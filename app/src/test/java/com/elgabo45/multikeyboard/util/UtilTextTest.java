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

    @Test
    public void wordEndingAtCursor_extractsPartialWordBeforeCursor() {
        String token = TestTokens.letters(205, 4);
        String partial = token.substring(0, 2);
        String sentence = TestTokens.letters(206, 3) + " " + partial;
        assertEquals(partial, Util.wordEndingAtCursor(sentence));
        assertEquals(token, Util.wordEndingAtCursor(sentence + token.substring(2)));
        assertEquals("", Util.wordEndingAtCursor(sentence + " "));
        assertEquals("", Util.wordEndingAtCursor(null));
        assertEquals("", Util.wordEndingAtCursor(""));
    }

    @Test
    public void wordEndingAtCursor_keepsContractionsAndHyphens() {
        String head = TestTokens.letters(207, 3);
        String tail = TestTokens.letters(208, 3);
        String contraction = head + "'" + tail;
        String hyphenated = head + "-" + tail;
        assertEquals(contraction, Util.wordEndingAtCursor(" " + contraction));
        assertEquals(hyphenated, Util.wordEndingAtCursor(" " + hyphenated));
        assertTrue(Util.isWordCodePoint('\''));
        assertTrue(Util.isWordCodePoint('-'));
        assertFalse(Util.isWordCodePoint(' '));
    }

    @Test
    public void wordAtCursor_returnsWholeWordFromMiddleOrEndIgnoringSpaces() {
        String word = TestTokens.letters(209, 4);
        String prefix = TestTokens.letters(210, 3);
        String suffix = TestTokens.letters(211, 3);
        String text = prefix + " " + word + " " + suffix;

        assertEquals(word, Util.wordStartingAtCursor(word + " " + suffix));
        assertEquals(word, Util.wordAtCursor(prefix + " ", word + " " + suffix));
        assertEquals(word, Util.wordAtCursor(prefix + " " + word, " " + suffix));
        assertEquals(word, Util.wordAtCursor(prefix + " " + word, ""));
        assertEquals(
                word, Util.wordAtCursor(prefix + " " + word.substring(0, 2), word.substring(2)));
        assertEquals("", Util.wordAtCursor(prefix + " ", " " + suffix));
        assertEquals("", Util.wordAtCursor("", " "));
        assertEquals(
                word.substring(0, 2),
                Util.wordAtCursor(prefix + " " + word.substring(0, 2), " " + suffix));
    }

    @Test
    public void graphemeClusterLengthBefore_coversSurrogatePairsAndSelectors() {
        String smile = new String(Character.toChars(0x1F600));
        assertEquals(2, Util.graphemeClusterLengthBefore("a" + smile, ("a" + smile).length()));
        String heart = new String(Character.toChars(0x2764)) + "\uFE0F";
        assertEquals(2, Util.graphemeClusterLengthBefore("x" + heart, ("x" + heart).length()));
        String keycap = "1\uFE0F\u20E3";
        assertEquals(3, Util.graphemeClusterLengthBefore(keycap, keycap.length()));
        assertEquals(2, Util.graphemeClusterLengthBefore("a\r\n", 3));
        assertEquals(0, Util.graphemeClusterLengthBefore("", 0));
        assertEquals(0, Util.graphemeClusterLengthBefore(null, 0));
    }

    @Test
    public void graphemeClusterLengthBefore_coversSkinToneFlagsAndZwj() {
        String thumbsUp = new String(Character.toChars(0x1F44D));
        String mediumSkin = new String(Character.toChars(0x1F3FD));
        String toned = thumbsUp + mediumSkin;
        assertEquals(4, Util.graphemeClusterLengthBefore(toned, toned.length()));

        String flag =
                new String(Character.toChars(0x1F1FA)) + new String(Character.toChars(0x1F1F8));
        assertEquals(4, Util.graphemeClusterLengthBefore("!" + flag, ("!" + flag).length()));

        String family =
                new String(Character.toChars(0x1F468))
                        + "\u200D"
                        + new String(Character.toChars(0x1F469))
                        + "\u200D"
                        + new String(Character.toChars(0x1F467));
        assertEquals(
                family.length(),
                Util.graphemeClusterLengthBefore("z" + family, ("z" + family).length()));
        assertEquals(1, Util.graphemeClusterLengthBefore("abc", 2));
    }
}
