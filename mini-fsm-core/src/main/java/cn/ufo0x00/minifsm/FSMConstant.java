package cn.ufo0x00.minifsm;

/**
 * 状态机中的常量
 */
public interface FSMConstant {
    /**
     * 状态类型：开始
     */
    String STATE_TYPE_START = "start";
    /**
     * 状态类型：结束
     */
    String STATE_TYPE_END = "end";
    /**
     * 状态类型：正常
     */
    String STATE_TYPE_NORMAL = "normal";
    /**
     * 事件名称：跳转前
     */
    String EVENT_NAME_BEFORE_JUMP = "before_jump";
    /**
     * 事件名称：跳转后
     */
    String EVENT_NAME_AFTER_JUMP = "after_jump";
    /**
     * 事件名称：禁止跳转
     */
    String EVENT_NAME_REJECT_JUMP = "reject_jump";
    /**
     * 空字符串
     */
    String EMPTY = "";
}
