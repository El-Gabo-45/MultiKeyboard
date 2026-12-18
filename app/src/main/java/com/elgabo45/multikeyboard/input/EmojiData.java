package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.graphics.Paint;
import android.os.Build;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Unicode emoji catalog, loaded from assets/emoji/emoji.tsv (data from unicode-emoji-json,
 * MIT). Emoji are inserted as standard Unicode code points. Emoji that this device cannot
 * draw (its emoji font is older than the emoji) are hidden instead of showing blank boxes.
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

    public static final String[] TAB_LABELS = {
            "🕘", "😀", "👋", "🐶", "🍔", "⚽", "🚗", "💡", "❤️", "🏁"
    };

    public static final String[] CATEGORY_NAMES = {
            "Recientes", "Caritas", "Personas", "Animales", "Comida",
            "Actividades", "Viajes", "Objetos", "Símbolos", "Banderas"
    };

    private static final int CATEGORY_COUNT = 10;
    private static String[][] categories;

    private EmojiData() {
    }

    public static synchronized String[] forCategory(Context context, int category) {
        if (category < 0 || category >= CATEGORY_COUNT) {
            return new String[0];
        }
        if (categories == null) {
            categories = load(context.getApplicationContext());
        }
        return categories[category];
    }

    private static String[][] load(Context context) {
        List<List<String>> lists = new ArrayList<List<String>>();
        List<List<Double>> versions = new ArrayList<List<Double>>();
        for (int i = 0; i < CATEGORY_COUNT; i++) {
            lists.add(new ArrayList<String>());
            versions.add(new ArrayList<Double>());
        }
        try {
            InputStream in = context.getAssets().open("emoji/emoji.tsv");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\t");
                if (parts.length < 3) {
                    continue;
                }
                int cat = Integer.parseInt(parts[0]);
                if (cat < 1 || cat >= CATEGORY_COUNT) {
                    continue;
                }
                lists.get(cat).add(parts[1]);
                versions.get(cat).add(Double.valueOf(parts[2]));
            }
            reader.close();
        } catch (Exception e) {
            // Without the asset the panel is empty rather than crashing the keyboard.
        }
        boolean[][] supported = new boolean[CATEGORY_COUNT][];
        int total = 0;
        int ok = 0;
        Paint probe = new Paint();
        for (int c = 0; c < CATEGORY_COUNT; c++) {
            List<String> list = lists.get(c);
            supported[c] = new boolean[list.size()];
            for (int i = 0; i < list.size(); i++) {
                boolean can;
                if (Build.VERSION.SDK_INT >= 23) {
                    can = probe.hasGlyph(list.get(i));
                } else {
                    // Android 4.4-5.1 draw roughly Emoji 0.6/0.7 and cannot report glyph support.
                    can = versions.get(c).get(i).doubleValue() <= 0.7;
                }
                supported[c][i] = can;
                total++;
                if (can) {
                    ok++;
                }
            }
        }
        // If almost nothing reports support, the device cannot tell us: show everything.
        boolean filter = total > 0 && ok * 2 >= total;
        String[][] result = new String[CATEGORY_COUNT][];
        for (int c = 0; c < CATEGORY_COUNT; c++) {
            List<String> out = new ArrayList<String>();
            List<String> list = lists.get(c);
            for (int i = 0; i < list.size(); i++) {
                if (!filter || supported[c][i]) {
                    out.add(list.get(i));
                }
            }
            result[c] = out.toArray(new String[out.size()]);
        }
        return result;
    }
}
