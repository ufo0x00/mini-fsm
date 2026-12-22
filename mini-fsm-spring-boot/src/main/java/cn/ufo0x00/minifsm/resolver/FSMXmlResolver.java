package cn.ufo0x00.minifsm.resolver;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMConstant;
import cn.ufo0x00.minifsm.FSMEdge;
import cn.ufo0x00.minifsm.FSMException;
import cn.ufo0x00.minifsm.FSMState;
import cn.ufo0x00.minifsm.FSMUtil;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 使用XML定义的状态机解析：
 * 只负责把XML解析成List<FSM>（根元素必须是fsm-list，不允许出现预期之外的标签，
 * 缺省的name为空串、type为normal，禁止DOCTYPE与外部实体以防XXE），
 * 校验由AbstractFSMResolver统一完成
 */
public class FSMXmlResolver extends AbstractFSMResolver {

    private static final String TAG_FSM_LIST = "fsm-list";
    private static final String TAG_FSM = "fsm";
    private static final String TAG_STATE = "state";
    private static final String TAG_JUMP = "jump";
    private static final String ATTR_ID = "id";
    private static final String ATTR_NAME = "name";
    private static final String ATTR_TYPE = "type";
    private static final String ATTR_TO = "to";

    public FSMXmlResolver() {
        super("FSM xml resolve error");
    }

    @Override
    protected List<FSM> parse(InputStream in) throws Exception {
        Document document = newDocumentBuilder().parse(in);
        return parse(document);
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
     * 把Document解析成List<FSM>，只做结构解析不做业务校验
     */
    private static List<FSM> parse(Document document) {
        Element root = document.getDocumentElement();
        if (Objects.isNull(root) || !TAG_FSM_LIST.equals(root.getTagName())) {
            throw new FSMException("FSM xml resolve error, root element must be <fsm-list>");
        }
        List<FSM> fsms = new ArrayList<>();
        for (Element fsmElement : childElements(root, TAG_FSM)) {
            fsms.add(parseFsm(fsmElement));
        }
        return fsms;
    }

    private static FSM parseFsm(Element fsmElement) {
        List<FSMState> states = new ArrayList<>();
        List<FSMEdge> edges = new ArrayList<>();
        for (Element stateElement : childElements(fsmElement, TAG_STATE)) {
            String stateId = FSMUtil.trimToNull(stateElement.getAttribute(ATTR_ID));
            String type = FSMUtil.trimToNull(stateElement.getAttribute(ATTR_TYPE));
            states.add(new FSMState(stateId, FSMUtil.trimToEmpty(stateElement.getAttribute(ATTR_NAME)),
                    Objects.isNull(type) ? FSMConstant.STATE_TYPE_NORMAL : type));
            for (Element jumpElement : childElements(stateElement, TAG_JUMP)) {
                edges.add(new FSMEdge(stateId, FSMUtil.trimToNull(jumpElement.getAttribute(ATTR_TO))));
            }
        }
        return new FSM(FSMUtil.trimToNull(fsmElement.getAttribute(ATTR_ID)), states, edges);
    }

    /**
     * 获取指定标签名的子元素，出现预期之外的标签直接报错
     */
    private static List<Element> childElements(Element parent, String expectedTag) {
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