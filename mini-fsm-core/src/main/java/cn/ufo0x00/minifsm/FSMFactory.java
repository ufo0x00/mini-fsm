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
     * @param fsm 状态机
     */
    public static void register(final FSM fsm) {
        if (Objects.isNull(fsm)) {
            throw new FSMException("FSM register error, fsm is null");
        }
        if (FSMUtil.isBlank(fsm.getId())) {
            throw new FSMException("FSM register error, fsm id is blank");
        }
        FSM_FACTORY.put(fsm.getId(), fsm);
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
        return FSM_FACTORY.get(FSMUtil.trimToLowerCase(id.trim()));
    }

}