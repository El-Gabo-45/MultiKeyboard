package com.elgabo45.multikeyboard.input;

import org.junit.Test;
import static org.junit.Assert.*;

public class AutoCorrectorTest {

    @Test
    public void score_prefersSmallDistance() {
        int good = AutoCorrector.score("hello", "hellp", 2);
        int bad = AutoCorrector.score("hello", "hxxxx", 2);
        assertTrue(good > bad);
        assertTrue(good > 0);
    }

    @Test
    public void score_rejectsSameWord() {
        assertEquals(Integer.MIN_VALUE, AutoCorrector.score("hello", "hello", 2));
    }
}
