package com.elgabo45.multikeyboard.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Describes an input language and its language-specific long-press characters. */
public final class Language {

    public static final String EN = "en";
    public static final String ES = "es";
    public static final String PT = "pt";
    public static final String RU = "ru";
    public static final String KO = "ko";
    public static final String JA = "ja";

    public static final int LAYOUT_LATIN = 0;
    public static final int LAYOUT_CYRILLIC = 1;
    public static final int LAYOUT_HANGUL = 2;
    public static final int LAYOUT_JAPANESE = 3;

    public final String code;
    public final String name;
    public final String nativeName;
    public final String dictionaryAsset;
    public final int layout;
    public final String locale;

    private Language(String code, String name, String nativeName, String dictionaryAsset,
                     int layout, String locale) {
        this.code = code;
        this.name = name;
        this.nativeName = nativeName;
        this.dictionaryAsset = dictionaryAsset;
        this.layout = layout;
        this.locale = locale;
    }

    public static final Language ENGLISH = new Language(EN, "English", "English", "en.txt",
            LAYOUT_LATIN, "en_US");
    public static final Language SPANISH = new Language(ES, "Spanish", "Español", "es.txt",
            LAYOUT_LATIN, "es_ES");
    public static final Language PORTUGUESE = new Language(PT, "Portuguese", "Português", "pt.txt",
            LAYOUT_LATIN, "pt_PT");
    public static final Language RUSSIAN = new Language(RU, "Russian", "Русский", "ru.txt",
            LAYOUT_CYRILLIC, "ru_RU");
    public static final Language KOREAN = new Language(KO, "Korean", "한국어", "ko.txt",
            LAYOUT_HANGUL, "ko_KR");
    public static final Language JAPANESE = new Language(JA, "Japanese", "日本語", "ja.txt",
            LAYOUT_JAPANESE, "ja_JP");

    public static final List<Language> ALL;

    static {
        List<Language> all = new ArrayList<Language>();
        all.add(ENGLISH);
        all.add(SPANISH);
        all.add(PORTUGUESE);
        all.add(RUSSIAN);
        all.add(KOREAN);
        all.add(JAPANESE);
        ALL = Collections.unmodifiableList(all);
    }

    public static boolean isKnown(String code) {
        return get(code) != null;
    }

    public static Language get(String code) {
        if (code == null) {
            return null;
        }
        for (Language language : ALL) {
            if (language.code.equals(code)) {
                return language;
            }
        }
        return null;
    }

    public static Language forLocale(String locale) {
        if (locale == null) {
            return null;
        }
        String lower = locale.toLowerCase();
        if (lower.startsWith("es")) {
            return SPANISH;
        }
        if (lower.startsWith("pt")) {
            return PORTUGUESE;
        }
        if (lower.startsWith("ru")) {
            return RUSSIAN;
        }
        if (lower.startsWith("ko")) {
            return KOREAN;
        }
        if (lower.startsWith("ja")) {
            return JAPANESE;
        }
        if (lower.startsWith("en")) {
            return ENGLISH;
        }
        return null;
    }

    private static final Map<Character, String> LATIN_LOWER = new HashMap<Character, String>();
    private static final Map<Character, String> LATIN_UPPER = new HashMap<Character, String>();
    private static final Map<Character, String> CYRILLIC_LOWER = new HashMap<Character, String>();
    private static final Map<Character, String> CYRILLIC_UPPER = new HashMap<Character, String>();
    private static final Map<Character, String> HANGUL = new HashMap<Character, String>();

    static {
        put(LATIN_LOWER, LATIN_UPPER, 'a', "áàâäãåā");
        put(LATIN_LOWER, LATIN_UPPER, 'c', "çćč");
        put(LATIN_LOWER, LATIN_UPPER, 'e', "éèêëē");
        put(LATIN_LOWER, LATIN_UPPER, 'i', "íìîïī");
        put(LATIN_LOWER, LATIN_UPPER, 'n', "ñń");
        put(LATIN_LOWER, LATIN_UPPER, 'o', "óòôöõōø");
        put(LATIN_LOWER, LATIN_UPPER, 's', "śšş");
        put(LATIN_LOWER, LATIN_UPPER, 'u', "úùûüū");
        put(LATIN_LOWER, LATIN_UPPER, 'y', "ýÿ");
        put(LATIN_LOWER, LATIN_UPPER, 'z', "źżž");
        put(LATIN_LOWER, LATIN_UPPER, 'g', "ğ");
        put(LATIN_LOWER, LATIN_UPPER, 'l', "ł");

        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'е', "ё");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ь', "ъ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'и', "й");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'г', "ґ");

        HANGUL.put('ㄱ', "ㄲ");
        HANGUL.put('ㄷ', "ㄸ");
        HANGUL.put('ㅂ', "ㅃ");
        HANGUL.put('ㅅ', "ㅆ");
        HANGUL.put('ㅈ', "ㅉ");
        HANGUL.put('ㅐ', "ㅒ");
        HANGUL.put('ㅔ', "ㅖ");
        HANGUL.put('ㅗ', "ㅘㅙㅚ");
        HANGUL.put('ㅜ', "ㅝㅞㅟ");
        HANGUL.put('ㅡ', "ㅢ");
    }

    private static void put(Map<Character, String> lower, Map<Character, String> upper,
                            char base, String alternatives) {
        lower.put(base, alternatives);
        StringBuilder up = new StringBuilder();
        for (int i = 0; i < alternatives.length(); i++) {
            up.append(Character.toUpperCase(alternatives.charAt(i)));
        }
        upper.put(Character.toUpperCase(base), up.toString());
    }

    /** Returns extra characters offered by a long press, or an empty array. */
    public String[] alternativesFor(String character, boolean shifted) {
        if (character == null || character.length() == 0) {
            return new String[0];
        }
        char c = character.charAt(0);
        String found = null;
        if (layout == LAYOUT_HANGUL) {
            found = HANGUL.get(c);
        } else if (layout == LAYOUT_CYRILLIC) {
            found = (shifted ? CYRILLIC_UPPER : CYRILLIC_LOWER).get(c);
            if (found == null && shifted) {
                found = CYRILLIC_UPPER.get(Character.toLowerCase(c));
            }
        } else {
            found = (shifted ? LATIN_UPPER : LATIN_LOWER).get(c);
            if (found == null && shifted) {
                found = LATIN_UPPER.get(Character.toLowerCase(c));
            }
        }
        if (found == null || found.length() == 0) {
            return new String[0];
        }
        String[] result = new String[found.length()];
        for (int i = 0; i < found.length(); i++) {
            result[i] = String.valueOf(found.charAt(i));
        }
        return result;
    }
}
