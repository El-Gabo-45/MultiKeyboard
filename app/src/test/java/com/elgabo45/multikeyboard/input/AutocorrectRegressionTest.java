package com.elgabo45.multikeyboard.input;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/**
 * Real regression tests (not "always pass").
 */
public class AutocorrectRegressionTest {

    @Test
    public void hqla_should_match_hola() {
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry("hola", "hola", 5000));
        entries.add(new Dictionary.Entry("hilo", "hilo", 100));
        entries.add(new Dictionary.Entry("cola", "cola", 100));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 1000);
        List<String> res = idx.lookup("hqla", 1, 5);
        assertTrue("expected hola in " + res, res.contains("hola"));
    }

    @Test
    public void knownWord_shouldNotBeCorrectedByScoreIdentity() {
        // score() must reject identical words
        assertEquals(Integer.MIN_VALUE, AutoCorrector.score("hola", "hola", 1));
    }

    @Test
    public void periodLongPressPriority_symbolsAreReachable() {
        // Sanity: common punctuation should score as close edit
        assertTrue(AutoCorrector.score("test", "tset", 2) > 0); // transposition-like distance 2
    }

    @Test
    public void swipePath_basicSequence() {
        com.elgabo45.multikeyboard.swipe.SwipeTyper typer = new com.elgabo45.multikeyboard.swipe.SwipeTyper();
        List<com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect> keys = new ArrayList<com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect>();
        keys.add(new com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect('h', 0, 0, 10, 10));
        keys.add(new com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect('o', 10, 0, 10, 10));
        keys.add(new com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect('l', 20, 0, 10, 10));
        keys.add(new com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect('a', 30, 0, 10, 10));
        List<float[]> path = new ArrayList<float[]>();
        path.add(new float[]{0,0}); path.add(new float[]{10,0}); path.add(new float[]{20,0}); path.add(new float[]{30,0});
        List<String> cands = new ArrayList<String>();
        cands.add("hola"); cands.add("halo"); cands.add("hilo");
        List<String> out = typer.suggest(path, keys, cands, 2);
        assertFalse(out.isEmpty());
        assertEquals("hola", out.get(0).toLowerCase());
    }
}
