package cn.ufo0x00.minifsm;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class FSMTest {

    /**
     * editing(start) -> reviewing -> done(end)
     */
    private static FSM buildFsm(String id) {
        List<FSMState> states = Arrays.asList(
                new FSMState("editing", "编辑中", FSMConstant.STATE_TYPE_START),
                new FSMState("reviewing", "审查中"),
                new FSMState("done", "完成", FSMConstant.STATE_TYPE_END));
        List<FSMEdge> edges = Arrays.asList(
                new FSMEdge("editing", "reviewing"),
                new FSMEdge("reviewing", "done"));
        return new FSM(id, states, edges);
    }

    /**
     * 只收集指定fsmId的事件
     */
    private static List<FSMEvent> collectEvents(String fsmId) {
        List<FSMEvent> events = Collections.synchronizedList(new ArrayList<FSMEvent>());
        FSMEventManager.register(event -> {
            if (fsmId.equals(event.getFsmId())) {
                events.add(event);
            }
        });
        return events;
    }

    @Test
    public void canJump() {
        FSM fsm = buildFsm("fsm_test_can_jump");
        assertTrue(fsm.canJump("editing", "reviewing"));
        assertTrue(fsm.canJump("reviewing", "done"));
        assertFalse(fsm.canJump("editing", "done"));
        assertFalse(fsm.canJump("reviewing", "editing"));
        assertFalse(fsm.canJump("done", "reviewing"));
        assertFalse(fsm.canJump(null, "reviewing"));
        assertFalse(fsm.canJump("editing", null));
        assertFalse(fsm.canJump("editing", "  "));
        assertFalse(fsm.canJump("editing", "unknown"));
        assertFalse(fsm.canJump("unknown", "reviewing"));
        // state id比较忽略大小写与两端空白
        assertTrue(fsm.canJump(" EditIng ", "REVIEWING"));
    }

    @Test
    public void jumpPublishesBeforeThenRunsTransitionThenPublishesAfter() {
        FSM fsm = buildFsm("fsm_test_jump_ok");
        List<FSMEvent> events = collectEvents("fsm_test_jump_ok");
        List<String> calls = new ArrayList<>();
        assertTrue(fsm.jump("editing", "reviewing", "data-1",
                (fromId, toId, data) -> calls.add("transition:" + fromId + "->" + toId + ":" + data + ":" + events.size())));

        // 转移执行时before_jump已经发布，且transition拿到from/to/data
        assertEquals(Collections.singletonList("transition:editing->reviewing:data-1:1"), calls);
        assertEquals(2, events.size());

        FSMEvent before = events.get(0);
        assertEquals(FSMConstant.EVENT_NAME_BEFORE_JUMP, before.getName());
        assertEquals("fsm_test_jump_ok", before.getFsmId());
        assertEquals("editing", before.getFromStateId());
        assertEquals("reviewing", before.getToStateId());
        assertEquals("data-1", before.getData());
        assertTrue(before.isStartState());
        assertFalse(before.isEndState());

        FSMEvent after = events.get(1);
        assertEquals(FSMConstant.EVENT_NAME_AFTER_JUMP, after.getName());
        assertEquals("editing", after.getFromStateId());
        assertEquals("reviewing", after.getToStateId());
        assertEquals("data-1", after.getData());
        assertTrue(after.isStartState());
        assertFalse(after.isEndState());
    }

    @Test
    public void afterJumpEventCarriesEndStateFlag() {
        FSM fsm = buildFsm("fsm_test_jump_end");
        List<FSMEvent> events = collectEvents("fsm_test_jump_end");
        assertTrue(fsm.jump("reviewing", "done", null, (fromId, toId, data) -> {
        }));
        assertEquals(2, events.size());
        FSMEvent after = events.get(1);
        assertEquals(FSMConstant.EVENT_NAME_AFTER_JUMP, after.getName());
        assertFalse(after.isStartState());
        assertTrue(after.isEndState());
    }

    @Test
    public void rejectJumpPublishesRejectEventAndSkipsTransition() {
        FSM fsm = buildFsm("fsm_test_reject");
        List<FSMEvent> events = collectEvents("fsm_test_reject");
        AtomicBoolean executed = new AtomicBoolean(false);
        assertFalse(fsm.jump("editing", "done", "data-2", (fromId, toId, data) -> executed.set(true)));

        assertFalse(executed.get());
        assertEquals(1, events.size());
        FSMEvent reject = events.get(0);
        assertEquals(FSMConstant.EVENT_NAME_REJECT_JUMP, reject.getName());
        assertEquals("fsm_test_reject", reject.getFsmId());
        assertEquals("editing", reject.getFromStateId());
        assertEquals("done", reject.getToStateId());
        assertEquals("data-2", reject.getData());
        assertTrue(reject.isStartState());
        assertTrue(reject.isEndState());
    }

    @Test
    public void transitionExceptionIsWrappedAndAfterJumpIsNotPublished() {
        FSM fsm = buildFsm("fsm_test_exception");
        List<FSMEvent> events = collectEvents("fsm_test_exception");
        try {
            fsm.jump("editing", "reviewing", null, (fromId, toId, data) -> {
                throw new IllegalStateException("boom");
            });
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("boom"));
            assertNotNull(e.getCause());
            assertTrue(e.getCause() instanceof IllegalStateException);
        }
        // 只有before_jump，没有after_jump
        assertEquals(1, events.size());
        assertEquals(FSMConstant.EVENT_NAME_BEFORE_JUMP, events.get(0).getName());
    }

    @Test
    public void nullTransitionReturnsSilently() {
        FSM fsm = buildFsm("fsm_test_null_transition");
        List<FSMEvent> events = collectEvents("fsm_test_null_transition");
        assertFalse(fsm.jump("editing", "reviewing", null, null));
        assertTrue(events.isEmpty());
    }

}