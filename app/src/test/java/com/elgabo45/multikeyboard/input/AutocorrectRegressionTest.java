package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import com.elgabo45.multikeyboard.swipe.SwipeTyper;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Real regression tests (not "always pass"). */
public class AutocorrectRegressionTest {

    @Test
    public void oneCharacterTypo_matchesDictionaryToken() {
        String target = TestTokens.letters(10, 5);
        String typo = TestTokens.replaceOne(target, 2);
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry(target, target, 5000));
        entries.add(
                new Dictionary.Entry(TestTokens.letters(11, 5), TestTokens.letters(11, 5), 100));
        entries.add(
                new Dictionary.Entry(TestTokens.letters(12, 5), TestTokens.letters(12, 5), 100));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 1000);
        List<String> res = idx.lookup(typo, 1, 5);
        assertTrue("expected generated target in " + res, res.contains(target));
    }

    @Test
    public void knownWord_shouldNotBeCorrectedByScoreIdentity() {
        String base = TestTokens.letters(13, 5);
        assertEquals(Integer.MIN_VALUE, AutoCorrector.score(base, base, 1));
    }

    @Test
    public void transposition_shouldScoreAsCloseEdit() {
        String base = TestTokens.letters(14, 4);
        String swapped = TestTokens.swap(base, 1, 2);
        assertTrue(AutoCorrector.score(base, swapped, 2) > 0);
    }

    @Test
    public void swipePath_basicSequence() {
        SwipeTyper typer = new SwipeTyper();
        String pathWord = TestTokens.letters(42, 4);
        List<SwipeTyper.KeyRect> keys = new ArrayList<SwipeTyper.KeyRect>();
        for (int i = 0; i < pathWord.length(); i++) {
            keys.add(new SwipeTyper.KeyRect(pathWord.charAt(i), i * 10, 0, 10, 10));
        }
        List<float[]> path = new ArrayList<float[]>();
        for (int i = 0; i < pathWord.length(); i++) {
            path.add(new float[] {i * 10, 0});
        }
        List<String> cands = new ArrayList<String>();
        cands.add(pathWord);
        cands.add(TestTokens.letters(43, 4));
        cands.add(TestTokens.letters(44, 4));
        List<String> out = typer.suggest(path, keys, cands, 2);
        assertFalse(out.isEmpty());
        assertEquals(pathWord, out.get(0).toLowerCase());
    }
}
