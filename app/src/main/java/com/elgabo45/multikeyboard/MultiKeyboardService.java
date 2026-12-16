package com.elgabo45.multikeyboard;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.elgabo45.multikeyboard.input.HangulComposer;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.input.SuggestionEngine;
import com.elgabo45.multikeyboard.ui.ClipboardPanel;
import com.elgabo45.multikeyboard.ui.EmojiPanel;
import com.elgabo45.multikeyboard.ui.KeyboardView;
import com.elgabo45.multikeyboard.ui.LanguagePanel;
import com.elgabo45.multikeyboard.ui.OverlayView;
import com.elgabo45.multikeyboard.ui.SuggestionBar;
import com.elgabo45.multikeyboard.ui.Theme;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;

import java.util.ArrayList;
import java.util.List;

/** Multilingual, Gboard-inspired input method. */
public class MultiKeyboardService extends InputMethodService
        implements KeyboardView.Listener, SuggestionBar.Listener,
        EmojiPanel.Listener, ClipboardPanel.Listener, LanguagePanel.Listener {

    private static final long DOUBLE_TAP_MS = 360;
    private static final long DOUBLE_SPACE_MS = 750;

    private SuggestionEngine engine;
    private Theme theme;
    private FrameLayout root;
    private LinearLayout column;
    private SuggestionBar suggestionBar;
    private FrameLayout keyboardContainer;
    private KeyboardView keyboardView;
    private EmojiPanel emojiPanel;
    private ClipboardPanel clipboardPanel;
    private LanguagePanel languagePanel;
    private OverlayView overlay;

    private Language language = Language.ENGLISH;
    private int mode = KeyboardLayout.MODE_LETTERS;
    private boolean shift;
    private boolean capsLock;
    private EditorInfo editorInfo;
    private boolean password;
    private boolean noSuggestions;
    private String enterLabel = "";

    private String currentWord = "";
    private String koreanWord = "";
    private final HangulComposer composer = new HangulComposer();

    private long lastShiftTap;
    private long lastSpaceTap;
    private boolean lastWasSpace;
    private boolean viewsReady;

    @Override
    public void onCreate() {
        super.onCreate();
        engine = new SuggestionEngine(this);
        engine.setLearningEnabled(Prefs.getLearning(this));
        String last = Prefs.getLastLanguage(this);
        if (!Prefs.isLanguageEnabled(this, last)) {
            List<String> enabled = Prefs.getEnabledLanguages(this);
            last = enabled.get(0);
        }
        final Language startup = Language.get(last);
        if (startup != null) {
            language = startup;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    engine.preload(startup);
                }
            }, "dict-preload").start();
        }
    }

    @Override
    public View onCreateInputView() {
        theme = Theme.fromPrefs(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(theme.keyboardBg);

        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        suggestionBar = new SuggestionBar(this);
        suggestionBar.setTheme(theme);
        suggestionBar.setListener(this);
        column.addView(suggestionBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Util.dpi(this, 42)));

        keyboardContainer = new FrameLayout(this);
        column.addView(keyboardContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Util.dpi(this, 250)));

        keyboardView = new KeyboardView(this);
        keyboardView.setTheme(theme);
        keyboardView.setListener(this);
        keyboardContainer.addView(keyboardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        emojiPanel = new EmojiPanel(this);
        emojiPanel.setTheme(theme);
        emojiPanel.setListener(this);
        emojiPanel.setVisibility(View.GONE);
        keyboardContainer.addView(emojiPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        clipboardPanel = new ClipboardPanel(this);
        clipboardPanel.setTheme(theme);
        clipboardPanel.setListener(this);
        clipboardPanel.setVisibility(View.GONE);
        keyboardContainer.addView(clipboardPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        overlay = new OverlayView(this);
        overlay.setTheme(theme);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        keyboardView.setOverlay(overlay);

        languagePanel = new LanguagePanel(this);
        languagePanel.setTheme(theme);
        languagePanel.setListener(this);
        root.addView(languagePanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        languagePanel.setVisibility(View.GONE);

        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        viewsReady = true;
        updateHeight();
        applyTheme();
        applyKeyboardState(true);
        return root;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        editorInfo = attribute;
        currentWord = "";
        koreanWord = "";
        composer.reset();
        lastWasSpace = false;
        lastShiftTap = 0;

        int inputType = attribute == null ? InputType.TYPE_CLASS_TEXT : attribute.inputType;
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        int typeClass = inputType & InputType.TYPE_MASK_CLASS;
        password = typeClass == InputType.TYPE_CLASS_TEXT
                && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
        noSuggestions = password
                || (inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0;
        mode = (typeClass == InputType.TYPE_CLASS_NUMBER
                || typeClass == InputType.TYPE_CLASS_PHONE
                || typeClass == InputType.TYPE_CLASS_DATETIME)
                ? KeyboardLayout.MODE_NUMBERS : KeyboardLayout.MODE_LETTERS;
        enterLabel = resolveEnterLabel(attribute);
        shift = false;
        capsLock = false;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!viewsReady) {
            return;
        }
        engine.setLearningEnabled(Prefs.getLearning(this));
        engine.invalidateUserCache();
        chooseLanguageForStart();
        applyTheme();
        updateHeight();
        showKeyboardPanel();
        shift = shouldAutoShift();
        capsLock = false;
        applyKeyboardState(false);
        updateSuggestions();
    }

    private void chooseLanguageForStart() {
        String last = Prefs.getLastLanguage(this);
        Language candidate = Language.get(last);
        if (candidate != null && Prefs.isLanguageEnabled(this, candidate.code)) {
            language = candidate;
            return;
        }
        List<String> enabled = Prefs.getEnabledLanguages(this);
        language = Language.get(enabled.get(0));
        if (language == null) {
            language = Language.ENGLISH;
        }
    }

    private String resolveEnterLabel(EditorInfo info) {
        if (info == null) {
            return "";
        }
        if (info.actionLabel != null && info.actionId != 0) {
            return info.actionLabel.toString();
        }
        int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if (action == EditorInfo.IME_ACTION_SEARCH) {
            return getString(R.string.key_search);
        }
        if (action == EditorInfo.IME_ACTION_GO) {
            return getString(R.string.key_go);
        }
        if (action == EditorInfo.IME_ACTION_SEND) {
            return getString(R.string.key_send);
        }
        if (action == EditorInfo.IME_ACTION_NEXT) {
            return getString(R.string.key_next);
        }
        if (action == EditorInfo.IME_ACTION_DONE) {
            return getString(R.string.key_done);
        }
        return "";
    }

    private void applyTheme() {
        Theme latest = Theme.fromPrefs(this);
        if (theme != null && latest.name.equals(theme.name) && latest.accent == theme.accent) {
            return;
        }
        theme = latest;
        if (!viewsReady) {
            return;
        }
        root.setBackgroundColor(theme.keyboardBg);
        suggestionBar.setTheme(theme);
        keyboardView.setTheme(theme);
        overlay.setTheme(theme);
        emojiPanel.setTheme(theme);
        clipboardPanel.setTheme(theme);
        languagePanel.setTheme(theme);
    }

    private void updateHeight() {
        if (!viewsReady) {
            return;
        }
        int kbDp = Prefs.getKeyboardHeight(this) + (Prefs.getNumberRow(this) ? 36 : 0);
        if (Util.isLandscape(this)) {
            kbDp = Math.min(kbDp, 220);
        }
        int kbPx = Util.dpi(this, kbDp);
        ViewGroup.LayoutParams kbParams = keyboardContainer.getLayoutParams();
        kbParams.height = kbPx;
        keyboardContainer.setLayoutParams(kbParams);

        int totalHeight = kbPx + Util.dpi(this, 42);
        ViewGroup.LayoutParams columnParams = column.getLayoutParams();
        columnParams.height = totalHeight;
        column.setLayoutParams(columnParams);

        ViewGroup.LayoutParams overlayParams = overlay.getLayoutParams();
        overlayParams.height = totalHeight;
        overlay.setLayoutParams(overlayParams);
    }

    private void applyKeyboardState(boolean autoShift) {
        if (!viewsReady) {
            return;
        }
        if (autoShift && !capsLock) {
            shift = shouldAutoShift();
        }
        boolean effectiveShift = shift || capsLock;
        keyboardView.setKeyboard(language, mode, effectiveShift, capsLock,
                Prefs.getNumberRow(this));
        keyboardView.setEnterLabel(enterLabel);
        keyboardView.invalidate();
    }

    private boolean shouldAutoShift() {
        if (!Prefs.getAutoCaps(this) || editorInfo == null || password) {
            return false;
        }
        int type = editorInfo.inputType;
        int variation = type & InputType.TYPE_MASK_VARIATION;
        if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_URI) {
            return false;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return false;
        }
        try {
            int caps = ic.getCursorCapsMode(type);
            return caps != 0;
        } catch (Exception e) {
            return false;
        }
    }

    private void updateAutoShiftAfterSpace() {
        if (capsLock) {
            return;
        }
        boolean auto = shouldAutoShift();
        if (auto != shift) {
            shift = auto;
            applyKeyboardState(false);
        }
    }

    private boolean isKorean() {
        return language.layout == Language.LAYOUT_HANGUL;
    }

    // ---------------------------------------------------------------------
    // KeyboardView.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onText(String text) {
        if (text == null || text.length() == 0) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        if (isKorean() && HangulComposer.isJamo(text)) {
            String committed = composer.input(text);
            if (committed.length() > 0) {
                koreanWord += committed;
            }
            ic.setComposingText(koreanWord + composer.currentText(), 1);
            updateSuggestions();
            if (!capsLock) {
                shift = false;
                applyKeyboardState(false);
            }
            return;
        }
        if (isKorean()) {
            commitCurrentWord(false);
            ic.commitText(text, 1);
            updateSuggestions();
            afterPunctuationOrSymbol(text);
            return;
        }
        if (Util.isLetter(text)) {
            currentWord += text;
            ic.setComposingText(currentWord, 1);
            updateSuggestions();
            if (!capsLock) {
                shift = false;
                applyKeyboardState(false);
            }
        } else {
            commitCurrentWord(false);
            ic.commitText(text, 1);
            updateSuggestions();
            afterPunctuationOrSymbol(text);
        }
    }

    private void afterPunctuationOrSymbol(String text) {
        if (capsLock) {
            return;
        }
        if (Prefs.getAutoCaps(this)
                && (text.equals(".") || text.equals("!") || text.equals("?")
                || text.equals("\u2026"))) {
            shift = true;
        } else if (!Prefs.getAutoCaps(this)) {
            shift = false;
        } else {
            shift = false;
        }
        applyKeyboardState(false);
    }

    @Override
    public void onBackspace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        if (isKorean()) {
            if (composer.backspace()) {
                ic.setComposingText(koreanWord + composer.currentText(), 1);
                updateSuggestions();
                return;
            }
            if (koreanWord.length() > 0) {
                koreanWord = koreanWord.substring(0, koreanWord.length() - 1);
                if (koreanWord.length() > 0) {
                    ic.setComposingText(koreanWord, 1);
                } else {
                    ic.finishComposingText();
                }
                updateSuggestions();
                return;
            }
            deleteOne(ic);
            updateSuggestions();
            return;
        }
        if (currentWord.length() > 0) {
            currentWord = Util.removeLastCodePoint(currentWord);
            if (currentWord.length() > 0) {
                ic.setComposingText(currentWord, 1);
            } else {
                ic.finishComposingText();
            }
            updateSuggestions();
            return;
        }
        deleteOne(ic);
        updateSuggestions();
        if (!capsLock && Prefs.getAutoCaps(this) && shift != shouldAutoShift()) {
            shift = shouldAutoShift();
            applyKeyboardState(false);
        }
    }

    private void deleteOne(InputConnection ic) {
        CharSequence selected = ic.getSelectedText(0);
        if (selected != null && selected.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        if (!ic.deleteSurroundingText(1, 0)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        }
    }

    @Override
    public void onEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        commitCurrentWord(false);
        InputConnection input = getCurrentInputConnection();
        if (input == null) {
            return;
        }
        EditorInfo info = editorInfo;
        int action = info == null ? EditorInfo.IME_ACTION_NONE
                : info.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean multiline = info != null
                && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        if (info != null && action != EditorInfo.IME_ACTION_NONE
                && action != EditorInfo.IME_ACTION_UNSPECIFIED
                && !(multiline && action == EditorInfo.IME_ACTION_NONE)) {
            input.performEditorAction(action);
        } else {
            input.commitText("\n", 1);
        }
        lastWasSpace = false;
        if (!capsLock) {
            shift = Prefs.getAutoCaps(this);
            applyKeyboardState(false);
        }
    }

    @Override
    public void onSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        boolean composing = isKorean() ? (composer.hasComposing() || koreanWord.length() > 0)
                : currentWord.length() > 0;
        long now = SystemClock.uptimeMillis();
        if (!composing && lastWasSpace && Prefs.getDoubleSpace(this)
                && now - lastSpaceTap < DOUBLE_SPACE_MS) {
            ic.deleteSurroundingText(1, 0);
            ic.commitText(". ", 1);
            lastWasSpace = false;
            lastSpaceTap = 0;
            if (!capsLock) {
                shift = Prefs.getAutoCaps(this);
                applyKeyboardState(false);
            }
            updateSuggestions();
            return;
        }
        if (composing) {
            commitCurrentWord(true);
            lastWasSpace = true;
            lastSpaceTap = now;
        } else if (lastWasSpace && now - lastSpaceTap < DOUBLE_SPACE_MS
                && Prefs.getDoubleSpace(this)) {
            ic.deleteSurroundingText(1, 0);
            ic.commitText(". ", 1);
            lastWasSpace = false;
            lastSpaceTap = 0;
            if (!capsLock) {
                shift = Prefs.getAutoCaps(this);
                applyKeyboardState(false);
            }
        } else {
            ic.commitText(" ", 1);
            lastWasSpace = true;
            lastSpaceTap = now;
        }
        updateSuggestions();
        updateAutoShiftAfterSpace();
    }

    @Override
    public void onShift() {
        long now = SystemClock.uptimeMillis();
        if (now - lastShiftTap <= DOUBLE_TAP_MS) {
            capsLock = !capsLock;
            shift = capsLock;
        } else if (capsLock) {
            capsLock = false;
            shift = false;
        } else {
            shift = !shift;
        }
        lastShiftTap = now;
        applyKeyboardState(false);
    }

    @Override
    public void onMode(int newMode) {
        if (mode == newMode) {
            return;
        }
        mode = newMode;
        if (mode != KeyboardLayout.MODE_LETTERS) {
            shift = false;
        }
        applyKeyboardState(false);
        updateSuggestions();
    }

    @Override
    public void onLanguage() {
        switchToNextLanguage();
    }

    @Override
    public void onLanguageLongPress() {
        showLanguagePanel();
    }

    @Override
    public void onEmoji() {
        if (emojiPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        } else {
            showEmojiPanel();
        }
    }

    @Override
    public void onSettings() {
        openSettings();
    }

    @Override
    public void onHide() {
        requestHideSelf(0);
    }

    @Override
    public void onClipboard() {
        if (clipboardPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        } else {
            showClipboardPanel();
        }
    }

    // ---------------------------------------------------------------------
    // SuggestionBar.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onSuggestion(String suggestion) {
        if (suggestion == null || suggestion.length() == 0) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        ic.commitText(suggestion + " ", 1);
        engine.learn(language, suggestion);
        resetComposing();
        suggestionBar.setSuggestions(null);
        lastWasSpace = true;
        lastSpaceTap = SystemClock.uptimeMillis();
        if (!capsLock) {
            shift = shouldAutoShift();
            applyKeyboardState(false);
        }
    }

    // ---------------------------------------------------------------------
    // EmojiPanel.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onEmoji(String emoji) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || emoji == null) {
            return;
        }
        if (isKorean() ? (composer.hasComposing() || koreanWord.length() > 0)
                : currentWord.length() > 0) {
            commitCurrentWord(false);
        }
        ic.commitText(emoji, 1);
        updateSuggestions();
    }

    @Override
    public void onAbc() {
        showKeyboardPanel();
    }

    // ---------------------------------------------------------------------
    // ClipboardPanel.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onPaste(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null && text != null) {
            commitCurrentWord(false);
            ic.commitText(text, 1);
        }
        showKeyboardPanel();
        updateSuggestions();
    }

    // ---------------------------------------------------------------------
    // Shared actions
    // ---------------------------------------------------------------------

    private void commitCurrentWord(boolean trailingSpace) {
        InputConnection ic = getCurrentInputConnection();
        String word;
        if (isKorean()) {
            word = koreanWord + composer.currentText();
            koreanWord = "";
            composer.reset();
        } else {
            word = currentWord;
            currentWord = "";
        }
        if (ic != null) {
            if (word.length() > 0) {
                ic.commitText(trailingSpace ? word + " " : word, 1);
                engine.learn(language, word);
            } else if (trailingSpace) {
                ic.commitText(" ", 1);
            } else {
                ic.finishComposingText();
            }
        }
        if (viewsReady && suggestionBar != null) {
            suggestionBar.setSuggestions(null);
        }
    }

    private void resetComposing() {
        currentWord = "";
        koreanWord = "";
        composer.reset();
    }

    private void updateSuggestions() {
        if (!viewsReady) {
            return;
        }
        if (!Prefs.getSuggestions(this) || noSuggestions
                || mode != KeyboardLayout.MODE_LETTERS) {
            suggestionBar.setSuggestions(null);
            return;
        }
        String prefix = isKorean() ? (koreanWord + composer.currentText()) : currentWord;
        if (prefix.length() == 0) {
            suggestionBar.setSuggestions(null);
            return;
        }
        List<String> suggestions = engine.getSuggestions(language, prefix, 3);
        suggestionBar.setSuggestions(suggestions);
    }

    private void switchToNextLanguage() {
        List<String> enabled = Prefs.getEnabledLanguages(this);
        if (enabled.size() <= 1) {
            Toast.makeText(this, R.string.enable_more_languages, Toast.LENGTH_SHORT).show();
            return;
        }
        int index = enabled.indexOf(language.code);
        int next = (index + 1) % enabled.size();
        Language nextLanguage = Language.get(enabled.get(next));
        if (nextLanguage != null) {
            setLanguage(nextLanguage);
        }
    }

    private void setLanguage(Language newLanguage) {
        if (newLanguage == null || newLanguage.code.equals(language.code)) {
            showKeyboardPanel();
            return;
        }
        commitCurrentWord(false);
        language = newLanguage;
        Prefs.setLastLanguage(this, language.code);
        mode = KeyboardLayout.MODE_LETTERS;
        capsLock = false;
        shift = shouldAutoShift();
        showKeyboardPanel();
        applyKeyboardState(false);
        updateSuggestions();
        Toast.makeText(this, language.nativeName, Toast.LENGTH_SHORT).show();
    }

    private void showLanguagePanel() {
        if (!viewsReady || languagePanel == null) {
            return;
        }
        List<String> enabled = Prefs.getEnabledLanguages(this);
        List<Language> languages = new ArrayList<Language>();
        for (int i = 0; i < enabled.size(); i++) {
            Language item = Language.get(enabled.get(i));
            if (item != null) {
                languages.add(item);
            }
        }
        if (languages.size() <= 1) {
            Toast.makeText(this, R.string.enable_more_languages, Toast.LENGTH_SHORT).show();
            return;
        }
        overlay.hide();
        emojiPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        keyboardView.setVisibility(View.VISIBLE);
        languagePanel.show(languages, language);
    }

    @Override
    public void onLanguageSelected(Language selected) {
        if (selected != null) {
            setLanguage(selected);
        }
    }

    private void openSettings() {
        Intent intent = new Intent(this, SettingsActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void showKeyboardPanel() {
        if (!viewsReady) {
            return;
        }
        keyboardView.setVisibility(View.VISIBLE);
        emojiPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        languagePanel.setVisibility(View.GONE);
        overlay.hide();
    }

    private void showEmojiPanel() {
        if (!viewsReady) {
            return;
        }
        overlay.hide();
        languagePanel.setVisibility(View.GONE);
        emojiPanel.refreshRecents();
        emojiPanel.setVisibility(View.VISIBLE);
        clipboardPanel.setVisibility(View.GONE);
        keyboardView.setVisibility(View.GONE);
    }

    private void showClipboardPanel() {
        if (!viewsReady) {
            return;
        }
        overlay.hide();
        languagePanel.setVisibility(View.GONE);
        clipboardPanel.refresh();
        clipboardPanel.setVisibility(View.VISIBLE);
        emojiPanel.setVisibility(View.GONE);
        keyboardView.setVisibility(View.GONE);
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                candidatesStart, candidatesEnd);
        if (viewsReady && (currentWord.length() > 0 || composer.hasComposing()
                || koreanWord.length() > 0) && candidatesStart < 0
                && newSelStart != oldSelStart) {
            resetComposing();
            updateSuggestions();
        }
    }

    @Override
    public void onFinishInput() {
        commitCurrentWord(false);
        resetComposing();
        if (viewsReady) {
            overlay.hide();
            showKeyboardPanel();
        }
        super.onFinishInput();
    }

    @Override
    public void onWindowHidden() {
        if (viewsReady) {
            overlay.hide();
            languagePanel.setVisibility(View.GONE);
        }
        super.onWindowHidden();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public void onDestroy() {
        if (engine != null) {
            engine.close();
        }
        super.onDestroy();
    }
}
