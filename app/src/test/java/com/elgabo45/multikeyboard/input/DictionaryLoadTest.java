package com.elgabo45.multikeyboard.input;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.List;

import static org.junit.Assert.*;

public class DictionaryLoadTest {

    @Test
    public void japaneseDictionary_usesOnlyReadingIndexAndNoCorrectionIndex() {
        String data = "こう\t買う\t100\n"
                + "こう\t講う\t50\n"
                + "こうかい\t後悔\t80\n"
                + "こうか\t効果\t70\n";
        Dictionary dictionary = Dictionary.fromReader("ja",
                new BufferedReader(new StringReader(data)));

        assertEquals(4, dictionary.size());
        List<String> exact = dictionary.lookupJapaneseExact("こう", 10);
        assertEquals(2, exact.size());
        assertEquals("買う", exact.get(0));
        assertEquals("講う", exact.get(1));

        List<String> predictive = dictionary.lookupJapanesePredictive("こう", 10);
        assertTrue(predictive.contains("後悔"));
        assertTrue(predictive.contains("効果"));
        assertFalse("CJK dictionaries must not build a correction index",
                dictionary.hasCorrectionIndex());
    }

    @Test
    public void latinDictionary_correctionIndexBuildsOnDemandAndFindsTypo() {
        String data = "hola 5000\n"
                + "hilo 100\n"
                + "cola 80\n";
        Dictionary dictionary = Dictionary.fromReader("es",
                new BufferedReader(new StringReader(data)));

        assertEquals(3, dictionary.size());
        assertFalse(dictionary.hasCorrectionIndex());

        dictionary.ensureCorrectionIndex();
        assertTrue(dictionary.hasCorrectionIndex());
        List<String> corrections = dictionary.lookupCorrection("hqla", 1, 5);
        assertTrue("expected hola in " + corrections, corrections.contains("hola"));
    }

    @Test
    public void latinDictionary_prefixLookupStillWorks() {
        String data = "hello 1000\nhelp 500\nworld 400\n";
        Dictionary dictionary = Dictionary.fromReader("en",
                new BufferedReader(new StringReader(data)));
        List<String> results = dictionary.lookup("hel", 10);
        assertTrue(results.contains("hello"));
        assertTrue(results.contains("help"));
        assertFalse(results.contains("world"));
    }
}
