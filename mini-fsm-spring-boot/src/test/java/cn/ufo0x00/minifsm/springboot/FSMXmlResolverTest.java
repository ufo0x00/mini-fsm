package cn.ufo0x00.minifsm.springboot;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMConstant;
import cn.ufo0x00.minifsm.FSMException;
import cn.ufo0x00.minifsm.FSMState;
import cn.ufo0x00.minifsm.resolver.FSMResolver;
import org.junit.Test;

import java.io.ByteArrayInputStream;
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

public class FSMXmlResolverTest {

    private static String wrapFsm(String body) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" ?><fsm-list>" + body + "</fsm-list>";
    }

    private static void assertResolveError(String xml, String expectedMsgPart) {
        try {
            FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8));
            fail("expect FSMException, but resolve success");
        } catch (FSMException e) {
            assertTrue("message is: " + e.getMessage(), e.getMessage().contains(expectedMsgPart));
        }
    }

    @Test
    public void resolveDemoXml() {
        InputStream in = getClass().getResourceAsStream("/demo.xml");
        assertNotNull(in);
        List<FSM> fsms = FSMResolver.resolveXml(in);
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
        String xml = wrapFsm("<fsm id=\"simple\">"
                + "<state id=\"s1\" name=\"开始\" type=\"start\"><jump to=\"s2\"/></state>"
                + "<state id=\"s2\" name=\"结束\" type=\"end\"/>"
                + "</fsm>");

        List<FSM> byBytes = FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, byBytes.size());
        assertEquals("simple", byBytes.get(0).getId());

        List<FSM> byString = FSMResolver.resolveXml(xml);
        assertEquals(1, byString.size());
        assertEquals("simple", byString.get(0).getId());
        assertEquals(1, byString.get(0).getEdges().size());

        Path path = Files.createTempFile("mini-fsm-test", ".xml");
        try {
            Files.write(path, xml.getBytes(StandardCharsets.UTF_8));
            List<FSM> byPath = FSMResolver.resolveXml(path);
            assertEquals(1, byPath.size());
            assertEquals("simple", byPath.get(0).getId());
            assertEquals(1, byPath.get(0).getEdges().size());
        } finally {
            Files.deleteIfExists(path);
        }
    }

    @Test
    public void resolveMultipleFsmsInOneList() {
        String xml = wrapFsm("<fsm id=\"a\"><state id=\"s1\" type=\"start\"><jump to=\"s2\"/></state>"
                + "<state id=\"s2\" type=\"end\"/></fsm>"
                + "<fsm id=\"b\"><state id=\"s1\" type=\"start\"/></fsm>");
        List<FSM> fsms = FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8));
        assertEquals(2, fsms.size());
        assertEquals("a", fsms.get(0).getId());
        assertEquals("b", fsms.get(1).getId());
    }

    @Test
    public void stateTypeDefaultsToNormalAndNameDefaultsToEmpty() {
        String xml = wrapFsm("<fsm id=\"t\">"
                + "<state id=\"s1\" type=\"start\"/>"
                + "<state id=\"s2\"/>"
                + "</fsm>");
        FSM fsm = FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8)).get(0);
        assertEquals(FSMConstant.STATE_TYPE_NORMAL, findState(fsm, "s2").getType());
        assertEquals("", findState(fsm, "s2").getName());
    }

    @Test
    public void stateTypeAndStateIdAreComparedIgnoreCase() {
        String xml = wrapFsm("<fsm id=\"c\">"
                + "<state id=\"s1\" type=\"START\"><jump to=\"S2\"/></state>"
                + "<state id=\"s2\" type=\"End\"/>"
                + "</fsm>");
        FSM fsm = FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8)).get(0);
        assertEquals(FSMConstant.STATE_TYPE_START, findState(fsm, "s1").getType().toLowerCase(Locale.ROOT));
        assertTrue(fsm.canJump("s1", "s2"));
        assertEquals("s1", fsm.getEdges().get(0).getFromId());
        assertEquals("S2", fsm.getEdges().get(0).getToId());
        // 大小写不同但视为同一个state，属于重复定义
        assertResolveError(wrapFsm("<fsm id=\"d\"><state id=\"s1\" type=\"start\"/>"
                + "<state id=\"S1\"/></fsm>"), "duplicate state id");
    }

    @Test
    public void resolveNullInput() {
        try {
            FSMResolver.resolveXml((InputStream) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("input stream is null"));
        }
        try {
            FSMResolver.resolveXml((byte[]) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("bytes is null"));
        }
        try {
            FSMResolver.resolveXml((Path) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("path is null"));
        }
        try {
            FSMResolver.resolveXml((String) null);
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("content is null"));
        }
    }

    @Test
    public void resolveMalformedXml() {
        try {
            FSMResolver.resolveXml("<fsm-list><fsm id=\"x\">".getBytes(StandardCharsets.UTF_8));
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("FSM xml resolve error"));
        }
    }

    @Test
    public void resolveDoctypeIsRejected() {
        String xml = "<?xml version=\"1.0\"?><!DOCTYPE fsm-list [<!ENTITY xxe \"x\">]>"
                + "<fsm-list><fsm id=\"x\"><state id=\"s1\" type=\"start\"/></fsm></fsm-list>";
        try {
            FSMResolver.resolveXml(xml.getBytes(StandardCharsets.UTF_8));
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("FSM xml resolve error"));
        }
    }

    @Test
    public void resolveEmptyInputStream() {
        try {
            FSMResolver.resolveXml(new ByteArrayInputStream(new byte[0]));
            fail("expect FSMException");
        } catch (FSMException e) {
            assertTrue(e.getMessage().contains("FSM xml resolve error"));
        }
    }

    @Test
    public void rootElementMustBeFsmList() {
        assertResolveError("<other/>", "root element must be <fsm-list>");
    }

    @Test
    public void noFsmElement() {
        assertResolveError(wrapFsm(""), "no fsm found");
    }

    @Test
    public void fsmIdBlank() {
        assertResolveError(wrapFsm("<fsm><state id=\"s1\" type=\"start\"/></fsm>"), "fsm id is blank");
    }

    @Test
    public void duplicateFsmId() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"/></fsm>"
                + "<fsm id=\"x\"><state id=\"s1\" type=\"start\"/></fsm>"), "duplicate fsm id");
    }

    @Test
    public void fsmWithoutState() {
        assertResolveError(wrapFsm("<fsm id=\"x\"/>"), "has no state");
    }

    @Test
    public void stateIdBlank() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state name=\"n\" type=\"start\"/></fsm>"), "has state with blank id");
    }

    @Test
    public void duplicateStateId() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"/><state id=\"s1\"/></fsm>"),
                "duplicate state id");
    }

    @Test
    public void invalidStateType() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"/>"
                + "<state id=\"s2\" type=\"unknown\"/></fsm>"), "invalid type");
    }

    @Test
    public void noStartState() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\"/><state id=\"s2\" type=\"end\"/></fsm>"),
                "must have exactly one start state, but was 0");
    }

    @Test
    public void multipleStartStates() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"/>"
                + "<state id=\"s2\" type=\"start\"/></fsm>"), "must have exactly one start state, but was 2");
    }

    @Test
    public void jumpToBlank() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"><jump/></state></fsm>"),
                "has edge with blank toId");
    }

    @Test
    public void jumpToUnknownState() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"><jump to=\"s9\"/></state></fsm>"),
                "jumps to unknown state [s9]");
    }

    @Test
    public void endStateCanNotJump() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\"><jump to=\"s2\"/></state>"
                + "<state id=\"s2\" type=\"end\"><jump to=\"s1\"/></state></fsm>"), "can not jump");
    }

    @Test
    public void duplicateJump() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\">"
                + "<jump to=\"s2\"/><jump to=\"s2\"/></state><state id=\"s2\" type=\"end\"/></fsm>"),
                "has duplicate jump");
    }

    @Test
    public void unexpectedElement() {
        assertResolveError(wrapFsm("<fsm id=\"x\"><state id=\"s1\" type=\"start\">"
                + "<other/></state></fsm>"), "unexpected element <other>");
        assertResolveError(wrapFsm("<foo/>"), "unexpected element <foo>");
        assertResolveError(wrapFsm("<fsm id=\"x\"><other/></fsm>"), "unexpected element <other>");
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