package com.elgabo45.multikeyboard.input;

import android.content.Context;

import com.elgabo45.multikeyboard.util.Util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Combines bundled frequency dictionaries with the user's learned words. */
public class SuggestionEngine {

    private final Context context;
    private final UserDictionary userDictionary;
    private final Object dictionaryLock = new Object();
    private final Map<String, Dictionary> dictionaries =
            new LinkedHashMap<String, Dictionary>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Dictionary> eldest) {
                    return size() > 6;
                }
            };
    private final Set<String> loading = new HashSet<String>();
    private final Object userLock = new Object();
    private final Map<String, List<String>> userCache = new HashMap<String, List<String>>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean closed;
    private boolean learningEnabled = true;

    public SuggestionEngine(Context context) {
        this.context = context.getApplicationContext();
        this.userDictionary = new UserDictionary(this.context);
    }

    public void setLearningEnabled(boolean enabled) {
        this.learningEnabled = enabled;
    }

    /** Starts loading a dictionary in the background if it is not cached yet. */
    public void preload(Language language) {
        if (language == null) {
            return;
        }
        ensureDictionary(language);
    }

    private void ensureDictionary(final Language language) {
        synchronized (dictionaryLock) {
            if (closed || dictionaries.containsKey(language.code) || loading.contains(language.code)) {
                return;
            }
            loading.add(language.code);
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Dictionary loaded = Dictionary.load(context, language);
                synchronized (dictionaryLock) {
                    loading.remove(language.code);
                    if (!closed) {
                        dictionaries.put(language.code, loaded);
                    }
                }
            }
        });
    }

    private Dictionary peekDictionary(Language language) {
        synchronized (dictionaryLock) {
            return dictionaries.get(language.code);
        }
    }

    private List<String> getUserWords(String languageCode) {
        synchronized (userLock) {
            List<String> words = userCache.get(languageCode);
            if (words == null) {
                words = userDictionary.getWords(languageCode);
                userCache.put(languageCode, words);
            }
            return words;
        }
    }

    public List<String> getSuggestions(Language language, String prefix, int max) {
        List<String> result = new ArrayList<String>();
        if (prefix == null || prefix.length() == 0) {
            return result;
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> userWords = getUserWords(language.code);
        for (String word : userWords) {
            if (word.startsWith(lower)) {
                add(result, word, prefix, max);
                if (result.size() >= max) {
                    return result;
                }
            }
        }
        ensureDictionary(language);
        Dictionary dictionary = peekDictionary(language);
        if (dictionary != null) {
            List<String> found = dictionary.lookup(prefix, max * 4);
            for (String word : found) {
                add(result, word, prefix, max);
                if (result.size() >= max) {
                    break;
                }
            }
        }
        return result;
    }

    /** Candidates for Japanese kana/kanji conversion. */
    public List<String> getJapaneseSuggestions(Language language, String reading, int max) {
        List<String> result = new ArrayList<String>();
        if (reading == null || reading.length() == 0 || max <= 0) {
            return result;
        }
        ensureDictionary(language);
        Dictionary dictionary = peekDictionary(language);
        String hiragana = reading;
        String katakana = JapaneseRomaji.toKatakana(reading);
        String halfWidth = JapaneseInput.toHalfWidthKatakana(katakana);

        List<String> exact = dictionary == null
                ? new ArrayList<String>() : dictionary.lookupJapaneseExact(reading, max);
        // Exact kanji conversions come first, followed by the raw kana forms,
        // and only then predictive conversions of longer readings.
        int kanjiSlots = exact.isEmpty() ? 0 : Math.max(1, max - 1);
        for (int i = 0; i < exact.size() && i < kanjiSlots; i++) {
            addUnique(result, exact.get(i), max);
        }
        addUnique(result, hiragana, max);
        addUnique(result, katakana, max);
        if (result.size() < max) {
            addUnique(result, halfWidth, max);
        }
        if (result.size() < max && dictionary != null) {
            List<String> predictive = dictionary.lookupJapanesePredictive(reading, max + 2);
            for (String word : predictive) {
                if (result.size() >= max) {
                    break;
                }
                if (!exact.contains(word)) {
                    addUnique(result, word, max);
                }
            }
        }
        return result;
    }

    private void addUnique(List<String> result, String value, int max) {
        if (result.size() >= max || value == null || value.length() == 0) {
            return;
        }
        for (String existing : result) {
            if (existing.equals(value)) {
                return;
            }
        }
        result.add(value);
    }

    private void add(List<String> result, String word, String prefix, int max) {
        if (result.size() >= max || word == null || word.length() == 0) {
            return;
        }
        String formatted = format(word, prefix);
        for (String existing : result) {
            if (existing.equalsIgnoreCase(formatted)) {
                return;
            }
        }
        result.add(formatted);
    }

    private String format(String word, String prefix) {
        if (prefix.length() == 0) {
            return word;
        }
        char first = prefix.charAt(0);
        if (Character.isUpperCase(first)) {
            if (prefix.equals(prefix.toUpperCase(Locale.ROOT))) {
                return word.toUpperCase(Locale.ROOT);
            }
            return Util.capitalize(word);
        }
        return word;
    }

    public void learn(final Language language, String word) {
        if (!learningEnabled || word == null || Language.JA.equals(language.code)) {
            return;
        }
        final String clean = word.trim();
        if (clean.length() < 2 || clean.length() > 40 || !Util.isLetter(clean)) {
            return;
        }
        final String code = language.code;
        final String lower = clean.toLowerCase(Locale.ROOT);
        if (closed) {
            return;
        }
        synchronized (userLock) {
            userCache.remove(code);
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                if (!closed) {
                    userDictionary.learn(code, lower);
                }
            }
        });
    }

    public void invalidateUserCache() {
        synchronized (userLock) {
            userCache.clear();
        }
    }

    public int getUserWordCount(String languageCode) {
        return userDictionary.count(languageCode);
    }

    public void clearUserWords() {
        userDictionary.clear();
        synchronized (userLock) {
            userCache.clear();
        }
    }

    public void close() {
        closed = true;
        executor.shutdown();
        userDictionary.close();
    }
}
