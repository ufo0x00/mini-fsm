package cn.ufo0x00.minifsm;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FSMUtilTest {

    @Test
    public void trimToEmpty() {
        assertEquals("", FSMUtil.trimToEmpty(null));
        assertEquals("", FSMUtil.trimToEmpty(""));
        assertEquals("", FSMUtil.trimToEmpty("   "));
        assertEquals("abc", FSMUtil.trimToEmpty("  abc  "));
    }

    @Test
    public void trimToNull() {
        assertNull(FSMUtil.trimToNull(null));
        assertNull(FSMUtil.trimToNull(""));
        assertNull(FSMUtil.trimToNull(" \t\n "));
        assertEquals("abc", FSMUtil.trimToNull("  abc  "));
    }

    @Test
    public void equalsIgnoreCase() {
        assertTrue(FSMUtil.equalsIgnoreCase("abc", "ABC"));
        assertTrue(FSMUtil.equalsIgnoreCase(" abc ", "ABC"));
        assertFalse(FSMUtil.equalsIgnoreCase(null, "abc"));
        assertFalse(FSMUtil.equalsIgnoreCase("abc", null));
        assertFalse(FSMUtil.equalsIgnoreCase("  ", "  "));
        assertFalse(FSMUtil.equalsIgnoreCase("abc", "abd"));
    }

    @Test
    public void trimToLowerCase() {
        assertEquals("", FSMUtil.trimToLowerCase(null));
        assertEquals("", FSMUtil.trimToLowerCase("   "));
        assertEquals("abc", FSMUtil.trimToLowerCase("  ABC  "));
        assertEquals("abc", FSMUtil.trimToLowerCase("AbC"));
    }

    @Test
    public void isBlank() {
        assertTrue(FSMUtil.isBlank(null));
        assertTrue(FSMUtil.isBlank(""));
        assertTrue(FSMUtil.isBlank("   "));
        assertFalse(FSMUtil.isBlank(" a "));
    }

}