package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.content.res.AssetManager;

import com.elgabo45.multikeyboard.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A compact, frequency-ranked word list loaded from an asset.
 *
 * <p>Words and readings are stored in flat primitive arrays instead of one
 * object per entry. The Japanese asset has >200k entries, and on Dalvik a
 * large object graph makes every GC pause hundreds of milliseconds long while
 * switching languages or editing text. Flat arrays keep the heap small and
 * make collection effectively free.</p>
 */
public class Dictionary {

    /** Kept for SymSpellIndex tests and small synthetic dictionaries. */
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

    private static final char[] EMPTY_CHARS = new char[0];
    private static final int[] EMPTY_INTS = new int[0];

    private final String languageCode;
    private final SymSpellIndex symSpell = new SymSpellIndex();

    private char[] wordChars = EMPTY_CHARS;
    private int[] wordOff = EMPTY_INTS;
    private int[] wordLen = EMPTY_INTS;
    private char[] normChars = EMPTY_CHARS;
    private int[] normOff = EMPTY_INTS;
    private int[] normLen = EMPTY_INTS;
    private int[] freq = EMPTY_INTS;
    private int count;

    // Sorted permutations over the primary arrays. Omitted for Japanese
    // dictionaries, which only use reading-indexed lookups.
    private int[] wordOrder;
    private int[] freqOrder;

    private Dictionary(String languageCode) {
        this.languageCode = languageCode;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public int size() {
        return count;
    }

    public static Dictionary load(Context context, Language language) {
        AssetManager assets = context.getAssets();
        Reader reader = null;
        try {
            InputStream stream = assets.open("dict/" + language.dictionaryAsset);
            reader = new InputStreamReader(stream, "UTF-8");
            int[] caps = capacityHints(language.code);
            return fromReader(language.code, reader, caps[0], caps[1], caps[2]);
        } catch (Exception ignored) {
            // A missing dictionary simply means no predictions; typing still works.
            return new Dictionary(language.code);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /**
     * Initial capacities for bundled dictionary assets. Keeping these close to
     * the real asset sizes avoids repeated array growth/copies (and the GC
     * pauses they cause) while loading large Japanese/Chinese dictionaries.
     */
    private static int[] capacityHints(String code) {
        if ("ja".equals(code)) {
            return new int[]{218000, 850000, 1120000};
        }
        if ("zh".equals(code)) {
            return new int[]{135000, 335000, 1030000};
        }
        if ("yue".equals(code)) {
            return new int[]{159000, 372000, 1160000};
        }
        if ("zh_bpmf".equals(code)) {
            return new int[]{64, 128, 128};
        }
        if ("ko".equals(code)) {
            return new int[]{20500, 62000, 62000};
        }
        return new int[]{20500, 160000, 160000};
    }

    /** Parses and indexes dictionary entries; package-visible for unit tests. */
    static Dictionary fromReader(String languageCode, Reader reader) {
        return fromReader(languageCode, reader, 0, 0, 0);
    }

    private static Dictionary fromReader(String languageCode, Reader reader,
                                         int entryCap, int wordCap, int normCap) {
        Dictionary dictionary = new Dictionary(languageCode);
        boolean japaneseFamily = Language.JA.equals(languageCode)
                || Language.isPhonetic(languageCode);
        Builder builder = new Builder(entryCap, wordCap, normCap);
        try {
            if (japaneseFamily) {
                loadJapanese(reader, builder);
            } else {
                loadLatin(reader, builder);
            }
        } catch (Exception ignored) {
        }
        dictionary.finish(builder, japaneseFamily);
        return dictionary;
    }

    private void finish(Builder b, boolean japaneseFamily) {
        int n = b.count;
        if (n <= 0) {
            return;
        }
        // Sort entry metadata in place (primitive arrays only, no temporary
        // index/temp arrays and no reallocation).
        heapSortPrimary(n, b.normPool, b.wordOff, b.wordLen, b.normOff, b.normLen, b.freq);

        wordChars = b.wordPool;
        normChars = b.normPool;
        wordOff = b.wordOff;
        wordLen = b.wordLen;
        normOff = b.normOff;
        normLen = b.normLen;
        freq = b.freq;
        count = n;

        if (!japaneseFamily) {
            int[] byWord = new int[n];
            for (int i = 0; i < n; i++) {
                byWord[i] = i;
            }
            heapSortWord(byWord, n, wordChars, wordOff, wordLen);
            wordOrder = byWord;

            int[] byFrequency = new int[n];
            for (int i = 0; i < n; i++) {
                byFrequency[i] = i;
            }
            heapSortFrequency(byFrequency, n, freq, wordLen, wordChars, wordOff);
            freqOrder = byFrequency;
        }
    }

    /**
     * Builds the SymSpell correction index. Call from a background thread (or
     * lazily when only a small dictionary needs it); never build it for CJK
     * dictionaries that do not use autocorrection.
     */
    public void ensureCorrectionIndex() {
        if (Language.JA.equals(languageCode) || Language.isPhonetic(languageCode)
                || freqOrder == null || freqOrder.length == 0) {
            return;
        }
        ensureDeletes();
    }

    public boolean hasCorrectionIndex() {
        return symSpell.isBuilt();
    }

    private void ensureDeletes() {
        if (!symSpell.isBuilt()) {
            // Keep the correction index compact for low-memory API 19 devices.
            symSpell.build(this, 3500);
        }
    }

    int frequencyOrderCount() {
        return freqOrder == null ? 0 : freqOrder.length;
    }

    int frequencyIndexAt(int rank) {
        return freqOrder[rank];
    }

    String wordAt(int index) {
        return new String(wordChars, wordOff[index], wordLen[index]);
    }

    String normalizedAt(int index) {
        return new String(normChars, normOff[index], normLen[index]);
    }

    int frequencyAt(int index) {
        return freq[index];
    }

    // ---------------------------------------------------------------------
    // Asset parsing
    // ---------------------------------------------------------------------

    /** Allocation-light line reader: reuses one char[] for every line. */
    private static final class LineReader {
        private final Reader in;
        private final char[] buf = new char[8192];
        private int pos;
        private int limit;
        private char[] line = new char[128];
        int length;

        LineReader(Reader in) {
            this.in = in;
        }

        boolean readLine() throws IOException {
            length = 0;
            boolean any = false;
            while (true) {
                if (pos >= limit) {
                    limit = in.read(buf);
                    pos = 0;
                    if (limit <= 0) {
                        return any;
                    }
                }
                char c = buf[pos++];
                if (c == '\n') {
                    return true;
                }
                if (c == '\r') {
                    continue;
                }
                any = true;
                if (length == line.length) {
                    line = Arrays.copyOf(line, length * 2);
                }
                line[length++] = c;
            }
        }
    }

    private static void loadLatin(Reader reader, Builder b) throws IOException {
        LineReader lines = new LineReader(reader);
        while (lines.readLine()) {
            char[] line = lines.line;
            int len = lines.length;
            int split = -1;
            for (int i = len - 1; i >= 0; i--) {
                if (line[i] == ' ') {
                    split = i;
                    break;
                }
            }
            if (split <= 0) {
                continue;
            }
            int wStart = trimStart(line, 0, split);
            int wEnd = trimEnd(line, wStart, split);
            int cStart = trimStart(line, split + 1, len);
            int cEnd = trimEnd(line, cStart, len);
            if (wStart >= wEnd || cStart >= cEnd) {
                continue;
            }
            int wLen = wEnd - wStart;
            if (wLen > 40) {
                continue;
            }
            boolean valid = true;
            for (int i = wStart; i < wEnd; ) {
                int cp = Character.codePointAt(line, i, wEnd);
                if (!Character.isLetter(cp) && cp != '\'' && cp != '\u2019' && cp != '-') {
                    valid = false;
                    break;
                }
                i += Character.charCount(cp);
            }
            if (!valid) {
                continue;
            }
            int count = parseInt(line, cStart, cEnd);
            if (count == Integer.MIN_VALUE) {
                continue;
            }
            boolean ascii = true;
            for (int i = wStart; i < wEnd; i++) {
                if (line[i] >= 128) {
                    ascii = false;
                    break;
                }
            }
            if (ascii) {
                b.addLatinAscii(line, wStart, wLen, count);
            } else {
                String raw = new String(line, wStart, wLen);
                b.addLatinNormalized(line, wStart, wLen, Util.normalize(raw), count);
            }
        }
    }

    /** Loads the Japanese reading<TAB>surface<TAB>score asset (JMdict + FrequencyWords). */
    private static void loadJapanese(Reader reader, Builder b) throws IOException {
        LineReader lines = new LineReader(reader);
        while (lines.readLine()) {
            char[] line = lines.line;
            int len = lines.length;
            int tab1 = -1;
            for (int i = 0; i < len; i++) {
                if (line[i] == '\t') {
                    tab1 = i;
                    break;
                }
            }
            if (tab1 <= 0) {
                continue;
            }
            int tab2 = -1;
            for (int i = tab1 + 1; i < len; i++) {
                if (line[i] == '\t') {
                    tab2 = i;
                    break;
                }
            }
            if (tab2 <= tab1 + 1) {
                continue;
            }
            int rStart = trimStart(line, 0, tab1);
            int rEnd = trimEnd(line, rStart, tab1);
            int sStart = trimStart(line, tab1 + 1, tab2);
            int sEnd = trimEnd(line, sStart, tab2);
            int cStart = trimStart(line, tab2 + 1, len);
            int cEnd = trimEnd(line, cStart, len);
            int rLen = rEnd - rStart;
            int sLen = sEnd - sStart;
            if (rLen <= 0 || rLen > 40 || sLen <= 0 || sLen > 24 || cStart >= cEnd) {
                continue;
            }
            int score = parseInt(line, cStart, cEnd);
            if (score == Integer.MIN_VALUE) {
                continue;
            }
            b.addJapanese(line, rStart, rLen, sStart, sLen, score);
        }
    }

    private static int trimStart(char[] line, int start, int end) {
        while (start < end && line[start] <= ' ') {
            start++;
        }
        return start;
    }

    private static int trimEnd(char[] line, int start, int end) {
        while (end > start && line[end - 1] <= ' ') {
            end--;
        }
        return end;
    }

    private static int parseInt(char[] line, int start, int end) {
        if (start >= end) {
            return Integer.MIN_VALUE;
        }
        int i = start;
        boolean negative = false;
        char c = line[i];
        if (c == '-' || c == '+') {
            negative = c == '-';
            i++;
            if (i >= end) {
                return Integer.MIN_VALUE;
            }
        }
        long value = 0;
        for (; i < end; i++) {
            char digit = line[i];
            if (digit < '0' || digit > '9') {
                return Integer.MIN_VALUE;
            }
            value = value * 10 + (digit - '0');
            if (value > 2147483648L) {
                return Integer.MIN_VALUE;
            }
        }
        if (negative) {
            value = -value;
        }
        if (value > Integer.MAX_VALUE || value < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) value;
    }

    private static final class Builder {
        char[] wordPool;
        char[] normPool;
        int wordPos;
        int normPos;
        int[] wordOff;
        int[] wordLen;
        int[] normOff;
        int[] normLen;
        int[] freq;
        int count;

        Builder(int entryCap, int wordCap, int normCap) {
            if (entryCap <= 0) entryCap = 1024;
            if (wordCap <= 0) wordCap = 8192;
            if (normCap <= 0) normCap = 4096;
            wordPool = new char[wordCap];
            normPool = new char[normCap];
            wordOff = new int[entryCap];
            wordLen = new int[entryCap];
            normOff = new int[entryCap];
            normLen = new int[entryCap];
            freq = new int[entryCap];
        }

        void ensure(int wordAdd, int normAdd) {
            if (wordPos + wordAdd > wordPool.length) {
                int cap = wordPool.length;
                while (cap < wordPos + wordAdd) {
                    cap += (cap >> 1) + 16;
                }
                wordPool = Arrays.copyOf(wordPool, cap);
            }
            if (normPos + normAdd > normPool.length) {
                int cap = normPool.length;
                while (cap < normPos + normAdd) {
                    cap += (cap >> 1) + 16;
                }
                normPool = Arrays.copyOf(normPool, cap);
            }
            if (count == wordOff.length) {
                int cap = wordOff.length + (wordOff.length >> 1) + 16;
                wordOff = Arrays.copyOf(wordOff, cap);
                wordLen = Arrays.copyOf(wordLen, cap);
                normOff = Arrays.copyOf(normOff, cap);
                normLen = Arrays.copyOf(normLen, cap);
                freq = Arrays.copyOf(freq, cap);
            }
        }

        void addLatinAscii(char[] line, int start, int len, int score) {
            ensure(len, len);
            int wStart = wordPos;
            int nStart = normPos;
            for (int i = 0; i < len; i++) {
                char c = line[start + i];
                wordPool[wordPos++] = c;
                normPool[normPos++] = Character.toLowerCase(c);
            }
            wordOff[count] = wStart;
            wordLen[count] = len;
            normOff[count] = nStart;
            normLen[count] = len;
            freq[count] = score;
            count++;
        }

        void addLatinNormalized(char[] line, int start, int len, String normalized, int score) {
            int nLen = normalized.length();
            ensure(len, nLen);
            int wStart = wordPos;
            int nStart = normPos;
            for (int i = 0; i < len; i++) {
                wordPool[wordPos++] = line[start + i];
            }
            for (int i = 0; i < nLen; i++) {
                normPool[normPos++] = normalized.charAt(i);
            }
            wordOff[count] = wStart;
            wordLen[count] = len;
            normOff[count] = nStart;
            normLen[count] = nLen;
            freq[count] = score;
            count++;
        }

        void addJapanese(char[] line, int rStart, int rLen, int sStart, int sLen, int score) {
            ensure(sLen, rLen);
            int wStart = wordPos;
            int nStart = normPos;
            for (int i = 0; i < rLen; i++) {
                char c = line[rStart + i];
                if (c >= '\u30A1' && c <= '\u30F6') {
                    c = (char) (c - 0x60);
                }
                normPool[normPos++] = c;
            }
            for (int i = 0; i < sLen; i++) {
                wordPool[wordPos++] = line[sStart + i];
            }
            wordOff[count] = wStart;
            wordLen[count] = sLen;
            normOff[count] = nStart;
            normLen[count] = rLen;
            freq[count] = score;
            count++;
        }
    }

    // ---------------------------------------------------------------------
    // Primitive index sorting (no boxing, no temporary Entry objects)
    // ---------------------------------------------------------------------

    private static int compareSlices(char[] chars, int aOff, int aLen, int bOff, int bLen) {
        int min = Math.min(aLen, bLen);
        for (int i = 0; i < min; i++) {
            char a = chars[aOff + i];
            char b = chars[bOff + i];
            if (a != b) {
                return a - b;
            }
        }
        return aLen - bLen;
    }

    private static int comparePrimary(int ia, int ib, char[] chars, int[] off, int[] len,
                                      int[] frequencies) {
        int c = compareSlices(chars, off[ia], len[ia], off[ib], len[ib]);
        if (c != 0) {
            return c;
        }
        int fa = frequencies[ia];
        int fb = frequencies[ib];
        if (fa != fb) {
            return fa > fb ? -1 : 1;
        }
        return 0;
    }

    private static void swapEntries(int ia, int ib, int[] wordOff, int[] wordLen,
                                    int[] normOff, int[] normLen, int[] freq) {
        int t = wordOff[ia]; wordOff[ia] = wordOff[ib]; wordOff[ib] = t;
        t = wordLen[ia]; wordLen[ia] = wordLen[ib]; wordLen[ib] = t;
        t = normOff[ia]; normOff[ia] = normOff[ib]; normOff[ib] = t;
        t = normLen[ia]; normLen[ia] = normLen[ib]; normLen[ib] = t;
        t = freq[ia]; freq[ia] = freq[ib]; freq[ib] = t;
    }

    private static void siftPrimary(int root, int end, char[] chars, int[] wordOff,
                                    int[] wordLen, int[] normOff, int[] normLen, int[] freq) {
        while (true) {
            int child = (root << 1) + 1;
            if (child >= end) {
                return;
            }
            if (child + 1 < end
                    && comparePrimary(child, child + 1, chars, normOff, normLen, freq) < 0) {
                child++;
            }
            if (comparePrimary(root, child, chars, normOff, normLen, freq) >= 0) {
                return;
            }
            swapEntries(root, child, wordOff, wordLen, normOff, normLen, freq);
            root = child;
        }
    }

    private static void heapSortPrimary(int n, char[] chars, int[] wordOff, int[] wordLen,
                                        int[] normOff, int[] normLen, int[] freq) {
        for (int start = (n >> 1) - 1; start >= 0; start--) {
            siftPrimary(start, n, chars, wordOff, wordLen, normOff, normLen, freq);
        }
        for (int end = n - 1; end > 0; end--) {
            swapEntries(0, end, wordOff, wordLen, normOff, normLen, freq);
            siftPrimary(0, end, chars, wordOff, wordLen, normOff, normLen, freq);
        }
    }

    private static int compareWords(int ia, int ib, char[] chars, int[] off, int[] len) {
        return compareSlices(chars, off[ia], len[ia], off[ib], len[ib]);
    }

    private static void heapSortWord(int[] idx, int n, char[] chars, int[] off, int[] len) {
        for (int start = (n >> 1) - 1; start >= 0; start--) {
            siftWord(idx, start, n, chars, off, len);
        }
        for (int end = n - 1; end > 0; end--) {
            int t = idx[0]; idx[0] = idx[end]; idx[end] = t;
            siftWord(idx, 0, end, chars, off, len);
        }
    }

    private static void siftWord(int[] idx, int root, int end, char[] chars,
                                 int[] off, int[] len) {
        while (true) {
            int child = (root << 1) + 1;
            if (child >= end) {
                return;
            }
            if (child + 1 < end && compareWords(idx[child], idx[child + 1], chars, off, len) < 0) {
                child++;
            }
            if (compareWords(idx[root], idx[child], chars, off, len) >= 0) {
                return;
            }
            int t = idx[root]; idx[root] = idx[child]; idx[child] = t;
            root = child;
        }
    }

    private static int compareFrequency(int ia, int ib, int[] frequencies, int[] lengths,
                                        char[] wordChars, int[] wordOff) {
        int fa = frequencies[ia];
        int fb = frequencies[ib];
        if (fa != fb) {
            return fa > fb ? -1 : 1;
        }
        int la = lengths[ia];
        int lb = lengths[ib];
        if (la != lb) {
            return la < lb ? -1 : 1;
        }
        return compareSlices(wordChars, wordOff[ia], la, wordOff[ib], lb);
    }

    private static void heapSortFrequency(int[] idx, int n, int[] frequencies, int[] lengths,
                                          char[] wordChars, int[] wordOff) {
        for (int start = (n >> 1) - 1; start >= 0; start--) {
            siftFrequency(idx, start, n, frequencies, lengths, wordChars, wordOff);
        }
        for (int end = n - 1; end > 0; end--) {
            int t = idx[0]; idx[0] = idx[end]; idx[end] = t;
            siftFrequency(idx, 0, end, frequencies, lengths, wordChars, wordOff);
        }
    }

    private static void siftFrequency(int[] idx, int root, int end, int[] frequencies,
                                      int[] lengths, char[] wordChars, int[] wordOff) {
        while (true) {
            int child = (root << 1) + 1;
            if (child >= end) {
                return;
            }
            if (child + 1 < end && compareFrequency(idx[child], idx[child + 1],
                    frequencies, lengths, wordChars, wordOff) < 0) {
                child++;
            }
            if (compareFrequency(idx[root], idx[child], frequencies, lengths,
                    wordChars, wordOff) >= 0) {
                return;
            }
            int t = idx[root]; idx[root] = idx[child]; idx[child] = t;
            root = child;
        }
    }

    // ---------------------------------------------------------------------
    // Lookups over the flat arrays
    // ---------------------------------------------------------------------

    private int compareNormTo(int index, String key) {
        int off = normOff[index];
        int len = normLen[index];
        int keyLen = key.length();
        int min = Math.min(len, keyLen);
        for (int i = 0; i < min; i++) {
            char a = normChars[off + i];
            char b = key.charAt(i);
            if (a != b) {
                return a - b;
            }
        }
        return len - keyLen;
    }

    private int lowerBoundNormalized(String key) {
        int low = 0;
        int high = count;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (compareNormTo(mid, key) < 0) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private boolean startsWithNormalized(int index, String key) {
        int keyLen = key.length();
        if (normLen[index] < keyLen) {
            return false;
        }
        int off = normOff[index];
        for (int i = 0; i < keyLen; i++) {
            if (normChars[off + i] != key.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private int compareWordTo(int index, String key) {
        int off = wordOff[index];
        int len = wordLen[index];
        int keyLen = key.length();
        int min = Math.min(len, keyLen);
        for (int i = 0; i < min; i++) {
            char a = wordChars[off + i];
            char b = key.charAt(i);
            if (a != b) {
                return a - b;
            }
        }
        return len - keyLen;
    }

    private boolean startsWithWord(int index, String key) {
        int keyLen = key.length();
        if (wordLen[index] < keyLen) {
            return false;
        }
        int off = wordOff[index];
        for (int i = 0; i < keyLen; i++) {
            if (wordChars[off + i] != key.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private boolean wordEqualsIgnoreCase(int index, String word) {
        int len = wordLen[index];
        if (len != word.length()) {
            return false;
        }
        int off = wordOff[index];
        for (int i = 0; i < len; i++) {
            char a = wordChars[off + i];
            char b = word.charAt(i);
            if (a == b) {
                continue;
            }
            if (Character.toLowerCase(a) != Character.toLowerCase(b)
                    && Character.toUpperCase(a) != Character.toUpperCase(b)) {
                return false;
            }
        }
        return true;
    }

    private static final class IntList {
        int[] data;
        int size;

        IntList(int capacity) {
            data = new int[Math.max(4, capacity)];
        }

        void add(int value) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length + (data.length >> 1) + 4);
            }
            data[size++] = value;
        }

        boolean contains(int value) {
            for (int i = 0; i < size; i++) {
                if (data[i] == value) {
                    return true;
                }
            }
            return false;
        }
    }

    private int compareMatchFrequency(int ia, int ib) {
        int fa = freq[ia];
        int fb = freq[ib];
        if (fa != fb) {
            return fa > fb ? -1 : 1;
        }
        int la = wordLen[ia];
        int lb = wordLen[ib];
        if (la != lb) {
            return la < lb ? -1 : 1;
        }
        return 0;
    }

    private void sortMatchesByFrequency(IntList matches) {
        int[] data = matches.data;
        int size = matches.size;
        for (int i = 1; i < size; i++) {
            int value = data[i];
            int j = i - 1;
            while (j >= 0 && compareMatchFrequency(data[j], value) > 0) {
                data[j + 1] = data[j];
                j--;
            }
            data[j + 1] = value;
        }
    }

    private String toHiragana(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') {
                out.append((char) (c - 0x60));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public List<String> getTopWords(int max) {
        List<String> result = new ArrayList<String>();
        if (max <= 0 || freqOrder == null) {
            return result;
        }
        for (int rank = 0; rank < freqOrder.length && result.size() < max; rank++) {
            String word = wordAt(freqOrder[rank]);
            boolean seen = false;
            for (String existing : result) {
                if (existing.equals(word)) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                result.add(word);
            }
        }
        return result;
    }

    public List<String> lookup(String prefix, int max) {
        if (prefix == null || prefix.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        String normalizedPrefix = Util.normalize(prefix);
        IntList matches = new IntList(16);
        if (wordOrder != null) {
            int low = 0;
            int high = wordOrder.length;
            while (low < high) {
                int mid = (low + high) >>> 1;
                if (compareWordTo(wordOrder[mid], lower) < 0) {
                    low = mid + 1;
                } else {
                    high = mid;
                }
            }
            int collected = 0;
            for (int i = low; i < wordOrder.length && collected < 120; i++) {
                int idx = wordOrder[i];
                if (!startsWithWord(idx, lower)) {
                    break;
                }
                if (!matches.contains(idx)) {
                    matches.add(idx);
                    collected++;
                }
            }
        }
        if (normalizedPrefix.length() > 0) {
            int low = lowerBoundNormalized(normalizedPrefix);
            int collected = 0;
            for (int i = low; i < count && collected < 120; i++) {
                if (!startsWithNormalized(i, normalizedPrefix)) {
                    break;
                }
                if (!matches.contains(i)) {
                    matches.add(i);
                    collected++;
                }
            }
        }
        if (matches.size == 0) {
            return Collections.emptyList();
        }
        sortMatchesByFrequency(matches);
        List<String> result = new ArrayList<String>(Math.min(max, matches.size));
        for (int i = 0; i < matches.size && result.size() < max; i++) {
            String word = wordAt(matches.data[i]);
            boolean duplicate = false;
            for (String existing : result) {
                if (existing.equals(word)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                result.add(word);
            }
        }
        return result;
    }

    /** Exact kanji conversion lookup by hiragana reading, best ranked first. */
    public List<String> lookupJapaneseExact(String reading, int max) {
        if (reading == null || reading.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String key = toHiragana(reading);
        List<String> result = new ArrayList<String>();
        int low = lowerBoundNormalized(key);
        for (int i = low; i < count && result.size() < max; i++) {
            if (compareNormTo(i, key) != 0) {
                break;
            }
            String word = wordAt(i);
            boolean duplicate = false;
            for (String existing : result) {
                if (existing.equals(word)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                result.add(word);
            }
        }
        return result;
    }

    /** True when the dictionary already contains this word (used by spell check). */
    public boolean containsWord(String word) {
        if (word == null || word.length() == 0) {
            return false;
        }
        String key = Util.normalize(word);
        int low = lowerBoundNormalized(key);
        for (int i = low; i < count; i++) {
            if (compareNormTo(i, key) != 0) {
                return false;
            }
            if (wordEqualsIgnoreCase(i, word)) {
                return true;
            }
        }
        return false;
    }

    /** Predictive kanji conversion: words whose reading starts with the input. */
    public List<String> lookupJapanesePredictive(String reading, int max) {
        if (reading == null || reading.length() == 0 || max <= 0) {
            return Collections.emptyList();
        }
        String key = toHiragana(reading);
        int low = lowerBoundNormalized(key);
        int keyLen = key.length();
        IntList prefixes = new IntList(32);
        for (int i = low; i < count && prefixes.size < 160; i++) {
            if (!startsWithNormalized(i, key)) {
                break;
            }
            if (normLen[i] > keyLen) {
                prefixes.add(i);
            }
        }
        if (prefixes.size == 0) {
            return Collections.emptyList();
        }
        sortMatchesByFrequency(prefixes);
        List<String> result = new ArrayList<String>();
        for (int i = 0; i < prefixes.size && result.size() < max; i++) {
            String word = wordAt(prefixes.data[i]);
            boolean duplicate = false;
            for (String existing : result) {
                if (existing.equals(word)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                result.add(word);
            }
        }
        return result;
    }

    /** Exact kanji candidates first, then predictive candidates if still needed. */
    public List<String> lookupJapanese(String reading, int max) {
        List<String> result = new ArrayList<String>(lookupJapaneseExact(reading, max));
        if (result.size() < max) {
            for (String word : lookupJapanesePredictive(reading, max - result.size())) {
                if (!result.contains(word)) {
                    result.add(word);
                }
            }
        }
        return result;
    }

    public List<String> lookupCorrection(String word, int maxDist, int max) {
        ensureDeletes();
        return symSpell.lookup(word, maxDist, max);
    }
}
