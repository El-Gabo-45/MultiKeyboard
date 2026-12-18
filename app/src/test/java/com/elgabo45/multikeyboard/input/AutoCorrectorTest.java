package com.elgabo45.multikeyboard.input;

import org.junit.Test;

import com.elgabo45.multikeyboard.TestTokens;

import static org.junit.Assert.*;

public class AutoCorrectorTest {

    @Test
    public void score_prefersSmallDistance() {
        String base = TestTokens.letters(1, 6);
        String close = TestTokens.replaceOne(base, 3);
        String far = TestTokens.letters(2, 6);
        int good = AutoCorrector.score(base, close, 2);
        int bad = AutoCorrector.score(base, far, 2);
        assertTrue(good > bad);
        assertTrue(good > 0);
    }

    @Test
    public void score_rejectsSameWord() {
        String base = TestTokens.letters(3, 5);
        assertEquals(Integer.MIN_VALUE, AutoCorrector.score(base, base, 2));
    }
}
