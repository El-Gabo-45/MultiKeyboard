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
    @Test
    public void contextualCandidateReceivesPreferenceBoost() {
        String typed = TestTokens.letters(5, 6);
        String candidate = TestTokens.replaceOne(typed, 2);
        int base = AutoCorrector.score(typed, candidate, 2);
        int contextual = AutoCorrector.score(typed, candidate, 2, true);
        assertEquals(base + 18, contextual);
        assertEquals(Integer.MIN_VALUE,
                AutoCorrector.score(typed, typed, 2, true));
    }

}
