package com.elgabo45.multikeyboard.input;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Incremental romaji-to-hiragana converter for the Japanese QWERTY layout.
 *
 * The syllable table is adapted from OpenWnn's JAJP/Romkan.java
 * (Copyright (C) 2008-2012 OMRON SOFTWARE Co., Ltd., Apache License 2.0).
 * Doubled consonants, the syllabic n and apostrophe handling are implemented
 * here so partial input can be displayed while typing.
 */
public final class JapaneseRomaji {

    /** Result of converting a raw romaji buffer. */
    public static final class Conversion {
        /** Kana plus any still-pending ASCII suffix (for display). */
        public final String display;
        /** Converted kana only (ignores a pending ASCII suffix). */
        public final String kana;
        /** Still-pending ASCII suffix (usually "n" or a consonant). */
        public final String pending;

        Conversion(String display, String kana, String pending) {
            this.display = display;
            this.kana = kana;
            this.pending = pending;
        }
    }

    private static final Map<String, String> TABLE = new HashMap<String, String>(512);

    static {
        table.put("la", "\u3041");
        table.put("xa", "\u3041");
        table.put("a", "\u3042");
        table.put("li", "\u3043");
        table.put("lyi", "\u3043");
        table.put("xi", "\u3043");
        table.put("xyi", "\u3043");
        table.put("i", "\u3044");
        table.put("yi", "\u3044");
        table.put("ye", "\u3044\u3047");
        table.put("lu", "\u3045");
        table.put("xu", "\u3045");
        table.put("u", "\u3046");
        table.put("whu", "\u3046");
        table.put("wu", "\u3046");
        table.put("wha", "\u3046\u3041");
        table.put("whi", "\u3046\u3043");
        table.put("wi", "\u3046\u3043");
        table.put("we", "\u3046\u3047");
        table.put("whe", "\u3046\u3047");
        table.put("who", "\u3046\u3049");
        table.put("le", "\u3047");
        table.put("lye", "\u3047");
        table.put("xe", "\u3047");
        table.put("xye", "\u3047");
        table.put("e", "\u3048");
        table.put("lo", "\u3049");
        table.put("xo", "\u3049");
        table.put("o", "\u304a");
        table.put("ca", "\u304b");
        table.put("ka", "\u304b");
        table.put("ga", "\u304c");
        table.put("ki", "\u304d");
        table.put("kyi", "\u304d\u3043");
        table.put("kye", "\u304d\u3047");
        table.put("kya", "\u304d\u3083");
        table.put("kyu", "\u304d\u3085");
        table.put("kyo", "\u304d\u3087");
        table.put("gi", "\u304e");
        table.put("gyi", "\u304e\u3043");
        table.put("gye", "\u304e\u3047");
        table.put("gya", "\u304e\u3083");
        table.put("gyu", "\u304e\u3085");
        table.put("gyo", "\u304e\u3087");
        table.put("cu", "\u304f");
        table.put("ku", "\u304f");
        table.put("qu", "\u304f");
        table.put("kwa", "\u304f\u3041");
        table.put("qa", "\u304f\u3041");
        table.put("qwa", "\u304f\u3041");
        table.put("qi", "\u304f\u3043");
        table.put("qwi", "\u304f\u3043");
        table.put("qyi", "\u304f\u3043");
        table.put("qwu", "\u304f\u3045");
        table.put("qe", "\u304f\u3047");
        table.put("qwe", "\u304f\u3047");
        table.put("qye", "\u304f\u3047");
        table.put("qo", "\u304f\u3049");
        table.put("qwo", "\u304f\u3049");
        table.put("qya", "\u304f\u3083");
        table.put("qyu", "\u304f\u3085");
        table.put("qyo", "\u304f\u3087");
        table.put("gu", "\u3050");
        table.put("gwa", "\u3050\u3041");
        table.put("gwi", "\u3050\u3043");
        table.put("gwu", "\u3050\u3045");
        table.put("gwe", "\u3050\u3047");
        table.put("gwo", "\u3050\u3049");
        table.put("ke", "\u3051");
        table.put("ge", "\u3052");
        table.put("co", "\u3053");
        table.put("ko", "\u3053");
        table.put("go", "\u3054");
        table.put("sa", "\u3055");
        table.put("za", "\u3056");
        table.put("ci", "\u3057");
        table.put("shi", "\u3057");
        table.put("si", "\u3057");
        table.put("syi", "\u3057\u3043");
        table.put("she", "\u3057\u3047");
        table.put("sye", "\u3057\u3047");
        table.put("sha", "\u3057\u3083");
        table.put("sya", "\u3057\u3083");
        table.put("shu", "\u3057\u3085");
        table.put("syu", "\u3057\u3085");
        table.put("sho", "\u3057\u3087");
        table.put("syo", "\u3057\u3087");
        table.put("ji", "\u3058");
        table.put("zi", "\u3058");
        table.put("jyi", "\u3058\u3043");
        table.put("zyi", "\u3058\u3043");
        table.put("je", "\u3058\u3047");
        table.put("jye", "\u3058\u3047");
        table.put("zye", "\u3058\u3047");
        table.put("ja", "\u3058\u3083");
        table.put("jya", "\u3058\u3083");
        table.put("zya", "\u3058\u3083");
        table.put("ju", "\u3058\u3085");
        table.put("jyu", "\u3058\u3085");
        table.put("zyu", "\u3058\u3085");
        table.put("jo", "\u3058\u3087");
        table.put("jyo", "\u3058\u3087");
        table.put("zyo", "\u3058\u3087");
        table.put("su", "\u3059");
        table.put("swa", "\u3059\u3041");
        table.put("swi", "\u3059\u3043");
        table.put("swu", "\u3059\u3045");
        table.put("swe", "\u3059\u3047");
        table.put("swo", "\u3059\u3049");
        table.put("zu", "\u305a");
        table.put("ce", "\u305b");
        table.put("se", "\u305b");
        table.put("ze", "\u305c");
        table.put("so", "\u305d");
        table.put("zo", "\u305e");
        table.put("ta", "\u305f");
        table.put("da", "\u3060");
        table.put("chi", "\u3061");
        table.put("ti", "\u3061");
        table.put("cyi", "\u3061\u3043");
        table.put("tyi", "\u3061\u3043");
        table.put("che", "\u3061\u3047");
        table.put("cye", "\u3061\u3047");
        table.put("tye", "\u3061\u3047");
        table.put("cha", "\u3061\u3083");
        table.put("cya", "\u3061\u3083");
        table.put("tya", "\u3061\u3083");
        table.put("chu", "\u3061\u3085");
        table.put("cyu", "\u3061\u3085");
        table.put("tyu", "\u3061\u3085");
        table.put("cho", "\u3061\u3087");
        table.put("cyo", "\u3061\u3087");
        table.put("tyo", "\u3061\u3087");
        table.put("di", "\u3062");
        table.put("dyi", "\u3062\u3043");
        table.put("dye", "\u3062\u3047");
        table.put("dya", "\u3062\u3083");
        table.put("dyu", "\u3062\u3085");
        table.put("dyo", "\u3062\u3087");
        table.put("ltsu", "\u3063");
        table.put("ltu", "\u3063");
        table.put("xtu", "\u3063");
        table.put("tsu", "\u3064");
        table.put("tu", "\u3064");
        table.put("tsa", "\u3064\u3041");
        table.put("tsi", "\u3064\u3043");
        table.put("tse", "\u3064\u3047");
        table.put("tso", "\u3064\u3049");
        table.put("du", "\u3065");
        table.put("te", "\u3066");
        table.put("thi", "\u3066\u3043");
        table.put("the", "\u3066\u3047");
        table.put("tha", "\u3066\u3083");
        table.put("thu", "\u3066\u3085");
        table.put("tho", "\u3066\u3087");
        table.put("de", "\u3067");
        table.put("dhi", "\u3067\u3043");
        table.put("dhe", "\u3067\u3047");
        table.put("dha", "\u3067\u3083");
        table.put("dhu", "\u3067\u3085");
        table.put("dho", "\u3067\u3087");
        table.put("to", "\u3068");
        table.put("twa", "\u3068\u3041");
        table.put("twi", "\u3068\u3043");
        table.put("twu", "\u3068\u3045");
        table.put("twe", "\u3068\u3047");
        table.put("two", "\u3068\u3049");
        table.put("do", "\u3069");
        table.put("dwa", "\u3069\u3041");
        table.put("dwi", "\u3069\u3043");
        table.put("dwu", "\u3069\u3045");
        table.put("dwe", "\u3069\u3047");
        table.put("dwo", "\u3069\u3049");
        table.put("na", "\u306a");
        table.put("ni", "\u306b");
        table.put("nyi", "\u306b\u3043");
        table.put("nye", "\u306b\u3047");
        table.put("nya", "\u306b\u3083");
        table.put("nyu", "\u306b\u3085");
        table.put("nyo", "\u306b\u3087");
        table.put("nu", "\u306c");
        table.put("ne", "\u306d");
        table.put("no", "\u306e");
        table.put("ha", "\u306f");
        table.put("ba", "\u3070");
        table.put("pa", "\u3071");
        table.put("hi", "\u3072");
        table.put("hyi", "\u3072\u3043");
        table.put("hye", "\u3072\u3047");
        table.put("hya", "\u3072\u3083");
        table.put("hyu", "\u3072\u3085");
        table.put("hyo", "\u3072\u3087");
        table.put("bi", "\u3073");
        table.put("byi", "\u3073\u3043");
        table.put("bye", "\u3073\u3047");
        table.put("bya", "\u3073\u3083");
        table.put("byu", "\u3073\u3085");
        table.put("byo", "\u3073\u3087");
        table.put("pi", "\u3074");
        table.put("pyi", "\u3074\u3043");
        table.put("pye", "\u3074\u3047");
        table.put("pya", "\u3074\u3083");
        table.put("pyu", "\u3074\u3085");
        table.put("pyo", "\u3074\u3087");
        table.put("fu", "\u3075");
        table.put("hu", "\u3075");
        table.put("fa", "\u3075\u3041");
        table.put("fwa", "\u3075\u3041");
        table.put("fi", "\u3075\u3043");
        table.put("fwi", "\u3075\u3043");
        table.put("fyi", "\u3075\u3043");
        table.put("fwu", "\u3075\u3045");
        table.put("fe", "\u3075\u3047");
        table.put("fwe", "\u3075\u3047");
        table.put("fye", "\u3075\u3047");
        table.put("fo", "\u3075\u3049");
        table.put("fwo", "\u3075\u3049");
        table.put("fya", "\u3075\u3083");
        table.put("fyu", "\u3075\u3085");
        table.put("fyo", "\u3075\u3087");
        table.put("bu", "\u3076");
        table.put("pu", "\u3077");
        table.put("he", "\u3078");
        table.put("be", "\u3079");
        table.put("pe", "\u307a");
        table.put("ho", "\u307b");
        table.put("bo", "\u307c");
        table.put("po", "\u307d");
        table.put("ma", "\u307e");
        table.put("mi", "\u307f");
        table.put("myi", "\u307f\u3043");
        table.put("mye", "\u307f\u3047");
        table.put("mya", "\u307f\u3083");
        table.put("myu", "\u307f\u3085");
        table.put("myo", "\u307f\u3087");
        table.put("mu", "\u3080");
        table.put("me", "\u3081");
        table.put("mo", "\u3082");
        table.put("lya", "\u3083");
        table.put("xya", "\u3083");
        table.put("ya", "\u3084");
        table.put("lyu", "\u3085");
        table.put("xyu", "\u3085");
        table.put("yu", "\u3086");
        table.put("lyo", "\u3087");
        table.put("xyo", "\u3087");
        table.put("yo", "\u3088");
        table.put("ra", "\u3089");
        table.put("ri", "\u308a");
        table.put("ryi", "\u308a\u3043");
        table.put("rye", "\u308a\u3047");
        table.put("rya", "\u308a\u3083");
        table.put("ryu", "\u308a\u3085");
        table.put("ryo", "\u308a\u3087");
        table.put("ru", "\u308b");
        table.put("re", "\u308c");
        table.put("ro", "\u308d");
        table.put("lwa", "\u308e");
        table.put("xwa", "\u308e");
        table.put("wa", "\u308f");
        table.put("wo", "\u3092");
        table.put("nn", "\u3093");
        table.put("xn", "\u3093");
        table.put("vu", "\u30f4");
        table.put("va", "\u30f4\u3041");
        table.put("vi", "\u30f4\u3043");
        table.put("vyi", "\u30f4\u3043");
        table.put("ve", "\u30f4\u3047");
        table.put("vye", "\u30f4\u3047");
        table.put("vo", "\u30f4\u3049");
        table.put("vya", "\u30f4\u3083");
        table.put("vyu", "\u30f4\u3085");
        table.put("vyo", "\u30f4\u3087");
        table.put("-", "\u30fc");
        table.put(".", "\u3002");
        table.put(",", "\u3001");
        table.put("?", "\uff1f");
        table.put("/", "\u30fb");
        table.put("@", "\uff20");
        table.put("#", "\uff03");
        table.put("%", "\uff05");
        table.put("&", "\uff06");
        table.put("*", "\uff0a");
        table.put("+", "\uff0b");
        table.put("=", "\uff1d");
        table.put("(", "\uff08");
        table.put(")", "\uff09");
        table.put("~", "\uff5e");
        table.put("\u0022", "\uff02");
        table.put("'", "\uff07");
        table.put(":", "\uff1a");
        table.put(";", "\uff1b");
        table.put("!", "\uff01");
        table.put("^", "\uff3e");
        table.put("\u00a5", "\uffe5");
        table.put("$", "\uff04");
        table.put("[", "\u300c");
        table.put("]", "\u300d");
        table.put("_", "\uff3f");
        table.put("{", "\uff5b");
        table.put("}", "\uff5d");
        table.put("`", "\uff40");
        table.put("<", "\uff1c");
        table.put(">", "\uff1e");
        table.put("\u005c", "\uff3c");
        table.put("|", "\uff5c");
        table.put("1", "\uff11");
        table.put("2", "\uff12");
        table.put("3", "\uff13");
        table.put("4", "\uff14");
        table.put("5", "\uff15");
        table.put("6", "\uff16");
        table.put("7", "\uff17");
        table.put("8", "\uff18");
        table.put("9", "\uff19");
        table.put("0", "\uff10");
    }

    private JapaneseRomaji() {
    }

    public static boolean isRomajiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    public static Conversion convert(String raw) {
        if (raw == null || raw.length() == 0) {
            return new Conversion("", "", "");
        }
        StringBuilder kana = new StringBuilder();
        StringBuilder pending = new StringBuilder();
        int length = raw.length();
        int i = 0;
        while (i < length) {
            char rawChar = raw.charAt(i);
            char c = Character.toLowerCase(rawChar);
            if (c == 'n') {
                if (i + 1 < length) {
                    char next = Character.toLowerCase(raw.charAt(i + 1));
                    if (next == '\'') {
                        kana.append('\u3093');
                        i += 2;
                        continue;
                    }
                    if (next == 'n') {
                        // First n becomes the syllabic n; the second n belongs to
                        // the following syllable (konnichiwa -> ko-n-ni-chi-wa).
                        kana.append('\u3093');
                        i += 1;
                        continue;
                    }
                    if (!isVowel(next) && next != 'y') {
                        kana.append('\u3093');
                        i += 1;
                        continue;
                    }
                    // Followed by a vowel or y: let the table match na/ni/nya...
                } else {
                    pending.append(rawChar);
                    i += 1;
                    continue;
                }
            } else if (c == 't' && i + 2 < length
                    && raw.charAt(i + 1) == 'c' && raw.charAt(i + 2) == 'h') {
                // matcha -> ma + small tsu + cha
                kana.append('\u3063');
                i += 1;
                continue;
            } else if (isConsonant(c) && i + 1 < length
                    && Character.toLowerCase(raw.charAt(i + 1)) == c) {
                kana.append('\u3063');
                i += 1;
                continue;
            }

            boolean matched = false;
            int maxLength = Math.min(4, length - i);
            for (int len = maxLength; len >= 1; len--) {
                String key = raw.substring(i, i + len).toLowerCase(Locale.US);
                String value = TABLE.get(key);
                if (value != null) {
                    kana.append(value);
                    i += len;
                    matched = true;
                    break;
                }
            }
            if (matched) {
                continue;
            }
            if (isRomajiLetter(rawChar) || rawChar == '\'') {
                pending.append(rawChar);
            } else {
                pending.append(rawChar);
            }
            i += 1;
        }
        String kanaText = kana.toString();
        String pendingText = pending.toString();
        return new Conversion(kanaText + pendingText, kanaText, pendingText);
    }

    /** Finalizes a raw romaji buffer for committing; a trailing n becomes ん. */
    public static String finalizeKana(String raw) {
        if (raw == null || raw.length() == 0) {
            return "";
        }
        Conversion conversion = convert(raw);
        String kana = conversion.kana;
        if (conversion.pending.length() > 0) {
            if (conversion.pending.equals("n") || conversion.pending.equals("N")) {
                if (!(kana.endsWith("\u3093") && raw.endsWith("nn"))) {
                    kana = kana + "\u3093";
                }
            } else if (conversion.pending.endsWith("n")) {
                kana = kana + "\u3093";
            } else {
                kana = kana + conversion.pending;
            }
        }
        return kana;
    }

    /** Converts hiragana to katakana (used for the katakana suggestion). */
    public static String toKatakana(String hiragana) {
        if (hiragana == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(hiragana.length());
        for (int i = 0; i < hiragana.length(); i++) {
            char c = hiragana.charAt(i);
            if (c >= '\u3041' && c <= '\u3096') {
                result.append((char) (c + 0x60));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    private static boolean isVowel(char c) {
        return c == 'a' || c == 'i' || c == 'u' || c == 'e' || c == 'o';
    }

    private static boolean isConsonant(char c) {
        return c >= 'a' && c <= 'z' && !isVowel(c) && c != 'n';
    }
}
