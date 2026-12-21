package cn.ufo0x00.minifsm;

/**
 * 状态的事件
 */
public class FSMEvent<T> {
    /**
     * 优先状态机的ID
     */
    private final String fsmId;
    /**
     * 是否是起始节点:默认false
     */
    private boolean isStartState = false;
    /**
     * 事件的起点ID
     */
    private final String fromStateId;
    /**
     * 是否是终止节点: 默认false
     */
    private boolean isEndState = false;
    /**
     * 事件节点的终点ID
     */
    private final String toStateId;
    /**
     * 事件数据
     */
    private final T data;
    /**
     * 事件名称
     */
    private final String name;

    public FSMEvent(String name, String fsmId, String fromStateId, String toStateId, T data) {
        this.name = name;
        this.fsmId = fsmId;
        this.fromStateId = fromStateId;
        this.toStateId = toStateId;
        this.data = data;
    }

    public String getName() {
        return name;
    }

    public String getFsmId() {
        return fsmId;
    }

    public boolean isStartState() {
        return isStartState;
    }

    public void setStartState(boolean startState) {
        isStartState = startState;
    }

    public String getFromStateId() {
        return fromStateId;
    }

    public boolean isEndState() {
        return isEndState;
    }

    public void setEndState(boolean endState) {
        isEndState = endState;
    }

    public String getToStateId() {
        return toStateId;
    }

    public T getData() {
        return data;
    }


}
