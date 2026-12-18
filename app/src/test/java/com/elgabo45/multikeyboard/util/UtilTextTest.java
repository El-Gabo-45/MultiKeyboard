package com.elgabo45.multikeyboard.util;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import org.junit.Test;

public class UtilTextTest {

    @Test
    public void previousWords_extractsTwoWordsBeforeCursor() {
        String first = TestTokens.letters(201, 5);
        String second = TestTokens.letters(202, 4);
        String third = TestTokens.letters(203, 6);
        String before = first + " " + second + ", " + third;
        String[] words = Util.previousWords(before);
        assertEquals(third, words[0]);
        assertEquals(second, words[1]);
    }

    @Test
    public void previousWords_handlesMissingTextAndPartialWord() {
        String[] empty = Util.previousWords("");
        assertEquals("", empty[0]);
        assertEquals("", empty[1]);
        String token = TestTokens.letters(204, 5);
        String[] words = Util.previousWords("   " + token + " ");
        assertEquals(token, words[0]);
        assertEquals("", words[1]);
        String[] partial = Util.previousWords(token.substring(0, 2));
        assertEquals(token.substring(0, 2), partial[0]);
        assertEquals("", partial[1]);
    }
}
