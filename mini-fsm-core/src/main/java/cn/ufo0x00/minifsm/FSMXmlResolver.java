package cn.ufo0x00.minifsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 使用内部类实现定义的解析
 * 解析与全部校验逻辑都在本类内完成：
 * 根元素必须是fsm-list；fsm id不能重复；state id不能重复；
 * type只允许start/end/normal（缺省normal）；每个fsm必须恰好一个start；
 * jump的to必须存在且不能重复；end状态不能有出边；不允许出现预期之外的标签
 */
public class FSMXmlResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(FSMXmlResolver.class);

    private FSMXmlResolver() {

    }

    /**
     * 解析成状态机
     *
     * @param in
     * @return
     */
    public static List<FSM> resolve(InputStream in) {
        if (Objects.isNull(in)) {
            throw new FSMException("FSM xml resolve error, input stream is null");
        }
        try {
            Document document = newDocumentBuilder().parse(in);
            List<FSM> fsms = new FSMListResolver(document).resolve();
            LOGGER.info("FSM xml resolved, fsm size is {}", fsms.size());
            return fsms;
        } catch (FSMException e) {
            throw e;
        } catch (Exception e) {
            throw new FSMException("FSM xml resolve error, msg is " + e.getMessage(), e);
        }
    }

    public static List<FSM> resolve(Path path) {
        if (Objects.isNull(path)) {
            throw new FSMException("FSM xml resolve error, path is null");
        }
        try (InputStream in = Files.newInputStream(path)) {
            return resolve(in);
        } catch (IOException e) {
            throw new FSMException("FSM xml resolve error, read path error, path is " + path
                    + ", msg is " + e.getMessage(), e);
        }
    }

    public static List<FSM> resolve(byte[] bytes) {
        if (Objects.isNull(bytes)) {
            throw new FSMException("FSM xml resolve error, bytes is null");
        }
        return resolve(new ByteArrayInputStream(bytes));
    }

    /**
     * 创建DocumentBuilder，禁用DOCTYPE与外部实体以防XXE
     */
    private static DocumentBuilder newDocumentBuilder() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(StrictErrorHandler.INSTANCE);
        return builder;
    }

    /**
     * 解析错误直接抛出，避免默认处理器向标准错误输出
     */
    private static final class StrictErrorHandler implements ErrorHandler {

        private static final StrictErrorHandler INSTANCE = new StrictErrorHandler();

        @Override
        public void warning(SAXParseException exception) {
            // 忽略警告
        }

        @Override
        public void error(SAXParseException exception) throws SAXParseException {
            throw exception;
        }

        @Override
        public void fatalError(SAXParseException exception) throws SAXParseException {
            throw exception;
        }
    }

    /**
     * fsm-list层级的解析与校验
     */
    private static final class FSMListResolver {

        private static final String TAG_FSM_LIST = "fsm-list";
        private static final String TAG_FSM = "fsm";
        private static final String TAG_STATE = "state";
        private static final String TAG_JUMP = "jump";
        private static final String ATTR_ID = "id";
        private static final String ATTR_NAME = "name";
        private static final String ATTR_TYPE = "type";
        private static final String ATTR_TO = "to";

        private final Document document;

        FSMListResolver(Document document) {
            this.document = document;
        }

        List<FSM> resolve() {
            Element root = document.getDocumentElement();
            if (Objects.isNull(root) || !TAG_FSM_LIST.equals(root.getTagName())) {
                throw new FSMException("FSM xml resolve error, root element must be <fsm-list>");
            }
            List<Element> fsmElements = childElements(root, TAG_FSM);
            if (FSMUtil.isEmpty(fsmElements)) {
                throw new FSMException("FSM xml resolve error, no <fsm> element found");
            }
            List<FSM> fsms = new ArrayList<>(fsmElements.size());
            Set<String> fsmIds = new HashSet<>();
            for (Element fsmElement : fsmElements) {
                FSM fsm = resolveFsm(fsmElement);
                if (!fsmIds.add(fsm.getId())) {
                    throw new FSMException("FSM xml resolve error, duplicate fsm id is [" + fsm.getId() + "]");
                }
                fsms.add(fsm);
            }
            return fsms;
        }

        private FSM resolveFsm(Element fsmElement) {
            String fsmId = FSMUtil.trimToNull(fsmElement.getAttribute(ATTR_ID));
            if (Objects.isNull(fsmId)) {
                throw new FSMException("FSM xml resolve error, <fsm> id is blank");
            }
            List<Element> stateElements = childElements(fsmElement, TAG_STATE);
            if (FSMUtil.isEmpty(stateElements)) {
                throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] has no <state> element");
            }
            List<FSMState> states = new ArrayList<>(stateElements.size());
            Map<String, FSMState> stateMap = new LinkedHashMap<>();
            for (Element stateElement : stateElements) {
                FSMState state = resolveState(fsmId, stateElement);
                if (Objects.nonNull(findState(stateMap, state.getId()))) {
                    throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] has duplicate state id ["
                            + state.getId() + "]");
                }
                stateMap.put(state.getId(), state);
                states.add(state);
            }
            // 必须恰好一个start节点
            int startCount = 0;
            for (FSMState state : states) {
                if (FSMUtil.equalsIgnoreCase(state.getType(), FSMConstant.STATE_TYPE_START)) {
                    startCount++;
                }
            }
            if (startCount != 1) {
                throw new FSMException("FSM xml resolve error, fsm [" + fsmId
                        + "] must have exactly one start state, but was " + startCount);
            }
            // 解析边
            List<FSMEdge> edges = new ArrayList<>();
            Set<String> edgeKeys = new HashSet<>();
            for (Element stateElement : stateElements) {
                String fromId = FSMUtil.trimToNull(stateElement.getAttribute(ATTR_ID));
                FSMState fromState = findState(stateMap, fromId);
                for (Element jumpElement : childElements(stateElement, TAG_JUMP)) {
                    String toId = FSMUtil.trimToNull(jumpElement.getAttribute(ATTR_TO));
                    if (Objects.isNull(toId)) {
                        throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] state [" + fromId
                                + "] has <jump> with blank to");
                    }
                    FSMState toState = findState(stateMap, toId);
                    if (Objects.isNull(toState)) {
                        throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] state [" + fromId
                                + "] jumps to unknown state [" + toId + "]");
                    }
                    if (FSMUtil.equalsIgnoreCase(fromState.getType(), FSMConstant.STATE_TYPE_END)) {
                        throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] end state [" + fromId
                                + "] can not jump to [" + toId + "]");
                    }
                    if (!edgeKeys.add(fromState.getId() + "->" + toState.getId())) {
                        throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] has duplicate jump ["
                                + fromId + " -> " + toId + "]");
                    }
                    edges.add(new FSMEdge(fromState.getId(), toState.getId()));
                }
            }
            return new FSM(fsmId, states, edges);
        }

        private FSMState resolveState(String fsmId, Element stateElement) {
            String stateId = FSMUtil.trimToNull(stateElement.getAttribute(ATTR_ID));
            if (Objects.isNull(stateId)) {
                throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] has state with blank id");
            }
            String name = FSMUtil.trimToEmpty(stateElement.getAttribute(ATTR_NAME));
            String type = FSMUtil.trimToNull(stateElement.getAttribute(ATTR_TYPE));
            if (Objects.isNull(type)) {
                type = FSMConstant.STATE_TYPE_NORMAL;
            }
            if (!FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_START)
                    && !FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_END)
                    && !FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_NORMAL)) {
                throw new FSMException("FSM xml resolve error, fsm [" + fsmId + "] state [" + stateId
                        + "] has invalid type [" + type + "]");
            }
            return new FSMState(stateId, name, type);
        }

        /**
         * 按ID查找状态，忽略大小写与两端空白
         *
         * @return 找不到返回null
         */
        private static FSMState findState(Map<String, FSMState> stateMap, String stateId) {
            for (FSMState state : stateMap.values()) {
                if (FSMUtil.equalsIgnoreCase(state.getId(), stateId)) {
                    return state;
                }
            }
            return null;
        }

        /**
         * 获取指定标签名的子元素，出现预期之外的标签直接报错
         */
        private List<Element> childElements(Element parent, String expectedTag) {
            List<Element> result = new ArrayList<>();
            NodeList nodes = parent.getChildNodes();
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node.getNodeType() != Node.ELEMENT_NODE) {
                    continue;
                }
                Element element = (Element) node;
                if (!expectedTag.equals(element.getTagName())) {
                    throw new FSMException("FSM xml resolve error, unexpected element <" + element.getTagName()
                            + "> under <" + parent.getTagName() + ">, expected <" + expectedTag + ">");
                }
                result.add(element);
            }
            return result;
        }
    }

}