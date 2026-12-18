package com.elgabo45.multikeyboard.input;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Incremental romaji-to-hiragana converter for the Japanese QWERTY layout.
 *
 * <p>The syllable table is adapted from OpenWnn's JAJP/Romkan.java (Copyright (C) 2008-2012 OMRON
 * SOFTWARE Co., Ltd., Apache License 2.0). Doubled consonants, the syllabic n and apostrophe
 * handling are implemented here so partial input can be displayed while typing.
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
        TABLE.put("la", "\u3041");
        TABLE.put("xa", "\u3041");
        TABLE.put("a", "\u3042");
        TABLE.put("li", "\u3043");
        TABLE.put("lyi", "\u3043");
        TABLE.put("xi", "\u3043");
        TABLE.put("xyi", "\u3043");
        TABLE.put("i", "\u3044");
        TABLE.put("yi", "\u3044");
        TABLE.put("ye", "\u3044\u3047");
        TABLE.put("lu", "\u3045");
        TABLE.put("xu", "\u3045");
        TABLE.put("u", "\u3046");
        TABLE.put("whu", "\u3046");
        TABLE.put("wu", "\u3046");
        TABLE.put("wha", "\u3046\u3041");
        TABLE.put("whi", "\u3046\u3043");
        TABLE.put("wi", "\u3046\u3043");
        TABLE.put("we", "\u3046\u3047");
        TABLE.put("whe", "\u3046\u3047");
        TABLE.put("who", "\u3046\u3049");
        TABLE.put("le", "\u3047");
        TABLE.put("lye", "\u3047");
        TABLE.put("xe", "\u3047");
        TABLE.put("xye", "\u3047");
        TABLE.put("e", "\u3048");
        TABLE.put("lo", "\u3049");
        TABLE.put("xo", "\u3049");
        TABLE.put("o", "\u304a");
        TABLE.put("ca", "\u304b");
        TABLE.put("ka", "\u304b");
        TABLE.put("ga", "\u304c");
        TABLE.put("ki", "\u304d");
        TABLE.put("kyi", "\u304d\u3043");
        TABLE.put("kye", "\u304d\u3047");
        TABLE.put("kya", "\u304d\u3083");
        TABLE.put("kyu", "\u304d\u3085");
        TABLE.put("kyo", "\u304d\u3087");
        TABLE.put("gi", "\u304e");
        TABLE.put("gyi", "\u304e\u3043");
        TABLE.put("gye", "\u304e\u3047");
        TABLE.put("gya", "\u304e\u3083");
        TABLE.put("gyu", "\u304e\u3085");
        TABLE.put("gyo", "\u304e\u3087");
        TABLE.put("cu", "\u304f");
        TABLE.put("ku", "\u304f");
        TABLE.put("qu", "\u304f");
        TABLE.put("kwa", "\u304f\u3041");
        TABLE.put("qa", "\u304f\u3041");
        TABLE.put("qwa", "\u304f\u3041");
        TABLE.put("qi", "\u304f\u3043");
        TABLE.put("qwi", "\u304f\u3043");
        TABLE.put("qyi", "\u304f\u3043");
        TABLE.put("qwu", "\u304f\u3045");
        TABLE.put("qe", "\u304f\u3047");
        TABLE.put("qwe", "\u304f\u3047");
        TABLE.put("qye", "\u304f\u3047");
        TABLE.put("qo", "\u304f\u3049");
        TABLE.put("qwo", "\u304f\u3049");
        TABLE.put("qya", "\u304f\u3083");
        TABLE.put("qyu", "\u304f\u3085");
        TABLE.put("qyo", "\u304f\u3087");
        TABLE.put("gu", "\u3050");
        TABLE.put("gwa", "\u3050\u3041");
        TABLE.put("gwi", "\u3050\u3043");
        TABLE.put("gwu", "\u3050\u3045");
        TABLE.put("gwe", "\u3050\u3047");
        TABLE.put("gwo", "\u3050\u3049");
        TABLE.put("ke", "\u3051");
        TABLE.put("ge", "\u3052");
        TABLE.put("co", "\u3053");
        TABLE.put("ko", "\u3053");
        TABLE.put("go", "\u3054");
        TABLE.put("sa", "\u3055");
        TABLE.put("za", "\u3056");
        TABLE.put("ci", "\u3057");
        TABLE.put("shi", "\u3057");
        TABLE.put("si", "\u3057");
        TABLE.put("syi", "\u3057\u3043");
        TABLE.put("she", "\u3057\u3047");
        TABLE.put("sye", "\u3057\u3047");
        TABLE.put("sha", "\u3057\u3083");
        TABLE.put("sya", "\u3057\u3083");
        TABLE.put("shu", "\u3057\u3085");
        TABLE.put("syu", "\u3057\u3085");
        TABLE.put("sho", "\u3057\u3087");
        TABLE.put("syo", "\u3057\u3087");
        TABLE.put("ji", "\u3058");
        TABLE.put("zi", "\u3058");
        TABLE.put("jyi", "\u3058\u3043");
        TABLE.put("zyi", "\u3058\u3043");
        TABLE.put("je", "\u3058\u3047");
        TABLE.put("jye", "\u3058\u3047");
        TABLE.put("zye", "\u3058\u3047");
        TABLE.put("ja", "\u3058\u3083");
        TABLE.put("jya", "\u3058\u3083");
        TABLE.put("zya", "\u3058\u3083");
        TABLE.put("ju", "\u3058\u3085");
        TABLE.put("jyu", "\u3058\u3085");
        TABLE.put("zyu", "\u3058\u3085");
        TABLE.put("jo", "\u3058\u3087");
        TABLE.put("jyo", "\u3058\u3087");
        TABLE.put("zyo", "\u3058\u3087");
        TABLE.put("su", "\u3059");
        TABLE.put("swa", "\u3059\u3041");
        TABLE.put("swi", "\u3059\u3043");
        TABLE.put("swu", "\u3059\u3045");
        TABLE.put("swe", "\u3059\u3047");
        TABLE.put("swo", "\u3059\u3049");
        TABLE.put("zu", "\u305a");
        TABLE.put("ce", "\u305b");
        TABLE.put("se", "\u305b");
        TABLE.put("ze", "\u305c");
        TABLE.put("so", "\u305d");
        TABLE.put("zo", "\u305e");
        TABLE.put("ta", "\u305f");
        TABLE.put("da", "\u3060");
        TABLE.put("chi", "\u3061");
        TABLE.put("ti", "\u3061");
        TABLE.put("cyi", "\u3061\u3043");
        TABLE.put("tyi", "\u3061\u3043");
        TABLE.put("che", "\u3061\u3047");
        TABLE.put("cye", "\u3061\u3047");
        TABLE.put("tye", "\u3061\u3047");
        TABLE.put("cha", "\u3061\u3083");
        TABLE.put("cya", "\u3061\u3083");
        TABLE.put("tya", "\u3061\u3083");
        TABLE.put("chu", "\u3061\u3085");
        TABLE.put("cyu", "\u3061\u3085");
        TABLE.put("tyu", "\u3061\u3085");
        TABLE.put("cho", "\u3061\u3087");
        TABLE.put("cyo", "\u3061\u3087");
        TABLE.put("tyo", "\u3061\u3087");
        TABLE.put("di", "\u3062");
        TABLE.put("dyi", "\u3062\u3043");
        TABLE.put("dye", "\u3062\u3047");
        TABLE.put("dya", "\u3062\u3083");
        TABLE.put("dyu", "\u3062\u3085");
        TABLE.put("dyo", "\u3062\u3087");
        TABLE.put("ltsu", "\u3063");
        TABLE.put("ltu", "\u3063");
        TABLE.put("xtu", "\u3063");
        TABLE.put("tsu", "\u3064");
        TABLE.put("tu", "\u3064");
        TABLE.put("tsa", "\u3064\u3041");
        TABLE.put("tsi", "\u3064\u3043");
        TABLE.put("tse", "\u3064\u3047");
        TABLE.put("tso", "\u3064\u3049");
        TABLE.put("du", "\u3065");
        TABLE.put("te", "\u3066");
        TABLE.put("thi", "\u3066\u3043");
        TABLE.put("the", "\u3066\u3047");
        TABLE.put("tha", "\u3066\u3083");
        TABLE.put("thu", "\u3066\u3085");
        TABLE.put("tho", "\u3066\u3087");
        TABLE.put("de", "\u3067");
        TABLE.put("dhi", "\u3067\u3043");
        TABLE.put("dhe", "\u3067\u3047");
        TABLE.put("dha", "\u3067\u3083");
        TABLE.put("dhu", "\u3067\u3085");
        TABLE.put("dho", "\u3067\u3087");
        TABLE.put("to", "\u3068");
        TABLE.put("twa", "\u3068\u3041");
        TABLE.put("twi", "\u3068\u3043");
        TABLE.put("twu", "\u3068\u3045");
        TABLE.put("twe", "\u3068\u3047");
        TABLE.put("two", "\u3068\u3049");
        TABLE.put("do", "\u3069");
        TABLE.put("dwa", "\u3069\u3041");
        TABLE.put("dwi", "\u3069\u3043");
        TABLE.put("dwu", "\u3069\u3045");
        TABLE.put("dwe", "\u3069\u3047");
        TABLE.put("dwo", "\u3069\u3049");
        TABLE.put("na", "\u306a");
        TABLE.put("ni", "\u306b");
        TABLE.put("nyi", "\u306b\u3043");
        TABLE.put("nye", "\u306b\u3047");
        TABLE.put("nya", "\u306b\u3083");
        TABLE.put("nyu", "\u306b\u3085");
        TABLE.put("nyo", "\u306b\u3087");
        TABLE.put("nu", "\u306c");
        TABLE.put("ne", "\u306d");
        TABLE.put("no", "\u306e");
        TABLE.put("ha", "\u306f");
        TABLE.put("ba", "\u3070");
        TABLE.put("pa", "\u3071");
        TABLE.put("hi", "\u3072");
        TABLE.put("hyi", "\u3072\u3043");
        TABLE.put("hye", "\u3072\u3047");
        TABLE.put("hya", "\u3072\u3083");
        TABLE.put("hyu", "\u3072\u3085");
        TABLE.put("hyo", "\u3072\u3087");
        TABLE.put("bi", "\u3073");
        TABLE.put("byi", "\u3073\u3043");
        TABLE.put("bye", "\u3073\u3047");
        TABLE.put("bya", "\u3073\u3083");
        TABLE.put("byu", "\u3073\u3085");
        TABLE.put("byo", "\u3073\u3087");
        TABLE.put("pi", "\u3074");
        TABLE.put("pyi", "\u3074\u3043");
        TABLE.put("pye", "\u3074\u3047");
        TABLE.put("pya", "\u3074\u3083");
        TABLE.put("pyu", "\u3074\u3085");
        TABLE.put("pyo", "\u3074\u3087");
        TABLE.put("fu", "\u3075");
        TABLE.put("hu", "\u3075");
        TABLE.put("fa", "\u3075\u3041");
        TABLE.put("fwa", "\u3075\u3041");
        TABLE.put("fi", "\u3075\u3043");
        TABLE.put("fwi", "\u3075\u3043");
        TABLE.put("fyi", "\u3075\u3043");
        TABLE.put("fwu", "\u3075\u3045");
        TABLE.put("fe", "\u3075\u3047");
        TABLE.put("fwe", "\u3075\u3047");
        TABLE.put("fye", "\u3075\u3047");
        TABLE.put("fo", "\u3075\u3049");
        TABLE.put("fwo", "\u3075\u3049");
        TABLE.put("fya", "\u3075\u3083");
        TABLE.put("fyu", "\u3075\u3085");
        TABLE.put("fyo", "\u3075\u3087");
        TABLE.put("bu", "\u3076");
        TABLE.put("pu", "\u3077");
        TABLE.put("he", "\u3078");
        TABLE.put("be", "\u3079");
        TABLE.put("pe", "\u307a");
        TABLE.put("ho", "\u307b");
        TABLE.put("bo", "\u307c");
        TABLE.put("po", "\u307d");
        TABLE.put("ma", "\u307e");
        TABLE.put("mi", "\u307f");
        TABLE.put("myi", "\u307f\u3043");
        TABLE.put("mye", "\u307f\u3047");
        TABLE.put("mya", "\u307f\u3083");
        TABLE.put("myu", "\u307f\u3085");
        TABLE.put("myo", "\u307f\u3087");
        TABLE.put("mu", "\u3080");
        TABLE.put("me", "\u3081");
        TABLE.put("mo", "\u3082");
        TABLE.put("lya", "\u3083");
        TABLE.put("xya", "\u3083");
        TABLE.put("ya", "\u3084");
        TABLE.put("lyu", "\u3085");
        TABLE.put("xyu", "\u3085");
        TABLE.put("yu", "\u3086");
        TABLE.put("lyo", "\u3087");
        TABLE.put("xyo", "\u3087");
        TABLE.put("yo", "\u3088");
        TABLE.put("ra", "\u3089");
        TABLE.put("ri", "\u308a");
        TABLE.put("ryi", "\u308a\u3043");
        TABLE.put("rye", "\u308a\u3047");
        TABLE.put("rya", "\u308a\u3083");
        TABLE.put("ryu", "\u308a\u3085");
        TABLE.put("ryo", "\u308a\u3087");
        TABLE.put("ru", "\u308b");
        TABLE.put("re", "\u308c");
        TABLE.put("ro", "\u308d");
        TABLE.put("lwa", "\u308e");
        TABLE.put("xwa", "\u308e");
        TABLE.put("wa", "\u308f");
        TABLE.put("wo", "\u3092");
        TABLE.put("nn", "\u3093");
        TABLE.put("xn", "\u3093");
        TABLE.put("vu", "\u30f4");
        TABLE.put("va", "\u30f4\u3041");
        TABLE.put("vi", "\u30f4\u3043");
        TABLE.put("vyi", "\u30f4\u3043");
        TABLE.put("ve", "\u30f4\u3047");
        TABLE.put("vye", "\u30f4\u3047");
        TABLE.put("vo", "\u30f4\u3049");
        TABLE.put("vya", "\u30f4\u3083");
        TABLE.put("vyu", "\u30f4\u3085");
        TABLE.put("vyo", "\u30f4\u3087");
        TABLE.put("-", "\u30fc");
        TABLE.put(".", "\u3002");
        TABLE.put(",", "\u3001");
        TABLE.put("?", "\uff1f");
        TABLE.put("/", "\u30fb");
        TABLE.put("@", "\uff20");
        TABLE.put("#", "\uff03");
        TABLE.put("%", "\uff05");
        TABLE.put("&", "\uff06");
        TABLE.put("*", "\uff0a");
        TABLE.put("+", "\uff0b");
        TABLE.put("=", "\uff1d");
        TABLE.put("(", "\uff08");
        TABLE.put(")", "\uff09");
        TABLE.put("~", "\uff5e");
        TABLE.put("\"", "\uff02");
        TABLE.put("'", "\uff07");
        TABLE.put(":", "\uff1a");
        TABLE.put(";", "\uff1b");
        TABLE.put("!", "\uff01");
        TABLE.put("^", "\uff3e");
        TABLE.put("\u00a5", "\uffe5");
        TABLE.put("$", "\uff04");
        TABLE.put("[", "\u300c");
        TABLE.put("]", "\u300d");
        TABLE.put("_", "\uff3f");
        TABLE.put("{", "\uff5b");
        TABLE.put("}", "\uff5d");
        TABLE.put("`", "\uff40");
        TABLE.put("<", "\uff1c");
        TABLE.put(">", "\uff1e");
        TABLE.put("\\", "\uff3c");
        TABLE.put("|", "\uff5c");
        TABLE.put("1", "\uff11");
        TABLE.put("2", "\uff12");
        TABLE.put("3", "\uff13");
        TABLE.put("4", "\uff14");
        TABLE.put("5", "\uff15");
        TABLE.put("6", "\uff16");
        TABLE.put("7", "\uff17");
        TABLE.put("8", "\uff18");
        TABLE.put("9", "\uff19");
        TABLE.put("0", "\uff10");
    }

    private JapaneseRomaji() {}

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
            } else if (c == 't'
                    && i + 2 < length
                    && raw.charAt(i + 1) == 'c'
                    && raw.charAt(i + 2) == 'h') {
                // matcha -> ma + small tsu + cha
                kana.append('\u3063');
                i += 1;
                continue;
            } else if (isConsonant(c)
                    && i + 1 < length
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
        // Typing "nn" completes a single ん; the second n is not left visible.
        if (pendingText.equals("n") && raw.endsWith("nn") && kanaText.endsWith("\u3093")) {
            pendingText = "";
        }
        String displayPending = pendingText.equals("n") ? "\u3093" : pendingText;
        return new Conversion(kanaText + displayPending, kanaText, pendingText);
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
