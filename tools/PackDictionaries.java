import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Packs the dictionary/ngram text sources into compact binary assets that are loaded straight into
 * off-heap ByteBuffers at runtime. Keeping the big arrays off the Dalvik heap avoids multi-megabyte
 * allocations and GC pauses while switching languages on Android 4.4 devices.
 *
 * <p>Usage: java tools/PackDictionaries.java [repoRoot]
 */
public final class PackDictionaries {
    private static final int DICT_MAGIC = 0x4D4B4442; // MKDB
    private static final int NGRAM_MAGIC = 0x4D4B4E47; // MKNG
    private static final int VERSION = 1;
    private static final int HEADER_BYTES = 64;

    private static final class Entry {
        final String word;
        final String norm;
        final int freq;

        Entry(String word, String norm, int freq) {
            this.word = word;
            this.norm = norm;
            this.freq = freq;
        }
    }

    private static final class Pair {
        final String key;
        final String value;

        Pair(String key, String value) {
            this.key = key;
            this.value = value;
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = args.length > 0 ? Paths.get(args[0]) : Paths.get(".");
        Path dictSrc = root.resolve("data/dict");
        Path ngramSrc = root.resolve("data/ngram");
        Path dictOut = root.resolve("app/src/main/assets/dict");
        Path ngramOut = root.resolve("app/src/main/assets/ngram");
        Files.createDirectories(dictOut);
        Files.createDirectories(ngramOut);

        List<Path> dictFiles = listTxt(dictSrc);
        for (Path file : dictFiles) {
            String name = file.getFileName().toString();
            String code = name.substring(0, name.length() - 4);
            Path out = dictOut.resolve(code + ".bin");
            packDictionary(code, file, out);
            System.out.println(
                    "packed " + file + " -> " + out + " (" + Files.size(out) + " bytes)");
        }
        List<Path> ngramFiles = listTxt(ngramSrc);
        for (Path file : ngramFiles) {
            String name = file.getFileName().toString();
            String code = name.substring(0, name.length() - 4);
            Path out = ngramOut.resolve(code + ".bin");
            packNgram(file, out);
            System.out.println(
                    "packed " + file + " -> " + out + " (" + Files.size(out) + " bytes)");
        }
    }

    private static List<Path> listTxt(Path dir) throws IOException {
        List<Path> out = new ArrayList<Path>();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        java.io.File[] files = dir.toFile().listFiles();
        if (files == null) {
            return out;
        }
        for (java.io.File file : files) {
            if (file.isFile() && file.getName().endsWith(".txt")) {
                out.add(file.toPath());
            }
        }
        Collections.sort(
                out,
                new Comparator<Path>() {
                    @Override
                    public int compare(Path a, Path b) {
                        return a.getFileName().toString().compareTo(b.getFileName().toString());
                    }
                });
        return out;
    }

    // ---------------------------------------------------------------------
    // Dictionary packing
    // ---------------------------------------------------------------------

    private static void packDictionary(String code, Path src, Path dst) throws IOException {
        boolean japaneseFamily = isJapaneseFamily(code);
        List<Entry> entries = new ArrayList<Entry>();
        List<String> lines = Files.readAllLines(src, StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line == null || line.length() == 0) {
                continue;
            }
            if (japaneseFamily) {
                parseJapaneseLine(line, entries);
            } else {
                parseLatinLine(line, entries);
            }
        }
        final boolean cjk = japaneseFamily;
        Collections.sort(
                entries,
                new Comparator<Entry>() {
                    @Override
                    public int compare(Entry a, Entry b) {
                        int c = a.norm.compareTo(b.norm);
                        if (c != 0) {
                            return c;
                        }
                        if (a.freq != b.freq) {
                            return a.freq > b.freq ? -1 : 1;
                        }
                        return a.word.compareTo(b.word);
                    }
                });

        int n = entries.size();
        int wordCharsTotal = 0;
        int normCharsTotal = 0;
        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            wordCharsTotal += e.word.length();
            normCharsTotal += e.norm.length();
        }
        int orderCount = cjk ? 0 : n;
        int freqOrderCount = cjk ? 0 : n;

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

        int[] wordOff = new int[n + 1];
        int[] normOff = new int[n + 1];
        int wordPos = 0;
        int normPos = 0;
        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            wordOff[i] = wordPos;
            wordPos += e.word.length();
            normOff[i] = normPos;
            normPos += e.norm.length();
        }
        wordOff[n] = wordPos;
        normOff[n] = normPos;

        int[] wordOrder = null;
        int[] freqOrder = null;
        if (!cjk) {
            Integer[] wordIdx = new Integer[n];
            Integer[] freqIdx = new Integer[n];
            for (int i = 0; i < n; i++) {
                wordIdx[i] = i;
                freqIdx[i] = i;
            }
            java.util.Arrays.sort(
                    wordIdx,
                    new Comparator<Integer>() {
                        @Override
                        public int compare(Integer a, Integer b) {
                            return entries.get(a).word.compareTo(entries.get(b).word);
                        }
                    });
            java.util.Arrays.sort(
                    freqIdx,
                    new Comparator<Integer>() {
                        @Override
                        public int compare(Integer a, Integer b) {
                            Entry ea = entries.get(a);
                            Entry eb = entries.get(b);
                            if (ea.freq != eb.freq) {
                                return ea.freq > eb.freq ? -1 : 1;
                            }
                            if (ea.word.length() != eb.word.length()) {
                                return ea.word.length() < eb.word.length() ? -1 : 1;
                            }
                            return ea.word.compareTo(eb.word);
                        }
                    });
            wordOrder = new int[n];
            freqOrder = new int[n];
            for (int i = 0; i < n; i++) {
                wordOrder[i] = wordIdx[i];
                freqOrder[i] = freqIdx[i];
            }
        }

        ByteBuffer buf = ByteBuffer.allocate(total);
        buf.position(wordCharsOff);
        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            for (int j = 0; j < e.word.length(); j++) {
                buf.putChar(e.word.charAt(j));
            }
        }
        buf.position(normCharsOff);
        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            for (int j = 0; j < e.norm.length(); j++) {
                buf.putChar(e.norm.charAt(j));
            }
        }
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
            buf.putInt(entries.get(i).freq);
        }
        if (!cjk) {
            buf.position(wordOrderOff);
            for (int i = 0; i < n; i++) {
                buf.putInt(wordOrder[i]);
            }
            buf.position(freqOrderOff);
            for (int i = 0; i < n; i++) {
                buf.putInt(freqOrder[i]);
            }
        }
        putHeader(
                buf,
                DICT_MAGIC,
                total,
                n,
                orderCount,
                freqOrderCount,
                wordCharsOff,
                wordOffOff,
                normCharsOff,
                normOffOff,
                freqOff,
                wordOrderOff,
                freqOrderOff);
        Files.write(dst, buf.array());
    }

    private static boolean isJapaneseFamily(String code) {
        return "ja".equals(code) || "zh".equals(code) || "yue".equals(code);
    }

    private static void parseLatinLine(String line, List<Entry> entries) {
        int split = line.lastIndexOf(' ');
        if (split <= 0) {
            return;
        }
        String word = trim(line.substring(0, split));
        String countText = trim(line.substring(split + 1));
        if (word.length() == 0 || word.length() > 40 || countText.length() == 0) {
            return;
        }
        for (int i = 0; i < word.length(); ) {
            int cp = word.codePointAt(i);
            if (!Character.isLetter(cp) && cp != '\'' && cp != '\u2019' && cp != '-') {
                return;
            }
            i += Character.charCount(cp);
        }
        int score = parseInt(countText);
        if (score == Integer.MIN_VALUE) {
            return;
        }
        boolean ascii = true;
        for (int i = 0; i < word.length(); i++) {
            if (word.charAt(i) >= 128) {
                ascii = false;
                break;
            }
        }
        String norm;
        if (ascii) {
            StringBuilder sb = new StringBuilder(word.length());
            for (int i = 0; i < word.length(); i++) {
                sb.append(Character.toLowerCase(word.charAt(i)));
            }
            norm = sb.toString();
        } else {
            norm = normalize(word);
        }
        entries.add(new Entry(word, norm, score));
    }

    private static void parseJapaneseLine(String line, List<Entry> entries) {
        int tab1 = line.indexOf('\t');
        if (tab1 <= 0) {
            return;
        }
        int tab2 = line.indexOf('\t', tab1 + 1);
        if (tab2 <= tab1 + 1) {
            return;
        }
        String reading = trim(line.substring(0, tab1));
        String surface = trim(line.substring(tab1 + 1, tab2));
        String scoreText = trim(line.substring(tab2 + 1));
        if (reading.length() == 0
                || reading.length() > 40
                || surface.length() == 0
                || surface.length() > 24
                || scoreText.length() == 0) {
            return;
        }
        int score = parseInt(scoreText);
        if (score == Integer.MIN_VALUE) {
            return;
        }
        StringBuilder norm = new StringBuilder(reading.length());
        for (int i = 0; i < reading.length(); i++) {
            char c = reading.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') {
                c = (char) (c - 0x60);
            }
            norm.append(c);
        }
        entries.add(new Entry(surface, norm.toString(), score));
    }

    private static String trim(String value) {
        int start = 0;
        int end = value.length();
        while (start < end && value.charAt(start) <= ' ') {
            start++;
        }
        while (end > start && value.charAt(end - 1) <= ' ') {
            end--;
        }
        return value.substring(start, end);
    }

    private static int parseInt(String value) {
        if (value.length() == 0) {
            return Integer.MIN_VALUE;
        }
        int i = 0;
        boolean negative = false;
        char c = value.charAt(i);
        if (c == '-' || c == '+') {
            negative = c == '-';
            i++;
            if (i >= value.length()) {
                return Integer.MIN_VALUE;
            }
        }
        long out = 0;
        for (; i < value.length(); i++) {
            char digit = value.charAt(i);
            if (digit < '0' || digit > '9') {
                return Integer.MIN_VALUE;
            }
            out = out * 10 + (digit - '0');
            if (out > 2147483648L) {
                return Integer.MIN_VALUE;
            }
        }
        if (negative) {
            out = -out;
        }
        if (out > Integer.MAX_VALUE || out < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) out;
    }

    private static String normalize(String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                out.append(Character.toLowerCase(c));
            }
        }
        return out.toString();
    }

    // ---------------------------------------------------------------------
    // N-gram packing
    // ---------------------------------------------------------------------

    private static void packNgram(Path src, Path dst) throws IOException {
        List<Pair> bigrams = new ArrayList<Pair>();
        List<Pair> trigrams = new ArrayList<Pair>();
        List<String> lines = Files.readAllLines(src, StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line == null || line.length() == 0) {
                continue;
            }
            if (line.length() < 4 || line.charAt(1) != '\t') {
                continue;
            }
            char kind = line.charAt(0);
            if (kind != 'B' && kind != 'T') {
                continue;
            }
            int secondTab = line.indexOf('\t', 2);
            if (secondTab <= 2) {
                continue;
            }
            String key = line.substring(2, secondTab);
            String value = line.substring(secondTab + 1);
            if (key.length() == 0 || value.length() == 0) {
                continue;
            }
            Pair pair = new Pair(key, value);
            if (kind == 'B') {
                bigrams.add(pair);
            } else {
                trigrams.add(pair);
            }
        }
        Comparator<Pair> byKey =
                new Comparator<Pair>() {
                    @Override
                    public int compare(Pair a, Pair b) {
                        return a.key.compareTo(b.key);
                    }
                };
        Collections.sort(bigrams, byKey);
        Collections.sort(trigrams, byKey);

        int offset = HEADER_BYTES;
        int bKeysOff = offset;
        offset = align4(offset + totalChars(bigrams, true) * 2);
        int bKeyOffOff = offset;
        offset += (bigrams.size() + 1) * 4;
        int bDataOff = offset;
        offset = align4(offset + totalChars(bigrams, false) * 2);
        int bDataOffOff = offset;
        offset += (bigrams.size() + 1) * 4;
        int tKeysOff = offset;
        offset = align4(offset + totalChars(trigrams, true) * 2);
        int tKeyOffOff = offset;
        offset += (trigrams.size() + 1) * 4;
        int tDataOff = offset;
        offset = align4(offset + totalChars(trigrams, false) * 2);
        int tDataOffOff = offset;
        offset += (trigrams.size() + 1) * 4;
        int total = offset;

        ByteBuffer buf = ByteBuffer.allocate(total);
        buf.position(bKeysOff);
        int[] bKeyOff = new int[bigrams.size() + 1];
        int bKeyPos = 0;
        for (int i = 0; i < bigrams.size(); i++) {
            bKeyOff[i] = bKeyPos;
            String key = bigrams.get(i).key;
            for (int j = 0; j < key.length(); j++) {
                buf.putChar(key.charAt(j));
            }
            bKeyPos += key.length();
        }
        bKeyOff[bigrams.size()] = bKeyPos;
        buf.position(bKeyOffOff);
        for (int v : bKeyOff) buf.putInt(v);

        buf.position(bDataOff);
        int[] bDataOffsets = new int[bigrams.size() + 1];
        int bDataPos = 0;
        for (int i = 0; i < bigrams.size(); i++) {
            bDataOffsets[i] = bDataPos;
            String value = bigrams.get(i).value;
            for (int j = 0; j < value.length(); j++) {
                buf.putChar(value.charAt(j));
            }
            bDataPos += value.length();
        }
        bDataOffsets[bigrams.size()] = bDataPos;
        buf.position(bDataOffOff);
        for (int v : bDataOffsets) buf.putInt(v);

        buf.position(tKeysOff);
        int[] tKeyOffsets = new int[trigrams.size() + 1];
        int tKeyPos = 0;
        for (int i = 0; i < trigrams.size(); i++) {
            tKeyOffsets[i] = tKeyPos;
            String key = trigrams.get(i).key;
            for (int j = 0; j < key.length(); j++) {
                buf.putChar(key.charAt(j));
            }
            tKeyPos += key.length();
        }
        tKeyOffsets[trigrams.size()] = tKeyPos;
        buf.position(tKeyOffOff);
        for (int v : tKeyOffsets) buf.putInt(v);

        buf.position(tDataOff);
        int[] tDataOffsets = new int[trigrams.size() + 1];
        int tDataPos = 0;
        for (int i = 0; i < trigrams.size(); i++) {
            tDataOffsets[i] = tDataPos;
            String value = trigrams.get(i).value;
            for (int j = 0; j < value.length(); j++) {
                buf.putChar(value.charAt(j));
            }
            tDataPos += value.length();
        }
        tDataOffsets[trigrams.size()] = tDataPos;
        buf.position(tDataOffOff);
        for (int v : tDataOffsets) buf.putInt(v);

        buf.putInt(0, NGRAM_MAGIC);
        buf.putInt(4, VERSION);
        buf.putInt(8, total);
        buf.putInt(12, bigrams.size());
        buf.putInt(16, trigrams.size());
        buf.putInt(20, bKeysOff);
        buf.putInt(24, bKeyOffOff);
        buf.putInt(28, bDataOff);
        buf.putInt(32, bDataOffOff);
        buf.putInt(36, tKeysOff);
        buf.putInt(40, tKeyOffOff);
        buf.putInt(44, tDataOff);
        buf.putInt(48, tDataOffOff);
        buf.putInt(52, 0);
        buf.putInt(56, 0);
        buf.putInt(60, 0);
        Files.write(dst, buf.array());
    }

    private static int totalChars(List<Pair> pairs, boolean key) {
        int total = 0;
        for (int i = 0; i < pairs.size(); i++) {
            total += (key ? pairs.get(i).key : pairs.get(i).value).length();
        }
        return total;
    }

    private static int align4(int value) {
        return (value + 3) & ~3;
    }

    private static void putHeader(
            ByteBuffer buf,
            int magic,
            int total,
            int count,
            int orderCount,
            int freqOrderCount,
            int wordCharsOff,
            int wordOffOff,
            int normCharsOff,
            int normOffOff,
            int freqOff,
            int wordOrderOff,
            int freqOrderOff) {
        buf.putInt(0, magic);
        buf.putInt(4, VERSION);
        buf.putInt(8, total);
        buf.putInt(12, count);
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
    }
}
