package cn.ufo0x00.minifsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 有限状态机
 * 无状态：不保存当前节点，调用方每次传入起始与目标节点，状态机只做校验、转移与事件发布
 */
public class FSM {

    private static final Logger LOGGER = LoggerFactory.getLogger(FSM.class);
    /**
     * 状态机的ID
     */
    private final String id;
    /**
     * 状态机的节点
     */
    private final List<FSMState> states;
    /**
     * 状态机的边
     */
    private final List<FSMEdge> edges;

    public FSM(String id, List<FSMState> states, List<FSMEdge> edges) {
        this.id = FSMUtil.trimToLowerCase(id);
        this.states = Collections.unmodifiableList(states);
        this.edges = Collections.unmodifiableList(edges);
    }

    public String getId() {
        return id;
    }

    /**
     * 获取有限状态机的状态集合
     *
     * @return
     */
    public List<FSMState> getStates() {
        return states;
    }

    /**
     * 获取有限状态机的边集合
     *
     * @return
     */
    public List<FSMEdge> getEdges() {
        return edges;
    }

    /**
     * 执行跳转
     *
     * @param fromStateId 当前节点ID
     * @param toStateId   目标节点ID
     * @param jumpData    状态转移时的数据
     * @param transition  状态转移
     * @param <T>
     * @return true代表跳转成功，false代表跳转失败
     */
    public <T> boolean jump(String fromStateId, String toStateId, T jumpData, FSMTransition<T> transition) {
        if (Objects.isNull(transition)) {
            // 如果转移动作在业务上是不存在的，那么你为什么要执行jump，吃多了没事吗?
            LOGGER.warn("FSM jump ignored, transition is null, fsmId is {}, fromStateId is {}, toStateId is {}", id, fromStateId, toStateId);
            return false;
        }
        // 可以跳转就跳
        if (canJump(fromStateId, toStateId)) {
            try {
                // 跳转前的事件发布
                FSMEventManager.publish(buildEvent(FSMConstant.EVENT_NAME_BEFORE_JUMP, fromStateId, toStateId, jumpData));
                transition.jump(fromStateId, toStateId, jumpData);
            } catch (Exception e) {
                throw new FSMException("FSM jump exception,msg is " + e.getMessage(), e);
            }
            // 跳转后的事件发布，只有转移成功才发布
            FSMEventManager.publish(buildEvent(FSMConstant.EVENT_NAME_AFTER_JUMP, fromStateId, toStateId, jumpData));
            return true;
        } else {
            // 禁止跳转的事件
            FSMEventManager.publish(buildEvent(FSMConstant.EVENT_NAME_REJECT_JUMP, fromStateId, toStateId, jumpData));
            return false;
        }
    }

    /**
     * 校验是否可以跳转
     *
     * @param fromStateId
     * @param toStateId
     * @return
     */
    public boolean canJump(String fromStateId, String toStateId) {
        if (FSMUtil.isBlank(fromStateId) || FSMUtil.isBlank(toStateId)) {
            return false;
        }
        // 起点和终点必须都是已定义的状态
        if (Objects.isNull(getState(fromStateId)) || Objects.isNull(getState(toStateId))) {
            return false;
        }
        // 存在对应的边即允许跳转
        for (FSMEdge edge : edges) {
            if (FSMUtil.equalsIgnoreCase(edge.getFromId(), fromStateId)
                    && FSMUtil.equalsIgnoreCase(edge.getToId(), toStateId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 根据ID查找状态
     *
     * @param stateId
     * @return 找不到返回null
     */
    private FSMState getState(String stateId) {
        for (FSMState state : states) {
            if (FSMUtil.equalsIgnoreCase(state.getId(), stateId)) {
                return state;
            }
        }
        return null;
    }

    /**
     * 构建事件
     *
     * @param name        事件名称
     * @param fromStateId 事件起点ID
     * @param toStateId   事件终点ID
     * @param data        事件数据
     * @return
     */
    private <T> FSMEvent<T> buildEvent(String name, String fromStateId, String toStateId, T data) {
        FSMEvent<T> event = new FSMEvent<>(name, id, fromStateId, toStateId, data);
        FSMState fromState = getState(fromStateId);
        event.setStartState(Objects.nonNull(fromState)
                && FSMUtil.equalsIgnoreCase(fromState.getType(), FSMConstant.STATE_TYPE_START));
        FSMState toState = getState(toStateId);
        event.setEndState(Objects.nonNull(toState)
                && FSMUtil.equalsIgnoreCase(toState.getType(), FSMConstant.STATE_TYPE_END));
        return event;
    }

}