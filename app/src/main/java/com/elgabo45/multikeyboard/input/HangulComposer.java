package com.elgabo45.multikeyboard.input;

import java.util.HashMap;
import java.util.Map;

/**
 * Two-beolsik Hangul automaton. It turns compatibility jamo into precomposed Hangul syllables using
 * the Unicode Hangul composition algorithm.
 */
public class HangulComposer {

    private static final String CHO =
            "\u3131\u3132\u3134\u3137\u3138\u3139\u3141\u3142\u3143\u3145\u3146\u3147\u3148\u3149\u314a\u314b\u314c\u314d\u314e";
    private static final String JUNG =
            "\u314f\u3150\u3151\u3152\u3153\u3154\u3155\u3156\u3157\u3158\u3159\u315a\u315b\u315c\u315d\u315e\u315f\u3160\u3161\u3162\u3163";
    private static final String JONG =
            "\u0000\u3131\u3132\u3133\u3134\u3135\u3136\u3137\u3139\u313a\u313b\u313c\u313d\u313e\u313f\u3140\u3141\u3142\u3144\u3145\u3146\u3147\u3148\u314a\u314b\u314c\u314d\u314e";

    private static final Map<Character, Integer> CHO_INDEX = new HashMap<Character, Integer>();
    private static final Map<Character, Integer> JUNG_INDEX = new HashMap<Character, Integer>();
    private static final Map<Character, Integer> JONG_INDEX = new HashMap<Character, Integer>();
    private static final Map<String, Character> CHO_COMPOUND = new HashMap<String, Character>();
    private static final Map<String, Character> JUNG_COMPOUND = new HashMap<String, Character>();
    private static final Map<String, Character> JONG_COMPOUND = new HashMap<String, Character>();
    private static final Map<Character, String> JUNG_SPLIT = new HashMap<Character, String>();
    private static final Map<Character, String> JONG_SPLIT = new HashMap<Character, String>();
    private static final Map<Character, Character> JONG_TO_CHO =
            new HashMap<Character, Character>();

    static {
        for (int i = 0; i < CHO.length(); i++) {
            CHO_INDEX.put(CHO.charAt(i), i);
        }
        for (int i = 0; i < JUNG.length(); i++) {
            JUNG_INDEX.put(JUNG.charAt(i), i);
        }
        for (int i = 1; i < JONG.length(); i++) {
            JONG_INDEX.put(JONG.charAt(i), i);
        }

        compound(CHO_COMPOUND, '\u3131', '\u3131', '\u3132');
        compound(CHO_COMPOUND, '\u3137', '\u3137', '\u3138');
        compound(CHO_COMPOUND, '\u3142', '\u3142', '\u3143');
        compound(CHO_COMPOUND, '\u3145', '\u3145', '\u3146');
        compound(CHO_COMPOUND, '\u3148', '\u3148', '\u3149');

        compound(JUNG_COMPOUND, '\u3157', '\u314f', '\u3158');
        compound(JUNG_COMPOUND, '\u3157', '\u3150', '\u3159');
        compound(JUNG_COMPOUND, '\u3157', '\u3163', '\u315a');
        compound(JUNG_COMPOUND, '\u315c', '\u3153', '\u315d');
        compound(JUNG_COMPOUND, '\u315c', '\u3154', '\u315e');
        compound(JUNG_COMPOUND, '\u315c', '\u3163', '\u315f');
        compound(JUNG_COMPOUND, '\u3161', '\u3163', '\u3162');

        compound(JONG_COMPOUND, '\u3131', '\u3145', '\u3133');
        compound(JONG_COMPOUND, '\u3134', '\u3148', '\u3135');
        compound(JONG_COMPOUND, '\u3134', '\u314e', '\u3136');
        compound(JONG_COMPOUND, '\u3139', '\u3131', '\u313a');
        compound(JONG_COMPOUND, '\u3139', '\u3141', '\u313b');
        compound(JONG_COMPOUND, '\u3139', '\u3142', '\u313c');
        compound(JONG_COMPOUND, '\u3139', '\u3145', '\u313d');
        compound(JONG_COMPOUND, '\u3139', '\u314c', '\u313e');
        compound(JONG_COMPOUND, '\u3139', '\u314d', '\u313f');
        compound(JONG_COMPOUND, '\u3139', '\u314e', '\u3140');
        compound(JONG_COMPOUND, '\u3142', '\u3145', '\u3144');

        split(JONG_SPLIT, '\u3133', "\u3131\u3145");
        split(JONG_SPLIT, '\u3135', "\u3134\u3148");
        split(JONG_SPLIT, '\u3136', "\u3134\u314e");
        split(JONG_SPLIT, '\u313a', "\u3139\u3131");
        split(JONG_SPLIT, '\u313b', "\u3139\u3141");
        split(JONG_SPLIT, '\u313c', "\u3139\u3142");
        split(JONG_SPLIT, '\u313d', "\u3139\u3145");
        split(JONG_SPLIT, '\u313e', "\u3139\u314c");
        split(JONG_SPLIT, '\u313f', "\u3139\u314d");
        split(JONG_SPLIT, '\u3140', "\u3139\u314e");
        split(JONG_SPLIT, '\u3144', "\u3142\u3145");

        split(JUNG_SPLIT, '\u3158', "\u3157\u314f");
        split(JUNG_SPLIT, '\u3159', "\u3157\u3150");
        split(JUNG_SPLIT, '\u315a', "\u3157\u3163");
        split(JUNG_SPLIT, '\u315d', "\u315c\u3153");
        split(JUNG_SPLIT, '\u315e', "\u315c\u3154");
        split(JUNG_SPLIT, '\u315f', "\u315c\u3163");
        split(JUNG_SPLIT, '\u3162', "\u3161\u3163");

        JONG_TO_CHO.put('\u3131', '\u3131');
        JONG_TO_CHO.put('\u3132', '\u3132');
        JONG_TO_CHO.put('\u3134', '\u3134');
        JONG_TO_CHO.put('\u3137', '\u3137');
        JONG_TO_CHO.put('\u3139', '\u3139');
        JONG_TO_CHO.put('\u3141', '\u3141');
        JONG_TO_CHO.put('\u3142', '\u3142');
        JONG_TO_CHO.put('\u3145', '\u3145');
        JONG_TO_CHO.put('\u3146', '\u3146');
        JONG_TO_CHO.put('\u3147', '\u3147');
        JONG_TO_CHO.put('\u3148', '\u3148');
        JONG_TO_CHO.put('\u314a', '\u314a');
        JONG_TO_CHO.put('\u314b', '\u314b');
        JONG_TO_CHO.put('\u314c', '\u314c');
        JONG_TO_CHO.put('\u314d', '\u314d');
        JONG_TO_CHO.put('\u314e', '\u314e');
    }

    private static void compound(Map<String, Character> map, char first, char second, char result) {
        map.put(first + "" + second, result);
    }

    private static void split(Map<Character, String> map, char compound, String parts) {
        map.put(compound, parts);
    }

    private int cho = -1;
    private int jung = -1;
    private int jong = -1;

    public boolean hasComposing() {
        return cho >= 0;
    }

    public void reset() {
        cho = -1;
        jung = -1;
        jong = -1;
    }

    public static boolean isJamo(String text) {
        if (text == null || text.length() != 1) {
            return false;
        }
        char c = text.charAt(0);
        return CHO_INDEX.containsKey(c) || JUNG_INDEX.containsKey(c);
    }

    /**
     * Feeds one compatibility jamo and returns a syllable that had to be committed before the new
     * jamo could be inserted (or an empty string).
     */
    public String input(String text) {
        if (text == null || text.length() != 1) {
            return "";
        }
        char jamo = text.charAt(0);
        boolean vowel = JUNG_INDEX.containsKey(jamo);
        boolean consonant = CHO_INDEX.containsKey(jamo);
        if (!vowel && !consonant) {
            return "";
        }
        if (!hasComposing()) {
            if (vowel) {
                cho = CHO_INDEX.get('\u3147');
                jung = JUNG_INDEX.get(jamo);
            } else {
                cho = CHO_INDEX.get(jamo);
            }
            return "";
        }
        if (jung < 0) {
            if (vowel) {
                jung = JUNG_INDEX.get(jamo);
                return "";
            }
            Character combined = CHO_COMPOUND.get(CHO.charAt(cho) + "" + jamo);
            if (combined != null) {
                cho = CHO_INDEX.get(combined);
                return "";
            }
            String committed = currentText();
            reset();
            cho = CHO_INDEX.get(jamo);
            return committed;
        }
        if (jong < 0) {
            if (vowel) {
                Character combined = JUNG_COMPOUND.get(JUNG.charAt(jung) + "" + jamo);
                if (combined != null) {
                    jung = JUNG_INDEX.get(combined);
                    return "";
                }
                String committed = currentText();
                reset();
                cho = CHO_INDEX.get('\u3147');
                jung = JUNG_INDEX.get(jamo);
                return committed;
            }
            Integer finalIndex = JONG_INDEX.get(jamo);
            if (finalIndex != null) {
                jong = finalIndex;
                return "";
            }
            String committed = currentText();
            reset();
            cho = CHO_INDEX.get(jamo);
            return committed;
        }
        // A final consonant is already present.
        if (vowel) {
            String committed;
            char finalChar = JONG.charAt(jong);
            String split = JONG_SPLIT.get(finalChar);
            if (split != null) {
                // Keep the first part as the final of the current syllable and move
                // the second part to the next syllable, e.g. 값 + ㅏ -> 갑사.
                char first = split.charAt(0);
                char second = split.charAt(1);
                jong = JONG_INDEX.get(first);
                committed = currentText();
                reset();
                cho = CHO_INDEX.get(second);
                jung = JUNG_INDEX.get(jamo);
                return committed;
            }
            Character nextCho = JONG_TO_CHO.get(finalChar);
            committed = currentText();
            reset();
            cho = nextCho == null ? CHO_INDEX.get('\u3147') : CHO_INDEX.get(nextCho);
            jung = JUNG_INDEX.get(jamo);
            return committed;
        }
        Character combined = JONG_COMPOUND.get(JONG.charAt(jong) + "" + jamo);
        if (combined != null) {
            jong = JONG_INDEX.get(combined);
            return "";
        }
        String committed = currentText();
        reset();
        cho = CHO_INDEX.get(jamo);
        return committed;
    }

    /** Deletes one composition step. Returns false when there is nothing left. */
    public boolean backspace() {
        if (jong >= 0) {
            char finalChar = JONG.charAt(jong);
            String split = JONG_SPLIT.get(finalChar);
            if (split != null) {
                jong = JONG_INDEX.get(split.charAt(0));
            } else {
                jong = -1;
            }
            return true;
        }
        if (jung >= 0) {
            char medial = JUNG.charAt(jung);
            String split = JUNG_SPLIT.get(medial);
            if (split != null) {
                jung = JUNG_INDEX.get(split.charAt(0));
            } else {
                jung = -1;
                if (cho == CHO_INDEX.get('\u3147')) {
                    cho = -1;
                }
            }
            return true;
        }
        if (cho >= 0) {
            cho = -1;
            return true;
        }
        return false;
    }

    public String currentText() {
        if (cho < 0) {
            return "";
        }
        if (jung < 0) {
            return String.valueOf(CHO.charAt(cho));
        }
        int syllable = 0xAC00 + (cho * 21 * 28) + (jung * 28) + Math.max(0, jong);
        return String.valueOf((char) syllable);
    }
}
