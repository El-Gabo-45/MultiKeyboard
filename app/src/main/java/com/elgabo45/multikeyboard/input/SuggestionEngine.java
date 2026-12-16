package com.elgabo45.multikeyboard.input;

import android.content.Context;

import com.elgabo45.multikeyboard.util.Util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Combines bundled frequency dictionaries with the user's learned words. */
public class SuggestionEngine {

    private final Context context;
    private final UserDictionary userDictionary;
    private final Map<String, Dictionary> dictionaries =
            new LinkedHashMap<String, Dictionary>(4, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Dictionary> eldest) {
                    return size() > 2;
                }
            };
    private final Map<String, List<String>> userCache = new HashMap<String, List<String>>();
    private boolean learningEnabled = true;

    public SuggestionEngine(Context context) {
        this.context = context.getApplicationContext();
        this.userDictionary = new UserDictionary(this.context);
    }

    public void setLearningEnabled(boolean enabled) {
        this.learningEnabled = enabled;
    }

    public synchronized void preload(Language language) {
        getDictionary(language);
    }

    private Dictionary getDictionary(Language language) {
        Dictionary dictionary = dictionaries.get(language.code);
        if (dictionary == null) {
            dictionary = Dictionary.load(context, language);
            dictionaries.put(language.code, dictionary);
        }
        return dictionary;
    }

    private List<String> getUserWords(String languageCode) {
        List<String> words = userCache.get(languageCode);
        if (words == null) {
            words = userDictionary.getWords(languageCode);
            userCache.put(languageCode, words);
        }
        return words;
    }

    public synchronized List<String> getSuggestions(Language language, String prefix, int max) {
        List<String> result = new ArrayList<String>();
        if (prefix == null || prefix.length() == 0) {
            return result;
        }
        String lower = prefix.toLowerCase();
        List<String> userWords = getUserWords(language.code);
        for (String word : userWords) {
            if (word.startsWith(lower)) {
                add(result, word, prefix, max);
                if (result.size() >= max) {
                    return result;
                }
            }
        }
        Dictionary dictionary = getDictionary(language);
        List<String> found = dictionary.lookup(prefix, max * 4);
        for (String word : found) {
            add(result, word, prefix, max);
            if (result.size() >= max) {
                break;
            }
        }
        return result;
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
            if (prefix.equals(prefix.toUpperCase())) {
                return word.toUpperCase();
            }
            return Util.capitalize(word);
        }
        return word;
    }

    public synchronized void learn(Language language, String word) {
        if (!learningEnabled || word == null) {
            return;
        }
        String clean = word.trim();
        if (clean.length() < 2 || clean.length() > 40 || !Util.isLetter(clean)) {
            return;
        }
        userDictionary.learn(language.code, clean.toLowerCase());
        userCache.remove(language.code);
    }

    public synchronized void invalidateUserCache() {
        userCache.clear();
    }

    public synchronized int getUserWordCount(String languageCode) {
        return userDictionary.count(languageCode);
    }

    public synchronized void clearUserWords() {
        userDictionary.clear();
        userCache.clear();
    }

    public void close() {
        userDictionary.close();
    }
}
