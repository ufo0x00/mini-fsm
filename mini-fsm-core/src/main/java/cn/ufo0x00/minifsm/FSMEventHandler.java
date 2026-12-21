package cn.ufo0x00.minifsm;

/**
 * 状态处理器
 */
@FunctionalInterface
public interface FSMEventHandler<T> {
    /**
     * 事件处理器
     *
     * @param event
     */
    void handle(FSMEvent<T> event);
}
