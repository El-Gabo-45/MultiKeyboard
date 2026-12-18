package com.elgabo45.multikeyboard.input;

import android.content.Context;
import com.elgabo45.multikeyboard.util.Util;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A compact, frequency-ranked word list loaded from a binary asset.
 *
 * <p>All word/reading characters, offsets and frequencies live in a single off-heap ByteBuffer (and
 * small index metadata). The Japanese asset has >200k entries; keeping it off the Dalvik heap
 * avoids multi-megabyte allocations and the long stop-the-world GC pauses they cause while
 * switching languages on old Android devices.
 *
 * <p>Text dictionaries are still supported through {@link #fromReader} for unit tests and as a
 * fallback if the generated binary asset is absent.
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

    private static final int MAGIC = 0x4D4B4442; // "MKDB"
    private static final int VERSION = 1;
    private static final int HEADER_BYTES = AssetBuffers.HEADER_BYTES;
    private static final int MAX_BINARY_BYTES = 64 * 1024 * 1024;

    private final String languageCode;
    private final SymSpellIndex symSpell = new SymSpellIndex();

    private ByteBuffer data;
    private int count;
    private int orderCount;
    private int freqOrderCount;
    private int wordCharsOff;
    private int wordOffOff;
    private int normCharsOff;
    private int normOffOff;
    private int freqOff;
    private int wordOrderOff;
    private int freqOrderOff;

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
        if (language == null) {
            return new Dictionary(null);
        }
        String code = language.code;
        String base = stripExtension(language.dictionaryAsset);
        try {
            ByteBuffer buffer =
                    AssetBuffers.mapOrRead(
                            context, "dict/" + base + ".bin", MAGIC, VERSION, MAX_BINARY_BYTES);
            Dictionary dictionary = new Dictionary(code);
            if (dictionary.bind(buffer)) {
                return dictionary;
            }
        } catch (Throwable ignored) {
            // Fall through to the text asset if present (or an empty dictionary).
        }
        InputStream in = null;
        try {
            in = context.getAssets().open("dict/" + language.dictionaryAsset);
            Reader reader = new InputStreamReader(in, "UTF-8");
            return fromReader(code, reader);
        } catch (Throwable ignored) {
            // A missing dictionary simply means no predictions; typing still works.
            return new Dictionary(code);
        } finally {
            closeQuietly(in);
        }
    }

    private static String stripExtension(String asset) {
        if (asset == null) {
            return "";
        }
        int dot = asset.lastIndexOf('.');
        return dot > 0 ? asset.substring(0, dot) : asset;
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    static Dictionary fromBinary(String languageCode, byte[] bytes) {
        Dictionary dictionary = new Dictionary(languageCode);
        if (bytes != null) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
            if (!dictionary.bind(buffer)) {
                return new Dictionary(languageCode);
            }
        }
        return dictionary;
    }

    private boolean bind(ByteBuffer buffer) {
        if (buffer == null || buffer.limit() < HEADER_BYTES) {
            return false;
        }
        buffer.order(ByteOrder.BIG_ENDIAN);
        if (buffer.getInt(0) != MAGIC || buffer.getInt(4) != VERSION) {
            return false;
        }
        int total = buffer.getInt(8);
        if (total < HEADER_BYTES || total > buffer.limit()) {
            return false;
        }
        int n = buffer.getInt(12);
        int oc = buffer.getInt(16);
        int fc = buffer.getInt(20);
        if (n < 0 || oc < 0 || fc < 0) {
            return false;
        }
        int wc = buffer.getInt(24);
        int wo = buffer.getInt(28);
        int nc = buffer.getInt(32);
        int no = buffer.getInt(36);
        int f = buffer.getInt(40);
        int wordOrd = buffer.getInt(44);
        int freqOrd = buffer.getInt(48);
        if (wc < HEADER_BYTES
                || nc < HEADER_BYTES
                || wo < HEADER_BYTES
                || no < HEADER_BYTES
                || f < HEADER_BYTES
                || wo + (n + 1) * 4 > total
                || no + (n + 1) * 4 > total
                || f + n * 4 > total
                || (oc > 0 && wordOrd + oc * 4 > total)
                || (fc > 0 && freqOrd + fc * 4 > total)) {
            return false;
        }
        data = buffer;
        count = n;
        orderCount = oc;
        freqOrderCount = fc;
        wordCharsOff = wc;
        wordOffOff = wo;
        normCharsOff = nc;
        normOffOff = no;
        freqOff = f;
        wordOrderOff = wordOrd;
        freqOrderOff = freqOrd;
        return true;
    }

    /** Package-visible for tests: serialise the current packed buffer. */
    byte[] toBinary() {
        if (data == null) {
            return new byte[0];
        }
        byte[] out = new byte[data.limit()];
        ByteBuffer duplicate = data.duplicate();
        duplicate.position(0);
        duplicate.get(out, 0, out.length);
        return out;
    }

    /** Parses and indexes dictionary entries; package-visible for unit tests. */
    static Dictionary fromReader(String languageCode, Reader reader) {
        Dictionary dictionary = new Dictionary(languageCode);
        boolean japaneseFamily =
                Language.JA.equals(languageCode) || Language.isPhonetic(languageCode);
        Builder builder = new Builder();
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

        int[] byWord = null;
        int[] byFrequency = null;
        if (!japaneseFamily) {
            byWord = new int[n];
            for (int i = 0; i < n; i++) {
                byWord[i] = i;
            }
            heapSortWord(byWord, n, b.wordPool, b.wordOff, b.wordLen);

            byFrequency = new int[n];
            for (int i = 0; i < n; i++) {
                byFrequency[i] = i;
            }
            heapSortFrequency(byFrequency, n, b.freq, b.wordLen, b.wordPool, b.wordOff);
        }

        int wordCharsTotal = 0;
        int normCharsTotal = 0;
        for (int i = 0; i < n; i++) {
            wordCharsTotal += b.wordLen[i];
            normCharsTotal += b.normLen[i];
        }
        int orderCount = japaneseFamily ? 0 : n;
        int freqOrderCount = japaneseFamily ? 0 : n;

        int offset = HEADER_BYTES;
        int wordCharsOff = offset;
        offset = align4(offset + wordCharsTotal * 2);
        int normCharsOff = offset;
        offset = align4(offset + normCharsTotal * 2);
        int wordOffOff = offset;
        offset += (n + 1) * 4;
        int normOffOff = offset;
        offset += (n + 1) * 4;
        int freqOff = offset;
        offset += n * 4;
        int wordOrderOff = offset;
        offset += orderCount * 4;
        int freqOrderOff = offset;
        offset += freqOrderCount * 4;
        int total = offset;

        ByteBuffer buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN);
        int[] wordOff = new int[n + 1];
        int wordPos = 0;
        buf.position(wordCharsOff);
        for (int i = 0; i < n; i++) {
            wordOff[i] = wordPos;
            int src = b.wordOff[i];
            int len = b.wordLen[i];
            for (int j = 0; j < len; j++) {
                buf.putChar(b.wordPool[src + j]);
            }
            wordPos += len;
        }
        wordOff[n] = wordPos;
        buf.position(normCharsOff);
        int[] normOff = new int[n + 1];
        int normPos = 0;
        for (int i = 0; i < n; i++) {
            normOff[i] = normPos;
            int src = b.normOff[i];
            int len = b.normLen[i];
            for (int j = 0; j < len; j++) {
                buf.putChar(b.normPool[src + j]);
            }
            normPos += len;
        }
        normOff[n] = normPos;
        buf.position(wordOffOff);
        for (int i = 0; i <= n; i++) {
            buf.putInt(wordOff[i]);
        }
        buf.position(normOffOff);
        for (int i = 0; i <= n; i++) {
            buf.putInt(normOff[i]);
        }
        buf.position(freqOff);
        for (int i = 0; i < n; i++) {
            buf.putInt(b.freq[i]);
        }
        if (!japaneseFamily) {
            buf.position(wordOrderOff);
            for (int i = 0; i < n; i++) {
                buf.putInt(byWord[i]);
            }
            buf.position(freqOrderOff);
            for (int i = 0; i < n; i++) {
                buf.putInt(byFrequency[i]);
            }
        }
        buf.putInt(0, MAGIC);
        buf.putInt(4, VERSION);
        buf.putInt(8, total);
        buf.putInt(12, n);
        buf.putInt(16, orderCount);
        buf.putInt(20, freqOrderCount);
        buf.putInt(24, wordCharsOff);
        buf.putInt(28, wordOffOff);
        buf.putInt(32, normCharsOff);
        buf.putInt(36, normOffOff);
        buf.putInt(40, freqOff);
        buf.putInt(44, wordOrderOff);
        buf.putInt(48, freqOrderOff);
        buf.putInt(52, 0);
        buf.putInt(56, 0);
        buf.putInt(60, 0);
        bind(buf);
    }

    private static int align4(int value) {
        return (value + 3) & ~3;
    }

    /**
     * Builds the SymSpell correction index. Call from a background thread (or lazily when only a
     * small dictionary needs it); never build it for CJK dictionaries that do not use
     * autocorrection.
     */
    public void ensureCorrectionIndex() {
        if (Language.JA.equals(languageCode)
                || Language.isPhonetic(languageCode)
                || freqOrderCount == 0
                || data == null) {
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
        return freqOrderCount;
    }

    int frequencyIndexAt(int rank) {
        return data.getInt(freqOrderOff + (rank << 2));
    }

    String wordAt(int index) {
        int off = data.getInt(wordOffOff + (index << 2));
        int end = data.getInt(wordOffOff + ((index + 1) << 2));
        return charsToString(wordCharsOff, off, end - off);
    }

    String normalizedAt(int index) {
        int off = data.getInt(normOffOff + (index << 2));
        int end = data.getInt(normOffOff + ((index + 1) << 2));
        return charsToString(normCharsOff, off, end - off);
    }

    int frequencyAt(int index) {
        return data.getInt(freqOff + (index << 2));
    }

    private String charsToString(int base, int charOff, int len) {
        char[] chars = new char[Math.max(0, len)];
        int byteOff = base + (charOff << 1);
        for (int i = 0; i < len; i++) {
            chars[i] = data.getChar(byteOff + (i << 1));
        }
        return new String(chars);
    }

    private int wordOffAt(int index) {
        return data.getInt(wordOffOff + (index << 2));
    }

    private int wordLenAt(int index) {
        return data.getInt(wordOffOff + ((index + 1) << 2)) - wordOffAt(index);
    }

    private int normOffAt(int index) {
        return data.getInt(normOffOff + (index << 2));
    }

    private int normLenAt(int index) {
        return data.getInt(normOffOff + ((index + 1) << 2)) - normOffAt(index);
    }

    // ---------------------------------------------------------------------
    // Asset parsing (fallback/test path)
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
            int freq = parseInt(line, cStart, cEnd);
            if (freq == Integer.MIN_VALUE) {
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
                b.addLatinAscii(line, wStart, wLen, freq);
            } else {
                String raw = new String(line, wStart, wLen);
                b.addLatinNormalized(line, wStart, wLen, Util.normalize(raw), freq);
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
        char[] wordPool = new char[8192];
        char[] normPool = new char[4096];
        int wordPos;
        int normPos;
        int[] wordOff = new int[1024];
        int[] wordLen = new int[1024];
        int[] normOff = new int[1024];
        int[] normLen = new int[1024];
        int[] freq = new int[1024];
        int count;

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
    // Primitive index sorting (builder/test path)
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

    private static int comparePrimary(
            int ia, int ib, char[] chars, int[] off, int[] len, int[] frequencies) {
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

    private static void swapEntries(
            int ia,
            int ib,
            int[] wordOff,
            int[] wordLen,
            int[] normOff,
            int[] normLen,
            int[] freq) {
        int t = wordOff[ia];
        wordOff[ia] = wordOff[ib];
        wordOff[ib] = t;
        t = wordLen[ia];
        wordLen[ia] = wordLen[ib];
        wordLen[ib] = t;
        t = normOff[ia];
        normOff[ia] = normOff[ib];
        normOff[ib] = t;
        t = normLen[ia];
        normLen[ia] = normLen[ib];
        normLen[ib] = t;
        t = freq[ia];
        freq[ia] = freq[ib];
        freq[ib] = t;
    }

    private static void siftPrimary(
            int root,
            int end,
            char[] chars,
            int[] wordOff,
            int[] wordLen,
            int[] normOff,
            int[] normLen,
            int[] freq) {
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

    private static void heapSortPrimary(
            int n,
            char[] chars,
            int[] wordOff,
            int[] wordLen,
            int[] normOff,
            int[] normLen,
            int[] freq) {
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
            int t = idx[0];
            idx[0] = idx[end];
            idx[end] = t;
            siftWord(idx, 0, end, chars, off, len);
        }
    }

    private static void siftWord(int[] idx, int root, int end, char[] chars, int[] off, int[] len) {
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
            int t = idx[root];
            idx[root] = idx[child];
            idx[child] = t;
            root = child;
        }
    }

    private static int compareFrequency(
            int ia, int ib, int[] frequencies, int[] lengths, char[] wordChars, int[] wordOff) {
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

    private static void heapSortFrequency(
            int[] idx, int n, int[] frequencies, int[] lengths, char[] wordChars, int[] wordOff) {
        for (int start = (n >> 1) - 1; start >= 0; start--) {
            siftFrequency(idx, start, n, frequencies, lengths, wordChars, wordOff);
        }
        for (int end = n - 1; end > 0; end--) {
            int t = idx[0];
            idx[0] = idx[end];
            idx[end] = t;
            siftFrequency(idx, 0, end, frequencies, lengths, wordChars, wordOff);
        }
    }

    private static void siftFrequency(
            int[] idx,
            int root,
            int end,
            int[] frequencies,
            int[] lengths,
            char[] wordChars,
            int[] wordOff) {
        while (true) {
            int child = (root << 1) + 1;
            if (child >= end) {
                return;
            }
            if (child + 1 < end
                    && compareFrequency(
                                    idx[child],
                                    idx[child + 1],
                                    frequencies,
                                    lengths,
                                    wordChars,
                                    wordOff)
                            < 0) {
                child++;
            }
            if (compareFrequency(idx[root], idx[child], frequencies, lengths, wordChars, wordOff)
                    >= 0) {
                return;
            }
            int t = idx[root];
            idx[root] = idx[child];
            idx[child] = t;
            root = child;
        }
    }

    // ---------------------------------------------------------------------
    // Lookups over the compact binary buffer
    // ---------------------------------------------------------------------

    private int compareNormTo(int index, String key) {
        int off = normOffAt(index);
        int len = normLenAt(index);
        int keyLen = key.length();
        int min = Math.min(len, keyLen);
        int base = normCharsOff + (off << 1);
        for (int i = 0; i < min; i++) {
            char a = data.getChar(base + (i << 1));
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
        if (normLenAt(index) < keyLen) {
            return false;
        }
        int off = normOffAt(index);
        int base = normCharsOff + (off << 1);
        for (int i = 0; i < keyLen; i++) {
            if (data.getChar(base + (i << 1)) != key.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private int compareWordTo(int index, String key) {
        int off = wordOffAt(index);
        int len = wordLenAt(index);
        int keyLen = key.length();
        int min = Math.min(len, keyLen);
        int base = wordCharsOff + (off << 1);
        for (int i = 0; i < min; i++) {
            char a = data.getChar(base + (i << 1));
            char b = key.charAt(i);
            if (a != b) {
                return a - b;
            }
        }
        return len - keyLen;
    }

    private boolean startsWithWord(int index, String key) {
        int keyLen = key.length();
        if (wordLenAt(index) < keyLen) {
            return false;
        }
        int off = wordOffAt(index);
        int base = wordCharsOff + (off << 1);
        for (int i = 0; i < keyLen; i++) {
            if (data.getChar(base + (i << 1)) != key.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private boolean wordEqualsIgnoreCase(int index, String word) {
        int len = wordLenAt(index);
        if (len != word.length()) {
            return false;
        }
        int off = wordOffAt(index);
        int base = wordCharsOff + (off << 1);
        for (int i = 0; i < len; i++) {
            char a = data.getChar(base + (i << 1));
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
        int fa = frequencyAt(ia);
        int fb = frequencyAt(ib);
        if (fa != fb) {
            return fa > fb ? -1 : 1;
        }
        int la = wordLenAt(ia);
        int lb = wordLenAt(ib);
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
        if (max <= 0 || freqOrderCount == 0 || data == null) {
            return result;
        }
        for (int rank = 0; rank < freqOrderCount && result.size() < max; rank++) {
            String word = wordAt(frequencyIndexAt(rank));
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
        if (prefix == null || prefix.length() == 0 || max <= 0 || data == null || count == 0) {
            return Collections.emptyList();
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        String normalizedPrefix = Util.normalize(prefix);
        IntList matches = new IntList(16);
        if (orderCount > 0) {
            int low = 0;
            int high = orderCount;
            while (low < high) {
                int mid = (low + high) >>> 1;
                int idx = data.getInt(wordOrderOff + (mid << 2));
                if (compareWordTo(idx, lower) < 0) {
                    low = mid + 1;
                } else {
                    high = mid;
                }
            }
            int collected = 0;
            for (int i = low; i < orderCount && collected < 120; i++) {
                int idx = data.getInt(wordOrderOff + (i << 2));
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
        if (reading == null || reading.length() == 0 || max <= 0 || data == null || count == 0) {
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
        if (word == null || word.length() == 0 || data == null || count == 0) {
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
        if (reading == null || reading.length() == 0 || max <= 0 || data == null || count == 0) {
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
            if (normLenAt(i) > keyLen) {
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
