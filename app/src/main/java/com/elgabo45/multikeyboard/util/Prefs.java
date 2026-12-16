package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.elgabo45.multikeyboard.input.Language;

import java.util.ArrayList;
import java.util.List;

/** Central access point for every user preference. */
public final class Prefs {

    public static final String KEY_LANGUAGES = "languages";
    public static final String KEY_THEME = "theme";
    public static final String KEY_ACCENT = "accent";
    public static final String KEY_HEIGHT = "keyboard_height";
    public static final String KEY_SOUND = "sound";
    public static final String KEY_VIBRATE = "vibrate";
    public static final String KEY_VIBRATE_MS = "vibrate_ms";
    public static final String KEY_POPUP = "popup";
    public static final String KEY_NUMBER_ROW = "number_row";
    public static final String KEY_SUGGESTIONS = "suggestions";
    public static final String KEY_AUTO_CAPS = "auto_caps";
    public static final String KEY_DOUBLE_SPACE = "double_space";
    public static final String KEY_KEY_BORDERS = "key_borders";
    public static final String KEY_LAST_LANGUAGE = "last_language";
    public static final String KEY_EMOJI_RECENTS = "emoji_recents";
    public static final String KEY_LEARNING = "learning";

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String THEME_AMOLED = "amoled";
    public static final String THEME_MINT = "mint";
    public static final String THEME_LAVENDER = "lavender";
    public static final String THEME_SUNSET = "sunset";

    private Prefs() {
    }

    private static SharedPreferences sp(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static List<String> getEnabledLanguages(Context context) {
        String raw = sp(context).getString(KEY_LANGUAGES, "en,es,pt,ru,ko");
        List<String> result = new ArrayList<String>();
        if (raw != null) {
            String[] parts = raw.split(",");
            for (String part : parts) {
                String code = part.trim();
                if (Language.isKnown(code) && !result.contains(code)) {
                    result.add(code);
                }
            }
        }
        if (result.isEmpty()) {
            result.add("en");
        }
        return result;
    }

    public static void setEnabledLanguages(Context context, List<String> languages) {
        StringBuilder sb = new StringBuilder();
        for (String code : languages) {
            if (Language.isKnown(code)) {
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(code);
            }
        }
        sp(context).edit().putString(KEY_LANGUAGES, sb.toString()).apply();
    }

    public static boolean isLanguageEnabled(Context context, String code) {
        return getEnabledLanguages(context).contains(code);
    }

    public static String getTheme(Context context) {
        return sp(context).getString(KEY_THEME, THEME_LIGHT);
    }

    public static void setTheme(Context context, String theme) {
        sp(context).edit().putString(KEY_THEME, theme).apply();
    }

    public static int getAccent(Context context) {
        return sp(context).getInt(KEY_ACCENT, 0xFF1A73E8);
    }

    public static void setAccent(Context context, int color) {
        sp(context).edit().putInt(KEY_ACCENT, color).apply();
    }

    public static int getKeyboardHeight(Context context) {
        int height = sp(context).getInt(KEY_HEIGHT, 250);
        return Util.clamp(height, 170, 360);
    }

    public static void setKeyboardHeight(Context context, int heightDp) {
        sp(context).edit().putInt(KEY_HEIGHT, Util.clamp(heightDp, 170, 360)).apply();
    }

    public static boolean getSound(Context context) {
        return sp(context).getBoolean(KEY_SOUND, true);
    }

    public static void setSound(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SOUND, value).apply();
    }

    public static boolean getVibrate(Context context) {
        return sp(context).getBoolean(KEY_VIBRATE, true);
    }

    public static void setVibrate(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_VIBRATE, value).apply();
    }

    public static int getVibrateMs(Context context) {
        return sp(context).getInt(KEY_VIBRATE_MS, 18);
    }

    public static void setVibrateMs(Context context, int ms) {
        sp(context).edit().putInt(KEY_VIBRATE_MS, Util.clamp(ms, 5, 60)).apply();
    }

    public static boolean getPopup(Context context) {
        return sp(context).getBoolean(KEY_POPUP, true);
    }

    public static void setPopup(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_POPUP, value).apply();
    }

    public static boolean getNumberRow(Context context) {
        return sp(context).getBoolean(KEY_NUMBER_ROW, false);
    }

    public static void setNumberRow(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_NUMBER_ROW, value).apply();
    }

    public static boolean getSuggestions(Context context) {
        return sp(context).getBoolean(KEY_SUGGESTIONS, true);
    }

    public static void setSuggestions(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SUGGESTIONS, value).apply();
    }

    public static boolean getAutoCaps(Context context) {
        return sp(context).getBoolean(KEY_AUTO_CAPS, true);
    }

    public static void setAutoCaps(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_AUTO_CAPS, value).apply();
    }

    public static boolean getDoubleSpace(Context context) {
        return sp(context).getBoolean(KEY_DOUBLE_SPACE, true);
    }

    public static void setDoubleSpace(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_DOUBLE_SPACE, value).apply();
    }

    public static boolean getKeyBorders(Context context) {
        return sp(context).getBoolean(KEY_KEY_BORDERS, false);
    }

    public static void setKeyBorders(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_KEY_BORDERS, value).apply();
    }

    public static boolean getLearning(Context context) {
        return sp(context).getBoolean(KEY_LEARNING, true);
    }

    public static void setLearning(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_LEARNING, value).apply();
    }

    public static String getLastLanguage(Context context) {
        String fallback = java.util.Locale.getDefault().getLanguage();
        if (!Language.isKnown(fallback)) {
            fallback = "en";
        }
        return sp(context).getString(KEY_LAST_LANGUAGE, fallback);
    }

    public static void setLastLanguage(Context context, String code) {
        sp(context).edit().putString(KEY_LAST_LANGUAGE, code).apply();
    }

    public static List<String> getEmojiRecents(Context context) {
        String raw = sp(context).getString(KEY_EMOJI_RECENTS, "");
        List<String> result = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split("\u001F");
            for (String part : parts) {
                if (part.length() > 0) {
                    result.add(part);
                }
            }
        }
        return result;
    }

    public static void addEmojiRecent(Context context, String emoji) {
        List<String> recents = getEmojiRecents(context);
        recents.remove(emoji);
        recents.add(0, emoji);
        while (recents.size() > 48) {
            recents.remove(recents.size() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (String item : recents) {
            if (sb.length() > 0) {
                sb.append('\u001F');
            }
            sb.append(item);
        }
        sp(context).edit().putString(KEY_EMOJI_RECENTS, sb.toString()).apply();
    }
}
