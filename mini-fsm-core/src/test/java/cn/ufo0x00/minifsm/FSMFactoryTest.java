package cn.ufo0x00.minifsm;

import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class FSMFactoryTest {

    @Test
    public void registerAndGet() {
        FSM fsm = new FSM("fsm_factory_test", new ArrayList<>(), new ArrayList<>());
        FSMFactory.register(fsm);
        assertSame(fsm, FSMFactory.get("fsm_factory_test"));
        assertNull(FSMFactory.get("fsm_factory_not_exists"));
        assertNull(FSMFactory.get(null));
        assertNull(FSMFactory.get("  "));
    }

    @Test
    public void fsmIdIsNormalizedAndLookupIgnoresCase() {
        // FSM构造时id统一trim+转小写
        FSM fsm = new FSM("  FSM_Factory_Case  ", new ArrayList<>(), new ArrayList<>());
        assertEquals("fsm_factory_case", fsm.getId());
        FSMFactory.register(fsm);
        // get忽略大小写与首尾空白
        assertSame(fsm, FSMFactory.get("fsm_factory_case"));
        assertSame(fsm, FSMFactory.get("FSM_FACTORY_CASE"));
        assertSame(fsm, FSMFactory.get("  Fsm_Factory_Case  "));
    }

    @Test
    public void registerAgainOverwrites() {
        FSM first = new FSM("fsm_factory_overwrite", new ArrayList<>(), new ArrayList<>());
        FSM second = new FSM("fsm_factory_overwrite", new ArrayList<>(), new ArrayList<>());
        FSMFactory.register(first);
        assertSame(first, FSMFactory.get("fsm_factory_overwrite"));
        FSMFactory.register(second);
        assertSame(second, FSMFactory.get("fsm_factory_overwrite"));
    }

    @Test
    public void registerBlankIdThrows() {
        try {
            FSMFactory.register(new FSM("  ", new ArrayList<>(), new ArrayList<>()));
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("fsm id is blank"));
        }
    }

    @Test
    public void registerNullFsmThrows() {
        try {
            FSMFactory.register(null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("fsm is null"));
        }
    }

}
