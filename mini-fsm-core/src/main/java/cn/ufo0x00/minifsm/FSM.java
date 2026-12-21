package cn.ufo0x00.minifsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

/**
 * 有限状态机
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
        this.id = id;
        this.states = states;
        this.edges = edges;
    }

    /**
     * 执行跳转
     *
     * @param fromStateId 当前节点ID
     * @param toStateId   目标节点ID
     * @param jumpData    状态转移时的数据
     * @param transition  状态转移
     * @param <T>
     */
    public <T> void jump(String fromStateId, String toStateId, T jumpData, FSMTransition<T> transition) {
        if (Objects.isNull(transition)) {
            LOGGER.warn("transition is null,fsmId={},fromStateId={},toStateId=", id, fromStateId, toStateId);
            return;
        }
        // 可以跳转就跳
        if (canJump(fromStateId, toStateId)) {
            try {
                // todo: 实现跳转前的事件发布 before_jump
                transition.jump(jumpData);
                // todo: 实现跳转后的事件发布: after_jump
            } catch (Exception e) {
                throw new FSMException("FSM jump exception,msg is " + e.getMessage(), e);
            }
        } else {
            // todo: 实现禁止跳转的事件: reject_jump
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
        // todo: 这里需要实现
        return false;
    }

}
