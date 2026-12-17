package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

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

/** Combines frequency dictionaries, a statistical next-word model and personal data. */
public class SuggestionEngine {

    /** Called on the main thread once a language's resources have loaded. */
    public interface Listener {
        void onDictionaryReady(Language language);
    }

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
    private final Map<String, NextWordModel> nextWordModels =
            new LinkedHashMap<String, NextWordModel>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, NextWordModel> eldest) {
                    return size() > 6;
                }
            };
    private final Set<String> loading = new HashSet<String>();
    private final Object userLock = new Object();
    private final Map<String, List<String>> userCache = new HashMap<String, List<String>>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean closed;
    private boolean learningEnabled = true;
    private volatile boolean filterOffensive = false;
    private Listener listener;

    private static final Set<String> OFFENSIVE_WORDS = new HashSet<String>(java.util.Arrays.asList(
            "fuck", "fucking", "shit", "bitch", "cunt", "asshole", "dick", "piss", "bastard",
            "slut", "whore", "puta", "puto", "mierda", "joder", "cabron", "cabrón", "coño",
            "caralho", "merda", "porra", "foda", "блядь", "сука", "хуй", "пизда", "ебать"));

    public SuggestionEngine(Context context) {
        this.context = context.getApplicationContext();
        this.userDictionary = new UserDictionary(this.context);
    }

    public void setLearningEnabled(boolean enabled) {
        this.learningEnabled = enabled;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setFilterOffensive(boolean enabled) {
        this.filterOffensive = enabled;
    }

    public boolean isDictionaryLoaded(Language language) {
        return language != null && peekDictionary(language) != null;
    }

    /** True when the word is already known to the bundled or personal dictionary. */
    public boolean isKnownWord(Language language, String word) {
        if (language == null || word == null || word.length() == 0) {
            return true;
        }
        String lower = word.toLowerCase(Locale.ROOT);
        for (String userWord : getUserWords(language.code)) {
            if (userWord.equalsIgnoreCase(lower)) {
                return true;
            }
        }
        Dictionary dictionary = peekDictionary(language);
        return dictionary == null || dictionary.containsWord(word);
    }

    private boolean isOffensive(String value) {
        if (!filterOffensive || value == null) {
            return false;
        }
        String clean = value.toLowerCase(Locale.ROOT).trim();
        return OFFENSIVE_WORDS.contains(clean);
    }

    /** Starts loading a language's dictionary in the background if it is not cached yet. */
    public void preload(Language language) {
        if (language == null) {
            return;
        }
        ensureResources(language);
    }

    private boolean isLoadedLocked(String code) {
        return dictionaries.containsKey(code)
                && (Language.JA.equals(code) || nextWordModels.containsKey(code));
    }

    private void ensureResources(final Language language) {
        synchronized (dictionaryLock) {
            if (closed || isLoadedLocked(language.code) || loading.contains(language.code)) {
                return;
            }
            loading.add(language.code);
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                Dictionary loaded = Dictionary.load(context, language);
                NextWordModel model = NextWordModel.load(context, language);
                boolean notify;
                synchronized (dictionaryLock) {
                    loading.remove(language.code);
                    notify = !closed;
                    if (!closed) {
                        dictionaries.put(language.code, loaded);
                        nextWordModels.put(language.code, model);
                    }
                }
                if (notify) {
                    final Listener currentListener = listener;
                    if (currentListener != null) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!closed && listener != null) {
                                    listener.onDictionaryReady(language);
                                }
                            }
                        });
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

    private NextWordModel peekNextWordModel(Language language) {
        synchronized (dictionaryLock) {
            return nextWordModels.get(language.code);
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

    /** Best autocorrect candidate (edit distance aware), or null. */
    public String getCorrection(Language language, String word, String previousWord) {
        if (language == null || word == null || word.length() < 2) return null;
        if (Language.JA.equals(language.code) || Language.isPhonetic(language.code)) return null;
        String lower = word.toLowerCase(Locale.ROOT);
        // Don't "correct" a word that is already known.
        if (isKnownWord(language, lower)) return null;
        ensureResources(language);
        Dictionary dictionary = peekDictionary(language);
        if (dictionary == null) return null;

        String best = null;
        int bestScore = Integer.MIN_VALUE;
        int maxDist = lower.length() <= 4 ? 1 : 2;
        // Scan user words first
        for (String uw : getUserWords(language.code)) {
            int score = scoreCorrection(lower, uw.toLowerCase(Locale.ROOT), maxDist);
            if (score > bestScore) { bestScore = score; best = uw; }
        }
        // Scan frequent dictionary words (limited for performance)
        List<String> pool = dictionary.getTopWords(3000);
        for (String cand : pool) {
            if (cand == null) continue;
            String c = cand.toLowerCase(Locale.ROOT);
            int lenDiff = Math.abs(c.length() - lower.length());
            if (lenDiff > maxDist) continue;
            if (maxDist == 1 && c.charAt(0) != lower.charAt(0)) continue;
            int score = scoreCorrection(lower, c, maxDist);
            if (score > bestScore) { bestScore = score; best = cand; }
        }
        if (bestScore < 0) return null;
        return best;
    }

    private int scoreCorrection(String typed, String cand, int maxDist) {
        if (typed.equals(cand)) return Integer.MIN_VALUE;
        int dist = editDistance(typed, cand, maxDist);
        if (dist < 0 || dist > maxDist) return Integer.MIN_VALUE;
        int score = 100 - dist * 25;
        if (cand.charAt(0) == typed.charAt(0)) score += 10;
        // common prefix bonus
        int p = 0; while (p < typed.length() && p < cand.length() && typed.charAt(p) == cand.charAt(p)) p++;
        score += p * 2;
        return score;
    }

    private int editDistance(String a, String b, int limit) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > limit) return limit + 1;
        int[] prev = new int[lb + 1];
        int[] cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= lb; j++) {
                int cost = (ca == b.charAt(j - 1)) ? 0 : 1;
                int v = prev[j - 1] + cost;
                int ins = cur[j - 1] + 1;
                int del = prev[j] + 1;
                if (ins < v) v = ins;
                if (del < v) v = del;
                cur[j] = v;
                if (v < rowMin) rowMin = v;
            }
            if (rowMin > limit) return limit + 1;
            int[] tmp = prev; prev = cur; cur = tmp;
        }
        return prev[lb];
    }

    /** Prefix completions for the word currently being typed. */
    public List<String> getSuggestions(Language language, String prefix, int max) {
        List<String> result = new ArrayList<String>();
        if (prefix == null || prefix.length() == 0 || max <= 0) {
            return result;
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> userWords = getUserWords(language.code);
        for (String word : userWords) {
            if (word.startsWith(lower) || Util.normalize(word).startsWith(Util.normalize(prefix))) {
                add(result, word, prefix, max);
                if (result.size() >= max) {
                    return result;
                }
            }
        }
        ensureResources(language);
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

    /**
     * Next-word predictions after a completed word. Personal learned bigrams
     * come first, followed by the statistical corpus model (trigram then
     * bigram) and finally the most frequent words of the language so even a
     * never-seen word produces useful suggestions from the first day.
     */
    public List<String> getNextWords(Language language, String previousPreviousWord,
                                     String previousWord, int max) {
        List<String> result = new ArrayList<String>();
        if (previousWord == null || previousWord.length() == 0 || max <= 0) {
            return result;
        }
        String previous = previousWord.toLowerCase(Locale.ROOT);
        String previous2 = previousPreviousWord == null
                ? "" : previousPreviousWord.toLowerCase(Locale.ROOT);

        List<String> learned = userDictionary.getBigrams(language.code, previous, max);
        for (String word : learned) {
            addUnique(result, word, max);
        }

        ensureResources(language);
        NextWordModel model = peekNextWordModel(language);
        if (model != null) {
            if (previous2.length() > 0) {
                appendWords(result, model.lookupTrigram(previous2, previous), max);
            }
            appendWords(result, model.lookupBigram(previous), max);
        }
        if (result.size() < max) {
            Dictionary dictionary = peekDictionary(language);
            if (dictionary != null) {
                List<String> top = dictionary.getTopWords(max * 3);
                for (String word : top) {
                    addUnique(result, word, max);
                    if (result.size() >= max) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    private void appendWords(List<String> result, String[] words, int max) {
        if (words == null) {
            return;
        }
        for (String word : words) {
            if (result.size() >= max) {
                break;
            }
            addUnique(result, word, max);
        }
    }

    /** Candidates for Japanese kana/kanji conversion. */
    public List<String> getJapaneseSuggestions(Language language, String reading, int max) {
        List<String> result = new ArrayList<String>();
        if (reading == null || reading.length() == 0 || max <= 0) {
            return result;
        }
        ensureResources(language);
        Dictionary dictionary = peekDictionary(language);

        List<String> exact = dictionary == null
                ? new ArrayList<String>() : dictionary.lookupJapaneseExact(reading, max);
        List<String> predictive = dictionary == null
                ? new ArrayList<String>() : dictionary.lookupJapanesePredictive(reading, max * 2);

        // Short strips prioritise kanji/predictive candidates; the expanded
        // panel also keeps raw kana forms near the end for quick selection.
        // Wi/we keep both their hiragana (ゐ/ゑ) and katakana (ヰ/ヱ) spellings,
        // as well as the common うぃ/うぇ and ウィ/ウェ variants.
        int rawReserve = max >= 10 ? 6 : 0;
        int kanjiLimit = Math.max(0, max - rawReserve);
        for (int i = 0; i < exact.size() && result.size() < kanjiLimit; i++) {
            addUnique(result, exact.get(i), max);
        }
        for (int i = 0; i < predictive.size() && result.size() < kanjiLimit; i++) {
            addUnique(result, predictive.get(i), max);
        }
        if (max >= 10) {
            addKanaForms(result, reading, max);
        }
        if (result.size() < max) {
            for (int i = 0; i < predictive.size() && result.size() < max; i++) {
                addUnique(result, predictive.get(i), max);
            }
        }
        if (result.size() < max) {
            addKanaForms(result, reading, max);
        }
        return result;
    }

    /** Pinyin / Jyutping candidates: exact readings first, then predictive words. */
    public List<String> getPhoneticSuggestions(Language language, String reading, int max) {
        List<String> result = new ArrayList<String>();
        if (language == null || reading == null || max <= 0) {
            return result;
        }
        StringBuilder keyBuilder = new StringBuilder();
        for (int i = 0; i < reading.length(); i++) {
            char c = Character.toLowerCase(reading.charAt(i));
            if (c >= 'a' && c <= 'z') {
                keyBuilder.append(c);
            }
        }
        String key = keyBuilder.toString();
        if (key.length() == 0) {
            return result;
        }
        ensureResources(language);
        Dictionary dictionary = peekDictionary(language);
        if (dictionary == null) {
            return result;
        }
        List<String> exact = dictionary.lookupJapaneseExact(key, max);
        List<String> predictive = dictionary.lookupJapanesePredictive(key, max * 2);
        int exactFirst = Math.min(exact.size(), max >= 10 ? 6 : 3);
        for (int i = 0; i < exactFirst; i++) {
            addUnique(result, exact.get(i), max);
        }
        for (int i = 0; i < predictive.size() && result.size() < max; i++) {
            addUnique(result, predictive.get(i), max);
        }
        for (int i = exactFirst; i < exact.size() && result.size() < max; i++) {
            addUnique(result, exact.get(i), max);
        }
        return result;
    }

    /** Adds the raw kana spellings for the current reading, including wi/we variants. */
    private void addKanaForms(List<String> result, String reading, int max) {
        if (reading == null || reading.length() == 0) {
            return;
        }
        String alternate = swapWiWe(reading);
        String[] hiraganas = alternate.equals(reading)
                ? new String[]{reading} : new String[]{reading, alternate};
        for (String hira : hiraganas) {
            addUnique(result, hira, max);
        }
        for (String hira : hiraganas) {
            addUnique(result, JapaneseRomaji.toKatakana(hira), max);
        }
        for (String hira : hiraganas) {
            addUnique(result,
                    JapaneseInput.toHalfWidthKatakana(JapaneseRomaji.toKatakana(hira)), max);
        }
    }

    /** Converts between the common うぃ/うぇ spellings and ゐ/ゑ. */
    private String swapWiWe(String reading) {
        if (reading.indexOf("うぃ") >= 0 || reading.indexOf("うぇ") >= 0) {
            return reading.replace("うぃ", "ゐ").replace("うぇ", "ゑ");
        }
        if (reading.indexOf("ゐ") >= 0 || reading.indexOf("ゑ") >= 0) {
            return reading.replace("ゐ", "うぃ").replace("ゑ", "うぇ");
        }
        return reading;
    }

    private void addUnique(List<String> result, String value, int max) {
        if (result.size() >= max || value == null || value.length() == 0 || isOffensive(value)) {
            return;
        }
        for (String existing : result) {
            if (existing.equalsIgnoreCase(value)) {
                return;
            }
        }
        result.add(value);
    }

    private void add(List<String> result, String word, String prefix, int max) {
        if (result.size() >= max || word == null || word.length() == 0 || isOffensive(word)) {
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
        if (!learningEnabled || word == null || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code)) {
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

    public void learnTransition(final Language language, final String previous, final String next) {
        if (!learningEnabled || language == null || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code) || previous == null || next == null) {
            return;
        }
        final String prev = previous.trim().toLowerCase(Locale.ROOT);
        final String word = next.trim().toLowerCase(Locale.ROOT);
        if (prev.length() == 0 || word.length() == 0 || !Util.isLetter(prev)
                || !Util.isLetter(word)) {
            return;
        }
        if (closed) {
            return;
        }
        final String code = language.code;
        executor.execute(new Runnable() {
            @Override
            public void run() {
                if (!closed) {
                    userDictionary.learnBigram(code, prev, word);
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
