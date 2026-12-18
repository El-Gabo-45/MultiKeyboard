package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class SymSpellIndexTest {

    @Test
    public void editDistance_basic() {
        String base = TestTokens.letters(71, 6);
        assertEquals(0, SymSpellIndex.editDistance(base, base, 2));
        assertEquals(1, SymSpellIndex.editDistance(base, TestTokens.removeAt(base, 2), 2));
        assertEquals(1, SymSpellIndex.editDistance(base, TestTokens.replaceOne(base, 4), 2));
        String inserted =
                base.substring(0, 2) + TestTokens.otherLetter(base.charAt(2)) + base.substring(2);
        assertEquals(1, SymSpellIndex.editDistance(base, inserted, 2));
        char[] aaa = new char[6];
        char[] zzz = new char[6];
        Arrays.fill(aaa, 'a');
        Arrays.fill(zzz, 'z');
        assertTrue(SymSpellIndex.editDistance(new String(aaa), new String(zzz), 2) > 2);
    }

    @Test
    public void lookup_findsWordWithTwoSeparateEdits() {
        String target = TestTokens.letters(84, 6);
        String typo = TestTokens.replaceOne(target, 1);
        typo = TestTokens.replaceOne(typo, 4);
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry(target, target, 100));
        entries.add(new Dictionary.Entry(TestTokens.letters(85, 6), TestTokens.letters(85, 6), 90));
        entries.add(new Dictionary.Entry(TestTokens.letters(86, 6), TestTokens.letters(86, 6), 80));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 100);

        assertFalse(idx.lookup(typo, 1, 5).contains(target));
        assertTrue(idx.lookup(typo, 2, 5).contains(target));
    }

    @Test
    public void lookup_findsCloseWord() {
        String target = TestTokens.letters(81, 5);
        String typo = TestTokens.replaceOne(target, 3);
        List<Dictionary.Entry> entries = new ArrayList<Dictionary.Entry>();
        entries.add(new Dictionary.Entry(target, target, 100));
        entries.add(new Dictionary.Entry(TestTokens.letters(82, 5), TestTokens.letters(82, 5), 80));
        entries.add(new Dictionary.Entry(TestTokens.letters(83, 5), TestTokens.letters(83, 5), 90));
        SymSpellIndex idx = new SymSpellIndex();
        idx.build(entries, 100);
        List<String> res = idx.lookup(typo, 1, 5);
        assertTrue(res.contains(target));
    }
}
