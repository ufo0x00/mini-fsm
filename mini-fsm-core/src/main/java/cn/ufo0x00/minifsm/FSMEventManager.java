package cn.ufo0x00.minifsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 事件管理
 */
public class FSMEventManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(FSMEventManager.class);

    /**
     * 事件处理器列表，注册发生在启动期，发布发生在运行期，使用 CopyOnWriteArrayList 保证线程安全
     */
    private static final List<FSMEventHandler> HANDLERS = new CopyOnWriteArrayList<>();

    /**
     * 注册事项
     *
     * @param handler
     */
    public static void register(FSMEventHandler handler) {
        if (Objects.isNull(handler)) {
            return;
        }
        if (!HANDLERS.contains(handler)) {
            HANDLERS.add(handler);
        }
    }

    /**
     * 状态机内部发布时间
     * 单个处理器异常只记录日志，不影响其他处理器，也不影响主流程
     *
     * @param event
     */
    public static void publish(FSMEvent event) {
        if (Objects.isNull(event)) {
            return;
        }
        for (FSMEventHandler handler : HANDLERS) {
            try {
                handler.handle(event);
            } catch (Exception e) {
                LOGGER.error("FSM event handle error, event name is {}, fsmId is {}, from is {}, to is {}",
                        event.getName(), event.getFsmId(), event.getFromStateId(), event.getToStateId(), e);
            }
        }
    }

}