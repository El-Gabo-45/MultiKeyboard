package com.elgabo45.multikeyboard.input;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight SymSpell-like index (delete-distance 1) for fast correction candidates. Not full
 * Hunspell morphology: optimized for low memory/CPU on old Android.
 *
 * <p>Delete keys and candidate words live in flat primitive arrays (sorted delete keys,
 * binary-searched at lookup time). This keeps the index to a few hundred KB and, more importantly,
 * prevents Dalvik GC from having to trace tens of thousands of tiny HashMap/String/ArrayList
 * objects on every language switch.
 */
public class SymSpellIndex {

    private static final int MAX_DELETES_PER_KEY = 8;

    private char[] wordChars = new char[0];
    private int[] wordOff = new int[0];
    private int[] wordLen = new int[0];
    private int[] wordFreq = new int[0];
    private char[] lowerChars = new char[0];
    private int[] lowerWordOff = new int[0];
    private int[] lowerWordLen = new int[0];
    private int wordPos;
    private int lowerPos;
    private int wordCount;

    private char[] deleteChars = new char[0];
    private int[] deleteOff = new int[0];
    private int[] deleteLen = new int[0];
    private int[] deleteCand = new int[0];
    private int deletePos;
    private int deleteCount;

    private volatile boolean built = false;

    public synchronized void build(List<Dictionary.Entry> byFrequency, int limit) {
        if (built) return;
        int n = Math.min(byFrequency.size(), limit);
        initCapacity(n);
        for (int i = 0; i < n; i++) {
            Dictionary.Entry e = byFrequency.get(i);
            addEntry(e.word, e.normalized, e.frequency);
        }
        finish();
    }

    /** Builds directly from the compact dictionary without allocating Entry objects. */
    public synchronized void build(Dictionary dictionary, int limit) {
        if (built || dictionary == null) return;
        int n = Math.min(dictionary.frequencyOrderCount(), limit);
        initCapacity(n);
        for (int i = 0; i < n; i++) {
            int index = dictionary.frequencyIndexAt(i);
            addEntry(
                    dictionary.wordAt(index),
                    dictionary.normalizedAt(index),
                    dictionary.frequencyAt(index));
        }
        finish();
    }

    private void initCapacity(int limit) {
        int n = Math.max(1, limit);
        wordOff = new int[n + 16];
        wordLen = new int[n + 16];
        wordFreq = new int[n + 16];
        lowerWordOff = new int[n + 16];
        lowerWordLen = new int[n + 16];
        wordChars = new char[Math.max(512, n * 12 + 64)];
        lowerChars = new char[Math.max(512, n * 12 + 64)];
        deleteOff = new int[Math.max(64, n * 9 + 64)];
        deleteLen = new int[Math.max(64, n * 9 + 64)];
        deleteCand = new int[Math.max(64, n * 9 + 64)];
        deleteChars = new char[Math.max(1024, n * 90 + 512)];
    }

    private void finish() {
        if (deleteCount > 0) {
            int n = deleteCount;
            for (int start = (n >> 1) - 1; start >= 0; start--) {
                siftDelete(start, n);
            }
            for (int end = n - 1; end > 0; end--) {
                swapDelete(0, end);
                siftDelete(0, end);
            }
        }
        built = true;
    }

    private void addEntry(String word, String normalized, int frequency) {
        if (word == null) return;
        String w = normalized != null && normalized.length() > 0 ? normalized : word;
        w = w.toLowerCase(Locale.ROOT);
        int len = w.length();
        if (len < 2) return;

        int index = wordCount;
        ensureWordCapacity(len);
        int wOff = wordPos;
        for (int i = 0; i < word.length(); i++) {
            wordChars[wordPos++] = word.charAt(i);
        }
        int lOff = lowerPos;
        for (int i = 0; i < len; i++) {
            lowerChars[lowerPos++] = w.charAt(i);
        }
        wordOff[index] = wOff;
        wordLen[index] = word.length();
        wordFreq[index] = frequency;
        lowerWordOff[index] = lOff;
        lowerWordLen[index] = len;
        wordCount++;

        // A missing letter typo maps to the full-word delete key; inserted
        // letters are matched by deleting a character from the typed word.
        addDeleteKey(lOff, len, -1, index);
        int maxDeletes = Math.min(len, 32);
        for (int d = 0; d < maxDeletes; d++) {
            addDeleteKey(lOff, len, d, index);
        }
    }

    private void ensureWordCapacity(int len) {
        if (wordCount == wordOff.length) {
            int cap = wordCount == 0 ? 256 : wordCount + (wordCount >> 1) + 16;
            wordOff = Arrays.copyOf(wordOff, cap);
            wordLen = Arrays.copyOf(wordLen, cap);
            wordFreq = Arrays.copyOf(wordFreq, cap);
            lowerWordOff = Arrays.copyOf(lowerWordOff, cap);
            lowerWordLen = Arrays.copyOf(lowerWordLen, cap);
        }
        if (wordPos + len > wordChars.length) {
            int cap = wordChars.length == 0 ? 2048 : wordChars.length;
            while (cap < wordPos + len) {
                cap += (cap >> 1) + 16;
            }
            wordChars = Arrays.copyOf(wordChars, cap);
        }
        if (lowerPos + len > lowerChars.length) {
            int cap = lowerChars.length == 0 ? 2048 : lowerChars.length;
            while (cap < lowerPos + len) {
                cap += (cap >> 1) + 16;
            }
            lowerChars = Arrays.copyOf(lowerChars, cap);
        }
        if (deleteCount + len + 1 > deleteOff.length) {
            int cap = deleteCount == 0 ? 1024 : deleteCount + (deleteCount >> 1) + 32;
            while (cap < deleteCount + len + 1) {
                cap += (cap >> 1) + 16;
            }
            deleteOff = Arrays.copyOf(deleteOff, cap);
            deleteLen = Arrays.copyOf(deleteLen, cap);
            deleteCand = Arrays.copyOf(deleteCand, cap);
        }
        if (deletePos + len * (len + 1) > deleteChars.length) {
            int need = (len + 1) * len;
            int cap = deleteChars.length == 0 ? 8192 : deleteChars.length;
            while (cap < deletePos + need) {
                cap += (cap >> 1) + 32;
            }
            deleteChars = Arrays.copyOf(deleteChars, cap);
        }
    }

    private void addDeleteKey(int lowerOff, int lowerLen, int skip, int candidate) {
        int keyLen = skip < 0 ? lowerLen : lowerLen - 1;
        int keyOff = deletePos;
        for (int i = 0; i < lowerLen; i++) {
            if (i == skip) continue;
            deleteChars[deletePos++] = lowerChars[lowerOff + i];
        }
        deleteOff[deleteCount] = keyOff;
        deleteLen[deleteCount] = keyLen;
        deleteCand[deleteCount] = candidate;
        deleteCount++;
    }

    public boolean isBuilt() {
        return built;
    }

    private int compareDeleteEntries(int ia, int ib) {
        int ao = deleteOff[ia];
        int al = deleteLen[ia];
        int bo = deleteOff[ib];
        int bl = deleteLen[ib];
        int min = Math.min(al, bl);
        for (int i = 0; i < min; i++) {
            char a = deleteChars[ao + i];
            char b = deleteChars[bo + i];
            if (a != b) {
                return a - b;
            }
        }
        if (al != bl) {
            return al - bl;
        }
        // Highest-frequency candidates first so lookups can cap each key.
        int fa = wordFreq[deleteCand[ia]];
        int fb = wordFreq[deleteCand[ib]];
        if (fa != fb) {
            return fa > fb ? -1 : 1;
        }
        return 0;
    }

    private void swapDelete(int ia, int ib) {
        int t = deleteOff[ia];
        deleteOff[ia] = deleteOff[ib];
        deleteOff[ib] = t;
        t = deleteLen[ia];
        deleteLen[ia] = deleteLen[ib];
        deleteLen[ib] = t;
        t = deleteCand[ia];
        deleteCand[ia] = deleteCand[ib];
        deleteCand[ib] = t;
    }

    private void siftDelete(int root, int end) {
        while (true) {
            int child = (root << 1) + 1;
            if (child >= end) {
                return;
            }
            if (child + 1 < end && compareDeleteEntries(child, child + 1) < 0) {
                child++;
            }
            if (compareDeleteEntries(root, child) >= 0) {
                return;
            }
            swapDelete(root, child);
            root = child;
        }
    }

    public List<String> lookup(String word, int maxDist, int max) {
        ArrayList<String> out = new ArrayList<String>();
        if (word == null || word.length() < 2 || !built || max <= 0) return out;
        String lower = word.toLowerCase(Locale.ROOT);
        int[] candidates = new int[Math.max(32, (lower.length() + 1) * MAX_DELETES_PER_KEY)];
        int candidateCount = 0;
        candidateCount = collectKeyCandidates(lower, -1, candidates, candidateCount);
        int maxDeletes = Math.min(lower.length(), 32);
        for (int d = 0; d < maxDeletes; d++) {
            candidateCount = collectKeyCandidates(lower, d, candidates, candidateCount);
        }
        if (candidateCount == 0) {
            return out;
        }
        sortCandidates(candidates, candidateCount);
        for (int i = 0; i < candidateCount && out.size() < max; i++) {
            int cand = candidates[i];
            String cw = new String(lowerChars, lowerWordOff[cand], lowerWordLen[cand]);
            int dist = editDistance(lower, cw, maxDist);
            if (dist < 0 || dist > maxDist) continue;
            String result = new String(wordChars, wordOff[cand], wordLen[cand]);
            boolean duplicate = false;
            for (int j = 0; j < out.size(); j++) {
                if (out.get(j).equalsIgnoreCase(result)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                out.add(result);
            }
        }
        return out;
    }

    private int collectKeyCandidates(String key, int skip, int[] candidates, int candidateCount) {
        int keyLen = skip < 0 ? key.length() : key.length() - 1;
        int low = 0;
        int high = deleteCount;
        while (low < high) {
            int mid = (low + high) >>> 1;
            int cmp = compareDeleteToKey(mid, key, keyLen, skip);
            if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        int added = 0;
        for (int i = low; i < deleteCount && added < MAX_DELETES_PER_KEY; i++) {
            int cmp = compareDeleteToKey(i, key, keyLen, skip);
            if (cmp != 0) {
                break;
            }
            int cand = deleteCand[i];
            boolean exists = false;
            for (int j = 0; j < candidateCount; j++) {
                if (candidates[j] == cand) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                candidates[candidateCount++] = cand;
            }
            added++;
        }
        return candidateCount;
    }

    private int compareDeleteToKey(int deleteIndex, String key, int keyLen, int skip) {
        int off = deleteOff[deleteIndex];
        int len = deleteLen[deleteIndex];
        int min = Math.min(len, keyLen);
        for (int i = 0; i < min; i++) {
            char kc;
            if (skip < 0 || i < skip) {
                kc = key.charAt(i);
            } else {
                kc = key.charAt(i + 1);
            }
            char dc = deleteChars[off + i];
            if (dc != kc) {
                return dc - kc;
            }
        }
        return len - keyLen;
    }

    private void sortCandidates(int[] data, int size) {
        // Insertion sort: at most a few dozen candidates, highest freq first.
        for (int i = 1; i < size; i++) {
            int value = data[i];
            int freq = wordFreq[value];
            int j = i - 1;
            while (j >= 0 && wordFreq[data[j]] < freq) {
                data[j + 1] = data[j];
                j--;
            }
            data[j + 1] = value;
        }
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
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[lb];
    }
}
