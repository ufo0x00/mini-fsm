package cn.ufo0x00.minifsm.resolver;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMConstant;
import cn.ufo0x00.minifsm.FSMEdge;
import cn.ufo0x00.minifsm.FSMException;
import cn.ufo0x00.minifsm.FSMState;
import cn.ufo0x00.minifsm.FSMUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 状态机解析基类（模板方法）：
 * 子类只负责把定义解析成List<FSM>（{@link #parse}），
 * 入参判空、异常包装、解析后的统一校验（{@link #validate}）都在本类实现
 */
public abstract class FSMBaseResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(FSMBaseResolver.class);

    /**
     * 错误信息前缀，如 FSM xml resolve error
     */
    private final String errorPrefix;

    protected FSMBaseResolver(String errorPrefix) {
        this.errorPrefix = errorPrefix;
    }

    /**
     * 解析成状态机
     *
     * @param in
     * @return
     */
    public List<FSM> resolve(InputStream in) {
        if (Objects.isNull(in)) {
            throw error("input stream is null");
        }
        try {
            List<FSM> fsms = parse(in);
            validate(fsms);
            LOGGER.info("{} resolved, fsm size is {}", getClass().getSimpleName(), fsms.size());
            return fsms;
        } catch (FSMException e) {
            throw e;
        } catch (Exception e) {
            throw error("msg is " + e.getMessage(), e);
        }
    }

    public List<FSM> resolve(Path path) {
        if (Objects.isNull(path)) {
            throw error("path is null");
        }
        try (InputStream in = Files.newInputStream(path)) {
            return resolve(in);
        } catch (IOException e) {
            throw error("read path error, path is " + path + ", msg is " + e.getMessage(), e);
        }
    }

    public List<FSM> resolve(byte[] bytes) {
        if (Objects.isNull(bytes)) {
            throw error("bytes is null");
        }
        return resolve(new ByteArrayInputStream(bytes));
    }

    public List<FSM> resolve(String content) {
        if (Objects.isNull(content)) {
            throw error("content is null");
        }
        return resolve(content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 把定义解析成List<FSM>，缺省值由子类补齐，不校验
     */
    protected abstract List<FSM> parse(InputStream in) throws Exception;

    /**
     * 构建带错误前缀的异常，子类解析阶段的结构错误统一复用
     */
    protected FSMException error(String message) {
        return new FSMException(errorPrefix + ", " + message);
    }

    private FSMException error(String message, Throwable cause) {
        return new FSMException(errorPrefix + ", " + message, cause);
    }

    /**
     * type缺省为normal
     */
    protected static String typeOrDefault(String type) {
        return Objects.isNull(type) ? FSMConstant.STATE_TYPE_NORMAL : type;
    }

    /**
     * 校验解析出的状态机（XML与JSON共用）：
     * 至少一个fsm；fsm id非空且不重复；state id非空且不重复；
     * type只允许start/end/normal（缺省normal）；每个fsm必须恰好一个start；
     * edge的fromId/toId必须存在且不能重复；end状态不能有出边
     */
    private void validate(List<FSM> fsms) {
        if (Objects.isNull(fsms) || fsms.isEmpty()) {
            throw error("no fsm found");
        }
        Set<String> fsmIds = new HashSet<>();
        for (FSM fsm : fsms) {
            validateFsm(fsm);
            if (!fsmIds.add(fsm.getId())) {
                throw error("duplicate fsm id is [" + fsm.getId() + "]");
            }
        }
    }

    private void validateFsm(FSM fsm) {
        if (Objects.isNull(fsm)) {
            throw error("fsm is null");
        }
        if (FSMUtil.isBlank(fsm.getId())) {
            throw error("fsm id is blank");
        }
        String fsmId = fsm.getId();
        List<FSMState> states = fsm.getStates();
        if (FSMUtil.isEmpty(states)) {
            throw error("fsm [" + fsmId + "] has no state");
        }
        Map<String, FSMState> stateMap = validateStates(fsmId, states);
        validateEdges(fsmId, stateMap, fsm.getEdges());
    }

    /**
     * 校验状态并返回 规范化state id -> state 的映射
     */
    private Map<String, FSMState> validateStates(String fsmId, List<FSMState> states) {
        Map<String, FSMState> stateMap = new HashMap<>();
        int startCount = 0;
        for (FSMState state : states) {
            if (Objects.isNull(state) || FSMUtil.isBlank(state.getId())) {
                throw error("fsm [" + fsmId + "] has state with blank id");
            }
            if (Objects.nonNull(stateMap.put(key(state.getId()), state))) {
                throw error("fsm [" + fsmId + "] has duplicate state id [" + state.getId() + "]");
            }
            String type = FSMUtil.trimToNull(state.getType());
            if (Objects.nonNull(type) && !isValidType(type)) {
                throw error("fsm [" + fsmId + "] state [" + state.getId() + "] has invalid type [" + type + "]");
            }
            if (FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_START)) {
                startCount++;
            }
        }
        // 必须恰好一个start节点
        if (startCount != 1) {
            throw error("fsm [" + fsmId + "] must have exactly one start state, but was " + startCount);
        }
        return stateMap;
    }

    private static boolean isValidType(String type) {
        return FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_START)
                || FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_END)
                || FSMUtil.equalsIgnoreCase(type, FSMConstant.STATE_TYPE_NORMAL);
    }

    private void validateEdges(String fsmId, Map<String, FSMState> stateMap, List<FSMEdge> edges) {
        if (FSMUtil.isEmpty(edges)) {
            return;
        }
        Set<String> edgeKeys = new HashSet<>();
        for (FSMEdge edge : edges) {
            String fromId = Objects.isNull(edge) ? null : FSMUtil.trimToNull(edge.getFromId());
            if (Objects.isNull(fromId)) {
                throw error("fsm [" + fsmId + "] has edge with blank fromId");
            }
            FSMState fromState = stateMap.get(key(fromId));
            if (Objects.isNull(fromState)) {
                throw error("fsm [" + fsmId + "] edge jumps from unknown state [" + fromId + "]");
            }
            String toId = FSMUtil.trimToNull(edge.getToId());
            if (Objects.isNull(toId)) {
                throw error("fsm [" + fsmId + "] state [" + fromId + "] has edge with blank toId");
            }
            FSMState toState = stateMap.get(key(toId));
            if (Objects.isNull(toState)) {
                throw error("fsm [" + fsmId + "] state [" + fromId + "] jumps to unknown state [" + toId + "]");
            }
            if (FSMUtil.equalsIgnoreCase(fromState.getType(), FSMConstant.STATE_TYPE_END)) {
                throw error("fsm [" + fsmId + "] end state [" + fromId + "] can not jump to [" + toId + "]");
            }
            if (!edgeKeys.add(key(fromState.getId()) + "->" + key(toState.getId()))) {
                throw error("fsm [" + fsmId + "] has duplicate jump [" + fromId + " -> " + toId + "]");
            }
        }
    }

    /**
     * state id 比较key：去两端空白并转小写
     */
    private static String key(String stateId) {
        return FSMUtil.trimToEmpty(stateId).toLowerCase(Locale.ROOT);
    }

}