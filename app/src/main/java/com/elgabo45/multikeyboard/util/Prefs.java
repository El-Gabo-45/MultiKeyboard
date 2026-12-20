package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import com.elgabo45.multikeyboard.input.Language;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
    public static final String KEY_LONG_PRESS_MS = "long_press_ms";
    public static final String KEY_KEY_RADIUS = "key_radius";
    public static final String KEY_KEY_SHADOW = "key_shadow";
    public static final String KEY_KEY_TEXT_SIZE = "key_text_size";
    public static final String KEY_SPACE_LABEL = "space_label";
    public static final String KEY_SUGGESTION_BAR = "suggestion_bar";
    public static final String KEY_AUTO_CORRECT = "auto_correct";
    public static final String KEY_BACKSPACE_UNDO_AUTOCORRECT = "backspace_undo_autocorrect";
    public static final String KEY_SPACE_CURSOR = "space_cursor";
    public static final String KEY_JP_LAYOUT = "jp_layout";
    public static final String KEY_JP_KANA = "jp_kana";
    public static final String KEY_JP_KANA_HINTS = "jp_kana_hints";
    public static final String KEY_JP_TRI_STATE = "jp_tri_state";
    public static final String KEY_JP_QWERTY_ALPHABET = "jp_qwerty_alphabet";
    public static final String KEY_JP_HALF_SPACE = "jp_half_width_space";
    public static final String KEY_JP_FLICK_SENSITIVITY = "jp_flick_sensitivity";
    public static final String KEY_NEXT_WORD = "next_word_prediction";
    public static final String KEY_EMOJI_RECENTS_ENABLED = "emoji_recents_enabled";
    public static final String KEY_CLIPBOARD_HISTORY = "clipboard_history";
    public static final String KEY_CLIPBOARD_ITEMS = "clipboard_items";
    public static final String KEY_CLIPBOARD_ENTRIES = "clipboard_entries";
    public static final String KEY_SCREENSHOT_PERMISSION_ASKED = "screenshot_permission_asked";
    public static final String KEY_TOOLBAR_ORDER = "toolbar_order";
    public static final String KEY_TOOLBAR_ENABLED = "toolbar_enabled";
    private static final String KEY_TOOLBAR_RECENT_MIGRATED = "toolbar_recent_migrated";
    public static final String KEY_EMOJI_SIZE = "emoji_size";
    public static final String KEY_ONE_HANDED = "one_handed";
    public static final String KEY_NUMBER_ROW_PASSWORDS = "number_row_passwords";
    public static final String KEY_EMOJI_KEY = "emoji_key";
    public static final String KEY_LANGUAGE_SWITCH_KEY = "language_switch_key";
    public static final String KEY_COMMA_KEY = "comma_key";
    public static final String KEY_PERIOD_KEY = "period_key";
    public static final String KEY_LONG_PRESS_SYMBOLS = "long_press_symbols";
    public static final String KEY_SPELL_CHECK = "spell_check";
    public static final String KEY_AUTO_SPACE_PUNCT = "auto_space_punctuation";
    public static final String KEY_FILTER_OFFENSIVE = "filter_offensive";
    public static final String KEY_EMOJI_SUGGESTIONS = "emoji_suggestions";
    public static final String KEY_EMOJI_ON_SYMBOLS = "emoji_on_symbols";
    public static final String KEY_CLIPBOARD_SUGGESTIONS = "clipboard_suggestions";
    public static final String KEY_CLIPBOARD_ADDRESSES = "clipboard_addresses";
    public static final String KEY_CUSTOM_BG = "custom_bg";

    public static final String ONE_HANDED_OFF = "off";
    public static final String ONE_HANDED_LEFT = "left";
    public static final String ONE_HANDED_RIGHT = "right";

    public static final String TOOLBAR_MENU = "menu";
    public static final String TOOLBAR_RECENT = "recent";
    public static final String TOOLBAR_EMOJI = "emoji";
    public static final String TOOLBAR_CLIPBOARD = "clipboard";
    public static final String TOOLBAR_EDIT = "edit";
    public static final String TOOLBAR_RESIZE = "resize";
    public static final String TOOLBAR_SETTINGS = "settings";
    public static final String TOOLBAR_HIDE = "hide";
    public static final String TOOLBAR_LANGUAGES = "languages";
    public static final String TOOLBAR_UNDO = "undo";
    public static final String TOOLBAR_ONE_HANDED = "one_handed";
    public static final String TOOLBAR_THEME = "theme";
    public static final String TOOLBAR_GIF = "gif";
    public static final String TOOLBAR_STICKER = "sticker";
    public static final String[] TOOLBAR_ALL = {
        TOOLBAR_MENU,
        TOOLBAR_RECENT,
        TOOLBAR_EMOJI,
        TOOLBAR_CLIPBOARD,
        TOOLBAR_EDIT,
        TOOLBAR_RESIZE,
        TOOLBAR_SETTINGS,
        TOOLBAR_HIDE,
        TOOLBAR_LANGUAGES,
        TOOLBAR_UNDO,
        TOOLBAR_ONE_HANDED,
        TOOLBAR_THEME,
        TOOLBAR_GIF,
        TOOLBAR_STICKER
    };
    private static final String TOOLBAR_DEFAULT =
            "menu,recent,emoji,clipboard,edit,resize,settings,hide";

    private static final int CLIPBOARD_LIMIT = 24;
    private static final int CLIPBOARD_TEXT_LIMIT = 4000;

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String THEME_AMOLED = "amoled";
    public static final String THEME_MINT = "mint";
    public static final String THEME_LAVENDER = "lavender";
    public static final String THEME_SUNSET = "sunset";
    public static final String THEME_OCEAN = "ocean";
    public static final String THEME_ROSE = "rose";
    public static final String THEME_CUSTOM = "custom";

    public static final String SPACE_LABEL_LANGUAGE = "language";
    public static final String SPACE_LABEL_SPACE = "space";

    public static final String JP_LAYOUT_12KEY = "12key";
    public static final String JP_LAYOUT_QWERTY = "qwerty";
    public static final String JP_LAYOUT_NUMBER = "number";

    public static final String JP_KANA_HIRAGANA = "hiragana";
    public static final String JP_KANA_KATAKANA = "katakana";
    public static final String JP_KANA_HALFWIDTH = "halfwidth";

    private Prefs() {}

    private static SharedPreferences sp(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static List<String> getEnabledLanguages(Context context) {
        String raw = sp(context).getString(KEY_LANGUAGES, "en,es,pt,ru,ko,ja");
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

    private static final String KEY_LANGUAGE_LAYOUT_PREFIX = "language_layout_";

    /** Effective layout for a language, honoring a per-language layout choice. */
    public static int getLanguageLayout(Context context, Language language) {
        if (language == null) {
            return Language.LAYOUT_LATIN;
        }
        if (!Language.supportsLayoutChoice(language)) {
            return language.layout;
        }
        int stored =
                sp(context).getInt(KEY_LANGUAGE_LAYOUT_PREFIX + language.code, language.layout);
        return Language.isLayoutAllowed(language, stored) ? stored : language.layout;
    }

    public static void setLanguageLayout(Context context, String code, int layout) {
        Language language = Language.get(code);
        if (language == null) {
            return;
        }
        if (!Language.supportsLayoutChoice(language)) {
            sp(context).edit().remove(KEY_LANGUAGE_LAYOUT_PREFIX + code).apply();
            return;
        }
        if (!Language.isLayoutAllowed(language, layout)) {
            sp(context).edit().remove(KEY_LANGUAGE_LAYOUT_PREFIX + code).apply();
            return;
        }
        if (layout == language.layout) {
            sp(context).edit().remove(KEY_LANGUAGE_LAYOUT_PREFIX + code).apply();
        } else {
            sp(context).edit().putInt(KEY_LANGUAGE_LAYOUT_PREFIX + code, layout).apply();
        }
    }

    public static String getTheme(Context context) {
        return sp(context).getString(KEY_THEME, THEME_LIGHT);
    }

    public static void setTheme(Context context, String theme) {
        sp(context).edit().putString(KEY_THEME, theme).apply();
    }

    public static int getAccent(Context context) {
        return sp(context).getInt(KEY_ACCENT, 0xFF5E97F6);
    }

    public static void setAccent(Context context, int color) {
        sp(context).edit().putInt(KEY_ACCENT, color).apply();
    }

    public static int getKeyboardHeight(Context context) {
        int height = sp(context).getInt(KEY_HEIGHT, 340);
        return Util.clamp(height, 170, 400);
    }

    public static void setKeyboardHeight(Context context, int heightDp) {
        sp(context).edit().putInt(KEY_HEIGHT, Util.clamp(heightDp, 170, 400)).apply();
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

    public static int getLongPressMs(Context context) {
        return Util.clamp(sp(context).getInt(KEY_LONG_PRESS_MS, 300), 200, 900);
    }

    public static void setLongPressMs(Context context, int ms) {
        sp(context).edit().putInt(KEY_LONG_PRESS_MS, Util.clamp(ms, 200, 900)).apply();
    }

    public static int getKeyRadius(Context context) {
        return Util.clamp(sp(context).getInt(KEY_KEY_RADIUS, 12), 0, 18);
    }

    public static void setKeyRadius(Context context, int radius) {
        sp(context).edit().putInt(KEY_KEY_RADIUS, Util.clamp(radius, 0, 18)).apply();
    }

    public static boolean getKeyShadow(Context context) {
        return sp(context).getBoolean(KEY_KEY_SHADOW, false);
    }

    public static void setKeyShadow(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_KEY_SHADOW, value).apply();
    }

    public static int getKeyTextSize(Context context) {
        return Util.clamp(sp(context).getInt(KEY_KEY_TEXT_SIZE, 21), 16, 30);
    }

    public static void setKeyTextSize(Context context, int size) {
        sp(context).edit().putInt(KEY_KEY_TEXT_SIZE, Util.clamp(size, 16, 30)).apply();
    }

    public static String getSpaceLabelMode(Context context) {
        return sp(context).getString(KEY_SPACE_LABEL, SPACE_LABEL_LANGUAGE);
    }

    public static void setSpaceLabelMode(Context context, String mode) {
        sp(context).edit().putString(KEY_SPACE_LABEL, mode).apply();
    }

    public static boolean isSuggestionBarVisible(Context context) {
        return sp(context).getBoolean(KEY_SUGGESTION_BAR, true);
    }

    public static void setSuggestionBarVisible(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SUGGESTION_BAR, value).apply();
    }

    public static boolean isAutoCorrectEnabled(Context context) {
        return sp(context).getBoolean(KEY_AUTO_CORRECT, false);
    }

    public static void setAutoCorrectEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_AUTO_CORRECT, value).apply();
    }

    public static boolean isBackspaceUndoAutocorrect(Context context) {
        return sp(context).getBoolean(KEY_BACKSPACE_UNDO_AUTOCORRECT, false);
    }

    public static void setBackspaceUndoAutocorrect(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_BACKSPACE_UNDO_AUTOCORRECT, value).apply();
    }

    public static boolean isSpaceCursorEnabled(Context context) {
        return sp(context).getBoolean(KEY_SPACE_CURSOR, true);
    }

    public static void setSpaceCursorEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SPACE_CURSOR, value).apply();
    }

    public static boolean isJapaneseQwerty(Context context) {
        return JP_LAYOUT_QWERTY.equals(getJapaneseLayout(context));
    }

    public static void setJapaneseQwerty(Context context, boolean qwerty) {
        setJapaneseLayout(context, qwerty ? JP_LAYOUT_QWERTY : JP_LAYOUT_12KEY);
    }

    public static String getJapaneseLayout(Context context) {
        String layout = sp(context).getString(KEY_JP_LAYOUT, JP_LAYOUT_12KEY);
        if (JP_LAYOUT_QWERTY.equals(layout)) {
            return JP_LAYOUT_QWERTY;
        }
        // Older builds stored "number" as a main layout; the digit keypad is
        // now a tri-state mode instead of a separate main layout.
        return JP_LAYOUT_12KEY;
    }

    public static void setJapaneseLayout(Context context, String layout) {
        if (!JP_LAYOUT_QWERTY.equals(layout)) {
            layout = JP_LAYOUT_12KEY;
        }
        sp(context).edit().putString(KEY_JP_LAYOUT, layout).apply();
    }

    public static boolean getJapaneseQwertyAlphabet(Context context) {
        return sp(context).getBoolean(KEY_JP_QWERTY_ALPHABET, true);
    }

    public static void setJapaneseQwertyAlphabet(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_JP_QWERTY_ALPHABET, value).apply();
    }

    public static boolean getJapaneseTriState(Context context) {
        return sp(context).getBoolean(KEY_JP_TRI_STATE, true);
    }

    public static void setJapaneseTriState(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_JP_TRI_STATE, value).apply();
    }

    public static boolean getJapaneseHalfWidthSpace(Context context) {
        return sp(context).getBoolean(KEY_JP_HALF_SPACE, false);
    }

    public static void setJapaneseHalfWidthSpace(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_JP_HALF_SPACE, value).apply();
    }

    public static int getJapaneseFlickSensitivity(Context context) {
        return Util.clamp(sp(context).getInt(KEY_JP_FLICK_SENSITIVITY, 16), 8, 32);
    }

    public static void setJapaneseFlickSensitivity(Context context, int dp) {
        sp(context).edit().putInt(KEY_JP_FLICK_SENSITIVITY, Util.clamp(dp, 8, 32)).apply();
    }

    public static String getJapaneseKanaMode(Context context) {
        String mode = sp(context).getString(KEY_JP_KANA, JP_KANA_HIRAGANA);
        if (JP_KANA_KATAKANA.equals(mode) || JP_KANA_HALFWIDTH.equals(mode)) {
            return mode;
        }
        return JP_KANA_HIRAGANA;
    }

    public static void setJapaneseKanaMode(Context context, String mode) {
        sp(context).edit().putString(KEY_JP_KANA, mode).apply();
    }

    public static boolean isNextWordEnabled(Context context) {
        return sp(context).getBoolean(KEY_NEXT_WORD, true);
    }

    public static void setNextWordEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_NEXT_WORD, value).apply();
    }

    public static boolean areEmojiRecentsEnabled(Context context) {
        return sp(context).getBoolean(KEY_EMOJI_RECENTS_ENABLED, true);
    }

    public static void setEmojiRecentsEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_EMOJI_RECENTS_ENABLED, value).apply();
    }

    public static boolean isClipboardHistoryEnabled(Context context) {
        return sp(context).getBoolean(KEY_CLIPBOARD_HISTORY, true);
    }

    public static void setClipboardHistoryEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_CLIPBOARD_HISTORY, value).apply();
    }

    public static boolean getJapaneseKanaHints(Context context) {
        return sp(context).getBoolean(KEY_JP_KANA_HINTS, false);
    }

    public static void setJapaneseKanaHints(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_JP_KANA_HINTS, value).apply();
    }

    public static boolean isToolbarItemKnown(String id) {
        if (id == null) {
            return false;
        }
        for (String item : TOOLBAR_ALL) {
            if (item.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> parseToolbar(String raw, boolean enabledList) {
        List<String> result = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            for (String part : raw.split(",")) {
                String id = part.trim();
                if (isToolbarItemKnown(id) && !result.contains(id)) {
                    result.add(id);
                }
            }
        }
        if (enabledList) {
            return result;
        }
        for (String item : TOOLBAR_ALL) {
            if (!result.contains(item)) {
                result.add(item);
            }
        }
        return result;
    }

    private static void saveToolbar(
            Context context, String key, List<String> items, boolean enabledList) {
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            if (!isToolbarItemKnown(item) || (enabledList && !isToolbarItemKnown(item))) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(item);
        }
        sp(context).edit().putString(key, sb.toString()).apply();
    }

    private static List<String> parseStoredToolbar(String raw) {
        List<String> result = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            for (String part : raw.split(",")) {
                String id = part.trim();
                if (isToolbarItemKnown(id) && !result.contains(id)) {
                    result.add(id);
                }
            }
        }
        return result;
    }

    private static void insertToolbarRecent(List<String> items) {
        if (items.contains(TOOLBAR_RECENT)) {
            return;
        }
        int menuIndex = items.indexOf(TOOLBAR_MENU);
        items.add(menuIndex >= 0 ? menuIndex + 1 : 0, TOOLBAR_RECENT);
    }

    /** Adds the recent-emoji bar to existing installations once. */
    private static void migrateToolbarRecent(Context context) {
        SharedPreferences prefs = sp(context);
        if (prefs.getBoolean(KEY_TOOLBAR_RECENT_MIGRATED, false)) {
            return;
        }
        List<String> order =
                parseStoredToolbar(prefs.getString(KEY_TOOLBAR_ORDER, TOOLBAR_DEFAULT));
        List<String> enabled =
                parseStoredToolbar(prefs.getString(KEY_TOOLBAR_ENABLED, TOOLBAR_DEFAULT));
        insertToolbarRecent(order);
        insertToolbarRecent(enabled);
        saveToolbar(context, KEY_TOOLBAR_ORDER, order, false);
        saveToolbar(context, KEY_TOOLBAR_ENABLED, enabled, true);
        prefs.edit().putBoolean(KEY_TOOLBAR_RECENT_MIGRATED, true).apply();
    }

    public static List<String> getToolbarOrder(Context context) {
        migrateToolbarRecent(context);
        String raw = sp(context).getString(KEY_TOOLBAR_ORDER, TOOLBAR_DEFAULT);
        return parseToolbar(raw, false);
    }

    public static void setToolbarOrder(Context context, List<String> order) {
        // Always persist every known item once, in the requested order.
        List<String> normalized = new ArrayList<String>();
        if (order != null) {
            for (String id : order) {
                if (isToolbarItemKnown(id) && !normalized.contains(id)) {
                    normalized.add(id);
                }
            }
        }
        for (String id : TOOLBAR_ALL) {
            if (!normalized.contains(id)) {
                normalized.add(id);
            }
        }
        saveToolbar(context, KEY_TOOLBAR_ORDER, normalized, false);
    }

    public static List<String> getToolbarEnabled(Context context) {
        migrateToolbarRecent(context);
        String raw = sp(context).getString(KEY_TOOLBAR_ENABLED, TOOLBAR_DEFAULT);
        return parseToolbar(raw, true);
    }

    /**
     * Pins a toolbar item and moves it to the given index among visible toolbar items (excluding
     * the dragged item itself). "Recent" is a separate bar and is not part of the toolbar row.
     */
    public static void reorderToolbarItem(Context context, String item, int visibleIndex) {
        if (!isToolbarItemKnown(item)) {
            return;
        }
        List<String> order = getToolbarOrder(context);
        List<String> enabled = getToolbarEnabled(context);
        order.remove(item);
        enabled.remove(item);
        List<String> visible = new ArrayList<String>();
        for (String id : order) {
            if (TOOLBAR_RECENT.equals(id)) {
                continue;
            }
            if (enabled.contains(id) && !id.equals(item)) {
                visible.add(id);
            }
        }
        int index = Util.clamp(visibleIndex, 0, visible.size());
        String anchor = index < visible.size() ? visible.get(index) : null;
        int insertAt;
        if (anchor != null) {
            insertAt = order.indexOf(anchor);
        } else if (!visible.isEmpty()) {
            insertAt = order.indexOf(visible.get(visible.size() - 1)) + 1;
        } else {
            insertAt = order.size();
        }
        if (insertAt < 0 || insertAt > order.size()) {
            insertAt = order.size();
        }
        order.add(insertAt, item);
        if (!TOOLBAR_RECENT.equals(item)) {
            // Keep the item enabled when dropped onto the toolbar.
            // (Recent is controlled separately as its own bar.)
        }
        enabled.add(item);
        setToolbarOrder(context, order);
        setToolbarEnabled(context, enabled);
    }

    public static void setToolbarEnabled(Context context, List<String> enabled) {
        saveToolbar(context, KEY_TOOLBAR_ENABLED, enabled, true);
    }

    /** Ordered list of toolbar ids that should currently be rendered. */
    public static List<String> getToolbarItems(Context context) {
        List<String> enabled = getToolbarEnabled(context);
        List<String> result = new ArrayList<String>();
        for (String id : getToolbarOrder(context)) {
            if (enabled.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    public static int getEmojiSize(Context context) {
        return Util.clamp(sp(context).getInt(KEY_EMOJI_SIZE, 24), 16, 36);
    }

    public static void setEmojiSize(Context context, int spValue) {
        sp(context).edit().putInt(KEY_EMOJI_SIZE, Util.clamp(spValue, 16, 36)).apply();
    }

    public static String getOneHanded(Context context) {
        String mode = sp(context).getString(KEY_ONE_HANDED, ONE_HANDED_OFF);
        if (ONE_HANDED_LEFT.equals(mode) || ONE_HANDED_RIGHT.equals(mode)) {
            return mode;
        }
        return ONE_HANDED_OFF;
    }

    public static void setOneHanded(Context context, String mode) {
        if (!ONE_HANDED_LEFT.equals(mode) && !ONE_HANDED_RIGHT.equals(mode)) {
            mode = ONE_HANDED_OFF;
        }
        sp(context).edit().putString(KEY_ONE_HANDED, mode).apply();
    }

    public static boolean getNumberRowPasswords(Context context) {
        return sp(context).getBoolean(KEY_NUMBER_ROW_PASSWORDS, false);
    }

    public static void setNumberRowPasswords(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_NUMBER_ROW_PASSWORDS, value).apply();
    }

    public static boolean isEmojiKeyEnabled(Context context) {
        return sp(context).getBoolean(KEY_EMOJI_KEY, false);
    }

    public static void setEmojiKeyEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_EMOJI_KEY, value).apply();
    }

    public static boolean isLanguageSwitchKeyEnabled(Context context) {
        return sp(context).getBoolean(KEY_LANGUAGE_SWITCH_KEY, true);
    }

    public static void setLanguageSwitchKeyEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_LANGUAGE_SWITCH_KEY, value).apply();
    }

    public static boolean isCommaKeyEnabled(Context context) {
        return sp(context).getBoolean(KEY_COMMA_KEY, true);
    }

    public static void setCommaKeyEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_COMMA_KEY, value).apply();
    }

    public static boolean isPeriodKeyEnabled(Context context) {
        return sp(context).getBoolean(KEY_PERIOD_KEY, true);
    }

    public static void setPeriodKeyEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_PERIOD_KEY, value).apply();
    }

    public static boolean isLongPressSymbolsEnabled(Context context) {
        return sp(context).getBoolean(KEY_LONG_PRESS_SYMBOLS, true);
    }

    public static void setLongPressSymbolsEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_LONG_PRESS_SYMBOLS, value).apply();
    }

    public static boolean isSpellCheckEnabled(Context context) {
        return sp(context).getBoolean(KEY_SPELL_CHECK, true);
    }

    public static void setSpellCheckEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SPELL_CHECK, value).apply();
    }

    public static boolean isAutoSpaceAfterPunctuation(Context context) {
        return sp(context).getBoolean(KEY_AUTO_SPACE_PUNCT, false);
    }

    public static void setAutoSpaceAfterPunctuation(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_AUTO_SPACE_PUNCT, value).apply();
    }

    public static boolean isFilterOffensiveEnabled(Context context) {
        return sp(context).getBoolean(KEY_FILTER_OFFENSIVE, false);
    }

    public static void setFilterOffensiveEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_FILTER_OFFENSIVE, value).apply();
    }

    public static boolean isEmojiSuggestionsEnabled(Context context) {
        return sp(context).getBoolean(KEY_EMOJI_SUGGESTIONS, true);
    }

    public static void setEmojiSuggestionsEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_EMOJI_SUGGESTIONS, value).apply();
    }

    public static boolean isEmojiOnSymbolsEnabled(Context context) {
        return sp(context).getBoolean(KEY_EMOJI_ON_SYMBOLS, false);
    }

    public static void setEmojiOnSymbolsEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_EMOJI_ON_SYMBOLS, value).apply();
    }

    public static boolean isClipboardSuggestionsEnabled(Context context) {
        return sp(context).getBoolean(KEY_CLIPBOARD_SUGGESTIONS, false);
    }

    public static void setClipboardSuggestionsEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_CLIPBOARD_SUGGESTIONS, value).apply();
    }

    public static boolean isClipboardAddressesEnabled(Context context) {
        return sp(context).getBoolean(KEY_CLIPBOARD_ADDRESSES, true);
    }

    public static void setClipboardAddressesEnabled(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_CLIPBOARD_ADDRESSES, value).apply();
    }

    public static int getCustomBackground(Context context) {
        return sp(context).getInt(KEY_CUSTOM_BG, 0xFF1F2933);
    }

    public static void setCustomBackground(Context context, int color) {
        sp(context).edit().putInt(KEY_CUSTOM_BG, color).apply();
    }

    public static void resetAll(Context context) {
        sp(context).edit().clear().apply();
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
        if (emoji == null || emoji.length() == 0 || !areEmojiRecentsEnabled(context)) {
            return;
        }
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

    public static void clearEmojiRecents(Context context) {
        sp(context).edit().remove(KEY_EMOJI_RECENTS).apply();
    }

    public static List<String> getClipboardHistory(Context context) {
        List<String> result = new ArrayList<String>();
        for (ClipboardEntry entry : getClipboardEntries(context)) {
            if (entry.isText() && entry.text != null && entry.text.length() > 0) {
                result.add(entry.text);
            }
        }
        return result;
    }

    public static boolean wasScreenshotPermissionAsked(Context context) {
        return sp(context).getBoolean(KEY_SCREENSHOT_PERMISSION_ASKED, false);
    }

    public static void setScreenshotPermissionAsked(Context context, boolean value) {
        sp(context).edit().putBoolean(KEY_SCREENSHOT_PERMISSION_ASKED, value).apply();
    }

    public static List<ClipboardEntry> getClipboardEntries(Context context) {
        List<ClipboardEntry> result = new ArrayList<ClipboardEntry>();
        String raw = sp(context).getString(KEY_CLIPBOARD_ENTRIES, "");
        if (raw != null && raw.length() > 0) {
            try {
                org.json.JSONArray array = new org.json.JSONArray(raw);
                for (int i = 0; i < array.length(); i++) {
                    org.json.JSONObject object = array.optJSONObject(i);
                    if (object != null) {
                        long time = object.optLong("time", 0L);
                        int type = object.optInt("type", ClipboardEntry.TYPE_TEXT);
                        if (type == ClipboardEntry.TYPE_IMAGE) {
                            ClipboardEntry entry =
                                    ClipboardEntry.image(
                                            object.optString("path", ""),
                                            object.optString("mime", "image/*"),
                                            null,
                                            time);
                            if (entry != null) {
                                result.add(entry);
                            }
                        } else {
                            ClipboardEntry entry =
                                    ClipboardEntry.text(object.optString("text", ""), time);
                            if (entry != null) {
                                result.add(entry);
                            }
                        }
                    } else {
                        ClipboardEntry entry = ClipboardEntry.text(array.optString(i, ""));
                        if (entry != null) {
                            result.add(entry);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        } else {
            // Migrate the old text-only history key once.
            String legacy = sp(context).getString(KEY_CLIPBOARD_ITEMS, "");
            if (legacy != null && legacy.length() > 0) {
                try {
                    org.json.JSONArray array = new org.json.JSONArray(legacy);
                    for (int i = 0; i < array.length(); i++) {
                        ClipboardEntry entry = ClipboardEntry.text(array.optString(i, ""));
                        if (entry != null) {
                            result.add(entry);
                        }
                    }
                } catch (Exception ignored) {
                }
                saveClipboardEntries(context, result);
                sp(context).edit().remove(KEY_CLIPBOARD_ITEMS).apply();
            }
        }
        Collections.sort(
                result,
                new Comparator<ClipboardEntry>() {
                    @Override
                    public int compare(ClipboardEntry first, ClipboardEntry second) {
                        if (first.time == second.time) {
                            return 0;
                        }
                        return first.time > second.time ? -1 : 1;
                    }
                });
        return result;
    }

    private static void saveClipboardEntries(Context context, List<ClipboardEntry> items) {
        org.json.JSONArray array = new org.json.JSONArray();
        for (ClipboardEntry entry : items) {
            if (entry == null) {
                continue;
            }
            try {
                org.json.JSONObject object = new org.json.JSONObject();
                if (entry.isImage()) {
                    object.put("type", ClipboardEntry.TYPE_IMAGE);
                    object.put("path", entry.path == null ? "" : entry.path);
                    object.put("mime", entry.mime == null ? "image/*" : entry.mime);
                } else {
                    object.put("type", ClipboardEntry.TYPE_TEXT);
                    object.put("text", entry.text == null ? "" : entry.text);
                }
                object.put("time", entry.time);
                array.put(object);
            } catch (Exception ignored) {
            }
        }
        sp(context).edit().putString(KEY_CLIPBOARD_ENTRIES, array.toString()).apply();
    }

    private static void trimClipboardEntries(Context context, List<ClipboardEntry> items) {
        while (items.size() > CLIPBOARD_LIMIT) {
            ClipboardEntry removed = items.remove(items.size() - 1);
            if (removed.isImage() && removed.path != null && !hasImagePath(items, removed.path)) {
                ClipboardImageStore.delete(removed.path);
            }
        }
    }

    private static boolean hasImagePath(List<ClipboardEntry> items, String path) {
        for (ClipboardEntry item : items) {
            if (item != null && item.isImage() && path.equals(item.path)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasClipboardText(Context context, String text) {
        if (context == null || text == null || text.length() == 0) {
            return false;
        }
        String item =
                text.length() > CLIPBOARD_TEXT_LIMIT
                        ? text.substring(0, CLIPBOARD_TEXT_LIMIT)
                        : text;
        for (ClipboardEntry entry : getClipboardEntries(context)) {
            if (entry != null && entry.isText() && item.equals(entry.text)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasClipboardImage(Context context, String path) {
        if (context == null || path == null || path.length() == 0) {
            return false;
        }
        for (ClipboardEntry entry : getClipboardEntries(context)) {
            if (entry != null && entry.isImage() && path.equals(entry.path)) {
                return true;
            }
        }
        return false;
    }

    public static void addClipboardItem(Context context, String text) {
        addClipboardItem(context, text, System.currentTimeMillis());
    }

    public static void addClipboardItem(Context context, String text, long time) {
        if (!isClipboardHistoryEnabled(context) || text == null || text.length() == 0) {
            return;
        }
        String item =
                text.length() > CLIPBOARD_TEXT_LIMIT
                        ? text.substring(0, CLIPBOARD_TEXT_LIMIT)
                        : text;
        ClipboardEntry entry = ClipboardEntry.text(item, time);
        if (entry == null) {
            return;
        }
        List<ClipboardEntry> items = getClipboardEntries(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            ClipboardEntry existing = items.get(i);
            if (existing.isText() && item.equals(existing.text)) {
                items.remove(i);
            }
        }
        insertClipboardEntry(items, entry);
        trimClipboardEntries(context, items);
        saveClipboardEntries(context, items);
    }

    public static void addClipboardImage(Context context, String path, String mime) {
        addClipboardImage(context, path, mime, System.currentTimeMillis());
    }

    public static void addClipboardImage(Context context, String path, String mime, long time) {
        if (!isClipboardHistoryEnabled(context) || path == null || path.length() == 0) {
            return;
        }
        ClipboardEntry entry = ClipboardEntry.image(path, mime, null, time);
        if (entry == null) {
            return;
        }
        List<ClipboardEntry> items = getClipboardEntries(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            ClipboardEntry existing = items.get(i);
            if (existing.isImage() && existing.path != null && existing.path.equals(entry.path)) {
                items.remove(i);
            }
        }
        insertClipboardEntry(items, entry);
        trimClipboardEntries(context, items);
        saveClipboardEntries(context, items);
    }

    private static void insertClipboardEntry(List<ClipboardEntry> items, ClipboardEntry entry) {
        int index = 0;
        while (index < items.size() && items.get(index).time > entry.time) {
            index++;
        }
        items.add(index, entry);
    }

    public static void removeClipboardEntry(Context context, ClipboardEntry entry) {
        if (entry == null) {
            return;
        }
        List<ClipboardEntry> items = getClipboardEntries(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).equals(entry)) {
                items.remove(i);
            }
        }
        if (entry.isImage() && entry.path != null && !hasImagePath(items, entry.path)) {
            ClipboardImageStore.delete(entry.path);
        }
        saveClipboardEntries(context, items);
    }

    public static void removeClipboardItem(Context context, String text) {
        if (text == null) {
            return;
        }
        List<ClipboardEntry> items = getClipboardEntries(context);
        for (int i = items.size() - 1; i >= 0; i--) {
            ClipboardEntry existing = items.get(i);
            if (existing.isText() && text.equals(existing.text)) {
                items.remove(i);
            }
        }
        saveClipboardEntries(context, items);
    }

    public static void clearClipboardHistory(Context context) {
        sp(context).edit().remove(KEY_CLIPBOARD_ENTRIES).remove(KEY_CLIPBOARD_ITEMS).apply();
        ClipboardImageStore.clearAll(context);
    }
}
