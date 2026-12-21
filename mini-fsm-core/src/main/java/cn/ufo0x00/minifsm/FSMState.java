package cn.ufo0x00.minifsm;

/**
 * 状态
 */
public class FSMState {
    /**
     * 状态ID
     */
    private final String id;
    /**
     * 状态名称
     */
    private final String name;
    /**
     * 状态类型：默认是正常
     */
    private final String type;

    public FSMState(String id, String name) {
        this(id, name, FSMConstant.STATE_TYPE_NORMAL);
    }

    public FSMState(String id, String name, String type) {
        this.id = id;
        this.name = name;
        this.type = type;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }
}
