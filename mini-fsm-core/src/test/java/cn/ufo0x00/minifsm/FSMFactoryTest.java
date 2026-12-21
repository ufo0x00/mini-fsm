package cn.ufo0x00.minifsm;

import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

public class FSMFactoryTest {

    @Test
    public void registerAndGet() {
        FSM fsm = new FSM("fsm_factory_test", new ArrayList<>(), new ArrayList<>());
        FSMFactory.register("fsm_factory_test", fsm);
        assertSame(fsm, FSMFactory.get("fsm_factory_test"));
        assertNull(FSMFactory.get("fsm_factory_not_exists"));
        assertNull(FSMFactory.get(null));
        assertNull(FSMFactory.get("  "));
    }

    @Test
    public void registerAgainOverwrites() {
        FSM first = new FSM("fsm_factory_overwrite", new ArrayList<>(), new ArrayList<>());
        FSM second = new FSM("fsm_factory_overwrite", new ArrayList<>(), new ArrayList<>());
        FSMFactory.register("fsm_factory_overwrite", first);
        assertSame(first, FSMFactory.get("fsm_factory_overwrite"));
        FSMFactory.register("fsm_factory_overwrite", second);
        assertSame(second, FSMFactory.get("fsm_factory_overwrite"));
    }

    @Test
    public void registerBlankNameThrows() {
        try {
            FSMFactory.register("  ", new FSM("x", new ArrayList<>(), new ArrayList<>()));
            fail("expect FSMException");
        } catch (FSMException e) {
            // expected
        }
    }

    @Test
    public void registerNullFsmThrows() {
        try {
            FSMFactory.register("fsm_factory_null", null);
            fail("expect FSMException");
        } catch (FSMException e) {
            // expected
        }
    }

}