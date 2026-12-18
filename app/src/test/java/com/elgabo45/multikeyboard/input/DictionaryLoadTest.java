package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import java.io.BufferedReader;
import java.io.StringReader;
import java.util.List;
import org.junit.Test;

public class DictionaryLoadTest {

    private static String codePoints(int... values) {
        StringBuilder out = new StringBuilder();
        for (int value : values) {
            out.appendCodePoint(value);
        }
        return out.toString();
    }

    @Test
    public void japaneseDictionary_usesOnlyReadingIndexAndNoCorrectionIndex() {
        String reading = codePoints(0x3042, 0x3044);
        String longerReadingA = reading + codePoints(0x304B, 0x3044);
        String longerReadingB = reading + codePoints(0x304B);
        String surfaceA = codePoints(0x4E00, 0x4E01);
        String surfaceB = codePoints(0x4E02, 0x4E03);
        String surfaceC = codePoints(0x4E04, 0x4E05);
        String surfaceD = codePoints(0x4E06, 0x4E07);
        String data =
                reading
                        + "\t"
                        + surfaceA
                        + "\t100\n"
                        + reading
                        + "\t"
                        + surfaceB
                        + "\t50\n"
                        + longerReadingA
                        + "\t"
                        + surfaceC
                        + "\t80\n"
                        + longerReadingB
                        + "\t"
                        + surfaceD
                        + "\t70\n";
        Dictionary dictionary =
                Dictionary.fromReader("ja", new BufferedReader(new StringReader(data)));

        assertEquals(4, dictionary.size());
        List<String> exact = dictionary.lookupJapaneseExact(reading, 10);
        assertEquals(2, exact.size());
        assertEquals(surfaceA, exact.get(0));
        assertEquals(surfaceB, exact.get(1));

        List<String> predictive = dictionary.lookupJapanesePredictive(reading, 10);
        assertTrue(predictive.contains(surfaceC));
        assertTrue(predictive.contains(surfaceD));
        assertFalse(
                "CJK dictionaries must not build a correction index",
                dictionary.hasCorrectionIndex());
    }

    @Test
    public void latinDictionary_correctionIndexBuildsOnDemandAndFindsTypo() {
        String target = TestTokens.letters(21, 5);
        String typo = TestTokens.replaceOne(target, 2);
        String data =
                target
                        + " 5000\n"
                        + TestTokens.letters(22, 5)
                        + " 100\n"
                        + TestTokens.letters(23, 5)
                        + " 80\n";
        Dictionary dictionary =
                Dictionary.fromReader("es", new BufferedReader(new StringReader(data)));

        assertEquals(3, dictionary.size());
        assertFalse(dictionary.hasCorrectionIndex());

        dictionary.ensureCorrectionIndex();
        assertTrue(dictionary.hasCorrectionIndex());
        List<String> corrections = dictionary.lookupCorrection(typo, 1, 5);
        assertTrue("expected generated target in " + corrections, corrections.contains(target));
    }

    @Test
    public void latinDictionary_correctsTwoSeparateTyposAsOneWord() {
        String target = TestTokens.letters(41, 6);
        String typo = TestTokens.replaceOne(target, 1);
        typo = TestTokens.replaceOne(typo, 4);
        String data =
                target
                        + " 5000\n"
                        + TestTokens.letters(42, 6)
                        + " 100\n"
                        + TestTokens.letters(43, 6)
                        + " 80\n";
        Dictionary dictionary =
                Dictionary.fromReader("es", new BufferedReader(new StringReader(data)));

        dictionary.ensureCorrectionIndex();
        List<String> corrections = dictionary.lookupCorrection(typo, 2, 10);
        assertTrue("expected " + target + " in " + corrections, corrections.contains(target));
        assertEquals(target, AutoCorrector.correct(typo, dictionary, null));
        List<String> fuzzy = SuggestionEngine.fuzzySuggestions(dictionary, typo, 5);
        assertTrue("expected fuzzy suggestion " + target, fuzzy.contains(target));
    }

    @Test
    public void latinDictionary_prefixLookupStillWorks() {
        String prefix = TestTokens.letters(31, 3);
        String first = prefix + TestTokens.letters(32, 2);
        String second = prefix + TestTokens.letters(33, 3);
        String unrelated = TestTokens.letters(34, 5);
        if (unrelated.startsWith(prefix)) {
            unrelated = TestTokens.letters(35, 5);
        }
        String data = first + " 1000\n" + second + " 500\n" + unrelated + " 400\n";
        Dictionary dictionary =
                Dictionary.fromReader("en", new BufferedReader(new StringReader(data)));
        List<String> results = dictionary.lookup(prefix, 10);
        assertTrue(results.contains(first));
        assertTrue(results.contains(second));
        assertFalse(results.contains(unrelated));
    }
}
