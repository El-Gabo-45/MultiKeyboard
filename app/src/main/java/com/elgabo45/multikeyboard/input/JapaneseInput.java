package com.elgabo45.multikeyboard.input;

import com.elgabo45.multikeyboard.util.Prefs;
import java.util.HashMap;
import java.util.Map;

/**
 * Japanese 12-key tables and kana helpers adapted from OpenWnn's DefaultSoftKeyboardJAJP (Copyright
 * (C) 2008-2012 OMRON SOFTWARE Co., Ltd., Apache License 2.0).
 */
public final class JapaneseInput {

    /** OpenWnn JP_FULL_HIRAGANA_CYCLE_TABLE, one row per 12-key key. */
    public static final String[][] HIRAGANA_CYCLE =
            new String[][] {
                {"あ", "い", "う", "え", "お", "ぁ", "ぃ", "ぅ", "ぇ", "ぉ"},
                {"か", "き", "く", "け", "こ"},
                {"さ", "し", "す", "せ", "そ"},
                {"た", "ち", "つ", "て", "と", "っ"},
                {"な", "に", "ぬ", "ね", "の"},
                {"は", "ひ", "ふ", "へ", "ほ"},
                {"ま", "み", "む", "め", "も"},
                {"や", "ゆ", "よ", "ゃ", "ゅ", "ょ"},
                {"ら", "り", "る", "れ", "ろ"},
                {"わ", "を", "ん", "ゎ", "ゐ", "ゑ", "ー"},
                {"、", "。", "？", "！", "・", "　"}
            };

    /** Key labels shown in the 12-key layout, matching HIRAGANA_CYCLE. */
    public static final String[] TWELVE_KEY_LABELS =
            new String[] {
                "あ", "か", "さ", "た", "な",
                "は", "ま", "や", "ら", "わ"
            };

    /**
     * Gboard-style 12-key flick table: [center, left, up, right, down]. Arranged as three kana
     * columns (あかさ / たなは / まやら) with わ in the bottom row, matching Gboard's Japanese 12-key layout.
     */
    public static final String[][] FLICK_KEYS =
            new String[][] {
                {"あ", "い", "う", "え", "お"},
                {"か", "き", "く", "け", "こ"},
                {"さ", "し", "す", "せ", "そ"},
                {"た", "ち", "つ", "て", "と"},
                {"な", "に", "ぬ", "ね", "の"},
                {"は", "ひ", "ふ", "へ", "ほ"},
                {"ま", "み", "む", "め", "も"},
                {"や", "ゃ", "ゆ", "ゅ", "よ"},
                {"ら", "り", "る", "れ", "ろ"},
                {"わ", "を", "ん", "ー", "〜"}
            };

    private static final Map<Character, Character> VOICED = new HashMap<Character, Character>();
    private static final Map<Character, Character> HANDAKUTEN = new HashMap<Character, Character>();
    private static final Map<Character, Character> UNDAKU = new HashMap<Character, Character>();
    private static final Map<Character, Character> SMALL = new HashMap<Character, Character>();
    private static final Map<Character, String> HALF_WIDTH_KATAKANA =
            new HashMap<Character, String>();

    static {
        pair(VOICED, "かきくけこ", "がぎぐげご");
        pair(VOICED, "さしすせそ", "ざじずぜぞ");
        pair(VOICED, "たちつてと", "だぢづでど");
        pair(VOICED, "はひふへほ", "ばびぶべぼ");
        VOICED.put('う', 'ゔ');

        pair(HANDAKUTEN, "はひふへほ", "ぱぴぷぺぽ");
        pair(HANDAKUTEN, "ばびぶべぼ", "ぱぴぷぺぽ");

        // Reverse tables for cycling が→か, ば→ぱ and ぱ→は.
        pair(UNDAKU, "がぎぐげござじずぜぞだぢづでどばびぶべぼ", "かきくけこさしすせそたちつてとはひふへほ");
        UNDAKU.put('ゔ', 'う');
        pair(UNDAKU, "ぱぴぷぺぽ", "はひふへほ");

        pair(SMALL, "あいうえお", "ぁぃぅぇぉ");
        pair(SMALL, "やゆよ", "ゃゅょ");
        SMALL.put('つ', 'っ');
        mapBack(SMALL, "あいうえお", "ぁぃぅぇぉ");
        mapBack(SMALL, "やゆよ", "ゃゅょ");
        SMALL.put('っ', 'つ');

        // Adapted from OpenWnn KanaConverter.mHalfKatakanaMap.
        String gojuonHira = "あいうえおかきくけこさしすせそたちつてとなにぬねの" + "はひふへほまみむめもやゆよらりるれろわをん";
        String gojuonKata = "アイウエオカキクケコサシスセソタチツテトナニヌネノ" + "ハヒフヘホマミムメモヤユヨラリルレロワヲン";
        String[] half = {
            "ｱ", "ｲ", "ｳ", "ｴ", "ｵ", "ｶ", "ｷ", "ｸ", "ｹ", "ｺ",
            "ｻ", "ｼ", "ｽ", "ｾ", "ｿ", "ﾀ", "ﾁ", "ﾂ", "ﾃ", "ﾄ",
            "ﾅ", "ﾆ", "ﾇ", "ﾈ", "ﾉ", "ﾊ", "ﾋ", "ﾌ", "ﾍ", "ﾎ",
            "ﾏ", "ﾐ", "ﾑ", "ﾒ", "ﾓ", "ﾔ", "ﾕ", "ﾖ", "ﾗ", "ﾘ",
            "ﾙ", "ﾚ", "ﾛ", "ﾜ", "ｦ", "ﾝ"
        };
        for (int i = 0; i < gojuonHira.length(); i++) {
            HALF_WIDTH_KATAKANA.put(gojuonHira.charAt(i), half[i]);
            HALF_WIDTH_KATAKANA.put(gojuonKata.charAt(i), half[i]);
        }
        String[] voicedHira = {
            "が", "ぎ", "ぐ", "げ", "ご", "ざ", "じ", "ず", "ぜ", "ぞ", "だ", "ぢ", "づ", "で", "ど", "ば", "び",
            "ぶ", "べ", "ぼ"
        };
        String[] voicedHalf = {
            "ｶﾞ", "ｷﾞ", "ｸﾞ", "ｹﾞ", "ｺﾞ", "ｻﾞ", "ｼﾞ", "ｽﾞ", "ｾﾞ", "ｿﾞ", "ﾀﾞ", "ﾁﾞ", "ﾂﾞ", "ﾃﾞ",
            "ﾄﾞ", "ﾊﾞ", "ﾋﾞ", "ﾌﾞ", "ﾍﾞ", "ﾎﾞ"
        };
        for (int i = 0; i < voicedHira.length; i++) {
            HALF_WIDTH_KATAKANA.put(voicedHira[i].charAt(0), voicedHalf[i]);
            HALF_WIDTH_KATAKANA.put((char) (voicedHira[i].charAt(0) + 0x60), voicedHalf[i]);
        }
        String[] handHira = {"ぱ", "ぴ", "ぷ", "ぺ", "ぽ"};
        String[] handHalf = {"ﾊﾟ", "ﾋﾟ", "ﾌﾟ", "ﾍﾟ", "ﾎﾟ"};
        for (int i = 0; i < handHira.length; i++) {
            HALF_WIDTH_KATAKANA.put(handHira[i].charAt(0), handHalf[i]);
            HALF_WIDTH_KATAKANA.put((char) (handHira[i].charAt(0) + 0x60), handHalf[i]);
        }
        smallHalfPairs();
    }

    private JapaneseInput() {}

    private static void smallHalfPairs() {
        HALF_WIDTH_KATAKANA.put('ぁ', "ｧ");
        HALF_WIDTH_KATAKANA.put('ぃ', "ｨ");
        HALF_WIDTH_KATAKANA.put('ぅ', "ｩ");
        HALF_WIDTH_KATAKANA.put('ぇ', "ｪ");
        HALF_WIDTH_KATAKANA.put('ぉ', "ｫ");
        HALF_WIDTH_KATAKANA.put('ゃ', "ｬ");
        HALF_WIDTH_KATAKANA.put('ゅ', "ｭ");
        HALF_WIDTH_KATAKANA.put('ょ', "ｮ");
        HALF_WIDTH_KATAKANA.put('っ', "ｯ");
        HALF_WIDTH_KATAKANA.put('ー', "ｰ");
        HALF_WIDTH_KATAKANA.put('ゔ', "ｳﾞ");
    }

    private static void pair(Map<Character, Character> map, String from, String to) {
        for (int i = 0; i < from.length(); i++) {
            map.put(from.charAt(i), to.charAt(i));
        }
    }

    private static void mapBack(Map<Character, Character> map, String large, String small) {
        for (int i = 0; i < large.length(); i++) {
            map.put(small.charAt(i), large.charAt(i));
        }
    }

    /** Returns the OpenWnn multi-tap cycle row containing the character. */
    public static String[] findCycleRow(char c) {
        for (String[] row : HIRAGANA_CYCLE) {
            for (String value : row) {
                if (value.charAt(0) == c) {
                    return row;
                }
            }
        }
        return null;
    }

    /**
     * Cycles the last character through dakuten/handakuten states like Gboard's 濁点 key: か→が→か,
     * は→ば→ぱ→は, う→ゔ→う.
     */
    public static String cycleDakuten(String text) {
        if (text == null || text.length() == 0) {
            return text;
        }
        int last = text.length() - 1;
        char c = text.charAt(last);
        Character replacement;
        // つ cycles through small tsu and voiced tsu: つ → っ → づ → つ
        // (katakana equivalents follow the same cycle).
        if (c == '\u3064') {
            replacement = '\u3063';
        } else if (c == '\u3063') {
            replacement = '\u3065';
        } else if (c == '\u3065') {
            replacement = '\u3064';
        } else if (c == '\u30c4') {
            replacement = '\u30c3';
        } else if (c == '\u30c3') {
            replacement = '\u30c5';
        } else if (c == '\u30c5') {
            replacement = '\u30c4';
        } else {
            replacement = SMALL.get(c);
        }
        if (replacement == null) {
            replacement = VOICED.get(c);
        }
        if (replacement == null) {
            replacement = HANDAKUTEN.get(c);
        }
        if (replacement == null) {
            replacement = UNDAKU.get(c);
        }
        if (replacement == null) {
            return text;
        }
        return text.substring(0, last) + replacement;
    }

    public static String applyDakuten(String text) {
        return cycleDakuten(text);
    }

    public static String applySmallKana(String text) {
        if (text == null || text.length() == 0) {
            return text;
        }
        int last = text.length() - 1;
        char c = text.charAt(last);
        Character replacement = SMALL.get(c);
        if (replacement == null) {
            return text;
        }
        return text.substring(0, last) + replacement;
    }

    public static String toHalfWidthKatakana(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String mapped = HALF_WIDTH_KATAKANA.get(c);
            if (mapped == null && c >= '\u30A1' && c <= '\u30F6') {
                mapped = HALF_WIDTH_KATAKANA.get((char) (c - 0x60));
            }
            if (mapped != null) {
                out.append(mapped);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Converts hiragana to katakana while leaving other characters untouched. */
    public static String toKatakana(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u3041' && c <= '\u3096') {
                out.append((char) (c + 0x60));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Applies the user's kana display mode to internally stored hiragana. */
    public static String formatKana(String hiragana, String kanaMode) {
        if (hiragana == null) {
            return "";
        }
        if (Prefs.JP_KANA_KATAKANA.equals(kanaMode)) {
            return toKatakana(hiragana);
        }
        if (Prefs.JP_KANA_HALFWIDTH.equals(kanaMode)) {
            return toHalfWidthKatakana(toKatakana(hiragana));
        }
        return hiragana;
    }

    public static boolean containsKana(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u3041' && c <= '\u3096')
                    || (c >= '\u30A1' && c <= '\u30FA')
                    || c == '\u30FC') {
                return true;
            }
        }
        return false;
    }

    public static boolean isJapanesePunctuation(String text) {
        return "、。？！・　，．".contains(text);
    }
}
