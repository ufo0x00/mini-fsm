package cn.ufo0x00.minifsm;

/**
 * 状态转移
 */
@FunctionalInterface
public interface FSMTransition<T> {
    /**
     * 执行跳转
     *
     * @param t
     */
    void jump(T t);
}
