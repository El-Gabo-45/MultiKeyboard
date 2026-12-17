package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.content.res.AssetManager;

import com.elgabo45.multikeyboard.util.Util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A compact, frequency-ranked word list loaded from an asset. */
public class Dictionary {

    public static class Entry {
        public final String word;
        public final String normalized;
        public final int frequency;

        Entry(String word, String normalized, int frequency) {
            this.word = word;
            this.normalized = normalized;
            this.frequency = frequency;
        }
    }

    private final List<Entry> byWord = new ArrayList<Entry>();
    private final List<Entry> byNormalized = new ArrayList<Entry>();
    private final List<Entry> byFrequency = new ArrayList<Entry>();
    private final SymSpellIndex symSpell = new SymSpellIndex();
    private final String languageCode;

    private Dictionary(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public int size() {
        return byWord.isEmpty() ? byNormalized.size() : byWord.size();
    }

    public static Dictionary load(Context context, Language language) {
        AssetManager assets = context.getAssets();
        BufferedReader reader = null;
        try {
            InputStream stream = assets.open("dict/" + language.dictionaryAsset);
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"), 8192);
            return fromReader(language.code, reader);
        } catch (Exception ignored) {
            // A missing dictionary simply means no predictions; typing still works.
            return new Dictionary(language.code);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** Parses and indexes dictionary entries; package-visible for unit tests. */
    static Dictionary fromReader(String languageCode, BufferedReader reader) {
        Dictionary dictionary = new Dictionary(languageCode);
        boolean japaneseFamily = Language.JA.equals(languageCode)
                || Language.isPhonetic(languageCode);
        try {
            if (japaneseFamily) {
                loadJapanese(reader, dictionary);
            } else {
                loadLatin(reader, dictionary);
            }
        } catch (Exception ignored) {
        }
        Collections.sort(dictionary.byNormalized, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                int result = a.normalized.compareTo(b.normalized);
                if (result == 0) {
                    result = b.frequency - a.frequency;
                }
                return result;
            }
        });
        if (japaneseFamily) {
            // Japanese/Chinese only use reading-indexed lookups; avoid keeping
            // duplicate word/frequency lists and a huge unused correction index.
            return dictionary;
        }
        Collections.sort(dictionary.byWord, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.word.compareTo(b.word);
            }
        });
        dictionary.byFrequency.addAll(dictionary.byWord);
        Collections.sort(dictionary.byFrequency, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.frequency != b.frequency) {
                    return b.frequency - a.frequency;
                }
                return a.word.length() - b.word.length();
            }
        });
        return dictionary;
    }

    /**
     * Builds the SymSpell correction index. Call from a background thread (or
     * lazily when only a small dictionary needs it); never build it for CJK
     * dictionaries that do not use autocorrection.
     */
    public void ensureCorrectionIndex() {
        if (Language.JA.equals(languageCode) || Language.isPhonetic(languageCode)
                || byFrequency.isEmpty()) {
            return;
        }
        ensureDeletes();
    }

    public boolean hasCorrectionIndex() {
        return symSpell.isBuilt();
    }

    private static void loadLatin(BufferedReader reader, Dictionary dictionary) throws Exception {
        String line;
        while ((line = reader.readLine()) != null) {
            int split = line.lastIndexOf(' ');
            if (split <= 0) {
                continue;
            }
            String word = line.substring(0, split).trim();
            String countText = line.substring(split + 1).trim();
            if (word.length() == 0 || word.length() > 40) {
                continue;
            }
            int count;
            try {
                count = Integer.parseInt(countText);
            } catch (NumberFormatException e) {
                continue;
            }
            boolean valid = true;
            for (int i = 0; i < word.length(); ) {
                int cp = word.codePointAt(i);
                if (!Character.isLetter(cp) && cp != '\'' && cp != '\u2019' && cp != '-') {
                    valid = false;
                    break;
                }
                i += Character.charCount(cp);
            }
            if (!valid) {
                continue;
            }
            Entry entry = new Entry(word, Util.normalize(word), count);
            dictionary.byWord.add(entry);
            dictionary.byNormalized.add(entry);
        }
    }

    /** Loads the Japanese reading<TAB>surface<TAB>score asset (JMdict + FrequencyWords). */
    private static void loadJapanese(BufferedReader reader, Dictionary dictionary) throws Exception {
        String line;
        while ((line = reader.readLine()) != null) {
            int tab1 = line.indexOf('\t');
            if (tab1 <= 0) {
                continue;
            }
            int tab2 = line.indexOf('\t', tab1 + 1);
            if (tab2 <= tab1 + 1) {
                continue;
            }
            String reading = line.substring(0, tab1).trim();
            String surface = line.substring(tab1 + 1, tab2).trim();
            String scoreText = line.substring(tab2 + 1).trim();
            if (reading.length() == 0 || reading.length() > 40
                    || surface.length() == 0 || surface.length() > 24) {
                continue;
            }
            int score;
            try {
                score = Integer.parseInt(scoreText);
            } catch (NumberFormatException e) {
                continue;
            }
            // word = written surface, normalized = hiragana reading.
            Entry entry = new Entry(surface, toHiragana(reading), score);
            dictionary.byNormalized.add(entry);
        }
    }

    private static String toHiragana(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') {
                out.append((char) (c - 0x60));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public List<String> getTopWords(int max) {
        List<String> result = new ArrayList<String>();
        if (max <= 0) {
            return result;
        }
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < byFrequency.size() && result.size() < max; i++) {
            String word = byFrequency.get(i).word;
            if (seen.add(word)) {
                result.add(word);
            }
        }
        return result;
    }

    public List<String> lookup(String prefix, int max) {
        if (prefix == null || prefix.length() == 0) {
            return Collections.emptyList();
        }
        String lower = prefix.toLowerCase(java.util.Locale.ROOT);
        String normalizedPrefix = Util.normalize(prefix);
        Set<String> seen = new HashSet<String>();
        List<Entry> matches = new ArrayList<Entry>();
        collect(byWord, lower, false, seen, matches);
        if (normalizedPrefix.length() > 0) {
            collect(byNormalized, normalizedPrefix, true, seen, matches);
        }
        Collections.sort(matches, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.frequency != b.frequency) {
                    return b.frequency - a.frequency;
                }
                return a.word.length() - b.word.length();
            }
        });
        List<String> result = new ArrayList<String>();
        for (Entry entry : matches) {
            if (result.size() >= max) {
                break;
            }
            result.add(entry.word);
        }
        return result;
    }

    private int lowerBoundNormalized(String key) {
        int low = 0;
        int high = byNormalized.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (byNormalized.get(mid).normalized.compareTo(key) < 0) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    /** Exact kanji conversion lookup by hiragana reading, best ranked first. */
    public List<String> lookupJapaneseExact(String reading, int max) {
        if (reading == null || reading.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String key = toHiragana(reading);
        List<String> result = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        int low = lowerBoundNormalized(key);
        // Entries with the same reading are already sorted by score descending.
        for (int i = low; i < byNormalized.size() && result.size() < max; i++) {
            Entry entry = byNormalized.get(i);
            if (!entry.normalized.equals(key)) {
                break;
            }
            if (seen.add(entry.word)) {
                result.add(entry.word);
            }
        }
        return result;
    }

    /** True when the dictionary already contains this word (used by spell check). */
    public boolean containsWord(String word) {
        if (word == null || word.length() == 0) {
            return false;
        }
        String key = Util.normalize(word);
        int low = lowerBoundNormalized(key);
        for (int i = low; i < byNormalized.size(); i++) {
            Entry entry = byNormalized.get(i);
            if (!entry.normalized.equals(key)) {
                return false;
            }
            if (entry.word.equalsIgnoreCase(word)) {
                return true;
            }
        }
        return false;
    }

    /** Predictive kanji conversion: words whose reading starts with the input. */
    public List<String> lookupJapanesePredictive(String reading, int max) {
        if (reading == null || reading.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String key = toHiragana(reading);
        List<String> result = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        int low = lowerBoundNormalized(key);
        List<Entry> prefixes = new ArrayList<Entry>();
        for (int i = low; i < byNormalized.size() && prefixes.size() < 160; i++) {
            Entry entry = byNormalized.get(i);
            if (!entry.normalized.startsWith(key)) {
                break;
            }
            if (entry.normalized.length() > key.length()) {
                prefixes.add(entry);
            }
        }
        Collections.sort(prefixes, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.frequency != b.frequency) {
                    return b.frequency - a.frequency;
                }
                return a.word.length() - b.word.length();
            }
        });
        for (Entry entry : prefixes) {
            if (result.size() >= max) {
                break;
            }
            if (seen.add(entry.word)) {
                result.add(entry.word);
            }
        }
        return result;
    }

    /** Exact kanji candidates first, then predictive candidates if still needed. */
    public List<String> lookupJapanese(String reading, int max) {
        List<String> result = new ArrayList<String>(lookupJapaneseExact(reading, max));
        if (result.size() < max) {
            for (String word : lookupJapanesePredictive(reading, max - result.size())) {
                if (!result.contains(word)) {
                    result.add(word);
                }
            }
        }
        return result;
    }

    private void ensureDeletes() {
        if (!symSpell.isBuilt()) {
            // Keep the correction index compact for low-memory API 19 devices.
            symSpell.build(byFrequency, 3500);
        }
    }

    public List<String> lookupCorrection(String word, int maxDist, int max) {
        ensureDeletes();
        return symSpell.lookup(word, maxDist, max);
    }

    private void collect(List<Entry> entries, String prefix, boolean normalized,
                         Set<String> seen, List<Entry> matches) {
        int low = 0;
        int high = entries.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            Entry entry = entries.get(mid);
            String key = normalized ? entry.normalized : entry.word;
            if (key.compareTo(prefix) < 0) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        int collected = 0;
        for (int i = low; i < entries.size() && collected < 120; i++) {
            Entry entry = entries.get(i);
            String key = normalized ? entry.normalized : entry.word;
            if (!key.startsWith(prefix)) {
                break;
            }
            if (seen.add(entry.word)) {
                matches.add(entry);
                collected++;
            }
        }
    }
}
