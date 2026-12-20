package com.elgabo45.multikeyboard;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.ui.Theme;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.List;

/** Renders a non-interactive preview of the physical layout selected for one language. */
public final class KeyboardLayoutPreview {

    private final Context context;
    private final Theme theme;
    private Typeface bopomofoTypeface;
    private boolean bopomofoTypefaceLoaded;

    public KeyboardLayoutPreview(Context context, Theme theme) {
        this.context = context;
        this.theme = theme;
    }

    public View create(Language base, int layout) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView label = new TextView(context);
        label.setText(R.string.languages_layout_preview);
        label.setTextSize(13);
        label.setTextColor(Util.withAlpha(theme.keyText, 160));
        label.setPadding(dp(24), dp(6), dp(24), dp(8));
        root.addView(label);

        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable background = new GradientDrawable();
        background.setColor(theme.keyboardBg);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), theme.divider);
        box.setBackgroundDrawable(background);
        LinearLayout.LayoutParams boxParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxParams.setMargins(dp(24), 0, dp(24), dp(16));
        root.addView(box, boxParams);

        Language previewLanguage = base.withLayout(layout);
        KeyboardLayout.Options options = previewOptions(previewLanguage);
        List<KeyboardLayout.Row> rows;
        try {
            rows =
                    KeyboardLayout.build(
                            previewLanguage, KeyboardLayout.MODE_LETTERS, false, options);
        } catch (RuntimeException error) {
            rows = new ArrayList<KeyboardLayout.Row>();
        }
        Typeface font = loadBopomofoTypeface();
        for (KeyboardLayout.Row row : rows) {
            addRow(box, row, previewLanguage, font);
        }
        return root;
    }

    private KeyboardLayout.Options previewOptions(Language language) {
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.japaneseQwerty = Prefs.JP_LAYOUT_QWERTY.equals(Prefs.getJapaneseLayout(context));
        options.spaceLabel =
                language.layout == Language.LAYOUT_JAPANESE ? "空白" : language.nativeName;
        options.emojiKey = true;
        options.languageKey = true;
        options.commaKey = true;
        options.periodKey = true;
        options.longPressSymbols = true;
        return options;
    }

    private void addRow(
            LinearLayout parent, KeyboardLayout.Row row, Language language, Typeface bopomofoFont) {
        LinearLayout rowView = new LinearLayout(context);
        rowView.setOrientation(LinearLayout.HORIZONTAL);
        rowView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, dp(2), 0, dp(2));
        parent.addView(rowView, rowParams);

        if (row.leftPad > 0) {
            rowView.addView(spacer(row.leftPad));
        }
        for (Key key : row.keys) {
            rowView.addView(createKeyPreview(key, language, bopomofoFont));
        }
        if (row.rightPad > 0) {
            rowView.addView(spacer(row.rightPad));
        }
    }

    private View createKeyPreview(Key key, Language language, Typeface bopomofoFont) {
        boolean special = isSpecialKey(key);
        TextView view = new TextView(context);
        view.setText(previewLabel(key, language));
        view.setTextSize(key.type == Key.TYPE_CHAR ? 12 : 10);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(special ? theme.specialKeyText : theme.keyText);
        view.setPadding(dp(1), dp(7), dp(1), dp(7));
        view.setSingleLine(true);
        if (bopomofoFont != null && containsBopomofo(view.getText())) {
            view.setTypeface(bopomofoFont);
        }
        GradientDrawable background = new GradientDrawable();
        background.setColor(special ? theme.specialKeyBg : theme.keyBg);
        background.setCornerRadius(dp(6));
        view.setBackgroundDrawable(background);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, dp(34), key.weight <= 0 ? 1f : key.weight);
        params.setMargins(dp(2), 0, dp(2), 0);
        view.setLayoutParams(params);
        return view;
    }

    private Typeface loadBopomofoTypeface() {
        if (!bopomofoTypefaceLoaded) {
            bopomofoTypefaceLoaded = true;
            try {
                bopomofoTypeface =
                        Typeface.createFromAsset(
                                context.getAssets(), "fonts/NotoSansBopomofo-Regular.ttf");
            } catch (RuntimeException ignored) {
                bopomofoTypeface = null;
            }
        }
        return bopomofoTypeface;
    }

    private static boolean containsBopomofo(CharSequence text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char value = text.charAt(i);
            if ((value >= 0x3100 && value <= 0x312F)
                    || (value >= 0x02C7 && value <= 0x02CB)
                    || value == 0x02CA
                    || value == 0x02D9) {
                return true;
            }
        }
        return false;
    }

    private View spacer(float weight) {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return view;
    }

    private static boolean isSpecialKey(Key key) {
        return key.type != Key.TYPE_CHAR
                && key.type != Key.TYPE_COMMA
                && key.type != Key.TYPE_PERIOD
                && key.type != Key.TYPE_SPACE
                && key.type != Key.TYPE_JP_PUNCT;
    }

    private static String previewLabel(Key key, Language language) {
        switch (key.type) {
            case Key.TYPE_SHIFT:
                return "Shift";
            case Key.TYPE_BACKSPACE:
                return "Del";
            case Key.TYPE_ENTER:
                return "Enter";
            case Key.TYPE_SPACE:
                return language != null && language.layout == Language.LAYOUT_JAPANESE
                        ? "空白"
                        : "Space";
            case Key.TYPE_SYMBOLS:
                return "?123";
            case Key.TYPE_ABC:
                return "ABC";
            case Key.TYPE_LANG:
                return "Lang";
            case Key.TYPE_EMOJI:
                return ":)";
            case Key.TYPE_LAYOUT_TOGGLE:
                return "あa1";
            case Key.TYPE_CURSOR_LEFT:
                return "<";
            case Key.TYPE_CURSOR_RIGHT:
                return ">";
            case Key.TYPE_UNDO:
                return "Undo";
            default:
                String label = key.displayLabel();
                if (label == null) return "";
                return label.length() > 6 ? label.substring(0, 6) : label;
        }
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
