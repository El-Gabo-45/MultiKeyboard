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

    private static void assertPunctuationAlternatives(Key key, String primary) {
        assertNotNull("missing key", key);
        assertEquals("key hint", primary, key.hintRight);
        String[] alternatives = key.longPress;
        assertTrue("expected punctuation alternatives", alternatives.length >= 9);
        assertEquals(
                "primary alternative drives default popup placement", primary, alternatives[0]);
        Set<String> seen = new HashSet<String>();
        for (String alternative : alternatives) {
            assertTrue("duplicate alternative: " + alternative, seen.add(alternative));
        }
        assertTrue(seen.contains("?"));
        assertTrue(seen.contains("!"));
        assertTrue(seen.contains("¿"));
        assertTrue(seen.contains("¡"));
        assertTrue(seen.contains("…"));
        assertTrue(seen.contains("\""));
    }

    @Test
    public void latinPeriodAndCommaLongPressHaveClosingMarksAsPrimary() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.SPANISH, KeyboardLayout.MODE_LETTERS, false, options);
        assertPunctuationAlternatives(findLastRowKey(rows, Key.TYPE_COMMA), "!");
        assertPunctuationAlternatives(findLastRowKey(rows, Key.TYPE_PERIOD), "?");
    }

    private static Key findKeyByBase(List<KeyboardLayout.Row> rows, char base) {
        for (KeyboardLayout.Row row : rows) {
            for (Key key : row.keys) {
                if (key.type == Key.TYPE_CHAR
                        && key.base != null
                        && key.base.length() == 1
                        && Character.toLowerCase(key.base.charAt(0)) == base) {
                    return key;
                }
            }
        }
        return null;
    }

    @Test
    public void numberRowUsesNonNumberQRowLongPressPrimary() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.numberRow = true;
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        Key q = findKeyByBase(rows, 'q');
        Key w = findKeyByBase(rows, 'w');
        Key a = findKeyByBase(rows, 'a');
        assertNotNull(q);
        assertNotNull(w);
        assertNotNull(a);
        assertNull("number row must not show numeric Q-row hint", q.hintRight);
        assertNull(w.hintRight);
        assertFalse(q.longPress[0].matches("\\d"));
        assertFalse(w.longPress[0].matches("\\d"));
        assertEquals("`", q.longPress[0]);
        assertEquals("~", w.longPress[0]);
        assertTrue(java.util.Arrays.asList(q.longPress).contains("\\"));
        assertEquals("@", a.longPress[0]);
    }

    @Test
    public void withoutNumberRowQRowKeepsNumberHintAndLongPress() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.numberRow = false;
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        Key q = findKeyByBase(rows, 'q');
        assertNotNull(q);
        assertEquals("1", q.hintRight);
        assertEquals("1", q.longPress[0]);
    }

    @Test
    public void digitLongPressPopupsIncludeSuperscriptAndFractions() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.numberRow = true;
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        KeyboardLayout.Row digitsRow = rows.get(0);
        String[] digits = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
        String[] superscripts = {"¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹", "⁰"};
        String[] fractions = {"½", "⅓", "⅔", "¼", "¾", "⅕", "⅖", "⅗", "⅙", "⅛", "⅜", "⅝"};
        assertEquals(digits.length, digitsRow.keys.size());
        for (int i = 0; i < digits.length; i++) {
            Key key = digitsRow.keys.get(i);
            assertEquals(digits[i], key.base);
            Set<String> alternatives = new HashSet<String>();
            for (String value : key.longPress) {
                assertTrue(
                        "duplicate alternative on " + digits[i] + ": " + value,
                        alternatives.add(value));
            }
            assertTrue(
                    "digit " + digits[i] + " missing superscript " + superscripts[i],
                    alternatives.contains(superscripts[i]));
            int fractionCount = 0;
            for (String fraction : fractions) {
                if (alternatives.contains(fraction)) fractionCount++;
            }
            assertTrue("digit " + digits[i] + " needs fraction alternatives", fractionCount >= 2);
        }
        Key zero = digitsRow.keys.get(9);
        assertTrue(java.util.Arrays.asList(zero.longPress).contains("⁰"));
        assertTrue(
                "0 popup missing Gboard superscript n",
                java.util.Arrays.asList(zero.longPress).contains("ⁿ"));
        assertTrue(
                "0 popup missing Gboard empty set",
                java.util.Arrays.asList(zero.longPress).contains("∅"));

        Key four = digitsRow.keys.get(3);
        assertTrue("4 popup must remain multi-row", four.longPress.length > 8);
        assertTrue(java.util.Arrays.asList(four.longPress).contains("⁴"));
        assertTrue(fractionCountAtLeast(four.longPress, fractions, 3));
    }

    private static boolean fractionCountAtLeast(String[] values, String[] fractions, int min) {
        Set<String> set = new HashSet<String>(java.util.Arrays.asList(values));
        int count = 0;
        for (String fraction : fractions) {
            if (set.contains(fraction)) count++;
        }
        return count >= min;
    }
}
