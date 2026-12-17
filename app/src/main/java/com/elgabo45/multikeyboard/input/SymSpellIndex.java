package com.elgabo45.multikeyboard.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight SymSpell-like index (delete-distance 1) for fast correction candidates.
 * Not full Hunspell morphology: optimized for low memory/CPU on old Android.
 */
public class SymSpellIndex {

    public static class Candidate {
        public final String word;
        public final int frequency;
        public Candidate(String word, int frequency) { this.word = word; this.frequency = frequency; }
    }

    private final HashMap<String, ArrayList<Candidate>> deletes = new HashMap<String, ArrayList<Candidate>>();
    private volatile boolean built = false;

    public synchronized void build(List<Dictionary.Entry> byFrequency, int limit) {
        if (built) return;
        int n = Math.min(byFrequency.size(), limit);
        for (int i = 0; i < n; i++) {
            Dictionary.Entry e = byFrequency.get(i);
            String w = e.normalized != null && e.normalized.length() > 0 ? e.normalized : e.word;
            if (w == null || w.length() < 2) continue;
            w = w.toLowerCase(Locale.ROOT);
            Candidate c = new Candidate(e.word, e.frequency);
            addDelete(w, c);
            int maxDeletes = w.length() <= 5 ? 1 : 1; // keep memory small
            for (int d = 0; d < w.length() && d < 32; d++) {
                addDelete(w.substring(0, d) + w.substring(d + 1), c);
            }
        }
        built = true;
    }

    public boolean isBuilt() { return built; }

    private void addDelete(String key, Candidate c) {
        ArrayList<Candidate> list = deletes.get(key);
        if (list == null) { list = new ArrayList<Candidate>(2); deletes.put(key, list); }
        if (list.size() < 8) list.add(c);
    }

    public List<String> lookup(String word, int maxDist, int max) {
        ArrayList<String> out = new ArrayList<String>();
        if (word == null || word.length() < 2 || !built) return out;
        String lower = word.toLowerCase(Locale.ROOT);
        HashSet<String> seen = new HashSet<String>();
        ArrayList<Candidate> candidates = new ArrayList<Candidate>();
        addCandidates(lower, candidates);
        for (int d = 0; d < lower.length(); d++) {
            addCandidates(lower.substring(0, d) + lower.substring(d + 1), candidates);
        }
        Collections.sort(candidates, new Comparator<Candidate>() {
            @Override public int compare(Candidate a, Candidate b) { return b.frequency - a.frequency; }
        });
        for (Candidate c : candidates) {
            String cw = c.word.toLowerCase(Locale.ROOT);
            if (!seen.add(cw)) continue;
            int dist = editDistance(lower, cw, maxDist);
            if (dist >= 0 && dist <= maxDist) {
                out.add(c.word);
                if (out.size() >= max) break;
            }
        }
        return out;
    }

    private void addCandidates(String key, ArrayList<Candidate> out) {
        ArrayList<Candidate> list = deletes.get(key);
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) out.add(list.get(i));
    }

    public static int editDistance(String a, String b, int limit) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > limit) return limit + 1;
        if (a.equals(b)) return 0;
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
}
