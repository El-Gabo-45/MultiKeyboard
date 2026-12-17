package com.elgabo45.multikeyboard.input;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/**
 * Guard tests: catch obvious performance regressions (not device microbenchmarks).
 */
public class PerformanceGuardTest {

    @Test
    public void symSpellLookup_staysFastForCommonCase() {
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        for (int i = 0; i < 8000; i++) {
            String w = "word" + i;
            entries.add(new Dictionary.Entry(w, w, 8000 - i));
        }
        entries.add(new Dictionary.Entry("hola", "hola", 9000));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 8000);

        long t0 = System.nanoTime();
        for (int i = 0; i < 500; i++) {
            idx.lookup("hqla", 1, 5);
            idx.lookup("word123", 1, 5);
        }
        long ms = (System.nanoTime() - t0) / 1000000L;
        // Very generous bound to catch catastrophic regressions only.
        assertTrue("lookup too slow: " + ms + "ms", ms < 3000);
    }

    @Test
    public void symSpellLookup_doesNotReturnGarbage() {
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry("hello", "hello", 100));
        entries.add(new Dictionary.Entry("help", "help", 90));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 100);
        List<String> res = idx.lookup("zzzzzz", 1, 5);
        assertTrue(res.isEmpty());
    }
}
