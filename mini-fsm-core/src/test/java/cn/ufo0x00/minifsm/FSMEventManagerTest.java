package cn.ufo0x00.minifsm;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;

public class FSMEventManagerTest {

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
        FSMEventManager.publish(new FSMEvent<>("event_error_case", "fsm_event_manager_test", "a", "b", null));
        assertEquals(1, count.get());
    }

    @Test
    public void registerNullAndPublishNullAreIgnored() {
        FSMEventManager.register(null);
        FSMEventManager.publish(null);
    }

}