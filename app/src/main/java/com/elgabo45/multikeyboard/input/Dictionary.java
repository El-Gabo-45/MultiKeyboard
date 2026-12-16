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
import java.util.zip.GZIPInputStream;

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
    private final String languageCode;

    private Dictionary(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public int size() {
        return byWord.size();
    }

    public static Dictionary load(Context context, Language language) {
        Dictionary dictionary = new Dictionary(language.code);
        AssetManager assets = context.getAssets();
        BufferedReader reader = null;
        try {
            InputStream stream = assets.open("dict/" + language.dictionaryAsset);
            reader = new BufferedReader(new InputStreamReader(
                    new GZIPInputStream(stream), "UTF-8"), 8192);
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
        } catch (Exception ignored) {
            // A missing dictionary simply means no predictions; typing still works.
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
        Collections.sort(dictionary.byWord, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.word.compareTo(b.word);
            }
        });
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
        return dictionary;
    }

    public List<String> lookup(String prefix, int max) {
        if (prefix == null || prefix.length() == 0) {
            return Collections.emptyList();
        }
        String lower = prefix.toLowerCase();
        String normalizedPrefix = Util.normalize(prefix);
        Set<String> seen = new HashSet<String>();
        List<Entry> matches = new ArrayList<Entry>();
        collect(byWord, lower, false, seen, matches);
        if (normalizedPrefix.length() > 0 && !normalizedPrefix.equals(lower)) {
            collect(byNormalized, normalizedPrefix, true, seen, matches);
        } else {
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
