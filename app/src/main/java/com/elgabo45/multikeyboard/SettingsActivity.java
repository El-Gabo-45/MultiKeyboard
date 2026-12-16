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
        buildSetupCard(content);
        buildLanguagesCard(content);
        buildAppearanceCard(content);
        buildTypingCard(content);
        buildDictionaryCard(content);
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

        LinearLayout heightRow = new LinearLayout(this);
        heightRow.setOrientation(LinearLayout.HORIZONTAL);
        heightRow.setPadding(0, dp(14), 0, 0);
        TextView heightLabel = labelText(getString(R.string.height_label));
        final TextView heightValue = new TextView(this);
        heightValue.setTextColor(theme.accent);
        heightValue.setTextSize(14);
        final int currentHeight = Prefs.getKeyboardHeight(this);
        heightValue.setText(currentHeight + " dp");
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueParams.weight = 1;
        heightValue.setGravity(Gravity.END);
        heightRow.addView(heightLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heightRow.addView(heightValue, valueParams);
        card.addView(heightRow);

        SeekBar seek = new SeekBar(this);
        seek.setMax(190);
        seek.setProgress(Util.clamp(currentHeight - 170, 0, 190));
        seek.setPadding(0, dp(4), 0, dp(4));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = 170 + progress;
                heightValue.setText(value + " dp");
                if (fromUser) {
                    Prefs.setKeyboardHeight(SettingsActivity.this, value);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        card.addView(seek);

        addCheckBox(card, R.string.number_row, Prefs.getNumberRow(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setNumberRow(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.key_borders, Prefs.getKeyBorders(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setKeyBorders(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.popup_keys, Prefs.getPopup(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setPopup(SettingsActivity.this, isChecked);
                    }
                });
    }

    private void buildTypingCard(LinearLayout parent) {
        LinearLayout card = addCardSection(parent, getString(R.string.typing_title));
        addCheckBox(card, R.string.sound, Prefs.getSound(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setSound(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.vibrate, Prefs.getVibrate(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setVibrate(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.auto_caps, Prefs.getAutoCaps(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setAutoCaps(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.double_space, Prefs.getDoubleSpace(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setDoubleSpace(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.suggestions, Prefs.getSuggestions(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setSuggestions(SettingsActivity.this, isChecked);
                    }
                });
        addCheckBox(card, R.string.learning, Prefs.getLearning(this),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        Prefs.setLearning(SettingsActivity.this, isChecked);
                    }
                });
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
                             CompoundButton.OnCheckedChangeListener listener) {
        CheckBox check = new CheckBox(this);
        check.setText(labelRes);
        check.setTextSize(15);
        check.setTextColor(theme.keyText);
        check.setChecked(checked);
        check.setPadding(dp(2), dp(6), 0, dp(6));
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.tintCheckBox(check, theme.accent);
        }
        check.setOnCheckedChangeListener(listener);
        parent.addView(check);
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
        dictionaryStatus.setText(getString(R.string.dictionary_status, 20000, learned,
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
