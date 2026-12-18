package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.Collections;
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

    private static final int MAX_CACHED_DICTIONARIES = 8;
    private static final int MAX_CACHED_ENTRIES = 600000;
    private static final int MAX_CACHED_BIGRAMS = 64;

    private final Context context;
    private final UserDictionary userDictionary;
    private final Object dictionaryLock = new Object();
    private final Map<String, Dictionary> dictionaries =
            new LinkedHashMap<String, Dictionary>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Dictionary> eldest) {
                    if (size() > MAX_CACHED_DICTIONARIES
                            || SuggestionEngine.this.cachedEntryCount > MAX_CACHED_ENTRIES) {
                        SuggestionEngine.this.cachedEntryCount -= eldest.getValue().size();
                        SuggestionEngine.this.nextWordModels.remove(eldest.getKey());
                        return true;
                    }
                    return false;
                }
            };
    private int cachedEntryCount;
    private final Map<String, NextWordModel> nextWordModels =
            new LinkedHashMap<String, NextWordModel>(8, 0.75f, true);
    private final Set<String> loading = new HashSet<String>();
    private final Set<String> correctionPreparing = new HashSet<String>();
    private final Object userLock = new Object();
    private final Map<String, List<String>> userCache = new HashMap<String, List<String>>();
    private final Set<String> loadingUserWords = new HashSet<String>();
    private final Map<String, List<String>> bigramCache =
            new LinkedHashMap<String, List<String>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
                    return size() > MAX_CACHED_BIGRAMS;
                }
            };
    private final Set<String> loadingBigrams = new HashSet<String>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean closed;
    private volatile boolean autoCorrectEnabled;
    private boolean learningEnabled = true;
    private volatile boolean filterOffensive = false;
    private Listener listener;

    private volatile Set<String> offensiveWords;

    public SuggestionEngine(Context context) {
        this.context = context.getApplicationContext();
        this.userDictionary = new UserDictionary(this.context);
        this.autoCorrectEnabled = Prefs.isAutoCorrectEnabled(this.context);
    }

    public void setLearningEnabled(boolean enabled) {
        this.learningEnabled = enabled;
    }

    public void setAutoCorrectEnabled(boolean enabled) {
        this.autoCorrectEnabled = enabled;
        if (!enabled) {
            return;
        }
        List<Dictionary> snapshot;
        synchronized (dictionaryLock) {
            snapshot = new ArrayList<Dictionary>(dictionaries.values());
        }
        for (Dictionary dictionary : snapshot) {
            scheduleCorrectionIndex(dictionary);
        }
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

    private Set<String> getOffensiveWords() {
        Set<String> words = offensiveWords;
        if (words == null) {
            HashSet<String> loaded = new HashSet<String>();
            for (String line : Util.readAssetLines(context, "word_filters/offensive_words.txt")) {
                String clean = line.trim().toLowerCase(Locale.ROOT);
                if (clean.length() > 0 && clean.charAt(0) != '#') {
                    loaded.add(clean);
                }
            }
            words = loaded;
            offensiveWords = words;
        }
        return words;
    }

    private boolean isOffensive(String value) {
        if (!filterOffensive || value == null) {
            return false;
        }
        String clean = value.toLowerCase(Locale.ROOT).trim();
        return getOffensiveWords().contains(clean);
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
        executor.execute(
                new Runnable() {
                    @Override
                    public void run() {
                        Dictionary loaded = Dictionary.load(context, language);
                        if (autoCorrectEnabled) {
                            loaded.ensureCorrectionIndex();
                        }
                        NextWordModel model = NextWordModel.load(context, language);
                        boolean notify;
                        synchronized (dictionaryLock) {
                            loading.remove(language.code);
                            notify = !closed;
                            if (!closed) {
                                Dictionary previous = dictionaries.put(language.code, loaded);
                                if (previous != null) {
                                    cachedEntryCount -= previous.size();
                                }
                                cachedEntryCount += loaded.size();
                                nextWordModels.remove(language.code);
                                nextWordModels.put(language.code, model);
                            }
                        }
                        if (notify) {
                            final Listener currentListener = listener;
                            if (currentListener != null) {
                                mainHandler.post(
                                        new Runnable() {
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

    private void scheduleCorrectionIndex(final Dictionary dictionary) {
        if (dictionary == null || closed || dictionary.hasCorrectionIndex()) {
            return;
        }
        final String code = dictionary.getLanguageCode();
        if (Language.JA.equals(code) || Language.isPhonetic(code)) {
            return;
        }
        synchronized (dictionaryLock) {
            if (closed || !correctionPreparing.add(code)) {
                return;
            }
        }
        executor.execute(
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            dictionary.ensureCorrectionIndex();
                        } finally {
                            synchronized (dictionaryLock) {
                                correctionPreparing.remove(code);
                            }
                            // The index is also used for fuzzy suggestions when autocorrect
                            // is off. Refresh the strip once it becomes available so a typo
                            // does not leave suggestions empty until the next key press.
                            final Language ready = Language.get(code);
                            if (ready != null) {
                                mainHandler.post(
                                        new Runnable() {
                                            @Override
                                            public void run() {
                                                if (!closed && listener != null) {
                                                    listener.onDictionaryReady(ready);
                                                }
                                            }
                                        });
                            }
                        }
                    }
                });
    }

    /**
     * Personal dictionary reads happen on the background executor. The UI thread always gets an
     * immediately-available snapshot (possibly empty while the first load is still running) instead
     * of blocking on SQLite.
     */
    private List<String> getUserWords(final String languageCode) {
        boolean schedule = false;
        synchronized (userLock) {
            List<String> words = userCache.get(languageCode);
            if (words != null) {
                return words;
            }
            if (loadingUserWords.add(languageCode)) {
                schedule = true;
            }
        }
        if (schedule && !closed) {
            executor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            List<String> loaded = new ArrayList<String>();
                            try {
                                loaded = userDictionary.getWords(languageCode);
                            } catch (Throwable ignored) {
                            }
                            synchronized (userLock) {
                                loadingUserWords.remove(languageCode);
                                if (!closed && !userCache.containsKey(languageCode)) {
                                    userCache.put(languageCode, loaded);
                                }
                            }
                        }
                    });
        }
        return Collections.emptyList();
    }

    private List<String> getUserBigrams(
            final String languageCode, final String previous, final int max) {
        if (previous == null || previous.length() == 0) {
            return Collections.emptyList();
        }
        final String key = languageCode + '\u0000' + previous.toLowerCase(Locale.ROOT);
        boolean schedule = false;
        synchronized (userLock) {
            List<String> cached = bigramCache.get(key);
            if (cached != null) {
                return cached;
            }
            if (loadingBigrams.add(key)) {
                schedule = true;
            }
        }
        if (schedule && !closed) {
            executor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            List<String> loaded = new ArrayList<String>();
                            try {
                                loaded =
                                        userDictionary.getBigrams(
                                                languageCode, previous, Math.max(32, max));
                            } catch (Throwable ignored) {
                            }
                            synchronized (userLock) {
                                loadingBigrams.remove(key);
                                if (!closed && !bigramCache.containsKey(key)) {
                                    bigramCache.put(key, loaded);
                                }
                            }
                        }
                    });
        }
        return Collections.emptyList();
    }

    /** Best autocorrect candidate (edit distance aware), or null. */
    public String getCorrection(Language language, String word, String previousWord) {
        if (language == null || word == null || word.length() < 2) return null;
        if (Language.JA.equals(language.code) || Language.isPhonetic(language.code)) return null;
        String lower = word.toLowerCase(Locale.ROOT);
        ensureResources(language);
        Dictionary dictionary = peekDictionary(language);
        if (dictionary == null) return null; // wait for async load
        if (!dictionary.hasCorrectionIndex()) {
            scheduleCorrectionIndex(dictionary);
            return null;
        }
        // Don't "correct" a word that is already known.
        if (dictionary.containsWord(lower)) return null;
        List<String> userWords = getUserWords(language.code);
        for (String uw : userWords) {
            if (uw != null && uw.equalsIgnoreCase(lower)) return null;
        }
        List<String> contextualWords = getContextualNextWords(language, previousWord, 32);
        return AutoCorrector.correct(lower, dictionary, userWords, contextualWords);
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
            if (result.isEmpty()) {
                if (!dictionary.hasCorrectionIndex()) {
                    scheduleCorrectionIndex(dictionary);
                } else {
                    List<String> fuzzy = fuzzySuggestions(dictionary, prefix, max);
                    for (int i = 0; i < fuzzy.size() && result.size() < max; i++) {
                        add(result, fuzzy.get(i), prefix, max);
                    }
                }
            }
        }
        return result;
    }

    /**
     * Fallback suggestions for a mistyped prefix with no exact dictionary matches. Uses the same
     * correction index as space auto-correct (up to two edits, so two separate typos still yield
     * the intended word as one candidate).
     */
    static List<String> fuzzySuggestions(Dictionary dictionary, String prefix, int max) {
        List<String> result = new ArrayList<String>();
        if (dictionary == null
                || prefix == null
                || prefix.length() < 2
                || max <= 0
                || !dictionary.hasCorrectionIndex()) {
            return result;
        }
        int maxDist = prefix.length() <= 4 ? 1 : 2;
        int limit = Math.min(64, Math.max(max, max * 4));
        List<String> candidates = dictionary.lookupCorrection(prefix, maxDist, limit);
        for (int i = 0; i < candidates.size() && result.size() < max; i++) {
            String word = candidates.get(i);
            if (word != null && word.length() > 0) {
                result.add(word);
            }
        }
        return result;
    }

    /**
     * Context-only candidates for autocorrection. Unlike getNextWords(), this deliberately omits
     * the generic most-frequent-word fallback so common words are not given a false boost.
     */
    private List<String> getContextualNextWords(Language language, String previousWord, int max) {
        if (language == null || previousWord == null || previousWord.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String previous = previousWord.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<String>();
        for (String word : getUserBigrams(language.code, previous, max)) {
            addUnique(result, word, max);
        }
        ensureResources(language);
        NextWordModel model = peekNextWordModel(language);
        if (model != null) {
            appendWords(result, model.lookupBigram(previous), max);
        }
        return result;
    }

    /**
     * Next-word predictions after a completed word. Personal learned bigrams come first, followed
     * by the statistical corpus model (trigram then bigram) and finally the most frequent words of
     * the language so even a never-seen word produces useful suggestions from the first day.
     */
    public List<String> getNextWords(
            Language language, String previousPreviousWord, String previousWord, int max) {
        List<String> result = new ArrayList<String>();
        if (previousWord == null || previousWord.length() == 0 || max <= 0) {
            return result;
        }
        String previous = previousWord.toLowerCase(Locale.ROOT);
        String previous2 =
                previousPreviousWord == null ? "" : previousPreviousWord.toLowerCase(Locale.ROOT);

        List<String> learned = getUserBigrams(language.code, previous, max);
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

        List<String> exact =
                dictionary == null
                        ? new ArrayList<String>()
                        : dictionary.lookupJapaneseExact(reading, max);
        List<String> predictive =
                dictionary == null
                        ? new ArrayList<String>()
                        : dictionary.lookupJapanesePredictive(reading, Math.min(max * 2, 40));

        // Short strips prioritise kanji/predictive candidates; the expanded
        // panel also keeps raw kana forms near the end for quick selection.
        int rawReserve = max >= 10 ? 6 : 0;
        int kanjiLimit = Math.max(0, max - rawReserve);
        for (int i = 0; i < exact.size() && result.size() < kanjiLimit; i++) {
            addUnique(result, exact.get(i), max);
        }
        for (int i = 0; i < predictive.size() && result.size() < kanjiLimit; i++) {
            addUnique(result, predictive.get(i), max);
        }
        if (result.size() < max) {
            addKanaForms(result, reading, max);
        }
        if (result.size() < max) {
            for (int i = 0; i < predictive.size() && result.size() < max; i++) {
                addUnique(result, predictive.get(i), max);
            }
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
        String[] hiraganas =
                alternate.equals(reading)
                        ? new String[] {reading}
                        : new String[] {reading, alternate};
        for (String hira : hiraganas) {
            addUnique(result, hira, max);
        }
        for (String hira : hiraganas) {
            addUnique(result, JapaneseRomaji.toKatakana(hira), max);
        }
        for (String hira : hiraganas) {
            addUnique(
                    result,
                    JapaneseInput.toHalfWidthKatakana(JapaneseRomaji.toKatakana(hira)),
                    max);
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
            // One capital letter is just a capitalised word; only 2+ capitals mean ALL CAPS.
            if (prefix.codePointCount(0, prefix.length()) > 1
                    && prefix.equals(prefix.toUpperCase(Locale.ROOT))) {
                return word.toUpperCase(Locale.ROOT);
            }
            return Util.capitalize(word);
        }
        return word;
    }

    public void learn(final Language language, String word) {
        if (!learningEnabled
                || word == null
                || Language.JA.equals(language.code)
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
            List<String> cached = userCache.get(code);
            if (cached != null) {
                boolean known = false;
                for (String existing : cached) {
                    if (existing != null && existing.equalsIgnoreCase(lower)) {
                        known = true;
                        break;
                    }
                }
                if (!known) {
                    List<String> updated = new ArrayList<String>(cached.size() + 1);
                    updated.add(lower);
                    updated.addAll(cached);
                    userCache.put(code, updated);
                }
            }
        }
        executor.execute(
                new Runnable() {
                    @Override
                    public void run() {
                        if (!closed) {
                            userDictionary.learn(code, lower);
                        }
                    }
                });
    }

    public void learnTransition(final Language language, final String previous, final String next) {
        if (!learningEnabled
                || language == null
                || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code)
                || previous == null
                || next == null) {
            return;
        }
        final String prev = previous.trim().toLowerCase(Locale.ROOT);
        final String word = next.trim().toLowerCase(Locale.ROOT);
        if (prev.length() == 0
                || word.length() == 0
                || !Util.isLetter(prev)
                || !Util.isLetter(word)) {
            return;
        }
        if (closed) {
            return;
        }
        final String code = language.code;
        synchronized (userLock) {
            List<String> cached = bigramCache.get(code + '\u0000' + prev);
            if (cached != null) {
                List<String> updated = new ArrayList<String>(cached.size() + 1);
                updated.add(word);
                for (String existing : cached) {
                    if (existing != null && !existing.equalsIgnoreCase(word)) {
                        updated.add(existing);
                    }
                }
                bigramCache.put(code + '\u0000' + prev, updated);
            }
        }
        executor.execute(
                new Runnable() {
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
            bigramCache.clear();
        }
    }

    public int getUserWordCount(String languageCode) {
        return userDictionary.count(languageCode);
    }

    public void clearUserWords() {
        userDictionary.clear();
        synchronized (userLock) {
            userCache.clear();
            bigramCache.clear();
        }
    }

    public void close() {
        closed = true;
        executor.shutdown();
        userDictionary.close();
    }
}
