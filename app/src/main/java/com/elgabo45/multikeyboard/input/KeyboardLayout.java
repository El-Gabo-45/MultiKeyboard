package com.elgabo45.multikeyboard.input;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds the rows of keys for every supported language and keyboard mode. */
public final class KeyboardLayout {

    public static final int MODE_LETTERS = 0;
    public static final int MODE_SYMBOLS = 1;
    public static final int MODE_SYMBOLS2 = 2;
    public static final int MODE_NUMBERS = 3;

    /** Layout switches controlled by user preferences. */
    public static class Options {
        public boolean numberRow;
        public boolean japaneseQwerty;
        public boolean japaneseNumber;
        public boolean japaneseAlphabet;
        public boolean japaneseAlphabetKeypad;
        public String spaceLabel;
        public boolean emojiKey;
        public boolean languageKey = true;
        public boolean commaKey = true;
        public boolean periodKey = true;
        public boolean longPressSymbols = true;
        public boolean emojiOnSymbols;
    }

    /** Extra symbols shown on long press for Japanese 12-key flick keys. */
    private static final String[][] JP_FLICK_EXTRAS = {
        {"ぁ", "ぃ", "ぅ", "ぇ", "ぉ"},
        {"が", "ぎ", "ぐ", "げ", "ご"},
        {"ざ", "じ", "ず", "ぜ", "ぞ"},
        {"だ", "ぢ", "づ", "で", "ど"},
        {"ナ", "ニ", "ヌ", "ネ", "ノ"},
        {"ば", "び", "ぶ", "べ", "ぼ", "ぱ", "ぴ", "ぷ", "ぺ", "ぽ"},
        {"マ", "ミ", "ム", "メ", "モ"},
        {"ヤ", "ユ", "ヨ"},
        {"ラ", "リ", "ル", "レ", "ロ"},
        {"ゎ", "ゐ", "ゑ", "ヮ", "ヰ", "ヱ", "ヲ", "ン"}
    };

    private static final Map<String, String[]> SYMBOL_LONG_PRESS = new HashMap<String, String[]>();

    // Gboard-like top-right hints and extra symbol long-presses for letter keys.
    private static final Map<Character, String> HINT_QWERTY = new HashMap<Character, String>();
    private static final Map<Character, String> HINT_AZERTY = new HashMap<Character, String>();
    private static final Map<Character, String> HINT_QWERTZ = new HashMap<Character, String>();
    private static final Map<Character, String> HINT_GREEK = new HashMap<Character, String>();
    private static final Map<Character, String> HINT_CYRILLIC = new HashMap<Character, String>();
    private static final Map<Character, String[]> EXTRA_LONGPRESS_QWERTY =
            new HashMap<Character, String[]>();
    private static final Map<Character, String[]> EXTRA_LONGPRESS_AZERTY =
            new HashMap<Character, String[]>();
    private static final Map<Character, String[]> EXTRA_LONGPRESS_QWERTZ =
            new HashMap<Character, String[]>();
    private static final Map<Character, String> LEFT_QWERTY = new HashMap<Character, String>();
    private static final Map<Character, String> BOTTOM_QWERTY = new HashMap<Character, String>();
    private static final Map<Character, String> LEFT_AZERTY = new HashMap<Character, String>();
    private static final Map<Character, String> BOTTOM_AZERTY = new HashMap<Character, String>();
    private static final Map<Character, String> LEFT_QWERTZ = new HashMap<Character, String>();
    private static final Map<Character, String> BOTTOM_QWERTZ = new HashMap<Character, String>();

    static {
        // QWERTY hints/symbols (also used for Japanese romaji QWERTY raw)
        putHint(
                HINT_QWERTY,
                EXTRA_LONGPRESS_QWERTY,
                "q1",
                "w2",
                "e3",
                "r4",
                "t5",
                "y6",
                "u7",
                "i8",
                "o9",
                "p0",
                "a@",
                "s#",
                "d$",
                "f%",
                "g&",
                "h-",
                "j+",
                "k(",
                "l)",
                "z*",
                "x\"",
                "c'",
                "v:",
                "b;",
                "n!",
                "m?");
        // AZERTY
        putHint(
                HINT_AZERTY,
                EXTRA_LONGPRESS_AZERTY,
                "a1",
                "z2",
                "e3",
                "r4",
                "t5",
                "y6",
                "u7",
                "i8",
                "o9",
                "p0",
                "q@",
                "s#",
                "d$",
                "f%",
                "g&",
                "h-",
                "j+",
                "k(",
                "l)",
                "m)",
                "w*",
                "x\"",
                "c'",
                "v:",
                "b;",
                "n!",
                "ù'",
                "é2",
                "è7",
                "ç9",
                "à0");
        // QWERTZ
        putHint(
                HINT_QWERTZ,
                EXTRA_LONGPRESS_QWERTZ,
                "q1",
                "w2",
                "e3",
                "r4",
                "t5",
                "z6",
                "u7",
                "i8",
                "o9",
                "p0",
                "a@",
                "s#",
                "d$",
                "f%",
                "g&",
                "h-",
                "j+",
                "k(",
                "l)",
                "y*",
                "x\"",
                "c'",
                "v:",
                "b;",
                "n!",
                "m?",
                "ö(",
                "ä)",
                "ü\"",
                "ß-");
        // Greek (common Gboard-style hints)
        putHintSimple(HINT_GREEK, "ερτυθιοπ", "1234567890");
        putHintSimple(HINT_GREEK, "ασδφγηξκλ", "@#$%&-+()");
        putHintSimple(HINT_GREEK, "ζχψωβνμ", "*\"':;!?");
        // Cyrillic common hints (by physical qwerty position approximation)
        putHintSimple(HINT_CYRILLIC, "йцукенгшщзх", "1234567890-");
        putHintSimple(HINT_CYRILLIC, "фывапролджэ", "@#$%&-+()'");
        putHintSimple(HINT_CYRILLIC, "ячсмитьбю", "*\"':;!?/");

        // Extra corner/bottom hints (useful for normal writing). Keep different from right hint.
        fillHints(LEFT_QWERTY, "qwertyuiop", "`~€£¥^{}[]");
        fillHints(BOTTOM_QWERTY, "qwertyuiop", "\\|=/_<>«»");
        fillHints(LEFT_QWERTY, "asdfghjkl", "~ß°÷×±=§");
        fillHints(BOTTOM_QWERTY, "asdfghjkl", "…·\\|/[]—");
        fillHints(LEFT_QWERTY, "zxcvbnm", "|«©»¿¡…");
        fillHints(BOTTOM_QWERTY, "zxcvbnm", "~<>'.,;:");

        fillHints(LEFT_AZERTY, "azertyuiop", "`~€£¥^{}[]");
        fillHints(BOTTOM_AZERTY, "azertyuiop", "\\|=/_<>«»");
        fillHints(LEFT_AZERTY, "qsdfghjklm", "~ß°÷×±=§[]");
        fillHints(BOTTOM_AZERTY, "qsdfghjklm", "…·\\|/—_«»");
        fillHints(LEFT_AZERTY, "wxcvbn", "|«©»¿¡");
        fillHints(BOTTOM_AZERTY, "wxcvbn", "~<>'.,");

        fillHints(LEFT_QWERTZ, "qwertzuiop", "`~€£¥^{}[]");
        fillHints(BOTTOM_QWERTZ, "qwertzuiop", "\\|=/_<>«»");
        fillHints(LEFT_QWERTZ, "asdfghjkl", "~ß°÷×±=§");
        fillHints(BOTTOM_QWERTZ, "asdfghjkl", "…·\\|/[]—");
        fillHints(LEFT_QWERTZ, "yxcvbnm", "|«©»¿¡…");
        fillHints(BOTTOM_QWERTZ, "yxcvbnm", "~<>'.,;:");
    }

    private static void fillHints(Map<Character, String> map, String chars, String values) {
        for (int i = 0; i < chars.length() && i < values.length(); i++) {
            map.put(Character.valueOf(chars.charAt(i)), String.valueOf(values.charAt(i)));
        }
    }

    private static void putHint(
            Map<Character, String> hints, Map<Character, String[]> extras, String... pairs) {
        for (String pair : pairs) {
            if (pair == null || pair.length() < 2) continue;
            char c = pair.charAt(0);
            String symbol = pair.substring(1);
            hints.put(Character.valueOf(c), symbol);
            extras.put(Character.valueOf(c), new String[] {symbol});
        }
    }

    private static void putHintSimple(Map<Character, String> hints, String chars, String symbols) {
        for (int i = 0; i < chars.length() && i < symbols.length(); i++) {
            hints.put(Character.valueOf(chars.charAt(i)), String.valueOf(symbols.charAt(i)));
        }
    }

    static {
        sym("1", "!", "¡", "¹", "½", "⅓", "¼");
        sym("2", "@", "²", "½", "⅔", "¼", "⅖");
        sym("3", "#", "³", "¾", "⅓", "⅔", "¼", "№");
        sym("4", "$", "€", "£", "¥", "₽", "¢", "₹", "₩", "⁴", "½", "¼", "¾", "⅓");
        sym("5", "%", "‰", "⁵", "½", "⅕", "⅖", "⅗");
        sym("6", "^", "⁶", "↑", "≠", "⅙", "½", "⅔");
        sym("7", "&", "⁷", "∞", "½", "¾", "⅓");
        sym("8", "*", "⁸", "×", "★", "⅛", "¼", "⅜", "⅝");
        sym("9", "(", "⁹", "[", "{", "⅓", "⅔", "¾", "½");
        sym("0", ")", "⁰", "ⁿ", "∅", "]", "}", "½", "¼", "¾");
        sym("@", "©", "®", "™", "✉", "☎");
        sym("#", "№", "♯", "＃", "⌗");
        sym("$", "€", "£", "¥", "₽", "¢", "₹", "₩", "₿");
        sym("_", "—", "–", "-", "‐", "…");
        sym("&", "¶", "§", "+", "∞");
        sym("-", "–", "—", "−", "_", "~", "¬");
        sym("+", "±", "∑", "√", "∞");
        sym("(", "[", "{", "⟨", "«", "（");
        sym(")", "]", "}", "⟩", "»", "）");
        sym("/", "\\", "÷", "⁄", "%");
        sym("*", "×", "•", "·", "★", "☆", "※");
        sym("\"", "“", "”", "„", "«", "»", "″");
        sym("'", "‘", "’", "‚", "‹", "›", "′", "`");
        sym(":", ";", "：", "∶", "؛");
        sym(";", ":", "；", "٫");
        sym("!", "¡", "‼", "⁉", "？", "❗");
        sym("?", "¿", "⁇", "？", "❓");
        sym("~", "≈", "∼", "〜", "˜");
        sym("`", "´", "˜", "^", "｀");
        sym("|", "¦", "‖", "│", "∣");
        sym("•", "·", "○", "●", "◉", "◦");
        sym("√", "∛", "∜", "≈", "±");
        sym("π", "Π", "τ", "ℼ");
        sym("÷", "⁄", "∕", "½", "⅓");
        sym("×", "✕", "✖", "·", "⋅");
        sym("¶", "§", "†", "‡", "•");
        sym("∆", "Δ", "▲", "△", "∂");
        sym("£", "€", "¥", "₽", "₹", "₺");
        sym("¢", "€", "£", "¥", "₽", "©");
        sym("€", "£", "$", "¥", "₽", "₿");
        sym("¥", "￥", "€", "$", "£", "₩");
        sym("^", "ˆ", "↑", "«", "»");
        sym("°", "˚", "º", "℃", "℉");
        sym("=", "≠", "≈", "≡", "≤", "≥");
        sym("{", "[", "(", "⟨", "｛");
        sym("}", "]", ")", "⟩", "｝");
        sym("%", "‰", "％", "⅓", "½");
        sym("©", "®", "™", "℠", "℗");
        sym("®", "©", "™", "℠");
        sym("™", "©", "®", "℠");
        sym("✓", "✔", "✗", "✘", "☑");
        sym("[", "{", "⟨", "（", "「");
        sym("]", "}", "⟩", "）", "」");
        sym("<", "≤", "‹", "«", "〈", "⟨");
        sym(">", "≥", "›", "»", "〉", "⟩");
        sym(",", ";", ":", "،", "‚", "、");
        sym(".", "…", "・", "。", "·");
        sym("、", "。", "？", "！", "・", "…", "「", "」", "（", "）");
        sym("。", "、", "？", "！", "…", "・", "「", "」", "（", "）");
        sym("…", "—", "–", "・", "。", "？", "！");
    }

    private static void sym(String key, String... values) {
        SYMBOL_LONG_PRESS.put(key, values);
    }

    private static String[] symbolAlternatives(String value) {
        String[] found = SYMBOL_LONG_PRESS.get(value);
        return found == null ? new String[0] : found;
    }

    public static class Row {
        public float leftPad;
        public float rightPad;
        public final List<Key> keys = new ArrayList<Key>();

        public Row add(Key key) {
            keys.add(key);
            return this;
        }
    }

    private KeyboardLayout() {}

    public static List<Row> build(
            Language language,
            int mode,
            boolean shift,
            boolean numberRow,
            boolean japaneseQwerty,
            boolean japaneseNumber,
            String spaceLabel) {
        Options options = new Options();
        options.numberRow = numberRow;
        options.japaneseQwerty = japaneseQwerty;
        options.japaneseNumber = japaneseNumber;
        options.spaceLabel = spaceLabel;
        return build(language, mode, shift, options);
    }

    private static final Object CACHE_LOCK = new Object();
    private static final java.util.LinkedHashMap<String, List<Row>> CACHE =
            new java.util.LinkedHashMap<String, List<Row>>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<Row>> eldest) {
                    return size() > 48;
                }
            };

    private static String cacheKey(Language language, int mode, boolean shift, Options options) {
        return (language == null ? "" : language.code)
                + '|'
                + mode
                + '|'
                + (shift ? '1' : '0')
                + '|'
                + (options.numberRow ? '1' : '0')
                + '|'
                + (options.japaneseQwerty ? '1' : '0')
                + '|'
                + (options.japaneseNumber ? '1' : '0')
                + '|'
                + (options.japaneseAlphabet ? '1' : '0')
                + '|'
                + (options.japaneseAlphabetKeypad ? '1' : '0')
                + '|'
                + (options.emojiKey ? '1' : '0')
                + '|'
                + (options.languageKey ? '1' : '0')
                + '|'
                + (options.commaKey ? '1' : '0')
                + '|'
                + (options.periodKey ? '1' : '0')
                + '|'
                + (options.longPressSymbols ? '1' : '0')
                + '|'
                + (options.emojiOnSymbols ? '1' : '0')
                + '|'
                + (options.spaceLabel == null ? "" : options.spaceLabel);
    }

    public static List<Row> build(Language language, int mode, boolean shift, Options options) {
        if (options == null) {
            options = new Options();
        }
        String cacheKey = cacheKey(language, mode, shift, options);
        synchronized (CACHE_LOCK) {
            List<Row> cached = CACHE.get(cacheKey);
            if (cached != null) {
                return cached;
            }
        }
        String spaceLabel = options.spaceLabel;
        List<Row> rows = new ArrayList<Row>();
        if (mode == MODE_LETTERS) {
            if (language.layout == Language.LAYOUT_JAPANESE) {
                if (options.japaneseNumber) {
                    buildJapaneseNumberKeypad(rows, language, spaceLabel);
                } else if (options.japaneseQwerty || options.japaneseAlphabet) {
                    // Both the romaji QWERTY layout and the Latin alphabet
                    // input mode use the same QWERTY key geometry when
                    // "QWERTY for alphabet" is enabled. The service decides
                    // whether letters are converted from romaji.
                    rows.add(numberRow());
                    buildJapaneseQwerty(rows, language, spaceLabel, shift, options);
                } else if (options.japaneseAlphabetKeypad) {
                    buildJapaneseAlphabetKeypad(rows, language, spaceLabel);
                } else {
                    buildJapanese12Key(rows, language, spaceLabel);
                }
            } else {
                if (options.numberRow) {
                    rows.add(numberRow());
                }
                if (language.layout == Language.LAYOUT_HANGUL) {
                    buildHangul(rows, language, shift);
                } else if (language.layout == Language.LAYOUT_CYRILLIC) {
                    buildCyrillic(rows, language, shift);
                } else if (language.layout == Language.LAYOUT_GREEK) {
                    buildGreek(rows, language, shift);
                } else if (language.layout == Language.LAYOUT_BOPOMOFO) {
                    buildBopomofo(rows, language, shift);
                } else if (language.layout == Language.LAYOUT_AZERTY) {
                    buildAzerty(rows, language, shift);
                } else if (language.layout == Language.LAYOUT_QWERTZ) {
                    buildQwertz(rows, language, shift);
                } else {
                    buildLatin(rows, language, shift);
                }
                rows.add(bottomRow(false, language, options));
            }
        } else if (mode == MODE_SYMBOLS) {
            buildSymbols(rows, false);
            rows.add(bottomRow(true, language, options));
        } else if (mode == MODE_SYMBOLS2) {
            buildSymbols(rows, true);
            rows.add(bottomRow(true, language, options));
        } else {
            buildNumbers(rows);
            rows.add(bottomRow(true, language, options));
        }
        applyLetterHintsAndSymbols(rows, language, mode, options);
        if (!options.longPressSymbols && language.layout != Language.LAYOUT_JAPANESE) {
            for (Row row : rows) {
                for (Key key : row.keys) {
                    key.longPress = new String[0];
                }
            }
        }
        synchronized (CACHE_LOCK) {
            CACHE.put(cacheKey, rows);
        }
        return rows;
    }

    private static void applyLetterHintsAndSymbols(
            List<Row> rows, Language language, int mode, Options options) {
        if (mode != MODE_LETTERS) return;
        boolean japaneseQwerty =
                language.layout == Language.LAYOUT_JAPANESE
                        && (options.japaneseQwerty || options.japaneseAlphabet);
        boolean showHints = japaneseQwerty || !options.numberRow;
        if (!showHints && !options.longPressSymbols) return;

        Map<Character, String> hints = null;
        Map<Character, String[]> extras = null;
        Map<Character, String> leftHints = null;
        Map<Character, String> bottomHints = null;
        if (language.layout == Language.LAYOUT_AZERTY) {
            hints = HINT_AZERTY;
            extras = EXTRA_LONGPRESS_AZERTY;
            leftHints = LEFT_AZERTY;
            bottomHints = BOTTOM_AZERTY;
        } else if (language.layout == Language.LAYOUT_QWERTZ) {
            hints = HINT_QWERTZ;
            extras = EXTRA_LONGPRESS_QWERTZ;
            leftHints = LEFT_QWERTZ;
            bottomHints = BOTTOM_QWERTZ;
        } else if (language.layout == Language.LAYOUT_GREEK) {
            hints = HINT_GREEK;
            extras = null;
        } else if (language.layout == Language.LAYOUT_CYRILLIC) {
            hints = HINT_CYRILLIC;
            extras = null;
        } else if (language.layout == Language.LAYOUT_LATIN
                || language.layout == Language.LAYOUT_JAPANESE) {
            // Japanese QWERTY raw uses qwerty physical positions.
            hints = HINT_QWERTY;
            extras = EXTRA_LONGPRESS_QWERTY;
            leftHints = LEFT_QWERTY;
            bottomHints = BOTTOM_QWERTY;
        } else {
            // Hangul/Pinyin/Jyutping: no qwerty number hints.
            hints = null;
            extras = null;
        }

        for (Row row : rows) {
            for (Key key : row.keys) {
                if (key == null || key.type != Key.TYPE_CHAR) continue;
                if (key.flick) continue; // Japanese 12-key flick keys
                if (key.base == null || key.base.length() != 1) continue;
                char base = Character.toLowerCase(key.base.charAt(0));
                String hint = (hints != null) ? hints.get(Character.valueOf(base)) : null;
                if (options.numberRow && isNumericHint(hint)) {
                    hint = null;
                }
                String[] extra = (extras != null) ? extras.get(Character.valueOf(base)) : null;
                if (extra == null && hint != null) {
                    extra = new String[] {hint};
                }

                // Add symbol hint when appropriate.
                if (showHints
                        && hint != null
                        && (key.hintRight == null || key.hintRight.length() == 0)) {
                    if (!(key.label != null && key.label.length() > 1)) {
                        key.hintRight = hint;
                    }
                }
                if (showHints && leftHints != null && key.hintLeft == null) {
                    String lh = leftHints.get(Character.valueOf(base));
                    if (lh != null && !lh.equals(hint)) key.hintLeft = lh;
                }
                if (showHints && bottomHints != null && key.hintBottom == null) {
                    String bh = bottomHints.get(Character.valueOf(base));
                    if (bh != null && !bh.equals(hint)) key.hintBottom = bh;
                }

                // Complement long-press with symbol (e.g. parentheses) without
                // removing existing variants. Include all 3 hint symbols.
                if (options.longPressSymbols) {
                    java.util.ArrayList<String> extrasList = new java.util.ArrayList<String>();
                    boolean hasSymbolExtra = false;
                    if (extra != null) {
                        for (String s : extra) {
                            if (s == null || s.length() == 0) continue;
                            if (options.numberRow && isNumericHint(s)) continue;
                            extrasList.add(s);
                            hasSymbolExtra = true;
                        }
                    }
                    String leftHint = key.hintLeft;
                    if (leftHint == null && !showHints && !hasSymbolExtra && leftHints != null) {
                        leftHint = leftHints.get(Character.valueOf(base));
                    }
                    if (leftHint != null && leftHint.length() > 0) extrasList.add(leftHint);
                    String bottomHint = key.hintBottom;
                    if (bottomHint == null
                            && !showHints
                            && !hasSymbolExtra
                            && bottomHints != null) {
                        bottomHint = bottomHints.get(Character.valueOf(base));
                    }
                    if (bottomHint != null && bottomHint.length() > 0) {
                        extrasList.add(bottomHint);
                    }
                    if (!extrasList.isEmpty()) {
                        key.longPress =
                                mergeLongPress(
                                        key.longPress,
                                        extrasList.toArray(new String[extrasList.size()]));
                    }
                }
            }
        }
    }

    private static boolean isNumericHint(String value) {
        if (value == null || value.length() == 0) return false;
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) return false;
        }
        return true;
    }

    private static String[] mergeLongPress(String[] existing, String[] extra) {
        if (extra == null || extra.length == 0) return existing == null ? new String[0] : existing;
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<String>();
        // Put symbol extras first so they are easy to discover, but keep them
        // after the base character is not in list; existing variants follow.
        for (String s : extra) {
            if (s != null && s.length() > 0) set.add(s);
        }
        if (existing != null) {
            for (String s : existing) {
                if (s != null && s.length() > 0) set.add(s);
            }
        }
        return set.toArray(new String[set.size()]);
    }

    private static Key letterKey(Language language, char base, boolean shift) {
        String lower = String.valueOf(base);
        char upperChar = shiftHangul(base, shift);
        String output;
        String label;
        if (language.layout == Language.LAYOUT_HANGUL) {
            output = String.valueOf(upperChar);
            label = output;
        } else {
            String lowerBase = String.valueOf(base);
            String value = shift ? upper(lowerBase) : lowerBase;
            output = value;
            label = value;
        }
        String[] alternatives =
                language.alternativesFor(
                        shift ? String.valueOf(base).toUpperCase() : String.valueOf(base), shift);
        if (language.layout == Language.LAYOUT_HANGUL) {
            // Shift already exposes the double consonants; still keep them on long press.
            alternatives = language.alternativesFor(String.valueOf(base), false);
        }
        return Key.character(output, label, String.valueOf(base), alternatives, shift, 1f);
    }

    private static char shiftHangul(char c, boolean shift) {
        if (!shift) {
            return c;
        }
        switch (c) {
            case 'ㅂ':
                return 'ㅃ';
            case 'ㅈ':
                return 'ㅉ';
            case 'ㄷ':
                return 'ㄸ';
            case 'ㄱ':
                return 'ㄲ';
            case 'ㅅ':
                return 'ㅆ';
            case 'ㅐ':
                return 'ㅒ';
            case 'ㅔ':
                return 'ㅖ';
            default:
                return c;
        }
    }

    private static String upper(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            sb.append(Character.toUpperCase(value.charAt(i)));
        }
        return sb.toString();
    }

    private static void addStringRow(
            List<Row> rows,
            Language language,
            String chars,
            boolean shift,
            float leftPad,
            float rightPad) {
        Row row = new Row();
        row.leftPad = leftPad;
        row.rightPad = rightPad;
        for (int i = 0; i < chars.length(); i++) {
            row.add(letterKey(language, chars.charAt(i), shift));
        }
        rows.add(row);
    }

    private static void buildLatin(List<Row> rows, Language language, boolean shift) {
        addStringRow(rows, language, "qwertyuiop", shift, 0f, 0f);
        if (Language.ES.equals(language.code)) {
            addStringRow(rows, language, "asdfghjkl\u00f1", shift, 0f, 0f);
        } else if (Language.PT.equals(language.code)) {
            addStringRow(rows, language, "asdfghjkl\u00e7", shift, 0f, 0f);
        } else {
            addStringRow(rows, language, "asdfghjkl", shift, 0.5f, 0.5f);
        }
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "zxcvbnm";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildCyrillic(List<Row> rows, Language language, boolean shift) {
        String row1;
        String row2;
        String row3;
        float pad = 0.5f;
        if (Language.SR.equals(language.code)) {
            row1 = "\u0459\u045a\u0435\u0440\u0442\u0437\u0443\u0438\u043e\u043f\u0448";
            row2 = "\u0430\u0441\u0434\u0444\u0433\u0445\u0458\u043a\u043b\u0447\u045b";
            row3 = "\u045f\u0446\u0432\u0431\u043d\u043c\u0452\u0436";
            pad = 0f;
        } else if (Language.UK.equals(language.code)) {
            row1 = "\u0439\u0446\u0443\u043a\u0435\u043d\u0433\u0448\u0449\u0437\u0445\u0457";
            row2 = "\u0444\u0456\u0432\u0430\u043f\u0440\u043e\u043b\u0434\u0436\u0454";
            row3 = "\u044f\u0447\u0441\u043c\u0438\u0442\u044c\u0431\u044e";
        } else {
            row1 = "\u0439\u0446\u0443\u043a\u0435\u043d\u0433\u0448\u0449\u0437\u0445\u044a";
            row2 = "\u0444\u044b\u0432\u0430\u043f\u0440\u043e\u043b\u0434\u0436\u044d";
            row3 = "\u044f\u0447\u0441\u043c\u0438\u0442\u044c\u0431\u044e";
        }
        addStringRow(rows, language, row1, shift, 0f, 0f);
        addStringRow(rows, language, row2, shift, pad, pad);
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        for (int i = 0; i < row3.length(); i++) {
            third.add(letterKey(language, row3.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildBopomofo(List<Row> rows, Language language, boolean shift) {
        addStringRow(rows, language, "ㄅㄉˇˋㄓˊ˙ㄚㄞㄢㄦ", false, 0f, 0f);
        addStringRow(rows, language, "ㄆㄊㄍㄐㄔㄗㄧㄛㄟㄣ", false, 0f, 0f);
        addStringRow(rows, language, "ㄇㄋㄎㄑㄕㄘㄨㄜㄠㄤ", false, 0f, 0f);
        Row fourth = new Row();
        fourth.add(Key.special(Key.TYPE_SHIFT, "", 1.2f));
        String r4 = "ㄈㄌㄏㄒㄖㄙㄩㄝㄡㄥ";
        for (int i = 0; i < r4.length(); i++) {
            fourth.add(letterKey(language, r4.charAt(i), false));
        }
        fourth.add(Key.special(Key.TYPE_BACKSPACE, "", 1.2f));
        rows.add(fourth);
    }

    private static void buildGreek(List<Row> rows, Language language, boolean shift) {
        addStringRow(
                rows,
                language,
                "\u03c2\u03b5\u03c1\u03c4\u03c5\u03b8\u03b9\u03bf\u03c0",
                shift,
                0f,
                0f);
        addStringRow(
                rows,
                language,
                "\u03b1\u03c3\u03b4\u03c6\u03b3\u03b7\u03be\u03ba\u03bb",
                shift,
                0.5f,
                0.5f);
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "\u03b6\u03c7\u03c8\u03c9\u03b2\u03bd\u03bc";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildAzerty(List<Row> rows, Language language, boolean shift) {
        addStringRow(rows, language, "azertyuiop", shift, 0f, 0f);
        addStringRow(rows, language, "qsdfghjklm", shift, 0f, 0f);
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "wxcvbn";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildQwertz(List<Row> rows, Language language, boolean shift) {
        addStringRow(rows, language, "qwertzuiop\u00fc", shift, 0f, 0f);
        addStringRow(rows, language, "asdfghjkl\u00f6\u00e4", shift, 0f, 0f);
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "yxcvbnm\u00df";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildHangul(List<Row> rows, Language language, boolean shift) {
        addStringRow(
                rows,
                language,
                "\u3142\u3148\u3137\u3131\u3145\u315b\u3155\u3151\u3140\u3144",
                shift,
                0f,
                0f);
        addStringRow(
                rows,
                language,
                "\u3141\u3134\u3137\u3139\u314e\u3157\u3153\u314f\u3163",
                shift,
                0.5f,
                0.5f);
        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "\u314b\u314c\u314a\u314d\u3160\u315c\u3161";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildJapanese12Key(List<Row> rows, Language language, String spaceLabel) {
        // Gboard-style 12-key layout: 3 kana columns plus function columns.
        // Row 1: undo   あ か さ  backspace
        // Row 2: left   た な は  right
        // Row 3: ☺記    ま や ら  space/変換
        // Row 4: あa1   globe/゛゜ わ 。、?! enter
        String[][] flick = JapaneseInput.FLICK_KEYS;

        Row first = new Row();
        first.add(Key.special(Key.TYPE_UNDO, "", 1f));
        first.add(japaneseFlickKey(flick[0], JP_FLICK_EXTRAS[0]));
        first.add(japaneseFlickKey(flick[1], JP_FLICK_EXTRAS[1]));
        first.add(japaneseFlickKey(flick[2], JP_FLICK_EXTRAS[2]));
        first.add(Key.special(Key.TYPE_BACKSPACE, "", 1f));
        rows.add(first);

        Row second = new Row();
        second.add(Key.special(Key.TYPE_CURSOR_LEFT, "", 1f));
        second.add(japaneseFlickKey(flick[3], JP_FLICK_EXTRAS[3]));
        second.add(japaneseFlickKey(flick[4], JP_FLICK_EXTRAS[4]));
        second.add(japaneseFlickKey(flick[5], JP_FLICK_EXTRAS[5]));
        second.add(Key.special(Key.TYPE_CURSOR_RIGHT, "", 1f));
        rows.add(second);

        Row third = new Row();
        // Gboard-style emoji key: tapping opens the emoji picker; long-press
        // keeps the punctuation shortcuts.
        third.add(
                Key.special(Key.TYPE_EMOJI, "\u8a18", 1f)
                        .withLongPress("？", "！", "・", "…", "「", "」", "（", "）", "【", "】", "〜"));
        third.add(japaneseFlickKey(flick[6], JP_FLICK_EXTRAS[6]));
        third.add(japaneseFlickKey(flick[7], JP_FLICK_EXTRAS[7]));
        third.add(japaneseFlickKey(flick[8], JP_FLICK_EXTRAS[8]));
        third.add(spaceKey(language, spaceLabel, 1f));
        rows.add(third);

        Row fourth = new Row();
        fourth.add(Key.special(Key.TYPE_LAYOUT_TOGGLE, "\u3042a1", 1f));
        fourth.add(Key.special(Key.TYPE_LANG, "", 1f));
        fourth.add(japaneseFlickKey(flick[9], JP_FLICK_EXTRAS[9]));
        Key punct =
                Key.special(Key.TYPE_JP_PUNCT, "\u3001", 1f)
                        .withLongPress(
                                "\u3001", "\u3002", "\uff1f", "\uff01", "\u2026", "\u30fb",
                                "\u300c", "\u300d", "\uff08", "\uff09", "\u3010", "\u3011",
                                "\u301c", "\uff1a");
        punct.flick = true;
        fourth.add(punct);
        fourth.add(Key.special(Key.TYPE_ENTER, "", 1f));
        rows.add(fourth);
    }

    /** Gboard-style 12-key alphabet keypad used when "QWERTY for alphabet" is off. */
    private static void buildJapaneseAlphabetKeypad(
            List<Row> rows, Language language, String spaceLabel) {
        Row first = new Row();
        first.add(Key.special(Key.TYPE_UNDO, "", 1f));
        first.add(alphabetGroupKey("abc", "ABC"));
        first.add(alphabetGroupKey("def", "DEF"));
        first.add(alphabetGroupKey("ghi", "GHI"));
        first.add(Key.special(Key.TYPE_BACKSPACE, "", 1f));
        rows.add(first);

        Row second = new Row();
        second.add(Key.special(Key.TYPE_CURSOR_LEFT, "", 1f));
        second.add(alphabetGroupKey("jkl", "JKL"));
        second.add(alphabetGroupKey("mno", "MNO"));
        second.add(alphabetGroupKey("pqrs", "PQRS"));
        second.add(Key.special(Key.TYPE_CURSOR_RIGHT, "", 1f));
        rows.add(second);

        Row third = new Row();
        third.add(
                Key.special(Key.TYPE_SYMBOLS, "?123", 1f)
                        .withLongPress("？", "！", "・", "…", "「", "」", "（", "）"));
        third.add(alphabetGroupKey("tuv", "TUV"));
        third.add(alphabetGroupKey("wxyz", "WXYZ"));
        third.add(
                Key.special(Key.TYPE_COMMA, ",", 1f)
                        .withLongPress(";", ":", "!", "?", "…", "«", "»", "—", "<3", ":-)", ":-("));
        third.add(
                Key.special(Key.TYPE_PERIOD, ".", 1f)
                        .withLongPress(
                                "!", "?", "…", ";", ":", "—", "–", "'", "\"", "<3", ":-)", ":D",
                                "^_^"));
        rows.add(third);

        Row fourth = new Row();
        fourth.add(Key.special(Key.TYPE_LAYOUT_TOGGLE, "\u3042a1", 1f));
        fourth.add(Key.special(Key.TYPE_LANG, "", 1f));
        fourth.add(spaceKey(language, spaceLabel, 2.2f));
        fourth.add(Key.special(Key.TYPE_ENTER, "", 1.4f));
        rows.add(fourth);
    }

    private static Key alphabetGroupKey(String lower, String label) {
        String[] longPress = new String[lower.length() * 2];
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            longPress[i] = String.valueOf(c);
            longPress[lower.length() + i] = String.valueOf(Character.toUpperCase(c));
        }
        Key key =
                Key.character(
                        String.valueOf(lower.charAt(0)),
                        label,
                        String.valueOf(lower.charAt(0)),
                        longPress,
                        false,
                        1f);
        key.subLabel = label;
        return key;
    }

    private static void buildJapaneseNumberKeypad(
            List<Row> rows, Language language, String spaceLabel) {
        // Gboard-style Japanese number keypad (tri-state keyboard).
        Row first = new Row();
        first.add(Key.special(Key.TYPE_UNDO, "", 1f));
        first.add(jpNumberKey("1", "\u2606", "\u2192"));
        first.add(jpNumberKey("2", "\u00a5", "$", "\u20ac"));
        first.add(jpNumberKey("3", "%", "\u00b0", "#"));
        first.add(Key.special(Key.TYPE_BACKSPACE, "", 1f));
        rows.add(first);

        Row second = new Row();
        second.add(Key.special(Key.TYPE_CURSOR_LEFT, "", 1f));
        second.add(jpNumberKey("4", "\u25cb", "*", "\u30fb"));
        second.add(jpNumberKey("5", "+", "\u00d7", "\u00f7"));
        second.add(jpNumberKey("6", "<", "=", ">"));
        second.add(Key.special(Key.TYPE_CURSOR_RIGHT, "", 1f));
        rows.add(second);

        Row third = new Row();
        third.add(
                Key.special(Key.TYPE_SYMBOLS, "!?#", 1f)
                        .withLongPress("？", "！", "・", "…", "「", "」", "（", "）"));
        third.add(jpNumberKey("7", "\u300c", "\u300d", ":"));
        third.add(jpNumberKey("8", "\u3012", "\u3005", "\u3006"));
        third.add(jpNumberKey("9", "^", "|", "\\"));
        third.add(spaceKey(language, spaceLabel, 1f));
        rows.add(third);

        Row fourth = new Row();
        fourth.add(Key.special(Key.TYPE_LAYOUT_TOGGLE, "\u3042a1", 1f));
        fourth.add(
                Key.special(Key.TYPE_MORE_SYMBOLS, "()[]", 1f)
                        .withLongPress("（", "）", "「", "」", "【", "】", "〈", "〉"));
        fourth.add(jpNumberKey("0", "~", "\u2026", "@"));
        Key punct =
                Key.character(
                        ".",
                        ".,-/",
                        ".",
                        new String[] {
                            ",", "-", "/", "\u2026", "。", "、", "？", "！", "・", "：", "（", "）"
                        },
                        false,
                        1f);
        fourth.add(punct);
        fourth.add(Key.special(Key.TYPE_ENTER, "", 1f));
        rows.add(fourth);
    }

    private static Key jpNumberKey(String label, String... alternatives) {
        String[] longPress = new String[5];
        longPress[0] = label;
        for (int i = 1; i < longPress.length; i++) {
            longPress[i] = i - 1 < alternatives.length ? alternatives[i - 1] : label;
        }
        String[] extras = JP_NUMBER_EXTRAS.get(label);
        if (extras != null && extras.length > 0) {
            String[] combined = new String[longPress.length + extras.length];
            System.arraycopy(longPress, 0, combined, 0, longPress.length);
            System.arraycopy(extras, 0, combined, longPress.length, extras.length);
            longPress = combined;
        }
        Key key = Key.character(label, label, label, longPress, false, 1f);
        key.flick = true;
        StringBuilder hints = new StringBuilder();
        for (int i = 0; i < Math.min(3, alternatives.length); i++) {
            if (i > 0) {
                hints.append(' ');
            }
            hints.append(alternatives[i]);
        }
        key.subLabel = hints.toString();
        return key;
    }

    private static final Map<String, String[]> JP_NUMBER_EXTRAS = new HashMap<String, String[]>();

    static {
        JP_NUMBER_EXTRAS.put("1", new String[] {"①", "½", "¼", "¹"});
        JP_NUMBER_EXTRAS.put("2", new String[] {"②", "²", "⅔", "½"});
        JP_NUMBER_EXTRAS.put("3", new String[] {"③", "³", "¾", "№"});
        JP_NUMBER_EXTRAS.put("4", new String[] {"④", "€", "$", "£", "¥"});
        JP_NUMBER_EXTRAS.put("5", new String[] {"⑤", "‰", "∞", "±"});
        JP_NUMBER_EXTRAS.put("6", new String[] {"⑥", "≠", "≈", "≤"});
        JP_NUMBER_EXTRAS.put("7", new String[] {"⑦", "「", "」", "『", "』"});
        JP_NUMBER_EXTRAS.put("8", new String[] {"⑧", "→", "←", "↑", "↓"});
        JP_NUMBER_EXTRAS.put("9", new String[] {"⑨", "√", "π", "∞", "∫"});
        JP_NUMBER_EXTRAS.put("0", new String[] {"⑩", "°", "℃", "№", "℡"});
    }

    private static Key japaneseFlickKey(String[] kana, String[] extras) {
        String[] combined;
        if (extras == null || extras.length == 0) {
            combined = kana;
        } else {
            combined = new String[kana.length + extras.length];
            System.arraycopy(kana, 0, combined, 0, kana.length);
            System.arraycopy(extras, 0, combined, kana.length, extras.length);
        }
        String base = kana[0];
        Key key = Key.character(base, base, base, combined, false, 1f);
        key.flick = true;
        return key;
    }

    private static Key japaneseCycleKey(String base, int cycleIndex) {
        String[] cycle = JapaneseInput.HIRAGANA_CYCLE[cycleIndex];
        Key key = Key.character(base, base, base, cycle, false, 1f);
        key.flick = true;
        return key;
    }

    private static void buildJapaneseQwerty(
            List<Row> rows, Language language, String spaceLabel, boolean shift, Options options) {
        addRomajiRow(rows, language, "qwertyuiop", 0f, 0f, shift);
        addRomajiRow(rows, language, "asdfghjkl", 0.5f, 0.5f, shift);

        Row third = new Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "zxcvbnm";
        for (int i = 0; i < bottom.length(); i++) {
            String value = String.valueOf(bottom.charAt(i));
            String label = shift ? value.toUpperCase(java.util.Locale.ROOT) : value;
            third.add(
                    Key.character(
                            label,
                            label,
                            value,
                            language.alternativesFor(
                                    shift ? value.toUpperCase(java.util.Locale.ROOT) : value,
                                    shift),
                            shift,
                            1f));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);

        Row fourth = new Row();
        fourth.add(Key.special(Key.TYPE_LAYOUT_TOGGLE, "\u3042a1", 1.15f));
        fourth.add(
                Key.special(Key.TYPE_SYMBOLS, "?123", 0.95f)
                        .withLongPress("？", "！", "・", "…", "「", "」", "（", "）"));
        fourth.add(
                Key.special(Key.TYPE_COMMA, ",", 0.8f)
                        .withLongPress(
                                "、", "。", ";", ":", "!", "?", "…", "«", "»", "—", "<3", ":-)",
                                ":-("));
        fourth.add(spaceKey(language, spaceLabel, 2.0f));
        fourth.add(
                Key.special(Key.TYPE_PERIOD, ".", 0.8f)
                        .withLongPress(
                                "。", "、", "!", "?", "…", "・", "—", "–", "•", "'", "<3", ":-)", ":D",
                                "^_^"));
        fourth.add(Key.special(Key.TYPE_CURSOR_LEFT, "", 0.95f));
        fourth.add(Key.special(Key.TYPE_CURSOR_RIGHT, "", 0.95f));
        fourth.add(Key.special(Key.TYPE_ENTER, "", 1.4f));
        rows.add(fourth);
    }

    private static void addRomajiRow(
            List<Row> rows,
            Language language,
            String chars,
            float leftPad,
            float rightPad,
            boolean shift) {
        Row row = new Row();
        row.leftPad = leftPad;
        row.rightPad = rightPad;
        for (int i = 0; i < chars.length(); i++) {
            String value = String.valueOf(chars.charAt(i));
            String label = shift ? value.toUpperCase(java.util.Locale.ROOT) : value;
            row.add(
                    Key.character(
                            label,
                            label,
                            value,
                            language.alternativesFor(
                                    shift ? value.toUpperCase(java.util.Locale.ROOT) : value,
                                    shift),
                            shift,
                            1f));
        }
        rows.add(row);
    }

    private static Row numberRow() {
        Row row = new Row();
        String[] digits = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
        for (int i = 0; i < digits.length; i++) {
            row.add(
                    Key.character(
                            digits[i],
                            digits[i],
                            digits[i],
                            symbolAlternatives(digits[i]),
                            false,
                            1f));
        }
        return row;
    }

    private static Key symbolKey(String c) {
        return Key.character(c, c, c, symbolAlternatives(c), false, 1f);
    }

    private static void buildSymbols(List<Row> rows, boolean secondPage) {
        if (!secondPage) {
            addFixedRow(rows, new String[] {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"});
            addFixedRow(rows, new String[] {"@", "#", "$", "_", "&", "-", "+", "(", ")", "/"});
            Row third = new Row();
            third.add(
                    Key.special(Key.TYPE_MORE_SYMBOLS, "=\\<", 1.5f)
                            .withLongPress("≠", "≈", "≤", "≥", "±", "≡", "∞"));
            String[] chars = {"*", "\"", "'", ":", ";", "!", "?"};
            for (String c : chars) {
                third.add(symbolKey(c));
            }
            third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
            rows.add(third);
        } else {
            addFixedRow(
                    rows,
                    new String[] {
                        "~", "`", "|", "\u2022", "\u221a", "\u03c0", "\u00f7", "\u00d7", "\u00b6",
                        "\u2206"
                    });
            addFixedRow(
                    rows,
                    new String[] {
                        "\u00a3", "\u00a2", "\u20ac", "\u00a5", "^", "\u00b0", "=", "{", "}"
                    });
            Row third = new Row();
            third.add(
                    Key.special(Key.TYPE_SYMBOLS, "123", 1.5f)
                            .withLongPress("¹", "²", "³", "½", "¼", "¾", "‰"));
            String[] chars = {"%", "\u00a9", "\u00ae", "\u2122", "\u2713", "[", "]", "<", ">"};
            for (String c : chars) {
                third.add(symbolKey(c));
            }
            third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
            rows.add(third);
        }
    }

    private static void buildNumbers(List<Row> rows) {
        addFixedRow(rows, new String[] {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"});
        addFixedRow(rows, new String[] {"+", "-", "*", "/", "%", ".", ",", "(", ")", ":"});
        Row third = new Row();
        third.add(
                Key.special(Key.TYPE_SYMBOLS, "=\\<", 1.5f)
                        .withLongPress("≠", "≈", "≤", "≥", "±", "≡", "∞"));
        String[] chars = {"@", "#", "$", "&", "\"", "'", "?", "!", ";"};
        for (String c : chars) {
            third.add(symbolKey(c));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void addFixedRow(List<Row> rows, String[] chars) {
        Row row = new Row();
        for (String c : chars) {
            if (c.length() == 0) {
                continue;
            }
            row.add(symbolKey(c));
        }
        rows.add(row);
    }

    private static Row bottomRow(boolean symbols, Language language, Options options) {
        Row row = new Row();
        if (symbols) {
            row.add(Key.special(Key.TYPE_ABC, "ABC", 1.3f));
        } else {
            row.add(
                    Key.special(Key.TYPE_SYMBOLS, "?123", 1.3f)
                            .withLongPress("？", "！", "・", "…", "「", "」", "（", "）"));
        }
        if (options.languageKey) {
            row.add(Key.special(Key.TYPE_LANG, "", 1.0f));
        }
        boolean chinesePunct =
                language.layout == Language.LAYOUT_PINYIN
                        || language.layout == Language.LAYOUT_JYUTPING;
        if (options.commaKey) {
            if (chinesePunct) {
                row.add(
                        Key.special(Key.TYPE_COMMA, "，", 1.0f)
                                .withLongPress(
                                        "、", "。", "；", "：", "？", "！", "…", "「", "」", "（", "）"));
            } else {
                row.add(
                        Key.special(Key.TYPE_COMMA, ",", 1.0f)
                                .withLongPress(
                                        "!", "…", "¿", "¡", ";", ":", "'", "\"", "?", "<3", ":-)",
                                        ":-(")
                                .withHints(null, "!", null));
            }
        }
        row.add(spaceKey(language, options.spaceLabel));
        if (options.periodKey) {
            if (chinesePunct) {
                row.add(
                        Key.special(Key.TYPE_PERIOD, "。", 1.0f)
                                .withLongPress(
                                        "？", "！", "，", "、", "…", "：", "；", "「", "」", "（", "）"));
            } else {
                row.add(
                        Key.special(Key.TYPE_PERIOD, ".", 1.0f)
                                .withLongPress(
                                        "?", "\"", "¿", "¡", ",", ";", ":", "'", "!", "…", ":-)",
                                        ":-(", ":D", ";)", "<3", ":P", "^_^")
                                .withHints(null, "?", null));
            }
        }
        if (symbols ? options.emojiOnSymbols : options.emojiKey) {
            row.add(Key.special(Key.TYPE_EMOJI, "", 0.95f));
        }
        row.add(Key.special(Key.TYPE_ENTER, "", 1.6f));
        return row;
    }

    private static Key spaceKey(Language language, String spaceLabel) {
        return spaceKey(language, spaceLabel, 4.4f);
    }

    private static Key spaceKey(Language language, String spaceLabel, float weight) {
        String label = spaceLabel;
        if (label == null || label.length() == 0) {
            label =
                    language.layout == Language.LAYOUT_JAPANESE
                            ? "\u5909\u63db"
                            : language.nativeName;
        }
        return Key.special(Key.TYPE_SPACE, label, weight);
    }
}
