package com.elgabo45.multikeyboard.input;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class SymSpellIndexTest {

    @Test
    public void editDistance_basic() {
        assertEquals(0, SymSpellIndex.editDistance("hello", "hello", 2));
        assertEquals(1, SymSpellIndex.editDistance("hello", "helo", 2));
        assertEquals(1, SymSpellIndex.editDistance("hello", "hellp", 2));
        assertEquals(1, SymSpellIndex.editDistance("hello", "hxllo", 2));
        assertTrue(SymSpellIndex.editDistance("hello", "world", 2) > 2);
    }

    @Test
    public void lookup_findsCloseWord() {
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry("hello", "hello", 100));
        entries.add(new Dictionary.Entry("help", "help", 80));
        entries.add(new Dictionary.Entry("world", "world", 90));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 100);
        List<String> res = idx.lookup("hellp", 1, 5);
        assertTrue(res.contains("hello"));
    }
}
