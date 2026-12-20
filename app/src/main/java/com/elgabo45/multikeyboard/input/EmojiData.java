package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.graphics.Typeface;
import com.elgabo45.multikeyboard.util.GlyphCheck;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Unicode emoji catalog plus a text-emoticon category. Unicode emoji data is loaded from
 * assets/emoji/emoji.tsv (data from unicode-emoji-json, MIT). Emoji are inserted as standard
 * Unicode code points. Emoji that this device cannot draw (its emoji font is older than the emoji)
 * are hidden instead of showing blank spaces.
 */
public final class EmojiData {

    public static final int CATEGORY_RECENTS = 0;
    public static final int CATEGORY_SMILEYS = 1;
    public static final int CATEGORY_PEOPLE = 2;
    public static final int CATEGORY_ANIMALS = 3;
    public static final int CATEGORY_FOOD = 4;
    public static final int CATEGORY_ACTIVITY = 5;
    public static final int CATEGORY_TRAVEL = 6;
    public static final int CATEGORY_OBJECTS = 7;
    public static final int CATEGORY_SYMBOLS = 8;
    public static final int CATEGORY_FLAGS = 9;
    public static final int CATEGORY_KAOMOJI = 10;

    public static final String[] TAB_LABELS = {
        "🕘", "😀", "👋", "🐶", "🍔", "⚽", "🚗", "💡", "❤️", "🏁", ":-)"
    };

    public static final String[] CATEGORY_NAMES = {
        "Recientes",
        "Caritas",
        "Personas",
        "Animales",
        "Comida",
        "Actividades",
        "Viajes",
        "Objetos",
        "Símbolos",
        "Banderas",
        "Caritas de texto"
    };

    private static final String[] KAOMOJI = {
        ":)",
        ":-)",
        ":D",
        ";)",
        ";-)",
        ":(",
        ":-(",
        ":'(",
        ":P",
        ";P",
        ":O",
        "<3",
        "</3",
        "^_^",
        "^-^",
        "-_-",
        "O_O",
        "T_T",
        "xD",
        "¯\\_(ツ)_/¯",
        "(^_^)",
        "(＾▽＾)",
        "(≧▽≦)",
        "(╥﹏╥)",
        "(¬_¬)",
        "(ಠ_ಠ)",
        "(づ｡◕‿‿◕｡)づ",
        "(ง'̀-'́)ง",
        "٩(◕‿◕｡)۶",
        "ヽ(・∀・)ﾉ",
        "Σ(°△°|||)︴"
    };

    private static final int CATEGORY_COUNT = 11;
    private static String[][] raw;
    private static final String[][] shown = new String[CATEGORY_COUNT][];
    private static Boolean filtering;
    private static Typeface face;

    /**
     * The bundled emoji font (looks the same on every device); the system one if it cannot load.
     */
    public static synchronized Typeface typeface(Context context) {
        if (face == null) {
            try {
                face =
                        Typeface.createFromAsset(
                                context.getApplicationContext().getAssets(),
                                "fonts/NotoColorEmoji.ttf");
            } catch (Throwable t) {
                face = Typeface.DEFAULT;
            }
        }
        return face;
    }

    private EmojiData() {}

    public static boolean isTextEmoticon(String value) {
        if (value == null) {
            return false;
        }
        for (String emoticon : KAOMOJI) {
            if (emoticon.equals(value)) {
                return true;
            }
        }
        return false;
    }

    public static synchronized String[] forCategory(Context context, int category) {
        if (category < 0 || category >= CATEGORY_COUNT) {
            return new String[0];
        }
        // Text emoticons use the system text font, not the bundled color-emoji font.
        if (category == CATEGORY_KAOMOJI) {
            return KAOMOJI.clone();
        }
        if (raw == null) {
            raw = load(context.getApplicationContext());
        }
        typeface(context);
        if (shown[category] == null) {
            shown[category] = filter(raw[category]);
        }
        return shown[category];
    }

    /**
     * Hides emoji that the emoji font cannot draw as one picture (blank space or separate pieces).
     * Each one is drawn once to find out.
     */
    private static String[] filter(String[] list) {
        if (filtering == null) {
            // If the very first emoji cannot be told apart from "missing", the test is not
            // reliable on this device, so show everything.
            filtering = Boolean.valueOf(GlyphCheck.canDraw(face, "\uD83D\uDE00", true));
        }
        if (!filtering.booleanValue()) {
            return list;
        }
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < list.length; i++) {
            if (GlyphCheck.canDraw(face, list[i], true)) {
                out.add(list[i]);
            }
        }
        return out.toArray(new String[out.size()]);
    }

    private static String[][] load(Context context) {
        List<List<String>> lists = new ArrayList<List<String>>();
        for (int i = 0; i < CATEGORY_COUNT; i++) {
            lists.add(new ArrayList<String>());
        }
        try {
            InputStream in = context.getAssets().open("emoji/emoji.tsv");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\t");
                if (parts.length < 3) {
                    continue;
                }
                int cat = Integer.parseInt(parts[0]);
                if (cat >= 1 && cat < CATEGORY_COUNT) {
                    lists.get(cat).add(parts[1]);
                }
            }
            reader.close();
        } catch (Exception e) {
            // Without the asset the panel is empty rather than crashing the keyboard.
        }
        String[][] result = new String[CATEGORY_COUNT][];
        for (int c = 0; c < CATEGORY_COUNT; c++) {
            result[c] = lists.get(c).toArray(new String[lists.get(c).size()]);
        }
        return result;
    }
}
