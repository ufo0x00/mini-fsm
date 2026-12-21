package cn.ufo0x00.minifsm;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 有限状态机工厂
 */
public final class FSMFactory {

    private FSMFactory() {

    }

    /**
     * 有限状态机工厂
     * key是状态机ID
     */
    private static final Map<String, FSM> FSM_FACTORY = new ConcurrentHashMap<>();

    /**
     * 注册状态机，重复注册时覆盖
     *
     * @param name 状态机ID
     * @param fsm  状态机
     */
    public static void register(final String name, final FSM fsm) {
        if (FSMUtil.isBlank(name)) {
            throw new FSMException("FSM register error, name is blank");
        }
        if (Objects.isNull(fsm)) {
            throw new FSMException("FSM register error, fsm is null, name is " + name);
        }
        FSM_FACTORY.put(name.trim(), fsm);
    }

    /**
     * 获取状态机
     *
     * @param id
     * @return
     */
    public static FSM get(final String id) {
        if (FSMUtil.isBlank(id)) {
            return null;
        }
        return FSM_FACTORY.get(id.trim());
    }

}