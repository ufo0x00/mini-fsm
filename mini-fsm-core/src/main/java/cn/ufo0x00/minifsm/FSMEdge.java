package cn.ufo0x00.minifsm;

/**
 * 状态的边
 */
public class FSMEdge {
    /**
     * 边的起点ID
     */
    private final String fromId;
    /**
     * 边的终点ID
     */
    private final String toId;

    public FSMEdge(String fromId, String toId) {
        this.fromId = fromId;
        this.toId = toId;
    }

    public String getFromId() {
        return fromId;
    }

    public String getToId() {
        return toId;
    }
}
