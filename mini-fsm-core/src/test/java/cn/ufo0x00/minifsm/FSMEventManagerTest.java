package cn.ufo0x00.minifsm;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class FSMEventManagerTest {

    private static FSMEvent newEvent(String name) {
        return new FSMEvent<>(name, "fsm_event_manager_test", "a", "b", null);
    }

    @FSMEventListener({"listener_case_a", "listener_case_b"})
    public static class NamedHandler implements FSMEventHandler {
        final List<FSMEvent> events = Collections.synchronizedList(new ArrayList<FSMEvent>());

        @Override
        public void handle(FSMEvent event) {
            events.add(event);
        }
    }

    /**
     * 模拟CGLIB代理：子类不重复标注，靠@Inherited继承注解
     */
    public static class ProxyNamedHandler extends NamedHandler {
    }

    @FSMEventListener
    public static class EmptyAnnotatedHandler implements FSMEventHandler {
        final List<FSMEvent> events = Collections.synchronizedList(new ArrayList<FSMEvent>());

        @Override
        public void handle(FSMEvent event) {
            events.add(event);
        }
    }

    @FSMEventListener({" ", "listener_blank_case"})
    public static class BlankNameHandler implements FSMEventHandler {
        @Override
        public void handle(FSMEvent event) {
        }
    }

    @Test
    public void annotatedHandlerOnlyReceivesSubscribedEvents() {
        NamedHandler handler = new NamedHandler();
        FSMEventManager.register(handler);

        FSMEventManager.publish(newEvent("listener_case_a"));
        FSMEventManager.publish(newEvent("listener_case_c"));
        FSMEventManager.publish(newEvent("other_event"));
        assertEquals(1, handler.events.size());
        assertEquals("listener_case_a", handler.events.get(0).getName());

        // 事件名匹配忽略大小写与两端空白
        FSMEventManager.publish(newEvent(" LISTENER_CASE_B "));
        assertEquals(2, handler.events.size());
        assertEquals(" LISTENER_CASE_B ", handler.events.get(1).getName());
    }

    @Test
    public void inheritedAnnotationWorksForSubclassProxy() {
        ProxyNamedHandler handler = new ProxyNamedHandler();
        FSMEventManager.register(handler);
        FSMEventManager.publish(newEvent("listener_case_a"));
        FSMEventManager.publish(newEvent("other_event"));
        assertEquals(1, handler.events.size());
    }

    @Test
    public void emptyAnnotationValueReceivesAllEvents() {
        EmptyAnnotatedHandler handler = new EmptyAnnotatedHandler();
        FSMEventManager.register(handler);
        FSMEventManager.publish(newEvent("empty_annotation_case_1"));
        FSMEventManager.publish(newEvent("empty_annotation_case_2"));
        assertEquals(2, handler.events.size());
    }

    @Test
    public void unannotatedLambdaReceivesAllEvents() {
        List<FSMEvent> events = Collections.synchronizedList(new ArrayList<FSMEvent>());
        FSMEventManager.register(event -> {
            if ("lambda_case_a".equals(event.getName()) || "lambda_case_b".equals(event.getName())) {
                events.add(event);
            }
        });
        FSMEventManager.publish(newEvent("lambda_case_a"));
        FSMEventManager.publish(newEvent("lambda_case_b"));
        assertEquals(2, events.size());
    }

    /**
     * 注解写两个规范化后相同的名字，注册时应去重
     */
    @FSMEventListener({"order_case", "ORDER_CASE"})
    public static class OrderNamedHandler implements FSMEventHandler {
        final List<String> calls;

        OrderNamedHandler(List<String> calls) {
            this.calls = calls;
        }

        @Override
        public void handle(FSMEvent event) {
            calls.add("named");
        }
    }

    @Test
    public void annotatedHandlersRunFirstAndOnlyOnce() {
        List<String> calls = Collections.synchronizedList(new ArrayList<String>());
        FSMEventManager.register(new OrderNamedHandler(calls));
        FSMEventManager.register(event -> {
            if ("order_case".equals(event.getName())) {
                calls.add("global");
            }
        });
        FSMEventManager.publish(newEvent("order_case"));
        // 先执行标注了注解的，再执行全局的；重复事件名只执行一次
        assertEquals(Arrays.asList("named", "global"), calls);
    }

    @Test
    public void blankEventNameInAnnotationThrows() {
        try {
            FSMEventManager.register(new BlankNameHandler());
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("event name is blank"));
        }
    }

    @Test
    public void handlerExceptionDoesNotAffectOtherHandlers() {
        FSMEventManager.register(event -> {
            if ("event_error_case".equals(event.getName())) {
                throw new IllegalStateException("handler boom");
            }
        });
        AtomicInteger count = new AtomicInteger();
        FSMEventManager.register(event -> {
            if ("event_error_case".equals(event.getName())) {
                count.incrementAndGet();
            }
        });
        FSMEventManager.publish(newEvent("event_error_case"));
        assertEquals(1, count.get());
    }

    @Test
    public void registerNullAndPublishNullAreIgnored() {
        FSMEventManager.register(null);
        FSMEventManager.publish(null);
    }

}