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

    @Test
    public void japaneseNumberPadRetainsVisibleJapaneseSymbolHints() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.japaneseNumber = true;
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(
                        Language.JAPANESE, KeyboardLayout.MODE_LETTERS, false, options);

        for (char digit = '0'; digit <= '9'; digit++) {
            Key key = findKeyByBase(rows, digit);
            assertNotNull("missing Japanese number key " + digit, key);
            assertTrue(
                    "number key " + digit + " must keep its symbol hints",
                    key.subLabel != null && !key.subLabel.isEmpty());
            assertTrue(
                    "number key " + digit + " must keep long-press alternatives",
                    key.longPress != null && key.longPress.length >= 5);
        }

        assertEquals("☆ →", findKeyByBase(rows, '1').subLabel);
        assertEquals("¥ $ €", findKeyByBase(rows, '2').subLabel);
        assertEquals("「 」 :", findKeyByBase(rows, '7').subLabel);
    }

    private static boolean fractionCountAtLeast(String[] values, String[] fractions, int min) {
        Set<String> set = new HashSet<String>(java.util.Arrays.asList(values));
        int count = 0;
        for (String fraction : fractions) {
            if (set.contains(fraction)) count++;
        }
        return count >= min;
    }

    private static String characterBases(KeyboardLayout.Row row, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end; i++) {
            result.append(row.keys.get(i).base);
        }
        return result.toString();
    }

    @Test
    public void latinLayoutProfilesProvideCorrectPhysicalRows() {
        assertLayoutRows(Language.LAYOUT_AZERTY, "azertyuiop", "qsdfghjklm", "wxcvbn");
        assertLayoutRows(Language.LAYOUT_QWERTZ, "qwertzuiopü", "asdfghjklöä", "yxcvbnmß");
        assertLayoutRows(Language.LAYOUT_COLEMAK, "qwfpgjluy", "arstdhneio", "zxcvbkm");
        assertLayoutRows(Language.LAYOUT_DVORAK, "',.pyfgcrl", "aoeuidhtns", ";qjkxbmwvz");
    }

    private static void assertLayoutRows(
            int layout, String topExpected, String middleExpected, String bottomExpected) {
        Language selected = Language.ENGLISH.withLayout(layout);
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(
                        selected, KeyboardLayout.MODE_LETTERS, false, new KeyboardLayout.Options());
        assertEquals("three letter rows plus the action row", 4, rows.size());
        assertEquals(topExpected, characterBases(rows.get(0), 0, rows.get(0).keys.size()));
        assertEquals(middleExpected, characterBases(rows.get(1), 0, rows.get(1).keys.size()));
        assertEquals(bottomExpected, characterBases(rows.get(2), 1, rows.get(2).keys.size() - 1));
        float totalBottomWeight = 0f;
        for (Key key : rows.get(2).keys) {
            totalBottomWeight += key.weight;
        }
        assertTrue("bottom row must fit a standard 10u keyboard", totalBottomWeight <= 10.01f);
    }

    @Test
    public void latinLanguagesCanChooseAllSupportedProfiles() {
        assertTrue(Language.supportsLayoutChoice(Language.ENGLISH));
        assertTrue(Language.isLayoutAllowed(Language.FRENCH, Language.LAYOUT_COLEMAK));
        assertTrue(Language.isLayoutAllowed(Language.GERMAN, Language.LAYOUT_DVORAK));
        assertFalse(Language.isLayoutAllowed(Language.JAPANESE, Language.LAYOUT_DVORAK));
    }

    @Test
    public void cachedLayoutsAreIsolatedFromCallerMutation() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        List<KeyboardLayout.Row> first =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        Key firstKey = first.get(0).keys.get(0);
        firstKey.label = "corrupted";
        firstKey.weight = 0.1f;
        firstKey.longPress[0] = "mutated";

        List<KeyboardLayout.Row> second =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        Key secondKey = second.get(0).keys.get(0);
        assertEquals("q", secondKey.label);
        assertEquals(1f, secondKey.weight, 0.001f);
        assertFalse(java.util.Arrays.asList(secondKey.longPress).contains("mutated"));
    }

    @Test
    public void everyBundledLanguageStillBuildsAUsableKeyboard() {
        for (Language language : Language.ALL) {
            List<KeyboardLayout.Row> rows =
                    KeyboardLayout.build(
                            language,
                            KeyboardLayout.MODE_LETTERS,
                            false,
                            new KeyboardLayout.Options());
            assertNotNull("missing layout for " + language.code, rows);
            assertFalse("empty layout for " + language.code, rows.isEmpty());
            for (KeyboardLayout.Row row : rows) {
                assertFalse("empty row for " + language.code, row.keys.isEmpty());
                for (Key key : row.keys) {
                    assertNotNull("null key for " + language.code, key);
                }
            }
        }
    }
}
