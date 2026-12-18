package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import java.util.List;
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

    private static void assertFinalAlternativesAreOnRight(Key key) {
        assertNotNull("missing key", key);
        String[] alternatives = key.longPress;
        assertTrue("expected long-press alternatives", alternatives.length >= 4);
        int question = -1;
        int exclamation = -1;
        for (int i = 0; i < alternatives.length; i++) {
            if ("?".equals(alternatives[i])) {
                question = i;
            } else if ("!".equals(alternatives[i])) {
                exclamation = i;
            }
        }
        assertTrue("missing ? alternative", question >= 0);
        assertTrue("missing ! alternative", exclamation >= 0);
        assertEquals(
                "? should be one of the final two alternatives", alternatives.length - 2, question);
        assertEquals("! should be final alternative", alternatives.length - 1, exclamation);
    }

    @Test
    public void latinPeriodAndCommaLongPressKeepQuestionAndExclamationOnRight() {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(Language.ENGLISH, KeyboardLayout.MODE_LETTERS, false, options);
        assertFinalAlternativesAreOnRight(findLastRowKey(rows, Key.TYPE_PERIOD));
        assertFinalAlternativesAreOnRight(findLastRowKey(rows, Key.TYPE_COMMA));
    }
}
