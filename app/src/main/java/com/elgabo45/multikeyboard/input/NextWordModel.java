package com.elgabo45.multikeyboard.input;

import android.content.Context;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Compact statistical next-word model generated from the bundled open corpus. Each asset contains
 * the most frequent next words for one-word (bigram) and two-word (trigram) contexts. The model is
 * language independent: adding a language only requires generating another asset, not changing this
 * code.
 *
 * <p>Keys, values and offset tables live in one off-heap ByteBuffer so language switches on old
 * Dalvik devices do not allocate megabyte-sized heap arrays or trigger stop-the-world GC pauses.
 */
public class NextWordModel {

    private static final int MAGIC = 0x4D4B4E47; // "MKNG"
    private static final int VERSION = 1;
    private static final int HEADER_BYTES = AssetBuffers.HEADER_BYTES;
    private static final int MAX_BINARY_BYTES = 32 * 1024 * 1024;

    private final Table bigrams;
    private final Table trigrams;

    private NextWordModel(Table bigrams, Table trigrams) {
        this.bigrams = bigrams;
        this.trigrams = trigrams;
    }

    public static NextWordModel load(Context context, Language language) {
        if (language == null
                || Language.JA.equals(language.code)
                || Language.isPhonetic(language.code)) {
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
        try {
            ByteBuffer buffer =
                    AssetBuffers.mapOrRead(
                            context,
                            "ngram/" + language.code + ".bin",
                            MAGIC,
                            VERSION,
                            MAX_BINARY_BYTES);
            buffer.order(ByteOrder.BIG_ENDIAN);
            int bigramCount = buffer.getInt(12);
            int trigramCount = buffer.getInt(16);
            if (bigramCount < 0 || trigramCount < 0) {
                return new NextWordModel(Table.EMPTY, Table.EMPTY);
            }
            Table bigramTable =
                    new Table(
                            buffer,
                            bigramCount,
                            buffer.getInt(20),
                            buffer.getInt(24),
                            buffer.getInt(28),
                            buffer.getInt(32));
            Table trigramTable =
                    new Table(
                            buffer,
                            trigramCount,
                            buffer.getInt(36),
                            buffer.getInt(40),
                            buffer.getInt(44),
                            buffer.getInt(48));
            return new NextWordModel(bigramTable, trigramTable);
        } catch (Throwable ignored) {
            // A missing model only means fewer next-word predictions.
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
    }

    /** Package-visible for unit tests: loads from an already read binary buffer. */
    static NextWordModel fromBinary(ByteBuffer buffer) {
        if (buffer == null || buffer.limit() < HEADER_BYTES) {
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
        buffer.order(ByteOrder.BIG_ENDIAN);
        if (buffer.getInt(0) != MAGIC || buffer.getInt(4) != VERSION) {
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
        int total = buffer.getInt(8);
        int bigramCount = buffer.getInt(12);
        int trigramCount = buffer.getInt(16);
        if (total < HEADER_BYTES || total > buffer.limit() || bigramCount < 0 || trigramCount < 0) {
            return new NextWordModel(Table.EMPTY, Table.EMPTY);
        }
        return new NextWordModel(
                new Table(
                        buffer,
                        bigramCount,
                        buffer.getInt(20),
                        buffer.getInt(24),
                        buffer.getInt(28),
                        buffer.getInt(32)),
                new Table(
                        buffer,
                        trigramCount,
                        buffer.getInt(36),
                        buffer.getInt(40),
                        buffer.getInt(44),
                        buffer.getInt(48)));
    }

    public String[] lookupBigram(String previousWord) {
        if (previousWord == null || previousWord.length() == 0) {
            return null;
        }
        return bigrams.lookup(previousWord);
    }

    public String[] lookupTrigram(String previousPreviousWord, String previousWord) {
        if (previousPreviousWord == null
                || previousPreviousWord.length() == 0
                || previousWord == null
                || previousWord.length() == 0) {
            return null;
        }
        return trigrams.lookup(previousPreviousWord + " " + previousWord);
    }

    private static final class Table {
        static final Table EMPTY = new Table(null, 0, 0, 0, 0, 0);

        private final ByteBuffer data;
        private final int count;
        private final int keysOff;
        private final int keyOffsetsOff;
        private final int valuesOff;
        private final int valueOffsetsOff;

        Table(
                ByteBuffer data,
                int count,
                int keysOff,
                int keyOffsetsOff,
                int valuesOff,
                int valueOffsetsOff) {
            this.data = data;
            this.count = count;
            this.keysOff = keysOff;
            this.keyOffsetsOff = keyOffsetsOff;
            this.valuesOff = valuesOff;
            this.valueOffsetsOff = valueOffsetsOff;
        }

        private int keyStart(int index) {
            return data.getInt(keyOffsetsOff + (index << 2));
        }

        private int valueStart(int index) {
            return data.getInt(valueOffsetsOff + (index << 2));
        }

        String[] lookup(String key) {
            if (count == 0 || key == null || data == null) {
                return null;
            }
            int keyLength = key.length();
            int low = 0;
            int high = count;
            while (low < high) {
                int mid = (low + high) >>> 1;
                int off = keyStart(mid);
                int len = keyStart(mid + 1) - off;
                int min = Math.min(len, keyLength);
                int cmp = 0;
                int base = keysOff + (off << 1);
                for (int i = 0; i < min; i++) {
                    char a = data.getChar(base + (i << 1));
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
            int off = keyStart(low);
            int len = keyStart(low + 1) - off;
            if (len != keyLength) {
                return null;
            }
            int keyBase = keysOff + (off << 1);
            for (int i = 0; i < len; i++) {
                if (data.getChar(keyBase + (i << 1)) != key.charAt(i)) {
                    return null;
                }
            }
            int valueOff = valueStart(low);
            int valueEnd = valueStart(low + 1);
            return splitValue(valueOff, valueEnd);
        }

        /** Splits a comma-separated value straight from the packed char buffer. */
        private String[] splitValue(int start, int end) {
            int countParts = 1;
            for (int i = start; i < end; i++) {
                if (data.getChar(valuesOff + (i << 1)) == ',') {
                    countParts++;
                }
            }
            String[] out = new String[countParts];
            int outIndex = 0;
            int partStart = start;
            for (int i = start; i < end; i++) {
                if (data.getChar(valuesOff + (i << 1)) != ',') {
                    continue;
                }
                out[outIndex++] = sliceToString(partStart, i - partStart);
                partStart = i + 1;
            }
            int lastLen = end - partStart;
            if (lastLen > 0 || outIndex == 0) {
                out[outIndex++] = sliceToString(partStart, lastLen);
            }
            if (outIndex != out.length) {
                String[] trimmed = new String[outIndex];
                System.arraycopy(out, 0, trimmed, 0, outIndex);
                return trimmed;
            }
            return out;
        }

        private String sliceToString(int charStart, int len) {
            char[] chars = new char[Math.max(0, len)];
            int base = valuesOff + (charStart << 1);
            for (int i = 0; i < len; i++) {
                chars[i] = data.getChar(base + (i << 1));
            }
            return new String(chars);
        }
    }
}
