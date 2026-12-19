package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public class KeyboardLayoutTest {

    private static Key findLastRowKey(List<KeyboardLayout.Row> rows, int type) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            for (Key key : rows.get(i).keys) {
                if (key.type == type) {
                    return key;
                }
            }
        }
        return null;
    }

    private static void assertPunctuationAlternatives(Key key, String first) {
        assertNotNull("missing key", key);
        String[] alternatives = key.longPress;
        assertTrue("expected long-press alternatives", alternatives.length >= 4);
        assertEquals("first alternative drives the key hint and popup", first, alternatives[0]);
        Set<String> seen = new HashSet<String>();
        for (String alternative : alternatives) {
            assertTrue("duplicate alternative: " + alternative, seen.add(alternative));
        }
        assertTrue(seen.contains("?"));
        assertTrue(seen.contains("!"));
        assertTrue(seen.contains("¿"));
        assertTrue(seen.contains("¡"));
    }

    @Test
    public void latinPeriodAndCommaLongPressUseClosingMarksAsPrimary() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.SPANISH, KeyboardLayout.MODE_LETTERS, false, options);
        assertPunctuationAlternatives(findLastRowKey(rows, Key.TYPE_COMMA), "!");
        assertPunctuationAlternatives(findLastRowKey(rows, Key.TYPE_PERIOD), "?");
    }
}
