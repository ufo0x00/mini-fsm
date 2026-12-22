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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 状态机解析模板类：
 * 子类只负责把定义解析成List<FSM>（{@link #parse}），
 * 入参判空、异常包装、解析后的统一校验（{@link #validate}）都在本类实现
 */
public abstract class AbstractFSMResolver {

    private static final Logger LOGGER = LoggerFactory.getLogger(AbstractFSMResolver.class);

    /**
     * 错误信息前缀，如 FSM xml resolve error
     */
    private final String errorPrefix;

    protected AbstractFSMResolver(String errorPrefix) {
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
            throw new FSMException(errorPrefix + ", input stream is null");
        }
        try {
            List<FSM> fsms = parse(in);
            validate(fsms);
            LOGGER.info("{} resolved, fsm size is {}", getClass().getSimpleName(), fsms.size());
            return fsms;
        } catch (FSMException e) {
            throw e;
        } catch (Exception e) {
            throw new FSMException(errorPrefix + ", msg is " + e.getMessage(), e);
        }
    }

    public List<FSM> resolve(Path path) {
        if (Objects.isNull(path)) {
            throw new FSMException(errorPrefix + ", path is null");
        }
        try (InputStream in = Files.newInputStream(path)) {
            return resolve(in);
        } catch (IOException e) {
            throw new FSMException(errorPrefix + ", read path error, path is " + path
                    + ", msg is " + e.getMessage(), e);
        }
    }

    public List<FSM> resolve(byte[] bytes) {
        if (Objects.isNull(bytes)) {
            throw new FSMException(errorPrefix + ", bytes is null");
        }
        return resolve(new ByteArrayInputStream(bytes));
    }

    /**
     * 把定义解析成List<FSM>，缺省值由子类补齐，不校验
     */
    protected abstract List<FSM> parse(InputStream in) throws Exception;

    /**
     * 校验解析出的状态机（XML与JSON共用）：
     * 至少一个fsm；fsm id非空且不重复；state id非空且不重复；
     * type只允许start/end/normal（缺省normal）；每个fsm必须恰好一个start；
     * edge的fromId/toId必须存在且不能重复；end状态不能有出边
     */
    private void validate(List<FSM> fsms) {
        if (Objects.isNull(fsms) || fsms.isEmpty()) {
            throw new FSMException(errorPrefix + ", no fsm found");
        }
        Set<String> fsmIds = new HashSet<>();
        for (FSM fsm : fsms) {
            validateFsm(fsm);
            if (!fsmIds.add(fsm.getId())) {
                throw new FSMException(errorPrefix + ", duplicate fsm id is [" + fsm.getId() + "]");
            }
        }
    }

    private void validateFsm(FSM fsm) {
        if (Objects.isNull(fsm)) {
            throw new FSMException(errorPrefix + ", fsm is null");
        }
        if (FSMUtil.isBlank(fsm.getId())) {
            throw new FSMException(errorPrefix + ", fsm id is blank");
        }
        String fsmId = fsm.getId();
        List<FSMState> states = fsm.getStates();
        if (Objects.isNull(states) || states.isEmpty()) {
            throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] has no state");
        }
        Set<String> stateIds = new HashSet<>();
        int startCount = 0;
        for (FSMState state : states) {
            if (Objects.isNull(state) || FSMUtil.isBlank(state.getId())) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] has state with blank id");
            }
            if (!stateIds.add(FSMUtil.trimToEmpty(state.getId()).toLowerCase())) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] has duplicate state id ["
                        + state.getId() + "]");
            }
            if (Objects.nonNull(FSMUtil.trimToNull(state.getType()))
                    && !FSMUtil.equalsIgnoreCase(state.getType(), FSMConstant.STATE_TYPE_START)
                    && !FSMUtil.equalsIgnoreCase(state.getType(), FSMConstant.STATE_TYPE_END)
                    && !FSMUtil.equalsIgnoreCase(state.getType(), FSMConstant.STATE_TYPE_NORMAL)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] state [" + state.getId()
                        + "] has invalid type [" + state.getType() + "]");
            }
            if (FSMUtil.equalsIgnoreCase(state.getType(), FSMConstant.STATE_TYPE_START)) {
                startCount++;
            }
        }
        // 必须恰好一个start节点
        if (startCount != 1) {
            throw new FSMException(errorPrefix + ", fsm [" + fsmId
                    + "] must have exactly one start state, but was " + startCount);
        }
        validateEdges(fsmId, states, fsm.getEdges());
    }

    private void validateEdges(String fsmId, List<FSMState> states, List<FSMEdge> edges) {
        if (Objects.isNull(edges) || edges.isEmpty()) {
            return;
        }
        Set<String> edgeKeys = new HashSet<>();
        for (FSMEdge edge : edges) {
            String fromId = Objects.isNull(edge) ? null : FSMUtil.trimToNull(edge.getFromId());
            if (Objects.isNull(fromId)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] has edge with blank fromId");
            }
            FSMState fromState = findState(states, fromId);
            if (Objects.isNull(fromState)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] edge jumps from unknown state ["
                        + fromId + "]");
            }
            String toId = FSMUtil.trimToNull(edge.getToId());
            if (Objects.isNull(toId)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] state [" + fromId
                        + "] has edge with blank toId");
            }
            FSMState toState = findState(states, toId);
            if (Objects.isNull(toState)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] state [" + fromId
                        + "] jumps to unknown state [" + toId + "]");
            }
            if (FSMUtil.equalsIgnoreCase(fromState.getType(), FSMConstant.STATE_TYPE_END)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] end state [" + fromId
                        + "] can not jump to [" + toId + "]");
            }
            String edgeKey = FSMUtil.trimToEmpty(fromState.getId()).toLowerCase() + "->"
                    + FSMUtil.trimToEmpty(toState.getId()).toLowerCase();
            if (!edgeKeys.add(edgeKey)) {
                throw new FSMException(errorPrefix + ", fsm [" + fsmId + "] has duplicate jump ["
                        + fromId + " -> " + toId + "]");
            }
        }
    }

    /**
     * 按ID查找状态，忽略大小写与两端空白
     *
     * @return 找不到返回null
     */
    private static FSMState findState(List<FSMState> states, String stateId) {
        for (FSMState state : states) {
            if (FSMUtil.equalsIgnoreCase(state.getId(), stateId)) {
                return state;
            }
        }
        return null;
    }

}