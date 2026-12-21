package cn.ufo0x00.minifsm;

import java.util.Map;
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
     * 一次一次的实现
     *
     * @param name
     * @param fsm
     */
    public static void register(final String name, final FSM fsm) {
        // todo: 实现注册
    }

    /**
     * 获取状态机
     *
     * @param id
     * @return
     */
    public static FSM get(final String id) {
        return FSM_FACTORY.get(id);
    }

}
