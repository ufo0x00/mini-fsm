package cn.ufo0x00.minifsm.springboot;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMEventHandler;
import cn.ufo0x00.minifsm.FSMFactory;
import org.junit.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MiniFsmAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MiniFsmAutoConfiguration.class));

    @Test
    public void loadsDemoXmlByDefaultLocation() {
        contextRunner.run(context -> {
            assertNull(context.getStartupFailure());
            FSM fsm = FSMFactory.get("review");
            assertNotNull(fsm);
            assertTrue(fsm.canJump("uploading", "reviewing"));
            assertFalse(fsm.canJump("uploading", "finished"));
        });
    }

    @Test
    public void loadsXmlFromConfiguredLocation() {
        contextRunner.withPropertyValues("mini-fsm.locations=classpath:custom/custom.xml")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    FSM fsm = FSMFactory.get("custom");
                    assertNotNull(fsm);
                    assertTrue(fsm.canJump("created", "paid"));
                });
    }

    @Test
    public void loadsJsonFromConfiguredLocation() {
        contextRunner.withPropertyValues("mini-fsm.locations=classpath:custom/custom.json")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    FSM fsm = FSMFactory.get("custom-json");
                    assertNotNull(fsm);
                    assertTrue(fsm.canJump("created", "paid"));
                    assertFalse(fsm.canJump("paid", "created"));
                });
    }

    @Test
    public void loadsXmlAndJsonFromConfiguredLocations() {
        contextRunner.withPropertyValues(
                        "mini-fsm.locations=classpath:custom/custom.xml,classpath:custom/custom.json")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    FSM xmlFsm = FSMFactory.get("custom");
                    assertNotNull(xmlFsm);
                    assertTrue(xmlFsm.canJump("created", "paid"));
                    FSM jsonFsm = FSMFactory.get("custom-json");
                    assertNotNull(jsonFsm);
                    assertTrue(jsonFsm.canJump("created", "paid"));
                });
    }

    @Test
    public void registersEventHandlersFromContext() {
        contextRunner.withUserConfiguration(HandlerConfig.class).run(context -> {
            assertNull(context.getStartupFailure());
            HandlerMarker marker = context.getBean(HandlerMarker.class);
            FSM fsm = FSMFactory.get("review");
            assertNotNull(fsm);
            assertTrue(fsm.jump("uploading", "reviewing", "data", (fromId, toId, data) -> {
            }));
            assertTrue(marker.handled);
        });
    }

    public static class HandlerMarker {
        volatile boolean handled;
    }

    @Configuration
    public static class HandlerConfig {

        @Bean
        public HandlerMarker handlerMarker() {
            return new HandlerMarker();
        }

        @Bean
        public FSMEventHandler eventHandler(HandlerMarker marker) {
            return event -> marker.handled = true;
        }
    }

}