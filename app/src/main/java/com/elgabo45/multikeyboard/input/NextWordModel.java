package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.Arrays;

/**
 * Compact statistical next-word model generated from the bundled open corpus.
 * Each asset contains the most frequent next words for one-word (bigram) and
 * two-word (trigram) contexts. The model is language independent: adding a
 * language only requires generating another asset, not changing this code.
 *
 * <p>Stored in flat primitive arrays instead of HashMap/ArrayList batches of
 * Strings so GC does not scan tens of thousands of small objects while the
 * user is typing or switching languages on old Dalvik devices.</p>
 */
public class NextWordModel {

    private final Table bigrams;
    private final Table trigrams;

    private NextWordModel(Table bigrams, Table trigrams) {
        this.bigrams = bigrams;
        this.trigrams = trigrams;
    }

    public static NextWordModel load(Context context, Language language) {
        if (language == null || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code)) {
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
        int[] caps = capacityHints(language.code);
        Table bigrams = new Table(caps[0], caps[1], caps[2]);
        Table trigrams = new Table(caps[3], caps[4], caps[5]);
        Reader reader = null;
        try {
            AssetManager assets = context.getAssets();
            InputStream stream = assets.open("ngram/" + language.code + ".txt");
            reader = new InputStreamReader(stream, "UTF-8");
            LineReader lines = new LineReader(reader);
            while (lines.readLine()) {
                char[] line = lines.line;
                int len = lines.length;
                int firstTab = -1;
                for (int i = 0; i < len; i++) {
                    if (line[i] == '\t') {
                        firstTab = i;
                        break;
                    }
                }
                if (firstTab != 1) {
                    continue;
                }
                int secondTab = -1;
                for (int i = firstTab + 1; i < len; i++) {
                    if (line[i] == '\t') {
                        secondTab = i;
                        break;
                    }
                }
                if (secondTab <= firstTab + 1) {
                    continue;
                }
                char kind = line[0];
                if (kind != 'B' && kind != 'T') {
                    continue;
                }
                int keyStart = firstTab + 1;
                int keyLen = secondTab - keyStart;
                int valStart = secondTab + 1;
                int valLen = len - valStart;
                if (valLen <= 0) {
                    continue;
                }
                if (kind == 'B') {
                    bigrams.add(line, keyStart, keyLen, valStart, valLen);
                } else {
                    trigrams.add(line, keyStart, keyLen, valStart, valLen);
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
        bigrams.finish();
        trigrams.finish();
        return new NextWordModel(bigrams, trigrams);
    }

    public String[] lookupBigram(String previousWord) {
        if (previousWord == null || previousWord.length() == 0) {
            return null;
        }
        return bigrams.lookup(previousWord);
    }

    private static int[] capacityHints(String code) {
        if ("de".equals(code)) return new int[]{12300, 95000, 300000, 5200, 46000, 105000};
        if ("el".equals(code)) return new int[]{4600, 32000, 45000, 5200, 49000, 46000};
        if ("en".equals(code)) return new int[]{12300, 86000, 305000, 5200, 44000, 90000};
        if ("es".equals(code)) return new int[]{12300, 89000, 195000, 5200, 45000, 94000};
        if ("fr".equals(code)) return new int[]{12300, 92000, 260000, 5200, 46000, 100000};
        if ("it".equals(code)) return new int[]{12300, 94000, 265000, 5200, 48000, 105000};
        if ("ko".equals(code)) return new int[]{6200, 19000, 64000, 1600, 8500, 15500};
        if ("pt".equals(code)) return new int[]{12300, 90000, 195000, 5200, 45000, 96000};
        if ("ru".equals(code)) return new int[]{12300, 89000, 340000, 5200, 45000, 105000};
        if ("sr".equals(code)) return new int[]{6300, 39000, 51000, 5200, 43000, 40000};
        if ("uk".equals(code)) return new int[]{11100, 82000, 123000, 5200, 46000, 87000};
        if ("zh_bpmf".equals(code)) return new int[]{1, 1, 1, 1, 1, 1};
        return new int[]{13000, 100000, 350000, 5500, 50000, 110000};
    }

    public String[] lookupTrigram(String previousPreviousWord, String previousWord) {
        if (previousPreviousWord == null || previousPreviousWord.length() == 0
                || previousWord == null || previousWord.length() == 0) {
            return null;
        }
        return trigrams.lookup(previousPreviousWord + " " + previousWord);
    }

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

    private static final class Table {
        static final Table EMPTY = new Table();

        char[] keys;
        char[] data;
        int keyPos;
        int dataPos;
        int[] keyOff;
        int[] keyLen;
        int[] dataOff;
        int[] dataLen;
        int count;

        Table() {
            this(0, 0, 0);
        }

        Table(int entryCap, int keyCap, int dataCap) {
            keys = new char[Math.max(0, keyCap)];
            data = new char[Math.max(0, dataCap)];
            keyOff = new int[Math.max(0, entryCap)];
            keyLen = new int[Math.max(0, entryCap)];
            dataOff = new int[Math.max(0, entryCap)];
            dataLen = new int[Math.max(0, entryCap)];
        }

        void add(char[] line, int kStart, int kLen, int vStart, int vLen) {
            if (count == keyOff.length) {
                int cap = count == 0 ? 256 : count + (count >> 1) + 16;
                keyOff = Arrays.copyOf(keyOff, cap);
                keyLen = Arrays.copyOf(keyLen, cap);
                dataOff = Arrays.copyOf(dataOff, cap);
                dataLen = Arrays.copyOf(dataLen, cap);
            }
            if (keyPos + kLen > keys.length) {
                int cap = keys.length == 0 ? 2048 : keys.length;
                while (cap < keyPos + kLen) {
                    cap += (cap >> 1) + 16;
                }
                keys = Arrays.copyOf(keys, cap);
            }
            if (dataPos + vLen > data.length) {
                int cap = data.length == 0 ? 4096 : data.length;
                while (cap < dataPos + vLen) {
                    cap += (cap >> 1) + 16;
                }
                data = Arrays.copyOf(data, cap);
            }
            keyOff[count] = keyPos;
            keyLen[count] = kLen;
            System.arraycopy(line, kStart, keys, keyPos, kLen);
            keyPos += kLen;
            dataOff[count] = dataPos;
            dataLen[count] = vLen;
            System.arraycopy(line, vStart, data, dataPos, vLen);
            dataPos += vLen;
            count++;
        }

        void finish() {
            if (count == 0) {
                keys = new char[0];
                data = new char[0];
                keyOff = new int[0];
                keyLen = new int[0];
                dataOff = new int[0];
                dataLen = new int[0];
                return;
            }
            int n = count;
            for (int start = (n >> 1) - 1; start >= 0; start--) {
                sift(start, n);
            }
            for (int end = n - 1; end > 0; end--) {
                swap(0, end);
                sift(0, end);
            }
        }

        private int compareKeys(int ia, int ib) {
            int ao = keyOff[ia];
            int al = keyLen[ia];
            int bo = keyOff[ib];
            int bl = keyLen[ib];
            int min = Math.min(al, bl);
            for (int i = 0; i < min; i++) {
                char a = keys[ao + i];
                char b = keys[bo + i];
                if (a != b) {
                    return a - b;
                }
            }
            return al - bl;
        }

        private void swap(int ia, int ib) {
            int t = keyOff[ia]; keyOff[ia] = keyOff[ib]; keyOff[ib] = t;
            t = keyLen[ia]; keyLen[ia] = keyLen[ib]; keyLen[ib] = t;
            t = dataOff[ia]; dataOff[ia] = dataOff[ib]; dataOff[ib] = t;
            t = dataLen[ia]; dataLen[ia] = dataLen[ib]; dataLen[ib] = t;
        }

        private void sift(int root, int end) {
            while (true) {
                int child = (root << 1) + 1;
                if (child >= end) {
                    return;
                }
                if (child + 1 < end && compareKeys(child, child + 1) < 0) {
                    child++;
                }
                if (compareKeys(root, child) >= 0) {
                    return;
                }
                swap(root, child);
                root = child;
            }
        }

        String[] lookup(String key) {
            if (count == 0 || key == null) {
                return null;
            }
            int keyLength = key.length();
            int low = 0;
            int high = count;
            while (low < high) {
                int mid = (low + high) >>> 1;
                int off = keyOff[mid];
                int len = keyLen[mid];
                int min = Math.min(len, keyLength);
                int cmp = 0;
                for (int i = 0; i < min; i++) {
                    char a = keys[off + i];
                    char b = key.charAt(i);
                    if (a != b) {
                        cmp = a - b;
                        break;
                    }
                }
                if (cmp == 0) {
                    cmp = len - keyLength;
                }
                if (cmp < 0) {
                    low = mid + 1;
                } else {
                    high = mid;
                }
            }
            if (low >= count) {
                return null;
            }
            int off = keyOff[low];
            int len = keyLen[low];
            if (len != keyLength) {
                return null;
            }
            for (int i = 0; i < len; i++) {
                if (keys[off + i] != key.charAt(i)) {
                    return null;
                }
            }
            String value = new String(data, dataOff[low], dataLen[low]);
            return value.split(",");
        }
    }
}
