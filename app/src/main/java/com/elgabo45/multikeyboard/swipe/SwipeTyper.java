package com.elgabo45.multikeyboard.swipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight swipe-typing matcher (libswipetype-style module). Matches a gesture path over key
 * centers against dictionary words. Designed for low-end devices (no ML model, no native deps).
 */
public class SwipeTyper {

    public static class KeyRect {
        public final char letter;
        public final float cx, cy, w, h;

        public KeyRect(char letter, float cx, float cy, float w, float h) {
            this.letter = Character.toLowerCase(letter);
            this.cx = cx;
            this.cy = cy;
            this.w = w;
            this.h = h;
        }
    }

    public static class Result {
        public final String word;
        public final float score;

        public Result(String word, float score) {
            this.word = word;
            this.score = score;
        }
    }

    public List<String> suggest(
            List<float[]> path, List<KeyRect> keys, List<String> candidates, int max) {
        ArrayList<Result> out = new ArrayList<Result>();
        if (path == null
                || path.size() < 2
                || keys == null
                || keys.isEmpty()
                || candidates == null) {
            return Collections.emptyList();
        }
        String pathSeq = pathToLetterSequence(path, keys);
        if (pathSeq.length() < 2) return Collections.emptyList();
        char first = pathSeq.charAt(0);
        char last = pathSeq.charAt(pathSeq.length() - 1);
        for (String cand : candidates) {
            if (cand == null) continue;
            String c = cand.toLowerCase(Locale.ROOT).trim();
            if (c.length() < 2) continue;
            if (!isWordLetters(c)) continue;
            if (c.charAt(0) != first) continue;
            if (c.charAt(c.length() - 1) != last && Math.abs(c.length() - pathSeq.length()) > 2)
                continue;
            float score = scoreWord(c, pathSeq, path, keys);
            if (score > Float.NEGATIVE_INFINITY) out.add(new Result(cand, score));
        }
        Collections.sort(
                out,
                new Comparator<Result>() {
                    @Override
                    public int compare(Result a, Result b) {
                        return Float.compare(b.score, a.score);
                    }
                });
        ArrayList<String> words = new ArrayList<String>();
        HashSet<String> seen = new HashSet<String>();
        for (Result r : out) {
            String k = r.word.toLowerCase(Locale.ROOT);
            if (seen.add(k)) {
                words.add(r.word);
                if (words.size() >= max) break;
            }
        }
        return words;
    }

    public String pathToLetterSequence(List<float[]> path, List<KeyRect> keys) {
        StringBuilder sb = new StringBuilder();
        char last = 0;
        for (float[] p : path) {
            char k = nearestKey(p[0], p[1], keys);
            if (k != 0 && k != last) {
                sb.append(k);
                last = k;
            }
        }
        return sb.toString();
    }

    private char nearestKey(float x, float y, List<KeyRect> keys) {
        char best = 0;
        float bestD = Float.MAX_VALUE;
        for (KeyRect k : keys) {
            float dx = x - k.cx;
            float dy = y - k.cy;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = k.letter;
            }
        }
        return best;
    }

    private float scoreWord(String word, String pathSeq, List<float[]> path, List<KeyRect> keys) {
        // Sequence similarity: how well path letter sequence matches word.
        int lcs = lcsLength(word, pathSeq);
        float seqScore = (2f * lcs) / (word.length() + pathSeq.length());
        // Length penalty
        float lenPenalty = Math.abs(word.length() - pathSeq.length()) * 0.08f;
        // Spatial score: average distance of word letters to path
        float spatial = spatialScore(word, path, keys);
        float score = seqScore * 2.0f - lenPenalty - spatial;
        if (seqScore < 0.35f) return Float.NEGATIVE_INFINITY;
        return score;
    }

    private float spatialScore(String word, List<float[]> path, List<KeyRect> keys) {
        float total = 0f;
        int n = 0;
        for (int i = 0; i < word.length(); i++) {
            KeyRect kr = findKey(word.charAt(i), keys);
            if (kr == null) continue;
            float best = Float.MAX_VALUE;
            // sample path
            for (int p = 0; p < path.size(); p += Math.max(1, path.size() / 12)) {
                float[] pt = path.get(p);
                float dx = (pt[0] - kr.cx) / Math.max(1f, kr.w);
                float dy = (pt[1] - kr.cy) / Math.max(1f, kr.h);
                float d = dx * dx + dy * dy;
                if (d < best) best = d;
            }
            total += (float) Math.sqrt(best);
            n++;
        }
        return n == 0 ? 1f : (total / n) * 0.15f;
    }

    private KeyRect findKey(char c, List<KeyRect> keys) {
        for (KeyRect k : keys) if (k.letter == c) return k;
        return null;
    }

    private int lcsLength(String a, String b) {
        int n = a.length(), m = b.length();
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int i = 1; i <= n; i++) {
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                if (ca == b.charAt(j - 1)) cur[j] = prev[j - 1] + 1;
                else cur[j] = Math.max(prev[j], cur[j - 1]);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
            for (int j = 0; j <= m; j++) cur[j] = 0;
        }
        return prev[m];
    }

    private boolean isWordLetters(String s) {
        for (int i = 0; i < s.length(); i++) if (!Character.isLetter(s.charAt(i))) return false;
        return true;
    }
}
