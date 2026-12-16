package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/**
 * Compact statistical next-word model generated from the bundled open corpus.
 * Each asset contains the most frequent next words for one-word (bigram) and
 * two-word (trigram) contexts. The model is language independent: adding a
 * language only requires generating another asset, not changing this code.
 */
public class NextWordModel {

    private final Map<String, String[]> bigrams = new HashMap<String, String[]>();
    private final Map<String, String[]> trigrams = new HashMap<String, String[]>();

    private NextWordModel() {
    }

    public static NextWordModel load(Context context, Language language) {
        NextWordModel model = new NextWordModel();
        if (language == null || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code)) {
            return model;
        }
        AssetManager assets = context.getAssets();
        BufferedReader reader = null;
        try {
            InputStream stream = assets.open("ngram/" + language.code + ".txt");
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"), 8192);
            String line;
            while ((line = reader.readLine()) != null) {
                int firstTab = line.indexOf('\t');
                if (firstTab <= 0) {
                    continue;
                }
                int secondTab = line.indexOf('\t', firstTab + 1);
                if (secondTab <= firstTab + 1) {
                    continue;
                }
                String kind = line.substring(0, firstTab);
                String key = line.substring(firstTab + 1, secondTab);
                String value = line.substring(secondTab + 1);
                if (value.length() == 0) {
                    continue;
                }
                String[] words = value.split(",");
                if ("T".equals(kind)) {
                    model.trigrams.put(key, words);
                } else if ("B".equals(kind)) {
                    model.bigrams.put(key, words);
                }
            }
        } catch (Exception ignored) {
            // A missing model only means fewer next-word predictions.
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
        return model;
    }

    public String[] lookupBigram(String previousWord) {
        if (previousWord == null || previousWord.length() == 0) {
            return null;
        }
        return bigrams.get(previousWord);
    }

    public String[] lookupTrigram(String previousPreviousWord, String previousWord) {
        if (previousPreviousWord == null || previousPreviousWord.length() == 0
                || previousWord == null || previousWord.length() == 0) {
            return null;
        }
        return trigrams.get(previousPreviousWord + " " + previousWord);
    }
}
