package com.elgabo45.multikeyboard.input;

import java.util.List;
import java.util.Locale;

/** Pure autocorrect logic (edit-distance + SymSpell candidates). */
public class AutoCorrector {

    public static String correct(String word, Dictionary dictionary, Iterable<String> userWords) {
        if (word == null || word.length() < 2 || dictionary == null) return null;
        String lower = word.toLowerCase(Locale.ROOT);
        String best = null;
        int bestScore = Integer.MIN_VALUE;
        int maxDist = lower.length() <= 4 ? 1 : 2;

        if (userWords != null) {
            for (String uw : userWords) {
                if (uw == null) continue;
                int score = score(lower, uw.toLowerCase(Locale.ROOT), maxDist);
                if (score > bestScore) { bestScore = score; best = uw; }
            }
        }

        List<String> candidates = dictionary.lookupCorrection(lower, maxDist, 20);
        for (String cand : candidates) {
            if (cand == null) continue;
            int score = score(lower, cand.toLowerCase(Locale.ROOT), maxDist);
            if (score > bestScore) { bestScore = score; best = cand; }
        }

        // Fallback only for very short/unindexed cases.
        if (best == null && lower.length() <= 4) {
            List<String> pool = dictionary.getTopWords(400);
            for (String cand : pool) {
                if (cand == null) continue;
                String c = cand.toLowerCase(Locale.ROOT);
                if (Math.abs(c.length() - lower.length()) > maxDist) continue;
                int score = score(lower, c, maxDist);
                if (score > bestScore) { bestScore = score; best = cand; }
            }
        }
        return bestScore < 0 ? null : best;
    }

    public static int score(String typed, String cand, int maxDist) {
        if (typed.equals(cand)) return Integer.MIN_VALUE;
        int dist = SymSpellIndex.editDistance(typed, cand, maxDist);
        if (dist < 0 || dist > maxDist) return Integer.MIN_VALUE;
        int score = 100 - dist * 25;
        if (cand.length() > 0 && typed.length() > 0 && cand.charAt(0) == typed.charAt(0)) score += 10;
        int p = 0;
        while (p < typed.length() && p < cand.length() && typed.charAt(p) == cand.charAt(p)) p++;
        score += p * 2;
        return score;
    }
}
