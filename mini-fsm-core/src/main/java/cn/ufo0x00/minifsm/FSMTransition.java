package cn.ufo0x00.minifsm;

/**
 * 状态转移
 */
@FunctionalInterface
public interface FSMTransition<T> {
    /**
     * 执行跳转
     *
     * @param fromStateId 当前节点ID
     * @param toStateId   目标节点ID
     * @param t           状态转移时的数据
     */
    void jump(String fromStateId, String toStateId, T t);
}