package com.elgabo45.multikeyboard.input;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Physical geometry for Latin-family keyboard layouts.
 *
 * <p>Keep key order and geometry here instead of growing one branch per layout in {@link
 * KeyboardLayout}. Character alternatives still come from {@link Language}, so a physical layout
 * can be reused by any Latin-script language.
 */
public final class LatinLayoutProfile {

    private static final String TOP_HINTS = "1234567890";
    private static final String HOME_HINTS = "@#$%&-+()";

    private static final Map<Integer, LatinLayoutProfile> PROFILES;

    static {
        Map<Integer, LatinLayoutProfile> profiles =
                new LinkedHashMap<Integer, LatinLayoutProfile>();
        add(
                profiles,
                Language.LAYOUT_LATIN,
                "QWERTY",
                "qwertyuiop",
                "asdfghjkl",
                "zxcvbnm",
                0.5f,
                0.5f,
                1.5f);
        add(
                profiles,
                Language.LAYOUT_AZERTY,
                "AZERTY",
                "azertyuiop",
                "qsdfghjklm",
                "wxcvbn",
                0f,
                0f,
                1.5f);
        add(
                profiles,
                Language.LAYOUT_QWERTZ,
                "QWERTZ",
                "qwertzuiopü",
                "asdfghjklöä",
                "yxcvbnmß",
                0f,
                0f,
                1.35f);
        add(
                profiles,
                Language.LAYOUT_COLEMAK,
                "Colemak",
                "qwfpgjluy",
                "arstdhneio",
                "zxcvbkm",
                0.5f,
                0.5f,
                1.5f);
        add(
                profiles,
                Language.LAYOUT_DVORAK,
                "Dvorak",
                "',.pyfgcrl",
                "aoeuidhtns",
                ";qjkxbmwvz",
                0f,
                0f,
                1.25f);
        PROFILES = Collections.unmodifiableMap(profiles);
    }

    public final int id;
    public final String name;
    public final String topRow;
    public final String middleRow;
    public final String bottomRow;
    public final float middleLeftPad;
    public final float middleRightPad;
    public final float modifierWidth;
    public final float bottomLetterWidth;

    private LatinLayoutProfile(
            int id,
            String name,
            String topRow,
            String middleRow,
            String bottomRow,
            float middleLeftPad,
            float middleRightPad,
            float modifierWidth) {
        this.id = id;
        this.name = name;
        this.topRow = topRow;
        this.middleRow = middleRow;
        this.bottomRow = bottomRow;
        this.middleLeftPad = middleLeftPad;
        this.middleRightPad = middleRightPad;
        this.modifierWidth = modifierWidth;
        this.bottomLetterWidth =
                bottomRow.length() > 7
                        ? Math.max(0.62f, (10f - modifierWidth * 2f) / bottomRow.length())
                        : 1f;
    }

    private static void add(
            Map<Integer, LatinLayoutProfile> profiles,
            int id,
            String name,
            String top,
            String middle,
            String bottom,
            float middleLeftPad,
            float middleRightPad,
            float modifierWidth) {
        profiles.put(
                id,
                new LatinLayoutProfile(
                        id,
                        name,
                        top,
                        middle,
                        bottom,
                        middleLeftPad,
                        middleRightPad,
                        modifierWidth));
    }

    public static LatinLayoutProfile get(int id) {
        LatinLayoutProfile profile = PROFILES.get(Integer.valueOf(id));
        return profile != null ? profile : PROFILES.get(Integer.valueOf(Language.LAYOUT_LATIN));
    }

    public static boolean supports(int id) {
        return PROFILES.containsKey(Integer.valueOf(id));
    }

    public static int[] selectableLayouts() {
        int[] result = new int[PROFILES.size()];
        int index = 0;
        for (Integer id : PROFILES.keySet()) {
            result[index++] = id.intValue();
        }
        return result;
    }

    /** Right-corner hints follow physical key positions, not the character's QWERTY identity. */
    public Map<Character, String> positionalHints() {
        Map<Character, String> result = new LinkedHashMap<Character, String>();
        putHints(result, topRow, TOP_HINTS);
        putHints(result, middleRow, HOME_HINTS);
        return result;
    }

    private static void putHints(Map<Character, String> target, String keys, String hints) {
        for (int i = 0; i < keys.length() && i < hints.length(); i++) {
            target.put(
                    Character.valueOf(Character.toLowerCase(keys.charAt(i))),
                    String.valueOf(hints.charAt(i)));
        }
    }
}
