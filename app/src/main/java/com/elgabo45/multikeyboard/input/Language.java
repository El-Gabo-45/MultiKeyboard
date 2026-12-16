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
        // Comprehensive Latin-international style long-press sets. Every
        // letter has useful diacritics and/or symbols, including letters that
        // have no accent in the base layout (b, d, f, j, k, m, q, v, x...).
        put(LATIN_LOWER, LATIN_UPPER, 'a', "áàâäãåāăą@");
        put(LATIN_LOWER, LATIN_UPPER, 'b', "ƀþß฿♭");
        put(LATIN_LOWER, LATIN_UPPER, 'c', "çćčĉċ©¢€");
        put(LATIN_LOWER, LATIN_UPPER, 'd', "ďđðɖḍ");
        put(LATIN_LOWER, LATIN_UPPER, 'e', "éèêëēėęě€ɛ");
        put(LATIN_LOWER, LATIN_UPPER, 'f', "ƒ₣₹♭");
        put(LATIN_LOWER, LATIN_UPPER, 'g', "ğĝġģǧ₲");
        put(LATIN_LOWER, LATIN_UPPER, 'h', "ĥħℌ♡");
        put(LATIN_LOWER, LATIN_UPPER, 'i', "íìîïīįı¡");
        put(LATIN_LOWER, LATIN_UPPER, 'j', "ĵǰʝ♪");
        put(LATIN_LOWER, LATIN_UPPER, 'k', "ķḱḳ₭κ");
        put(LATIN_LOWER, LATIN_UPPER, 'l', "łĺļľḷ£");
        put(LATIN_LOWER, LATIN_UPPER, 'm', "ḿṁṃɱ₥");
        put(LATIN_LOWER, LATIN_UPPER, 'n', "ñńňņṅṇŋ№");
        put(LATIN_LOWER, LATIN_UPPER, 'o', "óòôöõøōőœº°");
        put(LATIN_LOWER, LATIN_UPPER, 'p', "ṕṗþ¶₱π");
        put(LATIN_LOWER, LATIN_UPPER, 'q', "ʠɋℚ@?");
        put(LATIN_LOWER, LATIN_UPPER, 'r', "ŕřŗṙṛ®");
        put(LATIN_LOWER, LATIN_UPPER, 's', "śšşŝșß§");
        put(LATIN_LOWER, LATIN_UPPER, 't', "ţťțŧṫṭ™");
        put(LATIN_LOWER, LATIN_UPPER, 'u', "úùûüūůűųµ");
        put(LATIN_LOWER, LATIN_UPPER, 'v', "ṽṿν✓");
        put(LATIN_LOWER, LATIN_UPPER, 'w', "ŵẁẅẇẉω");
        put(LATIN_LOWER, LATIN_UPPER, 'x', "ẋẍ×✕✗");
        put(LATIN_LOWER, LATIN_UPPER, 'y', "ýÿŷȳ¥");
        put(LATIN_LOWER, LATIN_UPPER, 'z', "źżžƶ");
        put(LATIN_LOWER, LATIN_UPPER, 'ñ', "ńňņṅṇŋ");
        put(LATIN_LOWER, LATIN_UPPER, 'ç', "ćčĉċ©¢€");

        // Russian plus related Cyrillic letters and common typographic symbols.
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'й', "ѝӣјї");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ц', "џҵ₵©");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'у', "ўӯүʊ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'к', "ќқҡҟ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'е', "ёєѣэ€");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'н', "ңӈњñ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'г', "ґғǵ₲");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ш', "щљњ₩");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'щ', "шџћѫ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'з', "ѕżźž");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'х', "ћөһẋ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ъ', "ьыѣʹ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ф', "ƒ₣φ¶");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ы', "іъьӹ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'в', "ўβƀ฿");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'а', "ӑӓәɑ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'п', "ҏҧπ₽");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'р', "ҏρ®™");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'о', "өѳѻø");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'л', "љӆӏλ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'д', "ђѓðď");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ж', "җӝӟž");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'э', "єѣеε");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'я', "ѩѫѧλ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ч', "ќљћç");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'с', "ѕśšş");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'м', "ӎӊɱμ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'и', "йѝїі");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'т', "ћţť†");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ь', "ъыѣʹ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'б', "ƀɓßβ");
        put(CYRILLIC_LOWER, CYRILLIC_UPPER, 'ю', "ѭѯү≈");

        // Hangul jamo: double consonants, compound vowels, related jamo and
        // symbols so no key is empty on long press.
        HANGUL.put('ㅂ', "ㅃㅄβ฿");
        HANGUL.put('ㅈ', "ㅉʝǰ©");
        HANGUL.put('ㄷ', "ㄸðď");
        HANGUL.put('ㄱ', "ㄲㄳǵ");
        HANGUL.put('ㅅ', "ㅆㅄ§ś");
        HANGUL.put('ㅛ', "ㅠ¥￥~");
        HANGUL.put('ㅕ', "ㅖㅒŷ^");
        HANGUL.put('ㅑ', "ㅒㅖý~");
        HANGUL.put('ㅐ', "ㅒㅙㅚæ");
        HANGUL.put('ㅔ', "ㅖㅞㅟε");
        HANGUL.put('ㅁ', "ḿɱμ♪");
        HANGUL.put('ㄴ', "ㄵㄶñň№");
        HANGUL.put('ㅇ', "ㅎŋɲ○");
        HANGUL.put('ㄹ', "ㄺㄻㄼㄽㄾㄿㅀ");
        HANGUL.put('ㅎ', "ĥħ♡°");
        HANGUL.put('ㅗ', "ㅘㅙㅚㅛ");
        HANGUL.put('ㅓ', "ㅝㅞㅟㅕ");
        HANGUL.put('ㅏ', "ㅘㅙㅑ");
        HANGUL.put('ㅣ', "ㅢㅟㅚ");
        HANGUL.put('ㅋ', "ḱḳ₭κ");
        HANGUL.put('ㅌ', "ţť₸†");
        HANGUL.put('ㅊ', "çč©¢");
        HANGUL.put('ㅍ', "₱¶φπ");
        HANGUL.put('ㅠ', "ㅛ¥￥^");
        HANGUL.put('ㅜ', "ㅝㅞㅟ");
        HANGUL.put('ㅡ', "ㅢ—…_~");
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
            if (shifted) {
                found = CYRILLIC_UPPER.get(Character.toUpperCase(c));
                if (found == null) {
                    found = CYRILLIC_UPPER.get(c);
                }
            } else {
                found = CYRILLIC_LOWER.get(Character.toLowerCase(c));
            }
        } else {
            if (shifted) {
                found = LATIN_UPPER.get(Character.toUpperCase(c));
                if (found == null) {
                    found = LATIN_UPPER.get(c);
                }
            } else {
                found = LATIN_LOWER.get(c);
                if (found == null) {
                    found = LATIN_LOWER.get(Character.toLowerCase(c));
                }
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
