package com.elgabo45.multikeyboard.input;

import org.junit.Test;

import com.elgabo45.multikeyboard.TestTokens;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Guard tests: catch obvious performance regressions (not device microbenchmarks).
 */
public class PerformanceGuardTest {

    @Test
    public void symSpellLookup_staysFastForCommonCase() {
        String prefix = TestTokens.letters(51, 4);
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        for (int i = 0; i < 8000; i++) {
            String word = prefix + i;
            entries.add(new Dictionary.Entry(word, word, 8000 - i));
        }
        String target = TestTokens.letters(52, 5);
        String typo = TestTokens.replaceOne(target, 1);
        entries.add(new Dictionary.Entry(target, target, 9000));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 8000);

        long t0 = System.nanoTime();
        for (int i = 0; i < 500; i++) {
            idx.lookup(typo, 1, 5);
            idx.lookup(prefix + 123, 1, 5);
        }
        long ms = (System.nanoTime() - t0) / 1000000L;
        // Very generous bound to catch catastrophic regressions only.
        assertTrue("lookup too slow: " + ms + "ms", ms < 3000);
    }

    @Test
    public void symSpellLookup_doesNotReturnGarbage() {
        String first = TestTokens.letters(61, 5);
        String second = TestTokens.letters(62, 5);
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry(first, first, 100));
        entries.add(new Dictionary.Entry(second, second, 90));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 100);
        String unrelated = TestTokens.letters(63, 12);
        List<String> res = idx.lookup(unrelated, 1, 5);
        assertTrue(res.isEmpty());
    }
}
