package cn.ufo0x00.minifsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 事件管理
 */
public class FSMEventManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(FSMEventManager.class);

    /**
     * 全局事件处理器：未标注{@link FSMEventListener}（含lambda）或标注值为空，接收全部事件
     * 注册发生在启动期，发布发生在运行期，使用 CopyOnWriteArrayList 保证线程安全
     */
    private static final List<FSMEventHandler> GLOBAL_HANDLERS = new CopyOnWriteArrayList<>();

    /**
     * 按事件名订阅的处理器，key为规范化（trim+小写）后的事件名
     */
    private static final Map<String, List<FSMEventHandler>> NAMED_HANDLERS = new ConcurrentHashMap<>();

    /**
     * 注册事项
     * 实现类标注了{@link FSMEventListener}且值非空时按事件名分桶注册，publish时只回调订阅了该事件的处理器
     *
     * @param handler
     */
    public static void register(FSMEventHandler handler) {
        if (Objects.isNull(handler)) {
            return;
        }
        FSMEventListener listener = handler.getClass().getAnnotation(FSMEventListener.class);
        if (Objects.isNull(listener) || FSMUtil.isEmpty(listener.value())) {
            if (!GLOBAL_HANDLERS.contains(handler)) {
                GLOBAL_HANDLERS.add(handler);
            }
            return;
        }
        for (String eventName : listener.value()) {
            if (FSMUtil.isBlank(eventName)) {
                throw new FSMException("FSM event handler register error, event name is blank, handler is "
                        + handler.getClass().getName());
            }
            List<FSMEventHandler> handlers = NAMED_HANDLERS
                    .computeIfAbsent(normalize(eventName), key -> new CopyOnWriteArrayList<>());
            if (!handlers.contains(handler)) {
                handlers.add(handler);
            }
        }
    }

    /**
     * 状态机内部发布时间
     * 先执行标注了{@link FSMEventListener}的处理器（按事件名桶查），再执行未标注注解的全局处理器，
     * 已在命名桶中执行过的处理器跳过，防止重复执行
     * 单个处理器异常只记录日志，不影响其他处理器，也不影响主流程
     *
     * @param event
     */
    public static void publish(FSMEvent event) {
        if (Objects.isNull(event)) {
            return;
        }
        List<FSMEventHandler> namedHandlers = Collections.emptyList();
        if (!FSMUtil.isBlank(event.getName())) {
            List<FSMEventHandler> handlers = NAMED_HANDLERS.get(normalize(event.getName()));
            if (Objects.nonNull(handlers)) {
                namedHandlers = handlers;
            }
        }
        dispatch(namedHandlers, event);
        for (FSMEventHandler handler : GLOBAL_HANDLERS) {
            if (namedHandlers.contains(handler)) {
                continue;
            }
            handle(handler, event);
        }
    }

    /**
     * 回调处理器列表
     */
    private static void dispatch(List<FSMEventHandler> handlers, FSMEvent event) {
        for (FSMEventHandler handler : handlers) {
            handle(handler, event);
        }
    }

    /**
     * 回调单个处理器，异常隔离
     */
    private static void handle(FSMEventHandler handler, FSMEvent event) {
        try {
            handler.handle(event);
        } catch (Exception e) {
            LOGGER.error("FSM event handle error, event name is {}, fsmId is {}, from is {}, to is {}",
                    event.getName(), event.getFsmId(), event.getFromStateId(), event.getToStateId(), e);
        }
    }

    /**
     * 事件名规范化：trim转空串后转小写
     */
    private static String normalize(String eventName) {
        return FSMUtil.trimToEmpty(eventName).toLowerCase(Locale.ROOT);
    }

}