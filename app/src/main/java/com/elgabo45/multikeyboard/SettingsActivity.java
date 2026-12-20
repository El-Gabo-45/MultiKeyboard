package com.elgabo45.multikeyboard;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.input.UserDictionary;
import com.elgabo45.multikeyboard.ui.FlowLayout;
import com.elgabo45.multikeyboard.ui.IconView;
import com.elgabo45.multikeyboard.ui.Theme;
import com.elgabo45.multikeyboard.ui.ToggleSwitch;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Gboard-style settings: a clean category list with focused sub-pages. */
public class SettingsActivity extends Activity {

    private static final int REQUEST_IMPORT = 4101;
    private static final String STATE_PAGE = "settings_page";

    private static final int PAGE_MAIN = 0;
    private static final int PAGE_SETUP = 1;
    private static final int PAGE_LANGUAGES = 2;
    private static final int PAGE_PREFERENCES = 3;
    private static final int PAGE_THEME = 4;
    private static final int PAGE_CORRECTIONS = 5;
    private static final int PAGE_KEYS = 6;
    private static final int PAGE_TOOLBAR = 7;
    private static final int PAGE_EMOJI = 8;
    private static final int PAGE_CLIPBOARD = 9;
    private static final int PAGE_JAPANESE = 10;
    private static final int PAGE_CHINESE = 11;
    private static final int PAGE_DICTIONARY = 12;
    private static final int PAGE_PRIVACY = 13;
    private static final int PAGE_ABOUT = 14;
    private static final int PAGE_LANGUAGE_OPTIONS = 15;
    private static final int PAGE_LANGUAGE_ADD = 16;
    private static final String STATE_LANGUAGE = "settings_language";

    private Theme theme;
    private int secondaryText;
    private float density;
    private int currentPage = PAGE_MAIN;
    private String selectedLanguageCode;
    private ScrollView scrollView;
    private TextView imeStatus;
    private TextView dictionaryStatus;
    private TextView importTarget;
    private UserDictionary userDictionary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        userDictionary = new UserDictionary(this);
        if (savedInstanceState != null) {
            currentPage = savedInstanceState.getInt(STATE_PAGE, PAGE_MAIN);
            selectedLanguageCode = savedInstanceState.getString(STATE_LANGUAGE);
        }
        // Show window first, build heavy view tree next frame to reduce open lag.
        applyTheme();
        View placeholder = new View(this);
        placeholder.setBackgroundColor(theme.keyboardBg);
        setContentView(placeholder);
        final ScrollView dummy = null;
        placeholder.post(
                new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            render(false);
                        }
                    }
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshImeStatus();
        refreshDictionaryStatus();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PAGE, currentPage);
        outState.putString(STATE_LANGUAGE, selectedLanguageCode);
    }

    @Override
    protected void onDestroy() {
        if (userDictionary != null) {
            userDictionary.close();
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (currentPage != PAGE_MAIN) {
            goBack();
        } else {
            super.onBackPressed();
        }
    }

    private void goBack() {
        if (currentPage == PAGE_LANGUAGE_OPTIONS || currentPage == PAGE_LANGUAGE_ADD) {
            currentPage = PAGE_LANGUAGES;
        } else {
            currentPage = PAGE_MAIN;
        }
        render(false);
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private GradientDrawable rounded(
            int color, float radiusDp, int strokeColor, int strokeWidthDp) {
        GradientDrawable drawable = rounded(color, radiusDp);
        drawable.setStroke(dp(strokeWidthDp), strokeColor);
        return drawable;
    }

    private StateListDrawable rowBackground() {
        StateListDrawable bg = new StateListDrawable();
        bg.addState(
                new int[] {android.R.attr.state_pressed},
                new ColorDrawable(Util.mix(theme.keyboardBg, theme.keyText, 0.08f)));
        bg.addState(new int[] {}, new ColorDrawable(Color.TRANSPARENT));
        return bg;
    }

    private int chipBackground() {
        return Util.mix(theme.keyboardBg, theme.keyText, 0.08f);
    }

    private int offTrackColor() {
        return Util.mix(theme.keyboardBg, theme.keyText, 0.12f);
    }

    private int offThumbColor() {
        return Util.mix(theme.keyboardBg, theme.keyText, 0.55f);
    }

    private void applyTheme() {
        theme = Theme.fromPrefs(this);
        secondaryText = Util.mix(theme.keyText, theme.keyboardBg, 0.38f);
        getWindow().setBackgroundDrawable(new ColorDrawable(theme.keyboardBg));
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.setStatusBarColor(this, theme.dark ? theme.keyboardBg : 0xFFDDE2EA);
        }
    }

    private void render(boolean preserveScroll) {
        int scrollY = preserveScroll && scrollView != null ? scrollView.getScrollY() : 0;
        applyTheme();
        imeStatus = null;
        dictionaryStatus = null;
        importTarget = null;
        scrollView = null;
        setContentView(buildContent());
        if (scrollY > 0 && scrollView != null) {
            final int target = scrollY;
            scrollView.post(
                    new Runnable() {
                        @Override
                        public void run() {
                            if (scrollView != null) {
                                scrollView.scrollTo(0, target);
                            }
                        }
                    });
        }
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.keyboardBg);
        addTopBar(root);

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(theme.keyboardBg);
        scrollView.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(36));
        scrollView.addView(
                content,
                new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(
                scrollView,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (currentPage == PAGE_MAIN) {
            buildMain(content);
        } else {
            buildPage(content);
        }
        return root;
    }

    private void addTopBar(LinearLayout root) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(6), dp(4), dp(6), 0);

        FrameLayout back = new FrameLayout(this);
        back.setClickable(true);
        back.setFocusable(true);
        back.setBackgroundDrawable(rowBackground());
        back.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (currentPage != PAGE_MAIN) {
                            goBack();
                        } else {
                            finish();
                        }
                    }
                });
        IconView icon = new IconView(this, IconView.BACK);
        icon.setColor(theme.keyText);
        back.addView(icon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(
                bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
    }

    private void addPageTitle(LinearLayout parent, String text) {
        TextView title = new TextView(this);
        title.setText(text);
        title.setTextSize(30);
        title.setTextColor(theme.keyText);
        title.setTypeface(Typeface.DEFAULT);
        title.setPadding(dp(24), dp(18), dp(24), dp(18));
        parent.addView(
                title,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addParagraph(LinearLayout parent, String text) {
        TextView body = new TextView(this);
        body.setText(text);
        body.setTextSize(14);
        body.setTextColor(secondaryText);
        body.setLineSpacing(dp(2), 1.1f);
        body.setPadding(dp(24), 0, dp(24), dp(18));
        parent.addView(
                body,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addGroupLabel(LinearLayout parent, String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(14);
        label.setTextColor(secondaryText);
        label.setPadding(dp(24), dp(18), dp(24), dp(8));
        parent.addView(
                label,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildMain(LinearLayout content) {
        addPageTitle(content, getString(R.string.settings_title));

        String summary = languagesSummary();
        addMainRow(
                content,
                IconView.KEYBOARD,
                getString(R.string.setup_title),
                getString(isImeEnabled() ? R.string.ime_enabled : R.string.ime_disabled),
                PAGE_SETUP);
        addMainRow(
                content,
                IconView.GLOBE,
                getString(R.string.languages_title),
                summary,
                PAGE_LANGUAGES);
        addMainRow(
                content,
                IconView.SLIDERS,
                getString(R.string.preferences_title),
                null,
                PAGE_PREFERENCES);
        addMainRow(content, IconView.PALETTE, getString(R.string.theme_label), null, PAGE_THEME);
        addMainRow(
                content,
                IconView.CHECK,
                getString(R.string.corrections_title),
                null,
                PAGE_CORRECTIONS);
        addMainRow(content, IconView.GRID, getString(R.string.keys_title), null, PAGE_KEYS);
        addMainRow(
                content, IconView.TOOLBAR, getString(R.string.toolbar_title), null, PAGE_TOOLBAR);
        addMainRow(
                content,
                IconView.CLIPBOARD,
                getString(R.string.clipboard_section_title),
                null,
                PAGE_CLIPBOARD);
        addMainRow(
                content,
                IconView.BOOK,
                getString(R.string.dictionary_title),
                null,
                PAGE_DICTIONARY);
        addMainRow(
                content,
                IconView.SMILEY,
                getString(R.string.emoji_section_title),
                null,
                PAGE_EMOJI);
        addMainRow(
                content,
                IconView.JAPANESE,
                getString(R.string.japanese_title),
                null,
                PAGE_JAPANESE);
        addMainRow(
                content, IconView.CHINESE, getString(R.string.chinese_title), null, PAGE_CHINESE);
        addMainRow(content, IconView.SHIELD, getString(R.string.privacy_title), null, PAGE_PRIVACY);
        addMainRow(content, IconView.INFO, getString(R.string.about_title), null, PAGE_ABOUT);
    }

    private String languagesSummary() {
        List<String> names = new ArrayList<String>();
        for (String code : Prefs.getEnabledLanguages(this)) {
            Language language = Language.get(code);
            if (language != null) {
                names.add(language.nativeName);
            }
        }
        return TextUtils.join(", ", names);
    }

    private void addMainRow(
            LinearLayout parent,
            int iconType,
            String titleText,
            String subtitleText,
            final int page) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(24), dp(16), dp(24), dp(16));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundDrawable(rowBackground());

        IconView icon = new IconView(this, iconType);
        icon.setColor(theme.keyText);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(26), dp(26));
        iconParams.setMargins(0, 0, dp(24), 0);
        row.addView(icon, iconParams);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextSize(18);
        title.setTextColor(theme.keyText);
        column.addView(title);
        if (!TextUtils.isEmpty(subtitleText)) {
            TextView subtitle = new TextView(this);
            subtitle.setText(subtitleText);
            subtitle.setTextSize(14);
            subtitle.setTextColor(secondaryText);
            subtitle.setPadding(0, dp(3), 0, 0);
            subtitle.setMaxLines(2);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            column.addView(subtitle);
        }
        row.addView(
                column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        currentPage = page;
                        render(false);
                    }
                });
        parent.addView(
                row,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildPage(LinearLayout content) {
        switch (currentPage) {
            case PAGE_SETUP:
                buildSetupPage(content);
                break;
            case PAGE_LANGUAGES:
                buildLanguagesPage(content);
                break;
            case PAGE_LANGUAGE_OPTIONS:
                buildLanguageOptionsPage(content);
                break;
            case PAGE_LANGUAGE_ADD:
                buildLanguageAddPage(content);
                break;
            case PAGE_PREFERENCES:
                buildPreferencesPage(content);
                break;
            case PAGE_THEME:
                buildThemePage(content);
                break;
            case PAGE_CORRECTIONS:
                buildCorrectionsPage(content);
                break;
            case PAGE_KEYS:
                buildKeysPage(content);
                break;
            case PAGE_TOOLBAR:
                buildToolbarPage(content);
                break;
            case PAGE_EMOJI:
                buildEmojiPage(content);
                break;
            case PAGE_CLIPBOARD:
                buildClipboardPage(content);
                break;
            case PAGE_JAPANESE:
                buildJapanesePage(content);
                break;
            case PAGE_CHINESE:
                buildChinesePage(content);
                break;
            case PAGE_DICTIONARY:
                buildDictionaryPage(content);
                break;
            case PAGE_PRIVACY:
                buildPrivacyPage(content);
                break;
            case PAGE_ABOUT:
                buildAboutPage(content);
                break;
            default:
                break;
        }
    }

    private interface IntSetter {
        void set(int value);
    }

    private interface BoolSetter {
        void set(boolean value);
    }

    private interface StringSetter {
        void set(String value);
    }

    private void buildSetupPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.setup_title));

        // Status card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(theme.barBg);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), theme.divider);
        card.setBackgroundDrawable(cardBg);

        final IconView statusIcon = new IconView(this, IconView.KEYBOARD);
        statusIcon.setColor(theme.accent);
        card.addView(statusIcon, new LinearLayout.LayoutParams(dp(28), dp(28)));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMargins(dp(14), 0, 0, 0);
        card.addView(textCol, textLp);

        imeStatus = new TextView(this);
        imeStatus.setTextSize(16);
        imeStatus.setTextColor(theme.keyText);
        imeStatus.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif-medium", android.graphics.Typeface.NORMAL));
        textCol.addView(imeStatus);

        TextView statusHint = new TextView(this);
        statusHint.setText(R.string.setup_hint);
        statusHint.setTextSize(13);
        statusHint.setTextColor(theme.divider);
        statusHint.setPadding(0, dp(4), 0, 0);
        textCol.addView(statusHint);

        LinearLayout.LayoutParams cardLp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(dp(16), 0, dp(16), dp(18));
        content.addView(card, cardLp);
        refreshImeStatus();

        addGroupLabel(content, getString(R.string.setup_steps));
        addActionRow(
                content,
                IconView.KEYBOARD,
                getString(R.string.enable_keyboard),
                getString(R.string.enable_keyboard_summary),
                new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                        } catch (Exception e) {
                            Toast.makeText(
                                            SettingsActivity.this,
                                            R.string.test_not_enabled,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        }
                    }
                });
        addActionRow(
                content,
                IconView.GLOBE,
                getString(R.string.choose_keyboard),
                getString(R.string.choose_keyboard_summary),
                new Runnable() {
                    @Override
                    public void run() {
                        InputMethodManager imm =
                                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showInputMethodPicker();
                        }
                    }
                });
        addActionRow(
                content,
                IconView.CHECK,
                getString(R.string.try_keyboard),
                getString(R.string.try_keyboard_summary),
                new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(SettingsActivity.this, TestActivity.class));
                    }
                });
    }

    private void buildLanguagesPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.languages_title));
        addParagraph(content, getString(R.string.languages_hint));
        addActionButton(
                content,
                R.string.languages_add,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        currentPage = PAGE_LANGUAGE_ADD;
                        render(false);
                    }
                });
        addGroupLabel(content, getString(R.string.languages_your));
        final List<String> enabled = Prefs.getEnabledLanguages(this);
        for (final Language base : Language.ALL) {
            if (!enabled.contains(base.code)) {
                continue;
            }
            Language effective = base.withLayout(Prefs.getLanguageLayout(this, base));
            addLanguageRow(content, effective, true);
        }
    }

    private String layoutLabel(Language language) {
        if (language == null) {
            return "";
        }
        if (language.layout == Language.LAYOUT_JAPANESE) {
            return getString(
                    Prefs.JP_LAYOUT_QWERTY.equals(Prefs.getJapaneseLayout(this))
                            ? R.string.jp_layout_qwerty
                            : R.string.jp_layout_12key);
        }
        if (language.layout == Language.LAYOUT_PINYIN) {
            return getString(R.string.languages_layout_pinyin);
        }
        if (language.layout == Language.LAYOUT_JYUTPING) {
            return getString(R.string.languages_layout_jyutping);
        }
        if (language.layout == Language.LAYOUT_AZERTY) {
            return getString(R.string.languages_layout_azerty);
        }
        if (language.layout == Language.LAYOUT_QWERTZ) {
            return getString(R.string.languages_layout_qwertz);
        }
        if (language.layout == Language.LAYOUT_LATIN) {
            return getString(R.string.languages_layout_qwerty);
        }
        if (language.layout == Language.LAYOUT_CYRILLIC) {
            return getString(R.string.languages_layout_cyrillic);
        }
        if (language.layout == Language.LAYOUT_GREEK) {
            return getString(R.string.languages_layout_greek);
        }
        if (language.layout == Language.LAYOUT_HANGUL) {
            return getString(R.string.languages_layout_hangul);
        }
        return "";
    }

    private void addLanguageRow(LinearLayout parent, final Language language, boolean enabled) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(14), dp(12), dp(14));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundDrawable(rowBackground());

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView label = new TextView(this);
        label.setText(language.nativeName);
        label.setTextSize(17);
        label.setTextColor(theme.keyText);
        column.addView(label);
        String subtitleText = language.name;
        String layout = layoutLabel(language);
        if (layout.length() > 0) {
            subtitleText = subtitleText + " · " + layout;
        }
        TextView subtitle = new TextView(this);
        subtitle.setText(subtitleText);
        subtitle.setTextSize(14);
        subtitle.setTextColor(secondaryText);
        subtitle.setPadding(0, dp(2), 0, 0);
        column.addView(subtitle);
        LinearLayout.LayoutParams columnParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        columnParams.setMargins(0, 0, dp(8), 0);
        row.addView(column, columnParams);

        row.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectedLanguageCode = language.code;
                        currentPage = PAGE_LANGUAGE_OPTIONS;
                        render(false);
                    }
                });

        if (enabled) {
            FrameLayout remove = new FrameLayout(this);
            remove.setClickable(true);
            remove.setFocusable(true);
            remove.setBackgroundDrawable(rowBackground());
            IconView trash = new IconView(this, IconView.TRASH);
            trash.setColor(theme.keyText);
            remove.addView(trash, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            remove.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            List<String> current = Prefs.getEnabledLanguages(SettingsActivity.this);
                            if (current.size() <= 1) {
                                Toast.makeText(
                                                SettingsActivity.this,
                                                R.string.languages_keep_one,
                                                Toast.LENGTH_SHORT)
                                        .show();
                                return;
                            }
                            current.remove(language.code);
                            Prefs.setEnabledLanguages(SettingsActivity.this, current);
                            Toast.makeText(
                                            SettingsActivity.this,
                                            R.string.languages_removed_done,
                                            Toast.LENGTH_SHORT)
                                    .show();
                            render(true);
                        }
                    });
            row.addView(remove, new LinearLayout.LayoutParams(dp(44), dp(44)));
        }
        parent.addView(
                row,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildLanguageAddPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.languages_add_title));
        addParagraph(content, getString(R.string.languages_add_hint));
        final List<String> enabled = Prefs.getEnabledLanguages(this);
        boolean any = false;
        for (final Language language : Language.ALL) {
            if (enabled.contains(language.code)) {
                continue;
            }
            any = true;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(24), dp(14), dp(20), dp(14));
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackgroundDrawable(rowBackground());

            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            TextView label = new TextView(this);
            label.setText(language.nativeName);
            label.setTextSize(17);
            label.setTextColor(theme.keyText);
            column.addView(label);
            if (!language.nativeName.equalsIgnoreCase(language.name)) {
                TextView subtitle = new TextView(this);
                subtitle.setText(language.name);
                subtitle.setTextSize(14);
                subtitle.setTextColor(secondaryText);
                subtitle.setPadding(0, dp(2), 0, 0);
                column.addView(subtitle);
            }
            LinearLayout.LayoutParams columnParams =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            columnParams.setMargins(0, 0, dp(12), 0);
            row.addView(column, columnParams);

            FrameLayout add = new FrameLayout(this);
            add.setBackgroundDrawable(rounded(chipBackground(), 20));
            IconView plus = new IconView(this, IconView.PLUS);
            plus.setColor(theme.accent);
            add.addView(plus, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            row.addView(add, new LinearLayout.LayoutParams(dp(36), dp(36)));

            row.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            List<String> current = Prefs.getEnabledLanguages(SettingsActivity.this);
                            if (!current.contains(language.code)) {
                                List<String> ordered = new ArrayList<String>();
                                for (Language item : Language.ALL) {
                                    if (item.code.equals(language.code)
                                            || current.contains(item.code)) {
                                        ordered.add(item.code);
                                    }
                                }
                                Prefs.setEnabledLanguages(SettingsActivity.this, ordered);
                                Toast.makeText(
                                                SettingsActivity.this,
                                                R.string.languages_added_done,
                                                Toast.LENGTH_SHORT)
                                        .show();
                            }
                            currentPage = PAGE_LANGUAGES;
                            render(false);
                        }
                    });
            content.addView(
                    row,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (!any) {
            addParagraph(content, getString(R.string.languages_all_added));
        }
    }

    private void buildLanguageOptionsPage(LinearLayout content) {
        Language base = Language.get(selectedLanguageCode);
        if (base == null) {
            currentPage = PAGE_LANGUAGES;
            buildLanguagesPage(content);
            return;
        }
        addPageTitle(content, base.nativeName);
        if (!base.nativeName.equalsIgnoreCase(base.name)) {
            addGroupLabel(content, base.name);
        }
        if (Language.JA.equals(base.code)) {
            addJapaneseOptions(content);
            return;
        }
        if (Language.ZH.equals(base.code)) {
            addParagraph(content, getString(R.string.languages_chinese_hint));
            addGroupLabel(content, getString(R.string.languages_layout_label));
            addParagraph(
                    content,
                    getString(
                            R.string.languages_layout_fixed,
                            getString(R.string.languages_layout_pinyin)));
            addLayoutPreview(content, base, base.layout);
            return;
        }
        if (Language.YUE.equals(base.code)) {
            addParagraph(content, getString(R.string.languages_cantonese_hint));
            addGroupLabel(content, getString(R.string.languages_layout_label));
            addParagraph(
                    content,
                    getString(
                            R.string.languages_layout_fixed,
                            getString(R.string.languages_layout_jyutping)));
            addLayoutPreview(content, base, base.layout);
            return;
        }
        if (Language.ZH_BOPOMOFO.equals(base.code)) {
            addGroupLabel(content, getString(R.string.languages_layout_label));
            addParagraph(content, getString(R.string.languages_layout_fixed, "Bopomofo / 注音"));
            addLayoutPreview(content, base, base.layout);
            return;
        }
        if (Language.supportsLayoutChoice(base)) {
            addParagraph(content, getString(R.string.languages_latin_hint));
            addGroupLabel(content, getString(R.string.languages_layout_label));
            final int[] layouts =
                    new int[] {
                        Language.LAYOUT_LATIN, Language.LAYOUT_AZERTY, Language.LAYOUT_QWERTZ
                    };
            int[] labels =
                    new int[] {
                        R.string.languages_layout_qwerty,
                        R.string.languages_layout_azerty,
                        R.string.languages_layout_qwertz
                    };
            FlowLayout flow = new FlowLayout(this);
            flow.setSpacing(dp(8), dp(8));
            flow.setPadding(dp(24), 0, dp(24), dp(10));
            int selected = Prefs.getLanguageLayout(this, base);
            for (int i = 0; i < layouts.length; i++) {
                final int layout = layouts[i];
                TextView chip =
                        makeChip(
                                getString(labels[i]),
                                layout == selected,
                                new View.OnClickListener() {
                                    @Override
                                    public void onClick(View v) {
                                        Prefs.setLanguageLayout(
                                                SettingsActivity.this, base.code, layout);
                                        render(true);
                                    }
                                });
                flow.addView(chip);
            }
            content.addView(
                    flow,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
            addLayoutPreview(content, base, selected);
            return;
        }
        addGroupLabel(content, getString(R.string.languages_layout_label));
        addParagraph(content, getString(R.string.languages_layout_fixed, layoutLabel(base)));
        addLayoutPreview(content, base, base.layout);
    }

    private void addLayoutPreview(LinearLayout content, Language base, int layout) {
        TextView label = new TextView(this);
        label.setText(R.string.languages_layout_preview);
        label.setTextSize(13);
        label.setTextColor(Util.withAlpha(theme.keyText, 160));
        label.setPadding(dp(24), dp(6), dp(24), dp(8));
        content.addView(label);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(theme.keyboardBg);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), theme.divider);
        box.setBackgroundDrawable(bg);
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(24), 0, dp(24), dp(16));
        content.addView(box, lp);

        Language previewLang = base.withLayout(layout);
        android.graphics.Typeface bpmf = null;
        try {
            bpmf =
                    android.graphics.Typeface.createFromAsset(
                            getAssets(), "fonts/NotoSansBopomofo-Regular.ttf");
        } catch (Throwable ignored) {
        }
        final android.graphics.Typeface bpmfFont = bpmf;
        KeyboardLayout.Options opts = new KeyboardLayout.Options();
        opts.numberRow = false;
        opts.japaneseQwerty = Prefs.JP_LAYOUT_QWERTY.equals(Prefs.getJapaneseLayout(this));
        opts.japaneseNumber = false;
        opts.japaneseAlphabet = false;
        opts.japaneseAlphabetKeypad = false;
        opts.spaceLabel =
                previewLang.layout == Language.LAYOUT_JAPANESE ? "空白" : previewLang.nativeName;
        opts.emojiKey = true;
        opts.languageKey = true;
        opts.commaKey = true;
        opts.periodKey = true;
        opts.longPressSymbols = true;
        opts.emojiOnSymbols = false;
        java.util.List<KeyboardLayout.Row> rows;
        try {
            rows = KeyboardLayout.build(previewLang, KeyboardLayout.MODE_LETTERS, false, opts);
        } catch (Exception e) {
            rows = new java.util.ArrayList<KeyboardLayout.Row>();
        }

        for (KeyboardLayout.Row row : rows) {
            LinearLayout rowView = new LinearLayout(this);
            rowView.setOrientation(LinearLayout.HORIZONTAL);
            rowView.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams rlp =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, dp(2), 0, dp(2));
            box.addView(rowView, rlp);

            if (row.leftPad > 0) {
                rowView.addView(spacer(row.leftPad));
            }
            for (Key key : row.keys) {
                TextView tv = new TextView(this);
                tv.setText(previewKeyLabel(key, previewLang));
                tv.setTextSize(key.type == Key.TYPE_CHAR ? 12 : 10);
                tv.setGravity(android.view.Gravity.CENTER);
                tv.setTextColor(isSpecialPreviewKey(key) ? theme.specialKeyText : theme.keyText);
                tv.setPadding(dp(1), dp(7), dp(1), dp(7));
                tv.setSingleLine(true);
                if (bpmfFont != null) {
                    String t = tv.getText().toString();
                    for (int ci = 0; ci < t.length(); ci++) {
                        char c = t.charAt(ci);
                        if ((c >= 0x3100 && c <= 0x312F)
                                || (c >= 0x02C7 && c <= 0x02CB)
                                || c == 0x02CA
                                || c == 0x02D9) {
                            tv.setTypeface(bpmfFont);
                            break;
                        }
                    }
                }
                GradientDrawable kbg = new GradientDrawable();
                kbg.setColor(isSpecialPreviewKey(key) ? theme.specialKeyBg : theme.keyBg);
                kbg.setCornerRadius(dp(6));
                tv.setBackgroundDrawable(kbg);
                LinearLayout.LayoutParams klp =
                        new LinearLayout.LayoutParams(0, dp(34), key.weight <= 0 ? 1f : key.weight);
                klp.setMargins(dp(2), 0, dp(2), 0);
                rowView.addView(tv, klp);
            }
            if (row.rightPad > 0) {
                rowView.addView(spacer(row.rightPad));
            }
        }
    }

    private View spacer(float weight) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, weight));
        return v;
    }

    private boolean isSpecialPreviewKey(Key key) {
        return key.type != Key.TYPE_CHAR
                && key.type != Key.TYPE_COMMA
                && key.type != Key.TYPE_PERIOD
                && key.type != Key.TYPE_SPACE
                && key.type != Key.TYPE_JP_PUNCT;
    }

    private String previewKeyLabel(Key key, Language lang) {
        switch (key.type) {
            case Key.TYPE_SHIFT:
                return "Shift";
            case Key.TYPE_BACKSPACE:
                return "Del";
            case Key.TYPE_ENTER:
                return "Enter";
            case Key.TYPE_SPACE:
                return lang != null && lang.layout == Language.LAYOUT_JAPANESE ? "空白" : "Space";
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
                String l = key.displayLabel();
                if (l == null) return "";
                return l.length() > 6 ? l.substring(0, 6) : l;
        }
    }

    private void buildPreferencesPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.preferences_title));
        addToggleRow(
                content,
                R.string.popup_keys,
                Prefs.getPopup(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setPopup(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.sound,
                Prefs.getSound(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSound(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.vibrate,
                Prefs.getVibrate(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setVibrate(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(
                content,
                getString(R.string.vibrate_duration_label),
                " ms",
                5,
                60,
                Prefs.getVibrateMs(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setVibrateMs(SettingsActivity.this, value);
                    }
                });
        addToggleRow(
                content,
                R.string.long_press_symbols,
                Prefs.isLongPressSymbolsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLongPressSymbolsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(
                content,
                getString(R.string.long_press_delay_label),
                " ms",
                200,
                900,
                Prefs.getLongPressMs(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setLongPressMs(SettingsActivity.this, value);
                    }
                });
    }

    private void buildThemePage(LinearLayout content) {
        addPageTitle(content, getString(R.string.theme_label));

        FlowLayout themeFlow = new FlowLayout(this);
        themeFlow.setSpacing(dp(8), dp(8));
        themeFlow.setPadding(dp(24), dp(4), dp(24), dp(8));
        String[] themeNames =
                new String[] {
                    Prefs.THEME_LIGHT,
                    Prefs.THEME_DARK,
                    Prefs.THEME_AMOLED,
                    Prefs.THEME_MINT,
                    Prefs.THEME_LAVENDER,
                    Prefs.THEME_SUNSET,
                    Prefs.THEME_OCEAN,
                    Prefs.THEME_ROSE,
                    Prefs.THEME_CUSTOM
                };
        int[] themeLabels =
                new int[] {
                    R.string.theme_light,
                    R.string.theme_dark,
                    R.string.theme_amoled,
                    R.string.theme_mint,
                    R.string.theme_lavender,
                    R.string.theme_sunset,
                    R.string.theme_ocean,
                    R.string.theme_rose,
                    R.string.custom_theme
                };
        String currentTheme = Prefs.getTheme(this);
        for (int i = 0; i < themeNames.length; i++) {
            final String value = themeNames[i];
            TextView chip =
                    makeChip(
                            getString(themeLabels[i]),
                            value.equals(currentTheme),
                            new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    Prefs.setTheme(SettingsActivity.this, value);
                                    render(true);
                                }
                            });
            themeFlow.addView(chip);
        }
        content.addView(
                themeFlow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addGroupLabel(content, getString(R.string.custom_bg_label));
        FlowLayout customFlow = new FlowLayout(this);
        customFlow.setSpacing(dp(8), dp(8));
        customFlow.setPadding(dp(24), 0, dp(24), dp(8));
        final int[] customColors =
                new int[] {
                    0xFF1F2933, 0xFF1E1E1E, 0xFF263238,
                    0xFF2E1A47, 0xFF3B1F2B, 0xFF1B3A2F,
                    0xFFF3E5D8, 0xFFE8F0FE, 0xFFE6F4EA,
                    0xFFFCE8E6, 0xFFF1F3F4, 0xFFFFF8E1
                };
        for (final int color : customColors) {
            boolean selected =
                    Prefs.THEME_CUSTOM.equals(Prefs.getTheme(this))
                            && Prefs.getCustomBackground(this) == color;
            TextView swatch = new TextView(this);
            swatch.setText(selected ? "\u2713" : "");
            swatch.setTextSize(15);
            swatch.setTextColor(Util.isDarkColor(color) ? Color.WHITE : 0xFF202124);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackgroundDrawable(
                    rounded(color, 20, selected ? theme.accent : theme.divider, selected ? 2 : 1));
            swatch.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            Prefs.setCustomBackground(SettingsActivity.this, color);
                            Prefs.setTheme(SettingsActivity.this, Prefs.THEME_CUSTOM);
                            render(true);
                        }
                    });
            customFlow.addView(swatch, new LinearLayout.LayoutParams(dp(40), dp(40)));
        }
        content.addView(
                customFlow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addGroupLabel(content, getString(R.string.accent_label));
        FlowLayout accentFlow = new FlowLayout(this);
        accentFlow.setSpacing(dp(10), dp(10));
        accentFlow.setPadding(dp(24), 0, dp(24), dp(8));
        int selectedAccent = Prefs.getAccent(this);
        for (final int color : Theme.ACCENTS) {
            boolean selected = selectedAccent == color;
            TextView swatch = new TextView(this);
            swatch.setText(selected ? "\u2713" : "");
            swatch.setTextSize(15);
            swatch.setTextColor(Util.isDarkColor(color) ? Color.WHITE : 0xFF202124);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackgroundDrawable(
                    rounded(color, 20, selected ? theme.keyText : theme.divider, selected ? 2 : 1));
            swatch.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            Prefs.setAccent(SettingsActivity.this, color);
                            render(true);
                        }
                    });
            accentFlow.addView(swatch, new LinearLayout.LayoutParams(dp(40), dp(40)));
        }
        content.addView(
                accentFlow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addSlider(
                content,
                getString(R.string.height_label),
                " dp",
                170,
                400,
                Prefs.getKeyboardHeight(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyboardHeight(SettingsActivity.this, value);
                    }
                });
        addSlider(
                content,
                getString(R.string.key_radius_label),
                " dp",
                0,
                18,
                Prefs.getKeyRadius(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyRadius(SettingsActivity.this, value);
                    }
                });
        addSlider(
                content,
                getString(R.string.key_text_size_label),
                " sp",
                16,
                30,
                Prefs.getKeyTextSize(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyTextSize(SettingsActivity.this, value);
                    }
                });

        addToggleRow(
                content,
                R.string.key_shadow,
                Prefs.getKeyShadow(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setKeyShadow(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.key_borders,
                Prefs.getKeyBorders(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setKeyBorders(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.suggestion_bar_visible,
                Prefs.isSuggestionBarVisible(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSuggestionBarVisible(SettingsActivity.this, isChecked);
                    }
                });
        addOptionChips(
                content,
                getString(R.string.space_label_label),
                new int[] {R.string.space_label_language, R.string.space_label_space},
                new String[] {Prefs.SPACE_LABEL_LANGUAGE, Prefs.SPACE_LABEL_SPACE},
                Prefs.getSpaceLabelMode(this),
                new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setSpaceLabelMode(SettingsActivity.this, value);
                    }
                });
    }

    private void buildCorrectionsPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.corrections_title));
        addToggleRow(
                content,
                R.string.suggestions,
                Prefs.getSuggestions(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSuggestions(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.auto_correct,
                Prefs.isAutoCorrectEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoCorrectEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.backspace_undo_autocorrect,
                Prefs.isBackspaceUndoAutocorrect(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setBackspaceUndoAutocorrect(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.auto_caps,
                Prefs.getAutoCaps(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoCaps(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.double_space,
                Prefs.getDoubleSpace(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setDoubleSpace(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.next_word,
                Prefs.isNextWordEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNextWordEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.spell_check,
                Prefs.isSpellCheckEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSpellCheckEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.filter_offensive,
                Prefs.isFilterOffensiveEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setFilterOffensiveEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.learning,
                Prefs.getLearning(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLearning(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.auto_space_punctuation,
                Prefs.isAutoSpaceAfterPunctuation(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoSpaceAfterPunctuation(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.space_cursor,
                Prefs.isSpaceCursorEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSpaceCursorEnabled(SettingsActivity.this, isChecked);
                    }
                });
    }

    private void buildKeysPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.keys_title));
        addToggleRow(
                content,
                R.string.number_row,
                Prefs.getNumberRow(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNumberRow(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.number_row_passwords,
                Prefs.getNumberRowPasswords(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNumberRowPasswords(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.emoji_key,
                Prefs.isEmojiKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.language_switch_key,
                Prefs.isLanguageSwitchKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLanguageSwitchKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.comma_key,
                Prefs.isCommaKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setCommaKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.period_key,
                Prefs.isPeriodKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setPeriodKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
    }

    private void buildToolbarPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.toolbar_title));
        addParagraph(content, getString(R.string.toolbar_hint));
        final List<String> order = Prefs.getToolbarOrder(this);
        final List<String> enabled = Prefs.getToolbarEnabled(this);
        for (int index = 0; index < order.size(); index++) {
            final String id = order.get(index);
            final int position = index;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(24), dp(8), dp(16), dp(8));
            row.setClickable(true);
            row.setFocusable(true);
            row.setBackgroundDrawable(rowBackground());

            TextView label = new TextView(this);
            label.setText(toolbarLabel(id));
            label.setTextSize(17);
            label.setTextColor(theme.keyText);
            LinearLayout.LayoutParams labelParams =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            labelParams.setMargins(0, 0, dp(8), 0);
            row.addView(label, labelParams);

            View up =
                    moveButton(
                            IconView.UP,
                            position > 0,
                            new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    if (position <= 0) {
                                        return;
                                    }
                                    List<String> current =
                                            Prefs.getToolbarOrder(SettingsActivity.this);
                                    String moved = current.remove(position);
                                    current.add(position - 1, moved);
                                    Prefs.setToolbarOrder(SettingsActivity.this, current);
                                    render(true);
                                }
                            });
            row.addView(up, new LinearLayout.LayoutParams(dp(40), dp(40)));

            View down =
                    moveButton(
                            IconView.DOWN,
                            position < order.size() - 1,
                            new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    if (position >= order.size() - 1) {
                                        return;
                                    }
                                    List<String> current =
                                            Prefs.getToolbarOrder(SettingsActivity.this);
                                    String moved = current.remove(position);
                                    current.add(position + 1, moved);
                                    Prefs.setToolbarOrder(SettingsActivity.this, current);
                                    render(true);
                                }
                            });
            row.addView(down, new LinearLayout.LayoutParams(dp(40), dp(40)));

            final ToggleSwitch toggle = new ToggleSwitch(this);
            toggle.setColors(
                    theme.accent,
                    theme.accentText,
                    offTrackColor(),
                    offThumbColor(),
                    theme.divider);
            boolean isEnabled = enabled.contains(id);
            toggle.setChecked(isEnabled);
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(dp(52), dp(32));
            toggleParams.setMargins(dp(8), 0, 0, 0);
            row.addView(toggle, toggleParams);

            final boolean[] state = new boolean[] {isEnabled};
            row.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            List<String> current = Prefs.getToolbarEnabled(SettingsActivity.this);
                            if (state[0]) {
                                if (current.size() <= 1) {
                                    Toast.makeText(
                                                    SettingsActivity.this,
                                                    R.string.toolbar_keep_one,
                                                    Toast.LENGTH_SHORT)
                                            .show();
                                    return;
                                }
                                current.remove(id);
                            } else {
                                current.add(id);
                            }
                            Prefs.setToolbarEnabled(SettingsActivity.this, current);
                            state[0] = !state[0];
                            toggle.setChecked(state[0]);
                        }
                    });
            content.addView(
                    row,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private View moveButton(int iconType, boolean enabled, View.OnClickListener listener) {
        FrameLayout touch = new FrameLayout(this);
        touch.setClickable(enabled);
        touch.setFocusable(enabled);
        if (enabled) {
            touch.setBackgroundDrawable(rowBackground());
            touch.setOnClickListener(listener);
        }
        IconView icon = new IconView(this, iconType);
        icon.setColor(enabled ? theme.keyText : Util.mix(theme.keyboardBg, theme.keyText, 0.22f));
        touch.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        return touch;
    }

    private String toolbarLabel(String id) {
        if (Prefs.TOOLBAR_MENU.equals(id)) {
            return getString(R.string.toolbar_menu);
        }
        if (Prefs.TOOLBAR_EMOJI.equals(id)) {
            return getString(R.string.toolbar_emoji);
        }
        if (Prefs.TOOLBAR_CLIPBOARD.equals(id)) {
            return getString(R.string.toolbar_clipboard);
        }
        if (Prefs.TOOLBAR_EDIT.equals(id)) {
            return getString(R.string.toolbar_edit);
        }
        if (Prefs.TOOLBAR_RESIZE.equals(id)) {
            return getString(R.string.toolbar_resize);
        }
        if (Prefs.TOOLBAR_SETTINGS.equals(id)) {
            return getString(R.string.toolbar_settings);
        }
        if (Prefs.TOOLBAR_LANGUAGES.equals(id)) {
            return getString(R.string.toolbar_languages);
        }
        if (Prefs.TOOLBAR_UNDO.equals(id)) {
            return getString(R.string.toolbar_undo);
        }
        if (Prefs.TOOLBAR_ONE_HANDED.equals(id)) {
            return getString(R.string.toolbar_one_handed);
        }
        if (Prefs.TOOLBAR_THEME.equals(id)) {
            return getString(R.string.toolbar_theme);
        }
        if (Prefs.TOOLBAR_GIF.equals(id)) {
            return getString(R.string.toolbar_gif);
        }
        if (Prefs.TOOLBAR_STICKER.equals(id)) {
            return getString(R.string.toolbar_sticker);
        }
        return getString(R.string.toolbar_hide);
    }

    private void buildEmojiPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.emoji_section_title));
        addToggleRow(
                content,
                R.string.emoji_suggestions,
                Prefs.isEmojiSuggestionsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiSuggestionsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.emoji_on_symbols,
                Prefs.isEmojiOnSymbolsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiOnSymbolsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.emoji_recents_enabled,
                Prefs.areEmojiRecentsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiRecentsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addActionButton(
                content,
                R.string.emoji_recents_clear,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.clearEmojiRecents(SettingsActivity.this);
                        Toast.makeText(
                                        SettingsActivity.this,
                                        R.string.emoji_recents_cleared,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }
                });
        addSlider(
                content,
                getString(R.string.emoji_size_label),
                " sp",
                16,
                36,
                Prefs.getEmojiSize(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setEmojiSize(SettingsActivity.this, value);
                    }
                });
    }

    private void buildClipboardPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.clipboard_section_title));
        addParagraph(content, getString(R.string.clipboard_hint));
        addToggleRow(
                content,
                R.string.clipboard_history_enabled,
                Prefs.isClipboardHistoryEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardHistoryEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.clipboard_suggestions,
                Prefs.isClipboardSuggestionsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardSuggestionsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.clipboard_addresses,
                Prefs.isClipboardAddressesEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardAddressesEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addActionButton(
                content,
                R.string.clipboard_history_clear,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.clearClipboardHistory(SettingsActivity.this);
                        Toast.makeText(
                                        SettingsActivity.this,
                                        R.string.clipboard_history_cleared,
                                        Toast.LENGTH_SHORT)
                                .show();
                    }
                });
    }

    private void buildJapanesePage(LinearLayout content) {
        addPageTitle(content, getString(R.string.japanese_title));
        addParagraph(content, getString(R.string.japanese_hint));
        addJapaneseOptions(content);
    }

    private void addJapaneseOptions(LinearLayout content) {
        addOptionChips(
                content,
                getString(R.string.jp_layout_label),
                new int[] {R.string.jp_layout_12key, R.string.jp_layout_qwerty},
                new String[] {Prefs.JP_LAYOUT_12KEY, Prefs.JP_LAYOUT_QWERTY},
                Prefs.getJapaneseLayout(this),
                new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setJapaneseLayout(SettingsActivity.this, value);
                    }
                });
        addToggleRow(
                content,
                R.string.jp_qwerty_alphabet,
                Prefs.getJapaneseQwertyAlphabet(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseQwertyAlphabet(SettingsActivity.this, isChecked);
                    }
                });
        addOptionChips(
                content,
                getString(R.string.jp_kana_label),
                new int[] {
                    R.string.jp_kana_hiragana, R.string.jp_kana_katakana, R.string.jp_kana_halfwidth
                },
                new String[] {
                    Prefs.JP_KANA_HIRAGANA, Prefs.JP_KANA_KATAKANA, Prefs.JP_KANA_HALFWIDTH
                },
                Prefs.getJapaneseKanaMode(this),
                new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setJapaneseKanaMode(SettingsActivity.this, value);
                    }
                });
        addToggleRow(
                content,
                R.string.jp_kana_hints,
                Prefs.getJapaneseKanaHints(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseKanaHints(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.jp_tri_state,
                Prefs.getJapaneseTriState(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseTriState(SettingsActivity.this, isChecked);
                    }
                });
        addToggleRow(
                content,
                R.string.jp_half_width_space,
                Prefs.getJapaneseHalfWidthSpace(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseHalfWidthSpace(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(
                content,
                getString(R.string.jp_flick_sensitivity_label),
                " dp",
                8,
                32,
                Prefs.getJapaneseFlickSensitivity(this),
                new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setJapaneseFlickSensitivity(SettingsActivity.this, value);
                    }
                });

        Language jp = Language.get(Language.JA);
        if (jp != null) {
            addLayoutPreview(content, jp, jp.layout);
        }
    }

    private void buildChinesePage(LinearLayout content) {
        addPageTitle(content, getString(R.string.chinese_title));
        addParagraph(content, getString(R.string.chinese_hint));
    }

    private void buildDictionaryPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.dictionary_title));
        addParagraph(content, getString(R.string.dictionary_hint));

        dictionaryStatus = new TextView(this);
        dictionaryStatus.setTextSize(15);
        dictionaryStatus.setTextColor(theme.accent);
        dictionaryStatus.setPadding(dp(24), 0, dp(24), dp(4));
        content.addView(
                dictionaryStatus,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        importTarget = new TextView(this);
        importTarget.setTextSize(14);
        importTarget.setTextColor(secondaryText);
        importTarget.setPadding(dp(24), 0, dp(24), dp(12));
        content.addView(
                importTarget,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addActionButton(
                content,
                R.string.import_dictionary,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                        intent.setType("text/*");
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        try {
                            startActivityForResult(
                                    Intent.createChooser(
                                            intent, getString(R.string.import_dictionary)),
                                    REQUEST_IMPORT);
                        } catch (Exception e) {
                            Toast.makeText(
                                            SettingsActivity.this,
                                            R.string.import_failed,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        }
                    }
                });
        addActionButton(
                content,
                R.string.personal_dict_add,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAddWordDialog();
                    }
                });
        addActionButton(
                content,
                R.string.clear_learned,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        userDictionary.clear();
                        Toast.makeText(
                                        SettingsActivity.this,
                                        R.string.learned_cleared,
                                        Toast.LENGTH_SHORT)
                                .show();
                        refreshDictionaryStatus();
                    }
                });
        refreshDictionaryStatus();
    }

    private void buildPrivacyPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.privacy_title));
        addParagraph(content, getString(R.string.privacy_hint));
        int deleteBg = Util.mix(theme.keyboardBg, 0xFFD93025, theme.dark ? 0.22f : 0.10f);
        int deleteFg = theme.dark ? 0xFFF6AEA9 : 0xFFD93025;
        addActionButton(
                content,
                R.string.delete_learned_data,
                deleteBg,
                deleteFg,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmDeleteData();
                    }
                });
    }

    private void buildAboutPage(LinearLayout content) {
        addPageTitle(content, getString(R.string.about_title));
        String versionName;
        try {
            versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            versionName = "1.0.0";
        }
        TextView version = new TextView(this);
        version.setText(getString(R.string.version_label, versionName));
        version.setTextSize(15);
        version.setTextColor(theme.accent);
        version.setPadding(dp(24), 0, dp(24), dp(14));
        content.addView(
                version,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addParagraph(content, getString(R.string.about_text));

        addActionButton(
                content,
                R.string.view_license,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLicense();
                    }
                });
        addActionButton(
                content,
                R.string.reset_settings,
                theme.specialKeyBg,
                theme.keyText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmReset();
                    }
                });
    }

    private void addActionRow(
            LinearLayout parent,
            int iconType,
            String title,
            String summary,
            final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(14), dp(24), dp(14));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundDrawable(rowBackground());
        row.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (action != null) action.run();
                    }
                });

        IconView icon = new IconView(this, iconType);
        icon.setColor(theme.keyText);
        row.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMargins(dp(18), 0, 0, 0);
        row.addView(col, colLp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(16);
        t.setTextColor(theme.keyText);
        col.addView(t);

        if (summary != null && summary.length() > 0) {
            TextView s = new TextView(this);
            s.setText(summary);
            s.setTextSize(13);
            s.setTextColor(Util.withAlpha(theme.keyText, 160));
            s.setPadding(0, dp(2), 0, 0);
            col.addView(s);
        }

        parent.addView(
                row,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addActionButton(
            LinearLayout parent,
            int labelRes,
            int background,
            int foreground,
            View.OnClickListener listener) {
        TextView button = new TextView(this);
        button.setText(labelRes);
        button.setTextSize(15);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(foreground);
        button.setBackgroundDrawable(rounded(background, 24));
        button.setPadding(dp(16), dp(14), dp(16), dp(14));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(24), dp(6), dp(24), dp(6));
        parent.addView(button, params);
    }

    private void addToggleRow(
            LinearLayout parent, int labelRes, boolean checked, final BoolSetter setter) {
        addToggleRow(parent, getString(labelRes), null, checked, setter);
    }

    private void addToggleRow(
            LinearLayout parent,
            String labelText,
            String subtitleText,
            boolean checked,
            final BoolSetter setter) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(15), dp(24), dp(15));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundDrawable(rowBackground());

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView label = new TextView(this);
        label.setText(labelText);
        label.setTextSize(17);
        label.setTextColor(theme.keyText);
        label.setLineSpacing(dp(2), 1.05f);
        column.addView(label);
        if (!TextUtils.isEmpty(subtitleText)) {
            TextView subtitle = new TextView(this);
            subtitle.setText(subtitleText);
            subtitle.setTextSize(14);
            subtitle.setTextColor(secondaryText);
            subtitle.setPadding(0, dp(2), 0, 0);
            column.addView(subtitle);
        }
        LinearLayout.LayoutParams columnParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        columnParams.setMargins(0, 0, dp(16), 0);
        row.addView(column, columnParams);

        final ToggleSwitch toggle = new ToggleSwitch(this);
        toggle.setColors(
                theme.accent, theme.accentText, offTrackColor(), offThumbColor(), theme.divider);
        toggle.setChecked(checked);
        row.addView(toggle, new LinearLayout.LayoutParams(dp(52), dp(32)));

        final boolean[] state = new boolean[] {checked};
        row.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        state[0] = !state[0];
                        toggle.setChecked(state[0]);
                        setter.set(state[0]);
                    }
                });
        parent.addView(
                row,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addOptionChips(
            LinearLayout parent,
            String label,
            int[] labels,
            String[] values,
            String current,
            final StringSetter setter) {
        addGroupLabel(parent, label);
        FlowLayout flow = new FlowLayout(this);
        flow.setSpacing(dp(8), dp(8));
        flow.setPadding(dp(24), 0, dp(24), dp(10));
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            TextView chip =
                    makeChip(
                            getString(labels[i]),
                            value.equals(current),
                            new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    setter.set(value);
                                    render(true);
                                }
                            });
            flow.addView(chip);
        }
        parent.addView(
                flow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView makeChip(String label, boolean selected, View.OnClickListener listener) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(14);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(16), dp(9), dp(16), dp(9));
        chip.setTextColor(selected ? theme.accentText : theme.keyText);
        chip.setBackgroundDrawable(rounded(selected ? theme.accent : chipBackground(), 20));
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setOnClickListener(listener);
        return chip;
    }

    private void addSlider(
            LinearLayout parent,
            String label,
            final String unit,
            final int min,
            final int max,
            int current,
            final IntSetter setter) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(24), dp(18), dp(24), 0);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(16);
        labelView.setTextColor(theme.keyText);
        header.addView(
                labelView,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView valueView = new TextView(this);
        valueView.setTextColor(theme.accent);
        valueView.setTextSize(14);
        valueView.setText(current + unit);
        valueView.setGravity(Gravity.END);
        header.addView(
                valueView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(
                header,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        SeekBar seek = new SeekBar(this);
        seek.setMax(max - min);
        seek.setProgress(Util.clamp(current - min, 0, max - min));
        seek.setPadding(0, 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.setSeekBarTint(seek, theme.accent, offTrackColor());
        }
        seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        int value = min + progress;
                        valueView.setText(value + unit);
                        if (fromUser) {
                            setter.set(value);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
        LinearLayout.LayoutParams seekParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seekParams.setMargins(dp(18), 0, dp(18), dp(6));
        parent.addView(seek, seekParams);
    }

    private void confirmDeleteData() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_data_confirm_title)
                .setMessage(R.string.delete_data_confirm_message)
                .setPositiveButton(
                        R.string.delete_data_confirm_yes,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                userDictionary.clear();
                                Prefs.clearClipboardHistory(SettingsActivity.this);
                                Prefs.clearEmojiRecents(SettingsActivity.this);
                                Toast.makeText(
                                                SettingsActivity.this,
                                                R.string.delete_data_done,
                                                Toast.LENGTH_SHORT)
                                        .show();
                                refreshDictionaryStatus();
                            }
                        })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private void showAddWordDialog() {
        final Language language = currentDictionaryLanguage();
        final EditText input = new EditText(this);
        input.setHint(R.string.personal_dict_add_hint);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(theme.keyText);
        input.setHintTextColor(secondaryText);
        int pad = dp(16);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.personal_dict_add)
                .setMessage(language.nativeName)
                .setView(input)
                .setPositiveButton(
                        R.string.personal_dict_add_action,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                String word = input.getText().toString().trim();
                                if (word.length() == 0) {
                                    return;
                                }
                                List<String> words = new ArrayList<String>();
                                words.add(word.toLowerCase(Locale.ROOT));
                                userDictionary.addWords(language.code, words);
                                Toast.makeText(
                                                SettingsActivity.this,
                                                R.string.personal_dict_added,
                                                Toast.LENGTH_SHORT)
                                        .show();
                                refreshDictionaryStatus();
                            }
                        })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.reset_confirm_title)
                .setMessage(R.string.reset_confirm_message)
                .setPositiveButton(
                        R.string.reset_confirm_yes,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                Prefs.resetAll(SettingsActivity.this);
                                Toast.makeText(
                                                SettingsActivity.this,
                                                R.string.reset_done,
                                                Toast.LENGTH_SHORT)
                                        .show();
                                currentPage = PAGE_MAIN;
                                render(false);
                            }
                        })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private void refreshImeStatus() {
        if (imeStatus == null) {
            return;
        }
        boolean enabled = isImeEnabled();
        imeStatus.setText(enabled ? R.string.ime_enabled : R.string.ime_disabled);
        int okColor = theme.dark ? 0xFF81C995 : 0xFF1E8E3E;
        int errorColor = theme.dark ? 0xFFF28B82 : 0xFFD93025;
        imeStatus.setTextColor(enabled ? okColor : errorColor);
    }

    private boolean isImeEnabled() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) {
            return false;
        }
        List<InputMethodInfo> list = imm.getEnabledInputMethodList();
        if (list == null) {
            return false;
        }
        for (InputMethodInfo info : list) {
            if (getPackageName().equals(info.getPackageName())) {
                return true;
            }
        }
        return false;
    }

    private Language currentDictionaryLanguage() {
        String last = Prefs.getLastLanguage(this);
        Language language = Language.get(last);
        if (language == null || !Prefs.isLanguageEnabled(this, language.code)) {
            List<String> enabled = Prefs.getEnabledLanguages(this);
            language = Language.get(enabled.get(0));
        }
        return language == null ? Language.ENGLISH : language;
    }

    private void refreshDictionaryStatus() {
        if (dictionaryStatus == null) {
            return;
        }
        Language language = currentDictionaryLanguage();
        int learned = userDictionary.count(language.code);
        int bundled;
        if (Language.JA.equals(language.code)) {
            bundled = 214845;
        } else if (Language.ZH.equals(language.code)) {
            bundled = 132962;
        } else if (Language.YUE.equals(language.code)) {
            bundled = 156353;
        } else {
            bundled = 20000;
        }
        dictionaryStatus.setText(
                getString(R.string.dictionary_status, bundled, learned, language.nativeName));
        importTarget.setText(getString(R.string.import_target, language.nativeName));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        Language language = currentDictionaryLanguage();
        List<String> words = new ArrayList<String>();
        BufferedReader reader = null;
        try {
            InputStream stream = getContentResolver().openInputStream(uri);
            if (stream == null) {
                throw new IllegalStateException("null stream");
            }
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            String line;
            int limit = 20000;
            while ((line = reader.readLine()) != null && words.size() < limit) {
                String word = line.trim();
                if (word.length() < 1 || word.length() > 40) {
                    continue;
                }
                if (!word.isEmpty() && word.charAt(0) == '\ufeff') {
                    word = word.substring(1);
                }
                if (Util.isLetter(word)) {
                    words.add(word.toLowerCase(Locale.ROOT));
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.import_failed, Toast.LENGTH_SHORT).show();
            return;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                }
            }
        }
        if (words.isEmpty()) {
            Toast.makeText(this, R.string.import_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        userDictionary.addWords(language.code, words);
        Toast.makeText(this, getString(R.string.import_success, words.size()), Toast.LENGTH_SHORT)
                .show();
        refreshDictionaryStatus();
    }

    private void showLicense() {
        String text;
        try {
            text = readAsset("LICENSE.txt") + "\n\n" + readAsset("NOTICE.txt");
        } catch (Exception e) {
            text = getString(R.string.about_text);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.license_title)
                .setMessage(text)
                .setPositiveButton(R.string.close, null)
                .show();
    }

    private String readAsset(String name) throws Exception {
        InputStream stream = getAssets().open(name);
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
        }
        reader.close();
        return sb.toString();
    }

    /** Kept in a separate class so API 19's verifier never resolves API 21 methods. */
    @TargetApi(21)
    private static class Api21 {
        static void setStatusBarColor(Activity activity, int color) {
            activity.getWindow().setStatusBarColor(color);
        }

        static void setSeekBarTint(SeekBar seek, int color, int trackColor) {
            ColorStateList list = ColorStateList.valueOf(color);
            seek.setProgressTintList(list);
            seek.setThumbTintList(list);
            seek.setProgressBackgroundTintList(ColorStateList.valueOf(trackColor));
        }
    }
}
