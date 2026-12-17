package com.elgabo45.multikeyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.elgabo45.multikeyboard.input.Dictionary;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.input.UserDictionary;
import com.elgabo45.multikeyboard.ui.Theme;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Modern, fully custom settings screen. */
public class SettingsActivity extends Activity {

    private static final int REQUEST_IMPORT = 4101;

    private Theme theme;
    private float density;
    private TextView imeStatus;
    private TextView dictionaryStatus;
    private TextView importTarget;
    private UserDictionary userDictionary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        theme = Theme.fromPrefs(this);
        userDictionary = new UserDictionary(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(theme.keyboardBg));
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.setStatusBarColor(this, theme.dark ? 0xFF000000 : 0xFFDDE2EA);
        }
        setContentView(buildContent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshImeStatus();
        refreshDictionaryStatus();
    }

    @Override
    protected void onDestroy() {
        if (userDictionary != null) {
            userDictionary.close();
        }
        super.onDestroy();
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

    private GradientDrawable rounded(int color, float radiusDp, int strokeColor, int strokeWidthDp) {
        GradientDrawable drawable = rounded(color, radiusDp);
        drawable.setStroke(dp(strokeWidthDp), strokeColor);
        return drawable;
    }

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(theme.keyboardBg);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(20), dp(16), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildHeader(content);
        // Gboard-like settings order: General (setup/languages/appearance),
        // Preferences (keys/toolbar/touch), Text correction, Emoji,
        // Clipboard, language-specific options, Dictionaries, Privacy, About.
        buildSetupCard(content);
        buildLanguagesCard(content);
        buildAppearanceCard(content);
        buildKeysCard(content);
        buildToolbarCard(content);
        buildTouchCard(content);
        buildCorrectionsCard(content);
        buildEmojiCard(content);
        buildClipboardCard(content);
        buildJapaneseCard(content);
        buildChineseCard(content);
        buildDictionaryCard(content);
        buildPrivacyCard(content);
        buildAboutCard(content);
        return scroll;
    }

    private void buildHeader(LinearLayout parent) {
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(28);
        title.setTextColor(theme.keyText);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        parent.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.app_subtitle);
        subtitle.setTextSize(14);
        subtitle.setTextColor(theme.barText);
        subtitle.setPadding(0, dp(2), 0, dp(16));
        parent.addView(subtitle);
    }

    private LinearLayout addCardSection(LinearLayout parent, String titleText) {
        TextView section = new TextView(this);
        section.setText(titleText);
        section.setTextSize(12);
        section.setTextColor(theme.accent);
        section.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.setLetterSpacing(section, 0.08f);
        }
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionParams.setMargins(dp(4), dp(8), 0, dp(6));
        parent.addView(section, sectionParams);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundDrawable(rounded(theme.keyBg, 16, theme.divider, 1));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, dp(8));
        parent.addView(card, cardParams);
        return card;
    }

    private void buildSetupCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.setup_title));
        imeStatus = new TextView(this);
        imeStatus.setTextSize(15);
        imeStatus.setPadding(0, 0, 0, dp(10));
        card.addView(imeStatus);

        card.addView(button(R.string.enable_keyboard, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
                        } catch (Exception e) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.test_not_enabled, Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
        card.addView(button(R.string.choose_keyboard, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        InputMethodManager imm = (InputMethodManager)
                                getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showInputMethodPicker();
                        }
                    }
                }));
        card.addView(button(R.string.try_keyboard, theme.accent, theme.accentText,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this, TestActivity.class));
                    }
                }));
    }

    private void buildLanguagesCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.languages_title));
        TextView hint = bodyText(getString(R.string.languages_hint));
        hint.setPadding(0, 0, 0, dp(8));
        card.addView(hint);
        final List<String> enabled = Prefs.getEnabledLanguages(this);
        for (final Language language : Language.ALL) {
            CheckBox check = new CheckBox(this);
            check.setText(language.nativeName + "  ·  " + language.name);
            check.setTextSize(15);
            check.setTextColor(theme.keyText);
            check.setChecked(enabled.contains(language.code));
            check.setPadding(dp(2), dp(4), 0, dp(4));
            check.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    List<String> current = Prefs.getEnabledLanguages(SettingsActivity.this);
                    if (isChecked) {
                        if (!current.contains(language.code)) {
                            // Preserve the canonical order so the globe cycles predictably.
                            List<String> ordered = new ArrayList<String>();
                            for (Language item : Language.ALL) {
                                if (item.code.equals(language.code) || current.contains(item.code)) {
                                    ordered.add(item.code);
                                }
                            }
                            Prefs.setEnabledLanguages(SettingsActivity.this, ordered);
                        }
                    } else {
                        if (current.size() <= 1) {
                            buttonView.setChecked(true);
                            Toast.makeText(SettingsActivity.this,
                                    R.string.enable_more_languages, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        current.remove(language.code);
                        Prefs.setEnabledLanguages(SettingsActivity.this, current);
                    }
                }
            });
            card.addView(check);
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

    private void buildAppearanceCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.appearance_title));
        card.addView(labelText(getString(R.string.theme_label)));

        LinearLayout row1 = chipRow(card);
        addThemeChip(row1, Prefs.THEME_LIGHT, R.string.theme_light);
        addThemeChip(row1, Prefs.THEME_DARK, R.string.theme_dark);
        addThemeChip(row1, Prefs.THEME_AMOLED, R.string.theme_amoled);
        LinearLayout row2 = chipRow(card);
        addThemeChip(row2, Prefs.THEME_MINT, R.string.theme_mint);
        addThemeChip(row2, Prefs.THEME_LAVENDER, R.string.theme_lavender);
        addThemeChip(row2, Prefs.THEME_SUNSET, R.string.theme_sunset);
        LinearLayout row3 = chipRow(card);
        addThemeChip(row3, Prefs.THEME_OCEAN, R.string.theme_ocean);
        addThemeChip(row3, Prefs.THEME_ROSE, R.string.theme_rose);
        addThemeChip(row3, Prefs.THEME_CUSTOM, R.string.custom_theme);

        TextView customLabel = labelText(getString(R.string.custom_bg_label));
        customLabel.setPadding(0, dp(10), 0, dp(4));
        card.addView(customLabel);
        LinearLayout customRow1 = chipRow(card);
        LinearLayout customRow2 = chipRow(card);
        int[] customColors = new int[]{
                0xFF1F2933, 0xFF202124, 0xFF263238,
                0xFF2E1A47, 0xFF3B1F2B, 0xFF1B3A2F,
                0xFFF3E5D8, 0xFFE8F0FE, 0xFFE6F4EA,
                0xFFFCE8E6, 0xFFF1F3F4, 0xFFFFF8E1
        };
        for (int i = 0; i < customColors.length; i++) {
            final int color = customColors[i];
            TextView swatch = new TextView(this);
            boolean selected = Prefs.THEME_CUSTOM.equals(Prefs.getTheme(this))
                    && Prefs.getCustomBackground(this) == color;
            swatch.setText(selected ? "\u2713" : "");
            swatch.setTextColor(Util.isDarkColor(color) ? Color.WHITE : 0xFF202124);
            swatch.setTextSize(14);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackgroundDrawable(rounded(color, 16,
                    selected ? theme.accent : theme.divider, selected ? 2 : 1));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(34), dp(34));
            params.setMargins(0, 0, dp(6), dp(6));
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setCustomBackground(SettingsActivity.this, color);
                    Prefs.setTheme(SettingsActivity.this, Prefs.THEME_CUSTOM);
                    recreate();
                }
            });
            (i < 6 ? customRow1 : customRow2).addView(swatch, params);
        }

        TextView accentLabel = labelText(getString(R.string.accent_label));
        accentLabel.setPadding(0, dp(10), 0, dp(4));
        card.addView(accentLabel);

        LinearLayout accents = new LinearLayout(this);
        accents.setOrientation(LinearLayout.HORIZONTAL);
        int selectedAccent = Prefs.getAccent(this);
        for (final int color : Theme.ACCENTS) {
            TextView swatch = new TextView(this);
            swatch.setText(selectedAccent == color ? "✓" : "");
            swatch.setTextColor(Util.isDarkColor(color) ? Color.WHITE : 0xFF202124);
            swatch.setTextSize(15);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackgroundDrawable(rounded(color, 18,
                    selectedAccent == color ? theme.keyText : 0x00000000, 2));
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(dp(36), dp(36));
            swatchParams.setMargins(0, 0, dp(8), 0);
            swatch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setAccent(SettingsActivity.this, color);
                    recreate();
                }
            });
            accents.addView(swatch, swatchParams);
        }
        card.addView(accents);

        addSlider(card, getString(R.string.height_label), " dp", 170, 400,
                Prefs.getKeyboardHeight(this), dp(14), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyboardHeight(SettingsActivity.this, value);
                    }
                });
        addSlider(card, getString(R.string.key_radius_label), " dp", 0, 18,
                Prefs.getKeyRadius(this), dp(8), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyRadius(SettingsActivity.this, value);
                    }
                });
        addSlider(card, getString(R.string.key_text_size_label), " sp", 16, 30,
                Prefs.getKeyTextSize(this), dp(6), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setKeyTextSize(SettingsActivity.this, value);
                    }
                });

        addCheckBox(card, R.string.key_shadow, Prefs.getKeyShadow(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setKeyShadow(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.key_borders, Prefs.getKeyBorders(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setKeyBorders(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.suggestion_bar_visible, Prefs.isSuggestionBarVisible(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSuggestionBarVisible(SettingsActivity.this, isChecked);
                    }
                });

        addOptionChips(card, getString(R.string.space_label_label),
                new int[]{R.string.space_label_language, R.string.space_label_space},
                new String[]{Prefs.SPACE_LABEL_LANGUAGE, Prefs.SPACE_LABEL_SPACE},
                Prefs.getSpaceLabelMode(this), new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setSpaceLabelMode(SettingsActivity.this, value);
                    }
                });
    }

    private void buildKeysCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.keys_title));
        addCheckBox(card, R.string.number_row, Prefs.getNumberRow(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNumberRow(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.number_row_passwords, Prefs.getNumberRowPasswords(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNumberRowPasswords(SettingsActivity.this, isChecked);
                    }
                });
        addOptionChips(card, getString(R.string.one_handed_label),
                new int[]{R.string.one_handed_off, R.string.one_handed_left,
                        R.string.one_handed_right},
                new String[]{Prefs.ONE_HANDED_OFF, Prefs.ONE_HANDED_LEFT,
                        Prefs.ONE_HANDED_RIGHT},
                Prefs.getOneHanded(this), new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setOneHanded(SettingsActivity.this, value);
                    }
                });
        addCheckBox(card, R.string.emoji_key, Prefs.isEmojiKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.language_switch_key, Prefs.isLanguageSwitchKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLanguageSwitchKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.comma_key, Prefs.isCommaKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setCommaKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.period_key, Prefs.isPeriodKeyEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setPeriodKeyEnabled(SettingsActivity.this, isChecked);
                    }
                });
    }

    private void buildToolbarCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.toolbar_title));
        TextView hint = bodyText(getString(R.string.toolbar_hint));
        hint.setPadding(0, 0, 0, dp(6));
        card.addView(hint);
        final List<String> order = Prefs.getToolbarOrder(this);
        final List<String> enabled = Prefs.getToolbarEnabled(this);
        for (int index = 0; index < order.size(); index++) {
            final String id = order.get(index);
            final int position = index;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(2), dp(4), dp(2), dp(4));

            TextView label = new TextView(this);
            label.setText(toolbarLabel(id));
            label.setTextSize(15);
            label.setTextColor(theme.keyText);
            row.addView(label, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.addView(smallButton("\u2191", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (position <= 0) {
                        return;
                    }
                    List<String> current = Prefs.getToolbarOrder(SettingsActivity.this);
                    String moved = current.remove(position);
                    current.add(position - 1, moved);
                    Prefs.setToolbarOrder(SettingsActivity.this, current);
                    recreate();
                }
            }));
            row.addView(smallButton("\u2193", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (position >= order.size() - 1) {
                        return;
                    }
                    List<String> current = Prefs.getToolbarOrder(SettingsActivity.this);
                    String moved = current.remove(position);
                    current.add(position + 1, moved);
                    Prefs.setToolbarOrder(SettingsActivity.this, current);
                    recreate();
                }
            }));

            final boolean isOn = enabled.contains(id);
            final TextView toggle = new TextView(this);
            toggle.setTextSize(13);
            toggle.setGravity(Gravity.CENTER);
            updateTogglePill(toggle, isOn);
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(dp(46), dp(26));
            toggleParams.setMargins(dp(6), 0, 0, 0);
            toggle.setLayoutParams(toggleParams);
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<String> current = Prefs.getToolbarEnabled(SettingsActivity.this);
                    if (current.contains(id)) {
                        if (current.size() <= 1) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.toolbar_keep_one, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        current.remove(id);
                    } else {
                        current.add(id);
                    }
                    Prefs.setToolbarEnabled(SettingsActivity.this, current);
                    updateTogglePill(toggle, current.contains(id));
                }
            });
            row.addView(toggle);
            card.addView(row);
        }
    }

    private TextView smallButton(String text, View.OnClickListener listener) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(16);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(theme.specialKeyText);
        button.setBackgroundDrawable(rounded(theme.specialKeyBg, 10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(34), dp(30));
        params.setMargins(dp(4), 0, 0, 0);
        button.setLayoutParams(params);
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(listener);
        return button;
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
        return getString(R.string.toolbar_hide);
    }

    private void buildTouchCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.touch_title));
        addCheckBox(card, R.string.popup_keys, Prefs.getPopup(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setPopup(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.sound, Prefs.getSound(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSound(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.vibrate, Prefs.getVibrate(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setVibrate(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(card, getString(R.string.vibrate_duration_label), " ms", 5, 60,
                Prefs.getVibrateMs(this), dp(4), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setVibrateMs(SettingsActivity.this, value);
                    }
                });
        addCheckBox(card, R.string.long_press_symbols, Prefs.isLongPressSymbolsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLongPressSymbolsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(card, getString(R.string.long_press_delay_label), " ms", 200, 900,
                Prefs.getLongPressMs(this), dp(4), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setLongPressMs(SettingsActivity.this, value);
                    }
                });
    }

    private void buildCorrectionsCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.corrections_title));
        addCheckBox(card, R.string.suggestions, Prefs.getSuggestions(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSuggestions(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.auto_correct, Prefs.isAutoCorrectEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoCorrectEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.auto_caps, Prefs.getAutoCaps(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoCaps(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.double_space, Prefs.getDoubleSpace(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setDoubleSpace(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.next_word, Prefs.isNextWordEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setNextWordEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.spell_check, Prefs.isSpellCheckEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSpellCheckEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.filter_offensive, Prefs.isFilterOffensiveEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setFilterOffensiveEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.learning, Prefs.getLearning(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setLearning(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.auto_space_punctuation, Prefs.isAutoSpaceAfterPunctuation(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setAutoSpaceAfterPunctuation(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.space_cursor, Prefs.isSpaceCursorEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setSpaceCursorEnabled(SettingsActivity.this, isChecked);
                    }
                });
    }

    private void buildEmojiCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.emoji_section_title));
        addCheckBox(card, R.string.emoji_suggestions, Prefs.isEmojiSuggestionsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiSuggestionsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.emoji_on_symbols, Prefs.isEmojiOnSymbolsEnabled(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiOnSymbolsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.emoji_recents_enabled,
                Prefs.areEmojiRecentsEnabled(this), new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setEmojiRecentsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        card.addView(button(R.string.emoji_recents_clear, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.clearEmojiRecents(SettingsActivity.this);
                        Toast.makeText(SettingsActivity.this,
                                R.string.emoji_recents_cleared, Toast.LENGTH_SHORT).show();
                    }
                }));
        addSlider(card, getString(R.string.emoji_size_label), " sp", 16, 36,
                Prefs.getEmojiSize(this), dp(14), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setEmojiSize(SettingsActivity.this, value);
                    }
                });
    }

    private void buildClipboardCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.clipboard_section_title));
        TextView hint = bodyText(getString(R.string.clipboard_hint));
        hint.setPadding(0, 0, 0, dp(6));
        card.addView(hint);
        addCheckBox(card, R.string.clipboard_history_enabled,
                Prefs.isClipboardHistoryEnabled(this), new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardHistoryEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.clipboard_suggestions,
                Prefs.isClipboardSuggestionsEnabled(this), new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardSuggestionsEnabled(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.clipboard_addresses,
                Prefs.isClipboardAddressesEnabled(this), new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setClipboardAddressesEnabled(SettingsActivity.this, isChecked);
                    }
                });
        card.addView(button(R.string.clipboard_history_clear, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.clearClipboardHistory(SettingsActivity.this);
                        Toast.makeText(SettingsActivity.this,
                                R.string.clipboard_history_cleared, Toast.LENGTH_SHORT).show();
                    }
                }));
    }

    private void buildChineseCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.chinese_title));
        TextView hint = bodyText(getString(R.string.chinese_hint));
        hint.setPadding(0, 0, 0, dp(4));
        card.addView(hint);
    }

    private void buildPrivacyCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.privacy_title));
        TextView hint = bodyText(getString(R.string.privacy_hint));
        hint.setPadding(0, 0, 0, dp(6));
        card.addView(hint);
        card.addView(button(R.string.delete_learned_data, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmDeleteData();
                    }
                }));
    }

    private void confirmDeleteData() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_data_confirm_title)
                .setMessage(R.string.delete_data_confirm_message)
                .setPositiveButton(R.string.delete_data_confirm_yes,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                userDictionary.clear();
                                Prefs.clearClipboardHistory(SettingsActivity.this);
                                Prefs.clearEmojiRecents(SettingsActivity.this);
                                Toast.makeText(SettingsActivity.this,
                                        R.string.delete_data_done, Toast.LENGTH_SHORT).show();
                                refreshDictionaryStatus();
                            }
                        })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private void buildJapaneseCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.japanese_title));
        TextView hint = bodyText(getString(R.string.japanese_hint));
        hint.setPadding(0, 0, 0, dp(8));
        card.addView(hint);

        addOptionChips(card, getString(R.string.jp_layout_label),
                new int[]{R.string.jp_layout_12key, R.string.jp_layout_qwerty},
                new String[]{Prefs.JP_LAYOUT_12KEY, Prefs.JP_LAYOUT_QWERTY},
                Prefs.getJapaneseLayout(this), new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setJapaneseLayout(SettingsActivity.this, value);
                    }
                });
        addCheckBox(card, R.string.jp_qwerty_alphabet, Prefs.getJapaneseQwertyAlphabet(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseQwertyAlphabet(SettingsActivity.this, isChecked);
                    }
                });
        addOptionChips(card, getString(R.string.jp_kana_label),
                new int[]{R.string.jp_kana_hiragana, R.string.jp_kana_katakana,
                        R.string.jp_kana_halfwidth},
                new String[]{Prefs.JP_KANA_HIRAGANA, Prefs.JP_KANA_KATAKANA,
                        Prefs.JP_KANA_HALFWIDTH},
                Prefs.getJapaneseKanaMode(this), new StringSetter() {
                    @Override
                    public void set(String value) {
                        Prefs.setJapaneseKanaMode(SettingsActivity.this, value);
                    }
                });
        addCheckBox(card, R.string.jp_kana_hints, Prefs.getJapaneseKanaHints(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseKanaHints(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.jp_tri_state, Prefs.getJapaneseTriState(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseTriState(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.jp_half_width_space, Prefs.getJapaneseHalfWidthSpace(this),
                new BoolSetter() {
                    @Override
                    public void set(boolean isChecked) {
                        Prefs.setJapaneseHalfWidthSpace(SettingsActivity.this, isChecked);
                    }
                });
        addSlider(card, getString(R.string.jp_flick_sensitivity_label), " dp", 8, 32,
                Prefs.getJapaneseFlickSensitivity(this), dp(8), new IntSetter() {
                    @Override
                    public void set(int value) {
                        Prefs.setJapaneseFlickSensitivity(SettingsActivity.this, value);
                    }
                });
    }

    private void addSlider(LinearLayout parent, String label, final String unit,
                           final int min, final int max, int current, int topPadding,
                           final IntSetter setter) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(0, topPadding, 0, 0);
        TextView labelView = labelText(label);
        final TextView valueView = new TextView(this);
        valueView.setTextColor(theme.accent);
        valueView.setTextSize(14);
        valueView.setText(current + unit);
        valueView.setGravity(Gravity.END);
        header.addView(labelView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(valueView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(header);

        SeekBar seek = new SeekBar(this);
        seek.setMax(max - min);
        seek.setProgress(Util.clamp(current - min, 0, max - min));
        seek.setPadding(0, dp(4), 0, dp(4));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = min + progress;
                valueView.setText(value + unit);
                if (fromUser) {
                    setter.set(value);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        parent.addView(seek);
    }

    private void addOptionChips(LinearLayout parent, String label, int[] labels,
                                String[] values, String current, final StringSetter setter) {
        TextView labelView = labelText(label);
        labelView.setPadding(0, dp(12), 0, 0);
        parent.addView(labelView);
        LinearLayout row = chipRow(parent);
        for (int i = 0; i < labels.length; i++) {
            final String value = values[i];
            TextView chip = new TextView(this);
            chip.setText(labels[i]);
            chip.setTextSize(13);
            chip.setGravity(Gravity.CENTER);
            boolean selected = value.equals(current);
            chip.setTextColor(selected ? theme.accentText : theme.specialKeyText);
            chip.setBackgroundDrawable(rounded(selected ? theme.accent : theme.specialKeyBg, 18,
                    selected ? theme.accent : theme.divider, 1));
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, dp(6), 0);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setter.set(value);
                    recreate();
                }
            });
            row.addView(chip, params);
        }
    }

    private void buildDictionaryCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.dictionary_title));
        TextView hint = bodyText(getString(R.string.dictionary_hint));
        hint.setPadding(0, 0, 0, dp(8));
        card.addView(hint);

        dictionaryStatus = new TextView(this);
        dictionaryStatus.setTextSize(14);
        dictionaryStatus.setTextColor(theme.accent);
        dictionaryStatus.setPadding(0, 0, 0, dp(6));
        card.addView(dictionaryStatus);

        importTarget = new TextView(this);
        importTarget.setTextSize(13);
        importTarget.setTextColor(theme.barText);
        importTarget.setPadding(0, 0, 0, dp(8));
        card.addView(importTarget);

        card.addView(button(R.string.import_dictionary, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                        intent.setType("text/*");
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        try {
                            startActivityForResult(Intent.createChooser(intent,
                                    getString(R.string.import_dictionary)), REQUEST_IMPORT);
                        } catch (Exception e) {
                            Toast.makeText(SettingsActivity.this,
                                    R.string.import_failed, Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
        card.addView(button(R.string.personal_dict_add, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAddWordDialog();
                    }
                }));
        card.addView(button(R.string.clear_learned, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        userDictionary.clear();
                        Toast.makeText(SettingsActivity.this,
                                R.string.learned_cleared, Toast.LENGTH_SHORT).show();
                        refreshDictionaryStatus();
                    }
                }));
    }

    private void showAddWordDialog() {
        final Language language = currentDictionaryLanguage();
        final EditText input = new EditText(this);
        input.setHint(R.string.personal_dict_add_hint);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(theme.keyText);
        input.setHintTextColor(theme.barText);
        int pad = dp(16);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.personal_dict_add)
                .setMessage(language.nativeName)
                .setView(input)
                .setPositiveButton(R.string.personal_dict_add_action, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        String word = input.getText().toString().trim();
                        if (word.length() == 0) {
                            return;
                        }
                        List<String> words = new ArrayList<String>();
                        words.add(word.toLowerCase());
                        userDictionary.addWords(language.code, words);
                        Toast.makeText(SettingsActivity.this,
                                R.string.personal_dict_added, Toast.LENGTH_SHORT).show();
                        refreshDictionaryStatus();
                    }
                })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private void buildAboutCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.about_title));
        TextView version = new TextView(this);
        String versionName;
        try {
            versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            versionName = "1.0.0";
        }
        version.setText(getString(R.string.version_label, versionName));
        version.setTextSize(14);
        version.setTextColor(theme.accent);
        version.setPadding(0, 0, 0, dp(6));
        card.addView(version);

        TextView about = bodyText(getString(R.string.about_text));
        about.setLineSpacing(dp(2), 1f);
        card.addView(about);
        card.addView(button(R.string.view_license, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLicense();
                    }
                }));
        card.addView(button(R.string.reset_settings, theme.specialKeyBg,
                theme.specialKeyText, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmReset();
                    }
                }));
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.reset_confirm_title)
                .setMessage(R.string.reset_confirm_message)
                .setPositiveButton(R.string.reset_confirm_yes,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                Prefs.resetAll(SettingsActivity.this);
                                Toast.makeText(SettingsActivity.this,
                                        R.string.reset_done, Toast.LENGTH_SHORT).show();
                                recreate();
                            }
                        })
                .setNegativeButton(R.string.reset_confirm_no, null)
                .show();
    }

    private LinearLayout chipRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));
        parent.addView(row);
        return row;
    }

    private void addThemeChip(LinearLayout row, final String themeName, int labelRes) {
        TextView chip = new TextView(this);
        chip.setText(labelRes);
        chip.setTextSize(13);
        chip.setGravity(Gravity.CENTER);
        boolean selected = themeName.equals(Prefs.getTheme(this));
        chip.setTextColor(selected ? theme.accentText : theme.specialKeyText);
        chip.setBackgroundDrawable(rounded(selected ? theme.accent : theme.specialKeyBg, 18,
                selected ? theme.accent : theme.divider, 1));
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, dp(6), 0);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setTheme(SettingsActivity.this, themeName);
                recreate();
            }
        });
        row.addView(chip, params);
    }

    private void addCheckBox(LinearLayout parent, int labelRes, boolean checked,
                             final BoolSetter setter) {
        final boolean[] state = new boolean[]{checked};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(5), dp(2), dp(5));
        row.setClickable(true);
        row.setFocusable(true);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(15);
        label.setTextColor(theme.keyText);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView toggle = new TextView(this);
        toggle.setTextSize(13);
        toggle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(dp(46), dp(26));
        row.addView(toggle, toggleParams);
        updateTogglePill(toggle, state[0]);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                state[0] = !state[0];
                updateTogglePill(toggle, state[0]);
                setter.set(state[0]);
            }
        });
        parent.addView(row);
    }

    private void updateTogglePill(TextView toggle, boolean on) {
        toggle.setText(on ? "\u2713" : "");
        toggle.setTextColor(on ? theme.accentText : theme.specialKeyText);
        toggle.setBackgroundDrawable(rounded(on ? theme.accent : theme.specialKeyBg, 13,
                on ? theme.accent : theme.divider, 1));
    }

    private TextView button(int labelRes, int background, int foreground, View.OnClickListener l) {
        TextView button = new TextView(this);
        button.setText(labelRes);
        button.setTextSize(15);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(foreground);
        button.setBackgroundDrawable(rounded(background, 12));
        button.setPadding(dp(12), dp(11), dp(12), dp(11));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(l);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(4), 0, dp(4));
        button.setLayoutParams(params);
        return button;
    }

    private TextView labelText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(15);
        view.setTextColor(theme.keyText);
        return view;
    }

    private TextView bodyText(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(theme.barText);
        view.setLineSpacing(dp(1), 1f);
        return view;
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
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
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
            bundled = 154845;
        } else if (Language.ZH.equals(language.code)) {
            bundled = 132962;
        } else if (Language.YUE.equals(language.code)) {
            bundled = 156353;
        } else {
            bundled = 20000;
        }
        dictionaryStatus.setText(getString(R.string.dictionary_status, bundled, learned,
                language.nativeName));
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
                    words.add(word.toLowerCase());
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
        Toast.makeText(this, getString(R.string.import_success, words.size()),
                Toast.LENGTH_SHORT).show();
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
    private static class Api21 {
        static void setStatusBarColor(Activity activity, int color) {
            activity.getWindow().setStatusBarColor(color);
        }

        static void setLetterSpacing(TextView view, float spacing) {
            view.setLetterSpacing(spacing);
        }

        static void tintCheckBox(CheckBox checkBox, int color) {
            checkBox.setButtonTintList(ColorStateList.valueOf(color));
        }
    }
}
