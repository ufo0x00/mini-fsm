package cn.ufo0x00.minifsm.springboot;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMConstant;
import cn.ufo0x00.minifsm.FSMException;
import cn.ufo0x00.minifsm.FSMState;
import cn.ufo0x00.minifsm.resolver.FSMResolver;
import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class FSMJsonResolverTest {

    private static void assertResolveError(String json, String expectedMsgPart) {
        try {
            FSMResolver.resolveJson(json.getBytes(StandardCharsets.UTF_8));
            fail("expect FSMException, but resolve success");
        } catch (FSMException e) {
            assertTrue("message is: " + e.getMessage(), e.getMessage().contains(expectedMsgPart));
        }
    }

    @Test
    public void resolveDemoJson() {
        InputStream in = getClass().getResourceAsStream("/demo.json");
        assertNotNull(in);
        List<FSM> fsms = FSMResolver.resolveJson(in);
        assertEquals(1, fsms.size());
        FSM fsm = fsms.get(0);
        assertEquals("review", fsm.getId());
        assertEquals(5, fsm.getStates().size());
        assertEquals(7, fsm.getEdges().size());

        // 状态类型与名称
        assertEquals(FSMConstant.STATE_TYPE_START, findState(fsm, "uploading").getType());
        assertEquals("资料上传中", findState(fsm, "uploading").getName());
        assertEquals(FSMConstant.STATE_TYPE_NORMAL, findState(fsm, "reviewing").getType());
        assertEquals(FSMConstant.STATE_TYPE_NORMAL, findState(fsm, "rejected").getType());
        assertEquals(FSMConstant.STATE_TYPE_END, findState(fsm, "finished").getType());
        assertEquals(FSMConstant.STATE_TYPE_END, findState(fsm, "canceled").getType());

        // 边
        assertTrue(fsm.canJump("uploading", "reviewing"));
        assertTrue(fsm.canJump("uploading", "canceled"));
        assertTrue(fsm.canJump("reviewing", "rejected"));
        assertTrue(fsm.canJump("reviewing", "finished"));
        assertTrue(fsm.canJump("reviewing", "canceled"));
        assertTrue(fsm.canJump("rejected", "canceled"));
        assertTrue(fsm.canJump("rejected", "uploading"));
        assertFalse(fsm.canJump("uploading", "finished"));
        assertFalse(fsm.canJump("finished", "canceled"));
    }

    @Test
    public void resolveByBytesAndPath() throws Exception {
        String json = "[{\"id\":\"simple\","
                + "\"states\":[{\"id\":\"s1\",\"name\":\"开始\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"name\":\"结束\",\"type\":\"end\"}],"
                + "\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s2\"}]}]";

        List<FSM> byBytes = FSMResolver.resolveJson(json.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, byBytes.size());
        assertEquals("simple", byBytes.get(0).getId());

        List<FSM> byString = FSMResolver.resolveJson(json);
        assertEquals(1, byString.size());
        assertEquals("simple", byString.get(0).getId());
        assertEquals(1, byString.get(0).getEdges().size());

        Path path = Files.createTempFile("mini-fsm-test", ".json");
        try {
            Files.write(path, json.getBytes(StandardCharsets.UTF_8));
            List<FSM> byPath = FSMResolver.resolveJson(path);
            assertEquals(1, byPath.size());
            assertEquals("simple", byPath.get(0).getId());
            assertEquals(1, byPath.get(0).getEdges().size());
        } finally {
            Files.deleteIfExists(path);
        }
    }

    @Test
    public void resolveMultipleFsmsInOneList() {
        String json = "[{\"id\":\"a\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"end\"}],\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s2\"}]},"
                + "{\"id\":\"b\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]}]";
        List<FSM> fsms = FSMResolver.resolveJson(json.getBytes(StandardCharsets.UTF_8));
        assertEquals(2, fsms.size());
        assertEquals("a", fsms.get(0).getId());
        assertEquals("b", fsms.get(1).getId());
        assertEquals(0, fsms.get(1).getEdges().size());
    }

    @Test
    public void edgesAndTypeAndNameCanBeOmitted() {
        String json = "[{\"id\":\"t\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},{\"id\":\"s2\"}]}]";
        FSM fsm = FSMResolver.resolveJson(json.getBytes(StandardCharsets.UTF_8)).get(0);
        assertEquals(FSMConstant.STATE_TYPE_NORMAL, findState(fsm, "s2").getType());
        assertEquals("", findState(fsm, "s2").getName());
        assertEquals(0, fsm.getEdges().size());
    }

    @Test
    public void stateTypeAndStateIdAreComparedIgnoreCase() {
        String json = "[{\"id\":\"c\",\"states\":[{\"id\":\"s1\",\"type\":\"START\"},"
                + "{\"id\":\"s2\",\"type\":\"End\"}],\"edges\":[{\"fromId\":\"S1\",\"toId\":\"S2\"}]}]";
        FSM fsm = FSMResolver.resolveJson(json.getBytes(StandardCharsets.UTF_8)).get(0);
        assertEquals(FSMConstant.STATE_TYPE_START, findState(fsm, "s1").getType().toLowerCase(Locale.ROOT));
        assertTrue(fsm.canJump("s1", "s2"));
        assertEquals("S1", fsm.getEdges().get(0).getFromId());
        assertEquals("S2", fsm.getEdges().get(0).getToId());
        // 大小写不同但视为同一个state，属于重复定义
        assertResolveError("[{\"id\":\"d\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},{\"id\":\"S1\"}]}]",
                "duplicate state id");
    }

    @Test
    public void resolveNullInput() {
        try {
            FSMResolver.resolveJson((InputStream) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("input stream is null"));
        }
        try {
            FSMResolver.resolveJson((byte[]) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("bytes is null"));
        }
        try {
            FSMResolver.resolveJson((Path) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("path is null"));
        }
        try {
            FSMResolver.resolveJson((String) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("content is null"));
        }
    }

    @Test
    public void resolveMalformedJson() {
        assertResolveError("[{\"id\":\"x\",", "FSM json resolve error");
        assertResolveError("", "FSM json resolve error");
    }

    @Test
    public void trailingContentIsRejected() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]}] []",
                "FSM json resolve error");
    }

    @Test
    public void rootElementMustBeArray() {
        assertResolveError("{}", "FSM json resolve error");
        assertResolveError("\"fsm\"", "FSM json resolve error");
        assertResolveError("null", "no fsm found");
    }

    @Test
    public void noFsmElement() {
        assertResolveError("[]", "no fsm found");
    }

    @Test
    public void fsmMustBeObject() {
        assertResolveError("[\"x\"]", "FSM json resolve error");
    }

    @Test
    public void fsmIdBlank() {
        assertResolveError("[{\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]}]", "fsm id is blank");
        assertResolveError("[{\"id\":\"  \",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]}]", "fsm id is blank");
    }

    @Test
    public void duplicateFsmId() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]},"
                + "{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}]}]", "duplicate fsm id");
    }

    @Test
    public void fsmWithoutState() {
        assertResolveError("[{\"id\":\"x\"}]", "has no state");
        assertResolveError("[{\"id\":\"x\",\"states\":[]}]", "has no state");
        assertResolveError("[{\"id\":\"x\",\"states\":null}]", "has no state");
        assertResolveError("[{\"id\":\"x\",\"states\":{}}]", "FSM json resolve error");
    }

    @Test
    public void stateIdBlank() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"name\":\"n\",\"type\":\"start\"}]}]",
                "has state with blank id");
    }

    @Test
    public void duplicateStateId() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},{\"id\":\"s1\"}]}]",
                "duplicate state id");
    }

    @Test
    public void invalidStateType() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"unknown\"}]}]", "invalid type");
    }

    @Test
    public void noStartState() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\"},{\"id\":\"s2\",\"type\":\"end\"}]}]",
                "must have exactly one start state, but was 0");
    }

    @Test
    public void multipleStartStates() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"start\"}]}]", "must have exactly one start state, but was 2");
    }

    @Test
    public void edgesMustBeArray() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],\"edges\":{}}]",
                "FSM json resolve error");
    }

    @Test
    public void edgeMustBeObject() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],\"edges\":[\"y\"]}]",
                "FSM json resolve error");
    }

    @Test
    public void edgeFromIdBlank() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],"
                + "\"edges\":[{\"toId\":\"s1\"}]}]", "has edge with blank fromId");
    }

    @Test
    public void edgeFromUnknownState() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],"
                + "\"edges\":[{\"fromId\":\"s9\",\"toId\":\"s1\"}]}]", "jumps from unknown state [s9]");
    }

    @Test
    public void edgeToIdBlank() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],"
                + "\"edges\":[{\"fromId\":\"s1\"}]}]", "has edge with blank toId");
    }

    @Test
    public void edgeToUnknownState() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"}],"
                + "\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s9\"}]}]", "jumps to unknown state [s9]");
    }

    @Test
    public void endStateCanNotJump() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"end\"}],"
                + "\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s2\"},{\"fromId\":\"s2\",\"toId\":\"s1\"}]}]",
                "can not jump");
    }

    @Test
    public void duplicateJump() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"end\"}],"
                + "\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s2\"},{\"fromId\":\"s1\",\"toId\":\"s2\"}]}]",
                "has duplicate jump");
    }

    @Test
    public void duplicateJumpIgnoreCase() {
        assertResolveError("[{\"id\":\"x\",\"states\":[{\"id\":\"s1\",\"type\":\"start\"},"
                + "{\"id\":\"s2\",\"type\":\"end\"}],"
                + "\"edges\":[{\"fromId\":\"s1\",\"toId\":\"s2\"},{\"fromId\":\"S1\",\"toId\":\"S2\"}]}]",
                "has duplicate jump");
    }

    private static FSMState findState(FSM fsm, String stateId) {
        for (FSMState state : fsm.getStates()) {
            if (stateId.equals(state.getId())) {
                return state;
            }
        }
        fail("state not found: " + stateId);
        return null;
    }

}