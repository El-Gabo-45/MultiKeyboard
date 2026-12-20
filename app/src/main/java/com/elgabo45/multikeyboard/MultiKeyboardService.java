package com.elgabo45.multikeyboard;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.inputmethodservice.InputMethodService;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.elgabo45.multikeyboard.input.AutoCorrectRejectionCache;
import com.elgabo45.multikeyboard.input.EmojiData;
import com.elgabo45.multikeyboard.input.HangulComposer;
import com.elgabo45.multikeyboard.input.JapaneseInput;
import com.elgabo45.multikeyboard.input.JapaneseRomaji;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.input.SuggestionEngine;
import com.elgabo45.multikeyboard.ui.CandidatePanel;
import com.elgabo45.multikeyboard.ui.ClipboardPanel;
import com.elgabo45.multikeyboard.ui.EditTextPanel;
import com.elgabo45.multikeyboard.ui.EmojiPanel;
import com.elgabo45.multikeyboard.ui.GifPanel;
import com.elgabo45.multikeyboard.ui.KeyboardView;
import com.elgabo45.multikeyboard.ui.LanguagePanel;
import com.elgabo45.multikeyboard.ui.OverlayView;
import com.elgabo45.multikeyboard.ui.RecentEmojiBar;
import com.elgabo45.multikeyboard.ui.ResizePanel;
import com.elgabo45.multikeyboard.ui.SuggestionBar;
import com.elgabo45.multikeyboard.ui.Theme;
import com.elgabo45.multikeyboard.ui.ToolbarMenuPanel;
import com.elgabo45.multikeyboard.util.ClipboardEntry;
import com.elgabo45.multikeyboard.util.ClipboardImageStore;
import com.elgabo45.multikeyboard.util.ClipboardReader;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.ScreenshotImporter;
import com.elgabo45.multikeyboard.util.Util;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Multilingual, Gboard-inspired input method. */
public class MultiKeyboardService extends InputMethodService
        implements KeyboardView.Listener,
                SuggestionBar.Listener,
                EmojiPanel.Listener,
                ClipboardPanel.Listener,
                LanguagePanel.Listener,
                CandidatePanel.Listener,
                ToolbarMenuPanel.Listener,
                EditTextPanel.Listener,
                ResizePanel.Listener,
                SuggestionEngine.Listener {

    private static MultiKeyboardService instance;

    public static MultiKeyboardService getInstance() {
        return instance;
    }

    private final android.os.Handler mainHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable suggestionsRunnable =
            new Runnable() {
                @Override
                public void run() {
                    updateSuggestionsNow();
                }
            };

    private static final long DOUBLE_TAP_MS = 360;
    private static final long DOUBLE_SPACE_MS = 750;
    private static final long CYCLE_WAIT_MS = 800;
    private static final int UNDO_LIMIT = 30;
    private static final int UNDO_TEXT_WINDOW = 600;
    private static final int CANDIDATE_MAX = 48;
    private static final int SUGGESTION_MAX = 18;

    private SuggestionEngine engine;
    private dev.dettmer.swipetype.android.SwipeTypeEngine swipeEngine;
    private boolean swipeEngineReady;
    private String swipeDictLang;
    private String swipeDictionaryLoadingLang;
    private String swipeUnavailableLang;
    private String swipeLayoutFingerprint;
    private volatile int swipeDictionaryLoadGeneration;
    private final ExecutorService swipeDictionaryExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService clipboardExecutor = Executors.newSingleThreadExecutor();
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipboardListener;
    private ContentObserver screenshotObserver;
    private Runnable pendingScreenshotImport;
    private boolean reopenClipboardAfterPermission;
    private boolean clipboardServiceDestroyed;
    private long swipeRequestGeneration;
    private boolean swipeServiceDestroyed;
    private Theme theme;
    private FrameLayout root;
    private LinearLayout column;
    private RecentEmojiBar recentEmojiBar;
    private SuggestionBar suggestionBar;
    private FrameLayout keyboardContainer;
    private KeyboardView keyboardView;
    private EmojiPanel emojiPanel;
    private GifPanel gifPanel;
    private ClipboardPanel clipboardPanel;
    private CandidatePanel candidatePanel;
    private ToolbarMenuPanel toolbarMenuPanel;
    private EditTextPanel editTextPanel;
    private ResizePanel resizePanel;
    private LanguagePanel languagePanel;
    private OverlayView overlay;
    private int popupHeadroomPx;

    private Language language = Language.ENGLISH;
    private int mode = KeyboardLayout.MODE_LETTERS;
    private boolean shift;
    private boolean capsLock;
    private EditorInfo editorInfo;
    private boolean password;
    private boolean noSuggestions;
    private boolean noLearning;
    private String enterLabel = "";

    private String currentWord = "";
    private boolean adoptingCursorWord;
    private String lastAutoCorrectOriginal = null;
    private String lastAutoCorrectReplacement = null;
    private final AutoCorrectRejectionCache rejectedAutoCorrections =
            new AutoCorrectRejectionCache(AUTOCORRECT_REJECTION_MS, MAX_REJECTED_AUTOCORRECTIONS);
    private String koreanWord = "";
    private String japaneseKana = "";
    private String romajiRaw = "";
    private String phoneticBuffer = "";
    private boolean pendingAutoSpace;
    private boolean clipboardSuggestionActive;
    private ClipboardEntry clipboardSuggestionEntry;
    private String clipboardSuggestionDisplay = "";
    private String previousWord = "";
    private String previousPreviousWord = "";
    private final List<String> japaneseCandidates = new ArrayList<String>();
    private boolean candidateExpanded;
    private boolean suggestionsAreNextWord;
    private String[] lastCycleRow;
    private int lastCycleIndex = -1;
    private long lastCycleTime;
    private boolean cycleDisabled;
    private final HangulComposer composer = new HangulComposer();

    private static final int JP_MODE_KANA = 0;
    private static final int JP_MODE_ALPHABET = 1;
    private static final int JP_MODE_NUMBER = 2;
    private static final long AUTOCORRECT_REJECTION_MS = 30000L;
    private static final int MAX_REJECTED_AUTOCORRECTIONS = 128;
    private static final int CURSOR_WORD_WINDOW = 128;

    private int japaneseMode = JP_MODE_KANA;
    private long lastShiftTap;
    private long lastSpaceTap;
    private boolean lastWasSpace;
    private boolean viewsReady;
    private final ArrayDeque<String> undoStack = new ArrayDeque<String>();
    private boolean undoApplying;
    private Map<String, String> emojiWords;
    private String[] addressKeywords;

    private void ensureEmojiWordsLoaded() {
        if (emojiWords != null) {
            return;
        }
        Map<String, String> loaded = new HashMap<String, String>();
        for (String line : Util.readAssetLines(this, "word_filters/emoji_words.tsv")) {
            if (line.length() == 0 || line.charAt(0) == '#') {
                continue;
            }
            int firstTab = line.indexOf('\t');
            int secondTab = firstTab < 0 ? -1 : line.indexOf('\t', firstTab + 1);
            if (firstTab <= 0 || secondTab <= firstTab + 1) {
                continue;
            }
            String lang = line.substring(0, firstTab);
            String word = Util.normalize(line.substring(firstTab + 1, secondTab));
            String emoji = line.substring(secondTab + 1);
            if (emoji.length() > 0) {
                loaded.put(lang + ":" + word, emoji);
            }
        }
        emojiWords = loaded;
    }

    private String emojiSuggestionFor(String word) {
        if (word == null || word.length() == 0 || language == null) {
            return null;
        }
        ensureEmojiWordsLoaded();
        String key = language.code + ":" + Util.normalize(word);
        String emoji = emojiWords.get(key);
        if (emoji == null && Language.ENGLISH.equals(language)) {
            emoji = emojiWords.get("en:" + Util.normalize(word));
        }
        return emoji;
    }

    private boolean isEmojiSuggestion(String value) {
        if (value == null || value.length() == 0) {
            return false;
        }
        boolean hasEmoji = false;
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            if (cp >= 0x1F000 || (cp >= 0x2600 && cp <= 0x27BF)) {
                hasEmoji = true;
            } else if (Character.isLetterOrDigit(cp)) {
                return false;
            }
            i += Character.charCount(cp);
        }
        return hasEmoji;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        startClipboardMonitor();
        startScreenshotMonitor();
        importScreenshotsAsync();
        try {
            java.security.Security.insertProviderAt(org.conscrypt.Conscrypt.newProvider(), 1);
        } catch (Throwable ignored) {
        }
        instance = this;
        engine = new SuggestionEngine(this);
        engine.setListener(this);
        engine.setLearningEnabled(Prefs.getLearning(this));
        engine.setFilterOffensive(Prefs.isFilterOffensiveEnabled(this));
        String last = Prefs.getLastLanguage(this);
        if (!Prefs.isLanguageEnabled(this, last)) {
            List<String> enabled = Prefs.getEnabledLanguages(this);
            last = enabled.get(0);
        }
        final Language startup = effectiveLanguage(last);
        if (startup != null) {
            language = startup;
            new Thread(
                            new Runnable() {
                                @Override
                                public void run() {
                                    engine.preload(startup);
                                }
                            },
                            "dict-preload")
                    .start();
        }
    }

    @Override
    public View onCreateInputView() {
        theme = Theme.fromPrefs(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);

        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(theme.keyboardBg);

        recentEmojiBar = new RecentEmojiBar(this);
        recentEmojiBar.setTheme(theme);
        recentEmojiBar.setListener(
                new RecentEmojiBar.Listener() {
                    @Override
                    public void onEmoji(String emoji) {
                        MultiKeyboardService.this.onEmoji(emoji);
                    }
                });
        column.addView(
                recentEmojiBar,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Util.dpi(this, 34)));

        suggestionBar = new SuggestionBar(this);
        suggestionBar.setTheme(theme);
        suggestionBar.setListener(this);
        column.addView(
                suggestionBar,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Util.dpi(this, 42)));

        keyboardContainer = new FrameLayout(this);
        column.addView(
                keyboardContainer,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Util.dpi(this, 250)));

        keyboardView = new KeyboardView(this);
        keyboardView.setTheme(theme);
        keyboardView.setListener(this);
        keyboardContainer.addView(
                keyboardView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        emojiPanel = new EmojiPanel(this);
        emojiPanel.setTheme(theme);
        emojiPanel.setListener(this);
        emojiPanel.setVisibility(View.GONE);
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                emojiPanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        gifPanel = new GifPanel(this);
        gifPanel.setTheme(theme);
        gifPanel.setListener(
                new GifPanel.Listener() {
                    @Override
                    public void onGifSelected(String url, String previewUrl) {
                        commitGifUrl(url);
                    }

                    @Override
                    public void onBackToKeyboard() {
                        showKeyboardPanel();
                    }

                    @Override
                    public void onBackspace() {
                        MultiKeyboardService.this.onBackspace();
                    }
                });
        gifPanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                gifPanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        clipboardPanel = new ClipboardPanel(this);
        clipboardPanel.setTheme(theme);
        clipboardPanel.setListener(this);
        clipboardPanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                clipboardPanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        toolbarMenuPanel = new ToolbarMenuPanel(this);
        toolbarMenuPanel.setTheme(theme);
        toolbarMenuPanel.setListener(this);
        toolbarMenuPanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                toolbarMenuPanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        editTextPanel = new EditTextPanel(this);
        editTextPanel.setTheme(theme);
        editTextPanel.setListener(this);
        editTextPanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                editTextPanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        resizePanel = new ResizePanel(this);
        resizePanel.setTheme(theme);
        resizePanel.setListener(this);
        resizePanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                resizePanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        candidatePanel = new CandidatePanel(this);
        candidatePanel.setTheme(theme);
        candidatePanel.setListener(this);
        candidatePanel.setVisibility(View.GONE);
        keyboardContainer.addView(
                candidatePanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(
                column,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        overlay = new OverlayView(this);
        overlay.setTheme(theme);
        root.addView(
                overlay,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        keyboardView.setOverlay(overlay);
        toolbarMenuPanel.setSuggestionBar(suggestionBar);
        toolbarMenuPanel.setOverlay(overlay);
        suggestionBar.setOverlay(overlay);

        languagePanel = new LanguagePanel(this);
        languagePanel.setTheme(theme);
        languagePanel.setListener(this);
        root.addView(
                languagePanel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        languagePanel.setVisibility(View.GONE);

        root.setLayoutParams(
                new FrameLayout.LayoutParams(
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
        invalidateSwipeRequests();
        cancelPendingSwipeDictionaryLoad();
        editorInfo = attribute;
        currentWord = "";
        koreanWord = "";
        japaneseKana = "";
        romajiRaw = "";
        japaneseMode = JP_MODE_KANA;
        phoneticBuffer = "";
        clearClipboardSuggestion();
        previousWord = "";
        previousPreviousWord = "";
        suggestionsAreNextWord = false;
        lastAutoCorrectOriginal = null;
        lastAutoCorrectReplacement = null;
        rejectedAutoCorrections.clear();
        candidateExpanded = false;
        resetCycle();
        undoStack.clear();
        undoThrottle.reset();
        if (viewsReady && keyboardView != null) {
            keyboardView.setJapaneseComposing(false);
            keyboardView.setUndoAvailable(false);
        }
        if (viewsReady) {
            collapseCandidates();
            if (suggestionBar != null) {
                suggestionBar.setSuggestions(null);
            }
        }
        composer.reset();
        lastWasSpace = false;
        lastShiftTap = 0;

        int inputType = attribute == null ? InputType.TYPE_CLASS_TEXT : attribute.inputType;
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        int typeClass = inputType & InputType.TYPE_MASK_CLASS;
        com.elgabo45.multikeyboard.input.InputSecurityPolicy sec =
                new com.elgabo45.multikeyboard.input.InputSecurityPolicy(inputType);
        password = sec.password;
        noSuggestions = sec.noSuggestions;
        noLearning = sec.noLearning;
        mode =
                (typeClass == InputType.TYPE_CLASS_NUMBER
                                || typeClass == InputType.TYPE_CLASS_PHONE
                                || typeClass == InputType.TYPE_CLASS_DATETIME)
                        ? KeyboardLayout.MODE_NUMBERS
                        : KeyboardLayout.MODE_LETTERS;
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
        engine.setFilterOffensive(Prefs.isFilterOffensiveEnabled(this));
        engine.setAutoCorrectEnabled(Prefs.isAutoCorrectEnabled(this));
        chooseLanguageForStart();
        engine.preload(language);
        applyTheme();
        refreshCurrentLanguageLayout();
        if (viewsReady) {
            if (recentEmojiBar != null) {
                recentEmojiBar.reload();
            }
            suggestionBar.reloadToolbar();
            if (toolbarMenuPanel != null) {
                toolbarMenuPanel.refresh();
            }
            emojiPanel.updateSettings();
        }
        updateHeight();
        showKeyboardPanel();
        if (reopenClipboardAfterPermission) {
            reopenClipboardAfterPermission = false;
            showClipboardPanel();
        }
        shift = shouldAutoShift();
        capsLock = false;
        applyKeyboardState(false);
        updateSuggestions();
    }

    private Language effectiveLanguage(String code) {
        Language base = Language.get(code);
        if (base == null) {
            return null;
        }
        return base.withLayout(Prefs.getLanguageLayout(this, base));
    }

    private void refreshCurrentLanguageLayout() {
        if (language == null) {
            return;
        }
        Language base = Language.get(language.code);
        if (base != null) {
            language = base.withLayout(Prefs.getLanguageLayout(this, base));
        }
    }

    private void chooseLanguageForStart() {
        String last = Prefs.getLastLanguage(this);
        Language candidate = effectiveLanguage(last);
        if (candidate != null && Prefs.isLanguageEnabled(this, candidate.code)) {
            language = candidate;
            return;
        }
        List<String> enabled = Prefs.getEnabledLanguages(this);
        language = effectiveLanguage(enabled.get(0));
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
        if (theme != null
                && latest.name.equals(theme.name)
                && latest.accent == theme.accent
                && latest.customBg == theme.customBg) {
            return;
        }
        theme = latest;
        if (!viewsReady) {
            return;
        }
        root.setBackgroundColor(0x00000000);
        column.setBackgroundColor(theme.keyboardBg);
        if (recentEmojiBar != null) {
            recentEmojiBar.setTheme(theme);
        }
        suggestionBar.setTheme(theme);
        keyboardView.setTheme(theme);
        overlay.setTheme(theme);
        emojiPanel.setTheme(theme);
        clipboardPanel.setTheme(theme);
        toolbarMenuPanel.setTheme(theme);
        editTextPanel.setTheme(theme);
        resizePanel.setTheme(theme);
        candidatePanel.setTheme(theme);
        languagePanel.setTheme(theme);
    }

    private void updateHeight() {
        if (!viewsReady) {
            return;
        }
        int kbDp = Prefs.getKeyboardHeight(this) + (useNumberRow() ? 36 : 0);
        if (Util.isLandscape(this)) {
            kbDp = Math.min(kbDp, 220);
        }
        int kbPx = Util.dpi(this, kbDp);
        ViewGroup.LayoutParams kbParams = keyboardContainer.getLayoutParams();
        kbParams.height = kbPx;
        keyboardContainer.setLayoutParams(kbParams);

        boolean barVisible = Prefs.isSuggestionBarVisible(this);
        suggestionBar.setVisibility(barVisible ? View.VISIBLE : View.GONE);
        boolean recentVisible =
                barVisible
                        && Prefs.getToolbarEnabled(this).contains(Prefs.TOOLBAR_RECENT)
                        && recentEmojiBar != null
                        && recentEmojiBar.hasItems();
        if (recentEmojiBar != null) {
            recentEmojiBar.setVisibility(recentVisible ? View.VISIBLE : View.GONE);
        }
        int recentHeight = recentVisible ? Util.dpi(this, 34) : 0;
        int barHeight = (barVisible ? Util.dpi(this, 42) : 0) + recentHeight;
        popupHeadroomPx =
                Math.round(
                        OverlayView.requiredTopHeadroom(
                                barHeight, getResources().getDisplayMetrics().density));
        int totalHeight = kbPx + barHeight;
        ViewGroup.LayoutParams columnParams = column.getLayoutParams();
        columnParams.height = totalHeight;
        if (columnParams instanceof FrameLayout.LayoutParams) {
            ((FrameLayout.LayoutParams) columnParams).topMargin = popupHeadroomPx;
        }
        column.setLayoutParams(columnParams);

        ViewGroup.LayoutParams overlayParams = overlay.getLayoutParams();
        overlayParams.height = popupHeadroomPx + totalHeight;
        overlay.setLayoutParams(overlayParams);
        applyOneHanded();
    }

    private void applyOneHanded() {
        if (!viewsReady || column == null) {
            return;
        }
        String mode = Prefs.getOneHanded(this);
        ViewGroup.LayoutParams raw = column.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) raw;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        if (Prefs.ONE_HANDED_OFF.equals(mode)) {
            params.width = ViewGroup.LayoutParams.MATCH_PARENT;
            params.leftMargin = 0;
            params.rightMargin = 0;
        } else {
            int width = (int) (screenW * 0.72f);
            params.width = width;
            params.leftMargin = Prefs.ONE_HANDED_LEFT.equals(mode) ? 0 : screenW - width;
            params.rightMargin = 0;
        }
        column.setLayoutParams(params);
    }

    private boolean useNumberRow() {
        return Prefs.getNumberRow(this) && (!password || Prefs.getNumberRowPasswords(this));
    }

    private void applyKeyboardState(boolean autoShift) {
        if (!viewsReady) {
            return;
        }
        long t0 = android.os.SystemClock.uptimeMillis();
        if (autoShift && !capsLock) {
            shift = shouldAutoShift();
        }
        boolean effectiveShift = shift || capsLock;
        boolean jp = isJapanese();
        boolean jpQwerty = jp && japaneseMode == JP_MODE_KANA && Prefs.isJapaneseQwerty(this);
        boolean jpNumber = jp && japaneseMode == JP_MODE_NUMBER;
        boolean jpAlphabet =
                jp && japaneseMode == JP_MODE_ALPHABET && Prefs.getJapaneseQwertyAlphabet(this);
        boolean jpAlphabetKeypad =
                jp && japaneseMode == JP_MODE_ALPHABET && !Prefs.getJapaneseQwertyAlphabet(this);
        keyboardView.setKeyboard(
                language,
                mode,
                effectiveShift,
                capsLock,
                useNumberRow(),
                jpQwerty,
                jpNumber,
                jpAlphabet,
                jpAlphabetKeypad);
        keyboardView.setEnterLabel(enterLabel);
        long ms = android.os.SystemClock.uptimeMillis() - t0;
        if (ms >= 2)
            android.util.Log.d(
                    "MKPerf",
                    "applyKeyboardState "
                            + ms
                            + "ms lang="
                            + (language == null ? "null" : language.code)
                            + " mode="
                            + mode);
    }

    private boolean shouldAutoShift() {
        if (!Prefs.getAutoCaps(this) || editorInfo == null || password) {
            return false;
        }
        if (isJapanese() || isKorean() || isPhonetic()) {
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

    private boolean isJapanese() {
        return language.layout == Language.LAYOUT_JAPANESE;
    }

    private boolean isPhonetic() {
        return Language.isPhoneticLayout(language.layout);
    }

    private boolean isPhoneticComposing() {
        return isPhonetic() && phoneticBuffer.length() > 0;
    }

    private void resetPhoneticState() {
        phoneticBuffer = "";
        if (viewsReady && candidateExpanded) {
            collapseCandidates();
        }
    }

    private void updatePhoneticComposing() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        if (phoneticBuffer.length() > 0) {
            ic.setComposingText(phoneticBuffer, 1);
        } else {
            ic.setComposingText("", 1);
            ic.finishComposingText();
        }
    }

    private void commitPhonetic(boolean trailingSpace) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            resetPhoneticState();
            return;
        }
        String surface = phoneticBuffer;
        if (Prefs.getSuggestions(this) && !noSuggestions && phoneticBuffer.length() > 0) {
            List<String> candidates = engine.getPhoneticSuggestions(language, phoneticBuffer, 1);
            if (!candidates.isEmpty()) {
                surface = candidates.get(0);
            }
        }
        if (surface.length() > 0) {
            ic.commitText(trailingSpace ? surface + " " : surface, 1);
        } else if (trailingSpace) {
            ic.commitText(" ", 1);
        } else {
            ic.finishComposingText();
        }
        resetPhoneticState();
        if (viewsReady && suggestionBar != null) {
            suggestionBar.setSuggestions(null);
        }
    }

    private boolean jpQwerty() {
        return isJapanese() && japaneseMode == JP_MODE_KANA && Prefs.isJapaneseQwerty(this);
    }

    private boolean jpKanaMode() {
        return isJapanese() && japaneseMode == JP_MODE_KANA;
    }

    private boolean jpAlphabetMode() {
        return isJapanese() && japaneseMode == JP_MODE_ALPHABET;
    }

    private boolean jpNumberMode() {
        return isJapanese() && japaneseMode == JP_MODE_NUMBER;
    }

    private boolean isJapaneseComposing() {
        if (!isJapanese()) {
            return false;
        }
        if (jpQwerty()) {
            return japaneseKana.length() > 0 || romajiRaw.length() > 0;
        }
        return japaneseKana.length() > 0;
    }

    private void resetCycle() {
        lastCycleRow = null;
        lastCycleIndex = -1;
        lastCycleTime = 0;
    }

    private void resetJapaneseState() {
        japaneseKana = "";
        romajiRaw = "";
        resetCycle();
        if (viewsReady && keyboardView != null) {
            keyboardView.setJapaneseComposing(false);
        }
        if (viewsReady && candidateExpanded) {
            collapseCandidates();
        }
    }

    private void updateUndoUi() {
        if (viewsReady && keyboardView != null) {
            keyboardView.setUndoAvailable(!undoStack.isEmpty());
        }
    }

    private final com.elgabo45.multikeyboard.util.UndoThrottle undoThrottle =
            new com.elgabo45.multikeyboard.util.UndoThrottle();

    private void pushTypingUndoSnapshot() {
        pushUndoSnapshot(true);
    }

    private void pushUndoSnapshot() {
        pushUndoSnapshot(false);
    }

    private void pushUndoSnapshot(boolean throttledTyping) {
        if (undoApplying || !viewsReady) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (throttledTyping) {
            if (!undoThrottle.shouldSnapshotTyping(now)) {
                return;
            }
        } else {
            // A discrete action (space, enter, suggestion...) may snapshot
            // again; the next typed burst starts with its own snapshot.
            undoThrottle.onDiscreteAction();
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        CharSequence seq = null;
        try {
            seq = ic.getTextBeforeCursor(UNDO_TEXT_WINDOW, 0);
        } catch (Exception ignored) {
        }
        String text = seq == null ? "" : seq.toString();
        if (!undoStack.isEmpty() && undoStack.peek().equals(text)) {
            return;
        }
        undoStack.push(text);
        while (undoStack.size() > UNDO_LIMIT) {
            undoStack.removeLast();
        }
        updateUndoUi();
    }

    @Override
    public void onUndo() {
        if (undoStack.isEmpty()) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            undoStack.clear();
            updateUndoUi();
            return;
        }
        String prev = undoStack.pop();
        undoApplying = true;
        try {
            ic.finishComposingText();
            CharSequence curSeq = null;
            try {
                curSeq = ic.getTextBeforeCursor(UNDO_TEXT_WINDOW, 0);
            } catch (Exception ignored) {
            }
            String cur = curSeq == null ? "" : curSeq.toString();
            int common = 0;
            int max = Math.min(cur.length(), prev.length());
            while (common < max && cur.charAt(common) == prev.charAt(common)) {
                common++;
            }
            int deleteCount = cur.length() - common;
            if (deleteCount > 0) {
                ic.deleteSurroundingText(deleteCount, 0);
            }
            if (prev.length() > common) {
                ic.commitText(prev.substring(common), 1);
            }
            currentWord = "";
            koreanWord = "";
            japaneseKana = "";
            romajiRaw = "";
            phoneticBuffer = "";
            resetCycle();
            composer.reset();
            if (viewsReady && keyboardView != null) {
                keyboardView.setJapaneseComposing(false);
            }
            if (viewsReady && suggestionBar != null) {
                suggestionBar.setSuggestions(null);
            }
        } finally {
            undoApplying = false;
        }
        updateUndoUi();
        if (viewsReady
                && toolbarMenuPanel != null
                && toolbarMenuPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        }
        updateSuggestions();
    }

    private String japaneseDisplay() {
        if (!jpKanaMode()) {
            return "";
        }
        String mode = Prefs.getJapaneseKanaMode(this);
        if (jpQwerty()) {
            String converted =
                    romajiRaw.length() > 0 ? JapaneseRomaji.convert(romajiRaw).display : "";
            return JapaneseInput.formatKana(japaneseKana + converted, mode);
        }
        return JapaneseInput.formatKana(japaneseKana, mode);
    }

    private String japaneseRawText() {
        if (!jpKanaMode()) {
            return "";
        }
        String mode = Prefs.getJapaneseKanaMode(this);
        if (jpQwerty()) {
            return JapaneseInput.formatKana(
                    japaneseKana + JapaneseRomaji.finalizeKana(romajiRaw), mode);
        }
        return JapaneseInput.formatKana(japaneseKana, mode);
    }

    private String japaneseReadingForSuggestions() {
        if (!jpKanaMode()) {
            return "";
        }
        if (jpQwerty()) {
            if (romajiRaw.length() == 0) {
                return japaneseKana;
            }
            JapaneseRomaji.Conversion conversion = JapaneseRomaji.convert(romajiRaw);
            String kana = conversion.kana;
            if (conversion.pending.length() > 0) {
                if (conversion.pending.equals("n") || conversion.pending.equals("N")) {
                    if (!romajiRaw.toLowerCase(Locale.ROOT).endsWith("nn")) {
                        kana = kana + "\u3093";
                    }
                }
            }
            return japaneseKana + kana;
        }
        return japaneseKana;
    }

    private void moveRomajiToKana() {
        if (jpQwerty() && romajiRaw.length() > 0) {
            japaneseKana += JapaneseRomaji.finalizeKana(romajiRaw);
            romajiRaw = "";
        }
    }

    private void updateJapaneseComposing() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        String display = japaneseDisplay();
        if (keyboardView != null) {
            keyboardView.setJapaneseComposing(display.length() > 0);
        }
        if (display.length() > 0) {
            ic.setComposingText(display, 1);
        } else {
            ic.setComposingText("", 1);
            ic.finishComposingText();
        }
    }

    private void appendJapaneseChar(String text, boolean allowCycle) {
        if (jpQwerty()) {
            moveRomajiToKana();
            japaneseKana += text;
            resetCycle();
            return;
        }
        long now = SystemClock.uptimeMillis();
        String[] row = null;
        if (text.length() == 1) {
            row = JapaneseInput.findCycleRow(text.charAt(0));
            if (row != null && !text.equals(row[0])) {
                row = null;
            }
        }
        if (allowCycle
                && row != null
                && row == lastCycleRow
                && lastCycleIndex >= 0
                && japaneseKana.length() > 0
                && now - lastCycleTime <= CYCLE_WAIT_MS) {
            int next = (lastCycleIndex + 1) % row.length;
            japaneseKana = Util.removeLastCodePoint(japaneseKana) + row[next];
            lastCycleIndex = next;
        } else {
            japaneseKana += text;
            if (row != null) {
                int index = 0;
                for (int i = 0; i < row.length; i++) {
                    if (text.equals(row[i])) {
                        index = i;
                        break;
                    }
                }
                lastCycleRow = row;
                lastCycleIndex = index;
            } else {
                lastCycleRow = null;
                lastCycleIndex = -1;
            }
        }
        lastCycleTime = now;
    }

    private void commitJapaneseConverted() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            resetJapaneseState();
            return;
        }
        String raw = japaneseRawText();
        if (raw.length() == 0) {
            resetJapaneseState();
            if (viewsReady && suggestionBar != null) {
                suggestionBar.setSuggestions(null);
            }
            return;
        }
        String surface = raw;
        if (Prefs.getSuggestions(this) && !noSuggestions) {
            String reading = japaneseReadingForSuggestions();
            if (reading.length() > 0) {
                List<String> candidates = engine.getJapaneseSuggestions(language, reading, 4);
                if (!candidates.isEmpty()) {
                    surface = candidates.get(0);
                }
            }
        }
        ic.commitText(surface, 1);
        resetJapaneseState();
        if (viewsReady && suggestionBar != null) {
            suggestionBar.setSuggestions(null);
        }
    }

    private void commitJapaneseRaw() {
        InputConnection ic = getCurrentInputConnection();
        String raw = japaneseRawText();
        if (ic != null && raw.length() > 0) {
            ic.commitText(raw, 1);
        }
        resetJapaneseState();
        if (viewsReady && suggestionBar != null) {
            suggestionBar.setSuggestions(null);
        }
    }

    // ---------------------------------------------------------------------
    // KeyboardView.Listener
    // ---------------------------------------------------------------------

    private dev.dettmer.swipetype.android.KeyboardLayoutDescriptor swipeLayout;

    private void ensureSwipeEngine() {
        if (swipeEngine != null || swipeServiceDestroyed) return;
        try {
            swipeEngine = new dev.dettmer.swipetype.android.SwipeTypeEngine();
            swipeEngine.init(
                    this,
                    new dev.dettmer.swipetype.android.SwipeTypeAdapter() {
                        @Override
                        public void onInit(dev.dettmer.swipetype.android.SwipeTypeEngine engine) {}

                        @Override
                        public dev.dettmer.swipetype.android.KeyboardLayoutDescriptor
                                getKeyboardLayout() {
                            if (swipeLayout != null) return swipeLayout;
                            return new dev.dettmer.swipetype.android.KeyboardLayoutDescriptor(
                                    "en-US",
                                    new java.util.ArrayList<
                                            dev.dettmer.swipetype.android.KeyboardLayoutDescriptor
                                                    .KeyInfo>(),
                                    1f,
                                    1f);
                        }

                        @Override
                        public void onCandidatesReady(
                                final java.util.List<
                                                dev.dettmer.swipetype.android.SwipeTypeCandidate>
                                        candidates) {
                            mainHandler.post(
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            if (!swipeServiceDestroyed)
                                                onSwipeCandidates(candidates);
                                        }
                                    });
                        }

                        @Override
                        public void onError(dev.dettmer.swipetype.android.SwipeTypeError error) {
                            android.util.Log.w(
                                    "MultiKeyboard",
                                    "SwipeType error: "
                                            + (error == null ? "" : String.valueOf(error)));
                        }
                    });
            // init() only prepares the adapter. Readiness is set after a dictionary is loaded.
            swipeEngineReady = swipeEngine.isInitialized();
        } catch (Throwable t) {
            android.util.Log.w("MultiKeyboard", "SwipeType init failed", t);
            if (swipeEngine != null) swipeEngine.shutdown();
            swipeEngine = null;
            swipeEngineReady = false;
        }
    }

    /**
     * Ensure a dictionary for the active language is available. Dictionary I/O and native
     * construction run off the IME thread; the first swipe uses the Java fallback while loading.
     */
    private boolean ensureSwipeDictionary() {
        ensureSwipeEngine();
        if (swipeEngine == null
                || language == null
                || keyboardView == null
                || swipeServiceDestroyed
                || !buildSwipeLayout()) return false;

        final String languageCode = language.code;
        final String fingerprint = fingerprintSwipeLayout(swipeLayout);
        if (languageCode.equals(swipeDictLang) && swipeEngine.isInitialized()) {
            if (!fingerprint.equals(swipeLayoutFingerprint)) {
                swipeEngine.notifyLayoutChanged();
                swipeLayoutFingerprint = fingerprint;
            }
            swipeEngineReady = swipeEngine.isInitialized();
            return swipeEngineReady;
        }
        if (languageCode.equals(swipeUnavailableLang)
                || languageCode.equals(swipeDictionaryLoadingLang)) return false;

        final String dictionaryName = "dict/" + language.dictionaryAsset;
        final String glideAsset =
                dictionaryName.endsWith(".txt")
                        ? dictionaryName.substring(0, dictionaryName.length() - 4) + ".glide"
                        : dictionaryName + ".glide";
        final dev.dettmer.swipetype.android.KeyboardLayoutDescriptor layoutSnapshot = swipeLayout;
        final dev.dettmer.swipetype.android.SwipeTypeEngine engineForLoad = swipeEngine;
        final int loadGeneration = ++swipeDictionaryLoadGeneration;
        swipeDictionaryLoadingLang = languageCode;
        // Once a reload starts, the previous native handle must not be mistaken for
        // a successfully loaded dictionary for the newly requested language.
        swipeDictLang = null;
        swipeLayoutFingerprint = null;
        swipeEngineReady = false;

        try {
            swipeDictionaryExecutor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            if (loadGeneration != swipeDictionaryLoadGeneration) return;
                            boolean loaded = false;
                            boolean missing = false;
                            try {
                                java.io.InputStream input = getAssets().open(glideAsset);
                                loaded =
                                        engineForLoad.loadDictionary(
                                                languageCode, input, layoutSnapshot);
                            } catch (java.io.FileNotFoundException notFound) {
                                missing = true;
                                engineForLoad.unloadDictionary();
                            } catch (Throwable error) {
                                android.util.Log.w(
                                        "MultiKeyboard",
                                        "SwipeType dict load failed for " + languageCode,
                                        error);
                                engineForLoad.unloadDictionary();
                            }
                            final boolean result = loaded;
                            final boolean notAvailable = missing;
                            mainHandler.post(
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            if (swipeServiceDestroyed
                                                    || loadGeneration
                                                            != swipeDictionaryLoadGeneration)
                                                return;
                                            if (languageCode.equals(swipeDictionaryLoadingLang)) {
                                                swipeDictionaryLoadingLang = null;
                                            }
                                            if (result
                                                    && swipeEngine != null
                                                    && swipeEngine.isInitialized()) {
                                                swipeDictLang = languageCode;
                                                swipeLayoutFingerprint = fingerprint;
                                                swipeEngineReady = true;
                                                swipeUnavailableLang = null;
                                            } else if (notAvailable) {
                                                swipeUnavailableLang = languageCode;
                                                if (languageCode.equals(swipeDictLang))
                                                    swipeDictLang = null;
                                                swipeEngineReady = false;
                                            } else if (languageCode.equals(swipeDictLang)) {
                                                swipeDictLang = null;
                                                swipeEngineReady = false;
                                            }
                                        }
                                    });
                        }
                    });
        } catch (java.util.concurrent.RejectedExecutionException rejected) {
            swipeDictionaryLoadingLang = null;
            swipeEngineReady = false;
        }
        return false;
    }

    private boolean buildSwipeLayout() {
        if (keyboardView == null || language == null) return false;
        java.util.List<KeyboardView.KeyInfo> keys = keyboardView.getLetterKeyInfos();
        if (keys.isEmpty()) return false;
        float density = getResources().getDisplayMetrics().density;
        java.util.ArrayList<dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo> infos =
                new java.util.ArrayList<
                        dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo>();
        float maxX = 0f;
        float maxY = 0f;
        for (KeyboardView.KeyInfo key : keys) {
            float centerX = key.cx / density;
            float centerY = key.cy / density;
            float width = key.w / density;
            float height = key.h / density;
            int codePoint =
                    key.label != null && key.label.length() > 0 ? key.label.codePointAt(0) : -1;
            infos.add(
                    new dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo(
                            key.label, codePoint, centerX, centerY, width, height));
            maxX = Math.max(maxX, centerX + width / 2f);
            maxY = Math.max(maxY, centerY + height / 2f);
        }
        swipeLayout =
                new dev.dettmer.swipetype.android.KeyboardLayoutDescriptor(
                        language.code, infos, Math.max(1f, maxX), Math.max(1f, maxY));
        return true;
    }

    private String fingerprintSwipeLayout(
            dev.dettmer.swipetype.android.KeyboardLayoutDescriptor layout) {
        StringBuilder fingerprint = new StringBuilder(32 + layout.keys.size() * 48);
        fingerprint
                .append(layout.languageTag)
                .append(':')
                .append(Float.floatToIntBits(layout.layoutWidth))
                .append(':')
                .append(Float.floatToIntBits(layout.layoutHeight));
        for (dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo key : layout.keys) {
            fingerprint
                    .append('|')
                    .append(key.codePoint)
                    .append(',')
                    .append(Float.floatToIntBits(key.centerX))
                    .append(',')
                    .append(Float.floatToIntBits(key.centerY))
                    .append(',')
                    .append(Float.floatToIntBits(key.width))
                    .append(',')
                    .append(Float.floatToIntBits(key.height));
        }
        return fingerprint.toString();
    }

    private void invalidateSwipeRequests() {
        swipeRequestGeneration++;
    }

    private void cancelPendingSwipeDictionaryLoad() {
        swipeDictionaryLoadGeneration++;
        swipeDictionaryLoadingLang = null;
    }

    private void onSwipeCandidates(
            java.util.List<dev.dettmer.swipetype.android.SwipeTypeCandidate> candidates) {
        if (candidates == null || candidates.isEmpty() || noSuggestions || password) return;
        dev.dettmer.swipetype.android.SwipeTypeCandidate best = candidates.get(0);
        if (best == null || best.word == null || best.word.trim().length() == 0) return;
        String word = best.word.trim();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        try {
            commitCurrentWord(false);
            ic.commitText(word + " ", 1);
            if (!noLearning) {
                engine.learn(language, word);
            }
            recordCommittedWord(word);
            resetComposing();
            suggestionsAreNextWord = false;
            if (suggestionBar != null) suggestionBar.setSuggestions(null);
            lastWasSpace = true;
            lastSpaceTap = android.os.SystemClock.uptimeMillis();
            if (!capsLock) {
                shift = shouldAutoShift();
                applyKeyboardState(false);
            }
        } finally {
            ic.endBatchEdit();
        }
    }

    @Override
    public void onSwipe(java.util.List<float[]> path) {
        if (path == null || path.size() < 3 || keyboardView == null || language == null) return;
        if (noSuggestions || password || swipeServiceDestroyed) return;
        if (Language.JA.equals(language.code) || Language.isPhonetic(language.code)) return;
        invalidateSwipeRequests();
        final long requestId = swipeRequestGeneration;
        final String requestLanguage = language.code;
        final java.util.ArrayList<float[]> fallbackPath =
                new java.util.ArrayList<float[]>(path.size());
        for (float[] point : path) fallbackPath.add(point.clone());

        if (!ensureSwipeDictionary()) {
            onSwipeFallback(fallbackPath);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        java.util.ArrayList<dev.dettmer.swipetype.android.GesturePoint> points =
                new java.util.ArrayList<dev.dettmer.swipetype.android.GesturePoint>(path.size());
        long startTime = android.os.SystemClock.uptimeMillis();
        for (int i = 0; i < path.size(); i++) {
            float[] point = path.get(i);
            points.add(
                    new dev.dettmer.swipetype.android.GesturePoint(
                            point[0] / density, point[1] / density, i * 10L + startTime));
        }

        boolean queued =
                swipeEngine.processGestureAsync(
                        points,
                        requestId,
                        new dev.dettmer.swipetype.android.SwipeTypeEngine.GestureCallback() {
                            @Override
                            public void onCandidatesReady(
                                    final long completedRequestId,
                                    final java.util.List<
                                                    dev.dettmer.swipetype.android
                                                            .SwipeTypeCandidate>
                                            candidates) {
                                mainHandler.post(
                                        new Runnable() {
                                            @Override
                                            public void run() {
                                                if (swipeServiceDestroyed
                                                        || completedRequestId
                                                                != swipeRequestGeneration
                                                        || language == null
                                                        || !requestLanguage.equals(language.code)
                                                        || noSuggestions
                                                        || password) return;
                                                if (candidates == null || candidates.isEmpty()) {
                                                    onSwipeFallback(fallbackPath);
                                                } else {
                                                    onSwipeCandidates(candidates);
                                                }
                                            }
                                        });
                            }
                        });
        if (!queued) onSwipeFallback(fallbackPath);
    }

    private void onSwipeFallback(java.util.List<float[]> path) {
        try {
            if (keyboardView == null || language == null) return;
            java.util.List<KeyboardView.KeyInfo> keys = keyboardView.getLetterKeyInfos();
            java.util.ArrayList<com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect> rects =
                    new java.util.ArrayList<com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect>();
            for (KeyboardView.KeyInfo k : keys) {
                if (k.label != null && k.label.length() > 0)
                    rects.add(
                            new com.elgabo45.multikeyboard.swipe.SwipeTyper.KeyRect(
                                    k.label.charAt(0), k.cx, k.cy, k.w, k.h));
            }
            com.elgabo45.multikeyboard.swipe.SwipeTyper typer =
                    new com.elgabo45.multikeyboard.swipe.SwipeTyper();
            String seq = typer.pathToLetterSequence(path, rects);
            if (seq == null || seq.length() < 2) return;
            java.util.List<String> candidates =
                    engine.getSuggestions(language, String.valueOf(seq.charAt(0)), 120);
            if (seq.length() >= 2) {
                java.util.List<String> more =
                        engine.getSuggestions(
                                language, seq.substring(0, Math.min(2, seq.length())), 120);
                for (String m : more) {
                    if (!candidates.contains(m)) candidates.add(m);
                }
            }
            java.util.List<String> out = typer.suggest(path, rects, candidates, 1);
            if (out.isEmpty()) return;
            String word = out.get(0);
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) return;
            ic.beginBatchEdit();
            try {
                commitCurrentWord(false);
                ic.commitText(word + " ", 1);
                if (!noLearning) {
                    engine.learn(language, word);
                }
                recordCommittedWord(word);
                resetComposing();
                if (suggestionBar != null) suggestionBar.setSuggestions(null);
                lastWasSpace = true;
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onText(String text) {
        lastWasSpace = false;
        if (text == null || text.length() == 0) {
            return;
        }
        invalidateSwipeRequests();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        discardStaleComposition();
        pushTypingUndoSnapshot();
        if (isJapanese() && jpAlphabetMode()) {
            commitJapaneseRaw();
            InputConnection alphaIc = getCurrentInputConnection();
            if (alphaIc != null) {
                alphaIc.commitText(
                        com.elgabo45.multikeyboard.util.GlyphFallback.styleForCommit(text), 1);
            }
            updateSuggestions();
            return;
        }
        if (isJapanese()) {
            if (text.length() == 1 && JapaneseInput.containsKana(text)) {
                if (jpQwerty() && JapaneseRomaji.isRomajiLetter(text.charAt(0))) {
                    romajiRaw += text.toLowerCase(Locale.ROOT);
                    updateJapaneseComposing();
                    updateSuggestions();
                    return;
                }
                appendJapaneseChar(text, false);
                updateJapaneseComposing();
                updateSuggestions();
                return;
            }
            if (jpQwerty() && text.length() == 1 && JapaneseRomaji.isRomajiLetter(text.charAt(0))) {
                romajiRaw += text.toLowerCase(Locale.ROOT);
                updateJapaneseComposing();
                updateSuggestions();
                return;
            }
            commitJapaneseRaw();
            InputConnection jpIc = getCurrentInputConnection();
            if (jpIc != null) {
                jpIc.commitText(
                        com.elgabo45.multikeyboard.util.GlyphFallback.styleForCommit(text), 1);
            }
            updateSuggestions();
            afterPunctuationOrSymbol(text);
            return;
        }
        if (isPhonetic()) {
            if (text.length() == 1 && Character.isLetter(text.charAt(0))) {
                char c = Character.toLowerCase(text.charAt(0));
                if (c >= 'a' && c <= 'z') {
                    phoneticBuffer += c;
                } else {
                    phoneticBuffer += text.toLowerCase(Locale.ROOT);
                }
                updatePhoneticComposing();
                updateSuggestions();
                if (!capsLock && shift) {
                    shift = false;
                    applyKeyboardState(false);
                }
                return;
            }
            if (phoneticBuffer.length() > 0) {
                commitPhonetic(false);
                InputConnection pIc = getCurrentInputConnection();
                if (pIc != null) {
                    pIc.commitText(
                            com.elgabo45.multikeyboard.util.GlyphFallback.styleForCommit(text), 1);
                }
                updateSuggestions();
                afterPunctuationOrSymbol(text);
                return;
            }
        }
        if (isKorean() && HangulComposer.isJamo(text)) {
            String committed = composer.input(text);
            if (committed.length() > 0) {
                koreanWord += committed;
            }
            ic.setComposingText(koreanWord + composer.currentText(), 1);
            updateSuggestions();
            if (!capsLock && shift) {
                shift = false;
                applyKeyboardState(false);
            }
            return;
        }
        if (isKorean()) {
            commitCurrentWord(false);
            ic.commitText(com.elgabo45.multikeyboard.util.GlyphFallback.styleForCommit(text), 1);
            if (isSentenceEnd(text)) {
                previousWord = "";
                previousPreviousWord = "";
            }
            updateSuggestions();
            afterPunctuationOrSymbol(text);
            return;
        }
        if (Util.isLetter(text)) {
            if (currentWord.length() == 0) {
                adoptWordAtCursorForTyping();
            }
            currentWord += text;
            ic.setComposingText(currentWord, 1);
            updateSuggestions();
            if (!capsLock && shift) {
                shift = false;
                applyKeyboardState(false);
            }
        } else {
            commitCurrentWord(false);
            ic.commitText(com.elgabo45.multikeyboard.util.GlyphFallback.styleForCommit(text), 1);
            if (Prefs.isAutoSpaceAfterPunctuation(this) && isAutoSpacePunctuation(text)) {
                ic.commitText(" ", 1);
            }
            if (isSentenceEnd(text)) {
                previousWord = "";
                previousPreviousWord = "";
            }
            updateSuggestions();
            afterPunctuationOrSymbol(text);
        }
    }

    private boolean isAutoSpacePunctuation(String text) {
        return ".".equals(text)
                || ",".equals(text)
                || "!".equals(text)
                || "?".equals(text)
                || ";".equals(text)
                || ":".equals(text);
    }

    private boolean isSentenceEnd(String text) {
        return ".".equals(text)
                || "!".equals(text)
                || "?".equals(text)
                || "\u3002".equals(text)
                || "\uFF01".equals(text)
                || "\uFF1F".equals(text);
    }

    private void afterPunctuationOrSymbol(String text) {
        if (capsLock) {
            return;
        }
        if (Prefs.getAutoCaps(this)
                && (text.equals(".")
                        || text.equals("!")
                        || text.equals("?")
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
    public void onAlternatives(String text) {
        lastWasSpace = false;
        if (isJapanese()) {
            cycleDisabled = true;
            try {
                onText(text);
            } finally {
                cycleDisabled = false;
            }
            return;
        }
        onText(text);
    }

    @Override
    public void onLayoutToggle() {
        long t0 = android.os.SystemClock.uptimeMillis();
        if (!isJapanese()) {
            return;
        }
        commitCurrentWord(false);
        resetJapaneseState();
        boolean triState = Prefs.getJapaneseTriState(this);
        if (Prefs.isJapaneseQwerty(this)) {
            // The romaji QWERTY main layout must still return to the 12-key
            // layout via this toggle (passing through digits when tri-state
            // is enabled).
            if (triState && japaneseMode == JP_MODE_KANA) {
                japaneseMode = JP_MODE_NUMBER;
            } else {
                Prefs.setJapaneseLayout(this, Prefs.JP_LAYOUT_12KEY);
                japaneseMode = JP_MODE_KANA;
            }
        } else {
            // 12-key: Hiragana -> Alphabet (raw Latin, never romaji
            // conversion) -> Digit (tri-state) -> Hiragana.
            if (japaneseMode == JP_MODE_KANA) {
                japaneseMode = JP_MODE_ALPHABET;
            } else if (japaneseMode == JP_MODE_ALPHABET) {
                japaneseMode = triState ? JP_MODE_NUMBER : JP_MODE_KANA;
            } else {
                japaneseMode = JP_MODE_KANA;
            }
        }
        applyKeyboardState(false);
        updateSuggestions();
        android.util.Log.d(
                "MKPerf",
                "onLayoutToggle total="
                        + (android.os.SystemClock.uptimeMillis() - t0)
                        + "ms jpMode="
                        + japaneseMode);
    }

    @Override
    public void onDakuten() {
        if (!isJapanese()) {
            return;
        }
        pushUndoSnapshot();
        moveRomajiToKana();
        String next = JapaneseInput.cycleDakuten(japaneseKana);
        if (!next.equals(japaneseKana)) {
            japaneseKana = next;
            resetCycle();
            updateJapaneseComposing();
            updateSuggestions();
        }
    }

    @Override
    public void onSmallKana() {
        if (!isJapanese()) {
            return;
        }
        pushUndoSnapshot();
        moveRomajiToKana();
        String next = JapaneseInput.applySmallKana(japaneseKana);
        if (!next.equals(japaneseKana)) {
            japaneseKana = next;
            resetCycle();
            updateJapaneseComposing();
            updateSuggestions();
        }
    }

    @Override
    public void onCursorMove(int direction) {
        if (direction == 0) {
            return;
        }
        if (isJapanese() && isJapaneseComposing()) {
            // Commit the kana being composed so the caret can move over real text.
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                String display = japaneseDisplay();
                if (display.length() > 0) {
                    ic.commitText(display, 1);
                }
            }
            resetJapaneseState();
            updateSuggestions();
        }
        sendDownUpKeyEvents(
                direction < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    private long lastBackspaceMs = 0;

    @Override
    public void onBackspace() {
        invalidateSwipeRequests();
        lastWasSpace = false;
        long nowBs = android.os.SystemClock.uptimeMillis();
        boolean repeat = (nowBs - lastBackspaceMs) < 120;
        lastBackspaceMs = nowBs;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        discardStaleComposition();
        boolean rightAfterCorrectedWord = false;
        if (!repeat
                && currentWord.length() == 0
                && lastAutoCorrectOriginal != null
                && lastAutoCorrectReplacement != null) {
            CharSequence before =
                    ic.getTextBeforeCursor(lastAutoCorrectReplacement.length() + 1, 0);
            rightAfterCorrectedWord =
                    before != null && before.toString().equals(lastAutoCorrectReplacement + " ");
            if (rightAfterCorrectedWord) {
                // The user deleted the auto-corrected word instead of accepting it; do not
                // keep auto-correcting this same typo every time it is typed again.
                rejectAutoCorrection(language, lastAutoCorrectOriginal);
            }
        }
        // Undo last autocorrect (optional; off by default)
        if (!repeat
                && Prefs.isBackspaceUndoAutocorrect(this)
                && lastAutoCorrectOriginal != null
                && lastAutoCorrectReplacement != null) {
            if (currentWord.equals(lastAutoCorrectReplacement)) {
                String original = lastAutoCorrectOriginal;
                rejectAutoCorrection(language, original);
                lastAutoCorrectOriginal = null;
                lastAutoCorrectReplacement = null;
                currentWord = original;
                ic.setComposingText(currentWord, 1);
                updateSuggestions();
                return;
            }
            if (rightAfterCorrectedWord) {
                String original = lastAutoCorrectOriginal;
                ic.deleteSurroundingText(lastAutoCorrectReplacement.length() + 1, 0);
                ic.commitText(original, 1);
                lastAutoCorrectOriginal = null;
                lastAutoCorrectReplacement = null;
                updateSuggestions();
                return;
            }
        }
        lastAutoCorrectOriginal = null;
        lastAutoCorrectReplacement = null;
        if (!repeat) pushUndoSnapshot();
        if (isJapanese()) {
            resetCycle();
            if (jpQwerty() && romajiRaw.length() > 0) {
                romajiRaw = Util.removeLastCodePoint(romajiRaw);
            } else if (japaneseKana.length() > 0) {
                japaneseKana = Util.removeLastCodePoint(japaneseKana);
            } else {
                deleteOne(ic);
            }
            updateJapaneseComposing();
            updateSuggestions();
            return;
        }
        if (isPhonetic()) {
            if (phoneticBuffer.length() > 0) {
                phoneticBuffer = Util.removeLastCodePoint(phoneticBuffer);
                updatePhoneticComposing();
                updateSuggestions();
            } else {
                deleteOne(ic);
                updateSuggestions();
            }
            return;
        }
        if (isKorean()) {
            if (composer.backspace()) {
                String composing = koreanWord + composer.currentText();
                if (composing.length() > 0) {
                    ic.setComposingText(composing, 1);
                } else {
                    ic.setComposingText("", 1);
                    ic.finishComposingText();
                }
                updateSuggestions();
                return;
            }
            if (koreanWord.length() > 0) {
                koreanWord = koreanWord.substring(0, koreanWord.length() - 1);
                if (koreanWord.length() > 0) {
                    ic.setComposingText(koreanWord, 1);
                } else {
                    ic.setComposingText("", 1);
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
                ic.setComposingText("", 1);
                ic.finishComposingText();
            }
            updateSuggestions();
            return;
        }
        deleteOne(ic);
        adoptWordAtCursorForTyping();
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
        CharSequence before = ic.getTextBeforeCursor(64, 0);
        int count = before == null ? 1 : Util.graphemeClusterLengthBefore(before, before.length());
        if (count <= 0) {
            count = 1;
        }
        if (!ic.deleteSurroundingText(count, 0)) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        }
    }

    @Override
    public void onEnter() {
        invalidateSwipeRequests();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        discardStaleComposition();
        pushUndoSnapshot();
        if (isJapanese() && isJapaneseComposing()) {
            commitJapaneseRaw();
            updateSuggestions();
            return;
        }
        if (isPhonetic() && isPhoneticComposing()) {
            commitPhonetic(false);
            updateSuggestions();
            return;
        }
        commitCurrentWord(false);
        InputConnection input = getCurrentInputConnection();
        if (input == null) {
            return;
        }
        EditorInfo info = editorInfo;
        int action =
                info == null
                        ? EditorInfo.IME_ACTION_NONE
                        : info.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean multiline =
                info != null && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        if (info != null
                && action != EditorInfo.IME_ACTION_NONE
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
        invalidateSwipeRequests();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        discardStaleComposition();
        pushUndoSnapshot();
        long now = SystemClock.uptimeMillis();
        if (isJapanese()) {
            if (isJapaneseComposing()) {
                commitJapaneseConverted();
            } else if (jpAlphabetMode()) {
                ic.commitText(" ", 1);
                lastWasSpace = true;
                lastSpaceTap = now;
            } else {
                String space = Prefs.getJapaneseHalfWidthSpace(this) ? " " : "\u3000";
                ic.commitText(space, 1);
                lastWasSpace = true;
                lastSpaceTap = now;
            }
            updateSuggestions();
            return;
        }
        if (isPhonetic()) {
            if (isPhoneticComposing()) {
                commitPhonetic(false);
            } else {
                ic.commitText(" ", 1);
                lastWasSpace = true;
                lastSpaceTap = now;
            }
            updateSuggestions();
            return;
        }
        maybeAutoCorrect();
        boolean composing =
                isKorean()
                        ? (composer.hasComposing() || koreanWord.length() > 0)
                        : currentWord.length() > 0;
        if (!composing
                && lastWasSpace
                && Prefs.getDoubleSpace(this)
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
        } else if (lastWasSpace
                && now - lastSpaceTap < DOUBLE_SPACE_MS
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

    private void maybeAutoCorrect() {
        if (!Prefs.isAutoCorrectEnabled(this)
                || isKorean()
                || isJapanese()
                || isPhonetic()
                || currentWord.length() < 3
                || currentWord.length() > 25) {
            return;
        }
        if (isAutoCorrectRejected(language, currentWord)) {
            return;
        }
        if (Prefs.isSpellCheckEnabled(this)
                && engine.isDictionaryLoaded(language)
                && engine.isKnownWord(language, currentWord)) {
            return;
        }
        String correction = engine.getCorrection(language, currentWord, previousWord);
        if (correction != null
                && correction.length() > 0
                && !correction.equalsIgnoreCase(currentWord)) {
            String original = currentWord;
            correction = matchCase(correction, original);
            currentWord = correction;
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                ic.setComposingText(currentWord, 1);
            }
            lastAutoCorrectOriginal = original;
            lastAutoCorrectReplacement = correction;
        }
    }

    private String autoCorrectRejectionKey(Language lang, String word) {
        String code = lang == null ? "" : lang.code;
        return code + '\u0000' + word.toLowerCase(Locale.ROOT);
    }

    private boolean isAutoCorrectRejected(Language lang, String word) {
        if (word == null) {
            return false;
        }
        return rejectedAutoCorrections.isRejected(
                autoCorrectRejectionKey(lang, word), SystemClock.uptimeMillis());
    }

    private void rejectAutoCorrection(Language lang, String word) {
        if (word == null || word.length() == 0) {
            return;
        }
        rejectedAutoCorrections.reject(
                autoCorrectRejectionKey(lang, word), SystemClock.uptimeMillis());
    }

    private String matchCase(String correction, String original) {
        if (original == null || original.length() == 0) return correction;
        boolean allUpper = true;
        for (int i = 0; i < original.length(); i++) {
            if (!Character.isUpperCase(original.charAt(i))) {
                allUpper = false;
                break;
            }
        }
        if (allUpper && original.length() > 1)
            return correction.toUpperCase(java.util.Locale.getDefault());
        if (Character.isUpperCase(original.charAt(0))) {
            return correction.substring(0, 1).toUpperCase(java.util.Locale.getDefault())
                    + correction.substring(1);
        }
        return correction.toLowerCase(java.util.Locale.getDefault());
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
    public void onTheme() {
        openSettings();
    }

    @Override
    public void onSticker() {
        // No dedicated sticker panel yet; open GIF/emoji picker.
        onGif();
    }

    @Override
    public void onHide() {
        requestHideSelf(0);
    }

    @Override
    public void onClipboard() {
        if (clipboardPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
            updateSuggestions();
        } else {
            showClipboardPanel();
        }
    }

    @Override
    public void onMenu() {
        if (!viewsReady) {
            return;
        }
        if (toolbarMenuPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        } else {
            showToolbarMenuPanel();
        }
    }

    @Override
    public void onEditText() {
        if (!viewsReady) {
            return;
        }
        if (editTextPanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        } else {
            showEditTextPanel();
        }
    }

    @Override
    public void onResize() {
        if (!viewsReady) {
            return;
        }
        if (resizePanel.getVisibility() == View.VISIBLE) {
            showKeyboardPanel();
        } else {
            showResizePanel();
        }
    }

    @Override
    public void onLanguages() {
        showLanguagePanel();
    }

    @Override
    public void onOneHanded() {
        if (!viewsReady) {
            return;
        }
        String mode = Prefs.getOneHanded(this);
        String next;
        int labelRes;
        if (Prefs.ONE_HANDED_OFF.equals(mode)) {
            next = Prefs.ONE_HANDED_LEFT;
            labelRes = R.string.panel_one_handed_left;
        } else if (Prefs.ONE_HANDED_LEFT.equals(mode)) {
            next = Prefs.ONE_HANDED_RIGHT;
            labelRes = R.string.panel_one_handed_right;
        } else {
            next = Prefs.ONE_HANDED_OFF;
            labelRes = R.string.one_handed_off;
        }
        Prefs.setOneHanded(this, next);
        applyOneHanded();
        if (toolbarMenuPanel != null) {
            toolbarMenuPanel.refresh();
        }
        if (suggestionBar != null) {
            suggestionBar.reloadToolbar();
        }
        Toast.makeText(
                        this,
                        getString(R.string.toast_one_handed, getString(labelRes)),
                        Toast.LENGTH_SHORT)
                .show();
    }

    @Override
    public void onToggleToolbarItem(String item) {
        if (!Prefs.isToolbarItemKnown(item)) {
            return;
        }
        List<String> enabled = Prefs.getToolbarEnabled(this);
        boolean wasEnabled = enabled.contains(item);
        if (wasEnabled) {
            if (enabled.size() <= 1) {
                Toast.makeText(this, R.string.toolbar_keep_one, Toast.LENGTH_SHORT).show();
                return;
            }
            enabled.remove(item);
        } else {
            enabled.add(item);
        }
        Prefs.setToolbarEnabled(this, enabled);
        if (recentEmojiBar != null) {
            recentEmojiBar.reload();
        }
        if (suggestionBar != null) {
            suggestionBar.reloadToolbar();
        }
        if (toolbarMenuPanel != null) {
            toolbarMenuPanel.refresh();
        }
        updateHeight();
        Toast.makeText(
                        this,
                        wasEnabled ? R.string.toolbar_removed : R.string.toolbar_added,
                        Toast.LENGTH_SHORT)
                .show();
    }

    @Override
    public void onToolbarDrop(String item, int index) {
        if (!Prefs.isToolbarItemKnown(item)) {
            return;
        }
        boolean wasEnabled = Prefs.getToolbarEnabled(this).contains(item);
        if (Prefs.TOOLBAR_RECENT.equals(item)) {
            if (!wasEnabled) {
                List<String> enabled = Prefs.getToolbarEnabled(this);
                enabled.add(item);
                Prefs.setToolbarEnabled(this, enabled);
            }
        } else {
            Prefs.reorderToolbarItem(this, item, index);
        }
        if (recentEmojiBar != null) {
            recentEmojiBar.reload();
        }
        if (suggestionBar != null) {
            suggestionBar.reloadToolbar();
        }
        if (toolbarMenuPanel != null) {
            toolbarMenuPanel.refresh();
        }
        updateHeight();
        Toast.makeText(
                        this,
                        wasEnabled ? R.string.toolbar_moved : R.string.toolbar_added,
                        Toast.LENGTH_SHORT)
                .show();
    }

    // ---------------------------------------------------------------------
    // SuggestionBar.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onSuggestion(String suggestion) {
        invalidateSwipeRequests();
        if (suggestion == null || suggestion.length() == 0) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        pushUndoSnapshot();
        if (clipboardSuggestionActive
                && clipboardSuggestionEntry != null
                && suggestion.equals(clipboardSuggestionDisplay)) {
            ClipboardEntry pastedClip = clipboardSuggestionEntry;
            clearClipboardSuggestion();
            resetComposing();
            suggestionsAreNextWord = false;
            if (pastedClip.isImage()) {
                pasteClipboardImage(pastedClip);
            } else {
                ic.commitText(pastedClip.text.trim(), 1);
            }
            suggestionBar.setSuggestions(null);
            updateSuggestions();
            return;
        }
        if (isJapanese()) {
            ic.commitText(suggestion, 1);
            resetJapaneseState();
            suggestionBar.setSuggestions(null);
            lastWasSpace = false;
            lastSpaceTap = 0;
            updateSuggestions();
            return;
        }
        if (isPhonetic()) {
            ic.commitText(suggestion, 1);
            resetPhoneticState();
            suggestionBar.setSuggestions(null);
            lastWasSpace = false;
            lastSpaceTap = 0;
            updateSuggestions();
            return;
        }
        if (currentWord.length() == 0
                && !isKorean()
                && replaceCursorWordWithSuggestion(suggestion)) {
            return;
        }
        // Both a completion of the current word and a next-word prediction are
        // committed as a finished word followed by a space.
        ic.commitText(suggestion + " ", 1);
        if (isEmojiSuggestion(suggestion)) {
            resetComposing();
        } else {
            if (!noLearning) {
                engine.learn(language, suggestion);
                recordCommittedWord(suggestion);
            } else {
                recordCommittedWord(suggestion);
            }
            resetComposing();
        }
        suggestionsAreNextWord = false;
        suggestionBar.setSuggestions(null);
        lastWasSpace = true;
        lastSpaceTap = SystemClock.uptimeMillis();
        if (!capsLock) {
            shift = shouldAutoShift();
            applyKeyboardState(false);
        }
        updateSuggestions();
    }

    @Override
    public void onExpandCandidates() {
        if (!viewsReady || (!isJapanese() && !isPhonetic())) {
            return;
        }
        if (candidateExpanded) {
            collapseCandidates();
            return;
        }
        String reading;
        List<String> all;
        if (isPhonetic()) {
            reading = phoneticBuffer;
            if (reading.length() == 0) {
                return;
            }
            all = engine.getPhoneticSuggestions(language, reading, CANDIDATE_MAX);
        } else {
            reading = japaneseReadingForSuggestions();
            if (reading.length() == 0 || !JapaneseInput.containsKana(reading)) {
                return;
            }
            all = engine.getJapaneseSuggestions(language, reading, CANDIDATE_MAX);
        }
        if (all.isEmpty()) {
            return;
        }
        emojiPanel.setVisibility(View.GONE);
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        toolbarMenuPanel.setVisibility(View.GONE);
        suggestionBar.setToolbarEditMode(false);
        editTextPanel.setVisibility(View.GONE);
        resizePanel.setVisibility(View.GONE);
        languagePanel.setVisibility(View.GONE);
        overlay.hide();
        keyboardView.setVisibility(View.VISIBLE);
        candidateExpanded = true;
        candidatePanel.setData(reading, all);
        candidatePanel.setVisibility(View.VISIBLE);
        suggestionBar.setSuggestions(all);
        suggestionBar.setExpandable(true);
        suggestionBar.setExpanded(true);
    }

    // ---------------------------------------------------------------------
    // CandidatePanel.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onCandidateSelected(String candidate) {
        if (candidate == null || candidate.length() == 0) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        pushUndoSnapshot();
        ic.commitText(candidate, 1);
        resetJapaneseState();
        resetPhoneticState();
        collapseCandidates();
        suggestionBar.setSuggestions(null);
        lastWasSpace = false;
        lastSpaceTap = 0;
        updateSuggestions();
    }

    @Override
    public void onCollapse() {
        collapseCandidates();
    }

    // ---------------------------------------------------------------------
    // EditTextPanel.Listener
    // ---------------------------------------------------------------------

    private void moveCursorWithKey(int keyCode) {
        commitCurrentWord(false);
        sendDownUpKeyEvents(keyCode);
        updateSuggestions();
    }

    @Override
    public void onLeft() {
        moveCursorWithKey(KeyEvent.KEYCODE_DPAD_LEFT);
    }

    @Override
    public void onRight() {
        moveCursorWithKey(KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    @Override
    public void onUp() {
        moveCursorWithKey(KeyEvent.KEYCODE_DPAD_UP);
    }

    @Override
    public void onDown() {
        moveCursorWithKey(KeyEvent.KEYCODE_DPAD_DOWN);
    }

    @Override
    public void onHome() {
        moveCursorWithKey(KeyEvent.KEYCODE_MOVE_HOME);
    }

    @Override
    public void onEnd() {
        moveCursorWithKey(KeyEvent.KEYCODE_MOVE_END);
    }

    @Override
    public void onSelectAll() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            commitCurrentWord(false);
            ic.performContextMenuAction(android.R.id.selectAll);
        }
    }

    @Override
    public void onCopy() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        CharSequence selected = ic.getSelectedText(0);
        if (selected == null || selected.length() == 0) {
            ic.performContextMenuAction(android.R.id.copy);
            String fallback = readSystemClipboard();
            if (fallback.length() == 0) {
                Toast.makeText(this, R.string.edit_nothing_selected, Toast.LENGTH_SHORT).show();
                return;
            }
            Prefs.addClipboardItem(this, fallback);
            Toast.makeText(this, R.string.edit_copied, Toast.LENGTH_SHORT).show();
            return;
        }
        copyTextToClipboard(selected.toString());
        Toast.makeText(this, R.string.edit_copied, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCut() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        CharSequence selected = ic.getSelectedText(0);
        if (selected == null || selected.length() == 0) {
            Toast.makeText(this, R.string.edit_nothing_selected, Toast.LENGTH_SHORT).show();
            return;
        }
        pushUndoSnapshot();
        copyTextToClipboard(selected.toString());
        ic.commitText("", 1);
        Toast.makeText(this, R.string.edit_cut_done, Toast.LENGTH_SHORT).show();
        updateSuggestions();
    }

    @Override
    public void onPaste() {
        String text = readSystemClipboard();
        if (text.length() == 0) {
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        pushUndoSnapshot();
        commitCurrentWord(false);
        ic.commitText(text, 1);
        updateSuggestions();
    }

    @Override
    public void onDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return;
        }
        pushUndoSnapshot();
        commitCurrentWord(false);
        deleteOne(ic);
        updateSuggestions();
    }

    private void copyTextToClipboard(String text) {
        if (text == null || text.length() == 0) {
            return;
        }
        try {
            ClipboardManager manager =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null) {
                manager.setPrimaryClip(ClipData.newPlainText("", text));
            }
        } catch (Exception ignored) {
        }
        Prefs.addClipboardItem(this, text);
    }

    private String readSystemClipboard() {
        return ClipboardReader.readText(this);
    }

    private void startClipboardMonitor() {
        if (clipboardManager != null) {
            return;
        }
        try {
            clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboardManager == null) {
                return;
            }
            clipboardListener =
                    new ClipboardManager.OnPrimaryClipChangedListener() {
                        @Override
                        public void onPrimaryClipChanged() {
                            captureClipboardAsync(true);
                        }
                    };
            clipboardManager.addPrimaryClipChangedListener(clipboardListener);
        } catch (Throwable ignored) {
        }
    }

    private void startScreenshotMonitor() {
        if (screenshotObserver != null) {
            return;
        }
        try {
            screenshotObserver =
                    new ContentObserver(mainHandler) {
                        @Override
                        public void onChange(boolean selfChange) {
                            scheduleScreenshotImport(1000L);
                        }
                    };
            getContentResolver()
                    .registerContentObserver(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, screenshotObserver);
        } catch (Throwable ignored) {
        }
    }

    private void scheduleScreenshotImport(long delayMs) {
        if (clipboardServiceDestroyed) {
            return;
        }
        if (pendingScreenshotImport != null) {
            mainHandler.removeCallbacks(pendingScreenshotImport);
        }
        pendingScreenshotImport =
                new Runnable() {
                    @Override
                    public void run() {
                        pendingScreenshotImport = null;
                        importScreenshotsAsync();
                        if (!clipboardServiceDestroyed) {
                            mainHandler.postDelayed(
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            importScreenshotsAsync();
                                        }
                                    },
                                    2500L);
                        }
                    }
                };
        mainHandler.postDelayed(pendingScreenshotImport, delayMs);
    }

    public static void onScreenshotPermissionResult() {
        final MultiKeyboardService service = instance;
        if (service != null) {
            service.importScreenshotsAsync();
            service.mainHandler.postDelayed(
                    new Runnable() {
                        @Override
                        public void run() {
                            if (service.clipboardServiceDestroyed
                                    || !service.reopenClipboardAfterPermission) {
                                return;
                            }
                            service.reopenClipboardAfterPermission = false;
                            if (service.viewsReady) {
                                service.showClipboardPanel();
                            }
                        }
                    },
                    800L);
        }
    }

    private void requestScreenshotPermissionIfNeeded() {
        if (ScreenshotImporter.hasPermission(this)) {
            importScreenshotsAsync();
            return;
        }
        if (Build.VERSION.SDK_INT < 23 || Prefs.wasScreenshotPermissionAsked(this)) {
            return;
        }
        Prefs.setScreenshotPermissionAsked(this, true);
        reopenClipboardAfterPermission = true;
        try {
            Intent intent = new Intent(this, ScreenshotPermissionActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable ignored) {
            reopenClipboardAfterPermission = false;
        }
    }

    private void importScreenshotsAsync() {
        if (clipboardServiceDestroyed) {
            return;
        }
        try {
            clipboardExecutor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            if (clipboardServiceDestroyed) {
                                return;
                            }
                            int imported =
                                    ScreenshotImporter.importRecent(MultiKeyboardService.this);
                            if (imported <= 0 || clipboardServiceDestroyed) {
                                return;
                            }
                            mainHandler.post(
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            if (clipboardServiceDestroyed) {
                                                return;
                                            }
                                            if (clipboardPanel != null
                                                    && clipboardPanel.getVisibility()
                                                            == View.VISIBLE) {
                                                clipboardPanel.refresh();
                                            }
                                            if (viewsReady) {
                                                updateSuggestions();
                                            }
                                        }
                                    });
                        }
                    });
        } catch (Throwable ignored) {
        }
    }

    private void captureClipboardAsync(final boolean promote) {
        if (clipboardServiceDestroyed) {
            return;
        }
        try {
            clipboardExecutor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            if (clipboardServiceDestroyed) {
                                return;
                            }
                            boolean changed = false;
                            ClipboardEntry entry =
                                    ClipboardReader.capturePrimaryImage(MultiKeyboardService.this);
                            if (entry != null
                                    && entry.isImage()
                                    && entry.path != null
                                    && entry.path.length() > 0) {
                                if (promote
                                        || !Prefs.hasClipboardImage(
                                                MultiKeyboardService.this, entry.path)) {
                                    Prefs.addClipboardImage(
                                            MultiKeyboardService.this,
                                            entry.path,
                                            entry.mime,
                                            promote ? System.currentTimeMillis() : 0L);
                                    changed = true;
                                }
                            } else {
                                String text = ClipboardReader.readText(MultiKeyboardService.this);
                                if (text != null
                                        && text.length() > 0
                                        && (promote
                                                || !Prefs.hasClipboardText(
                                                        MultiKeyboardService.this, text))) {
                                    Prefs.addClipboardItem(
                                            MultiKeyboardService.this,
                                            text,
                                            promote ? System.currentTimeMillis() : 0L);
                                    changed = true;
                                }
                            }
                            if (!changed || clipboardServiceDestroyed) {
                                return;
                            }
                            mainHandler.post(
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            if (clipboardServiceDestroyed) {
                                                return;
                                            }
                                            if (clipboardPanel != null
                                                    && clipboardPanel.getVisibility()
                                                            == View.VISIBLE) {
                                                clipboardPanel.refresh();
                                            }
                                            if (viewsReady) {
                                                updateSuggestions();
                                            }
                                        }
                                    });
                        }
                    });
        } catch (Throwable ignored) {
        }
    }

    // ---------------------------------------------------------------------
    // ResizePanel.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onHeightChanged(int heightDp) {
        Prefs.setKeyboardHeight(this, heightDp);
        updateHeight();
    }

    @Override
    public void onClose() {
        showKeyboardPanel();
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
        if (!EmojiData.isTextEmoticon(emoji)) {
            Prefs.addEmojiRecent(this, emoji);
        }
        if (recentEmojiBar != null) {
            recentEmojiBar.reload();
        }
        updateHeight();
        pushUndoSnapshot();
        if (isJapaneseComposing()
                || (isKorean()
                        ? (composer.hasComposing() || koreanWord.length() > 0)
                        : currentWord.length() > 0)) {
            commitCurrentWord(false);
        }
        ic.commitText(emoji, 1);
        updateSuggestions();
    }

    @Override
    public void onAbc() {
        showKeyboardPanel();
        updateSuggestions();
    }

    @Override
    public void onGif() {
        if (!viewsReady) return;
        hideAuxPanels();
        keyboardView.setVisibility(View.GONE);
        emojiPanel.setVisibility(View.GONE);
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        gifPanel.setVisibility(View.VISIBLE);
        gifPanel.refresh();
    }

    private void commitGifUrl(String url) {
        if (url == null) return;
        // Try to download and commit as image content (API 25+)
        final String gifUrl = url;
        new Thread(
                        new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    java.net.HttpURLConnection conn =
                                            (java.net.HttpURLConnection)
                                                    new java.net.URL(gifUrl).openConnection();
                                    if (conn instanceof javax.net.ssl.HttpsURLConnection) {
                                        try {
                                            javax.net.ssl.SSLContext sc =
                                                    javax.net.ssl.SSLContext.getInstance("TLSv1.3");
                                            sc.init(null, null, null);
                                            ((javax.net.ssl.HttpsURLConnection) conn)
                                                    .setSSLSocketFactory(sc.getSocketFactory());
                                        } catch (Exception e1) {
                                            try {
                                                javax.net.ssl.SSLContext sc =
                                                        javax.net.ssl.SSLContext.getInstance(
                                                                "TLSv1.2");
                                                sc.init(null, null, null);
                                                ((javax.net.ssl.HttpsURLConnection) conn)
                                                        .setSSLSocketFactory(sc.getSocketFactory());
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    }
                                    conn.setConnectTimeout(10000);
                                    conn.setReadTimeout(10000);
                                    conn.setRequestProperty("User-Agent", "MultiKeyboard/1.0");
                                    java.io.InputStream is = conn.getInputStream();
                                    java.io.ByteArrayOutputStream bos =
                                            new java.io.ByteArrayOutputStream();
                                    byte[] buf = new byte[4096];
                                    int n;
                                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                                    try {
                                        is.close();
                                    } catch (Exception ignored) {
                                    }
                                    conn.disconnect();
                                    byte[] bytes = bos.toByteArray();
                                    final java.io.File f =
                                            new java.io.File(
                                                    getCacheDir(),
                                                    "gif_" + System.currentTimeMillis() + ".gif");
                                    java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                                    fos.write(bytes);
                                    fos.close();
                                    new android.os.Handler(android.os.Looper.getMainLooper())
                                            .post(
                                                    new Runnable() {
                                                        @Override
                                                        public void run() {
                                                            Uri uri = Uri.fromFile(f);
                                                            boolean ok =
                                                                    commitImageUri(
                                                                            uri, "image/gif");
                                                            if (!ok) {
                                                                InputConnection ic =
                                                                        getCurrentInputConnection();
                                                                if (ic != null)
                                                                    ic.commitText(gifUrl, 1);
                                                            }
                                                        }
                                                    });
                                } catch (final Exception e) {
                                    new android.os.Handler(android.os.Looper.getMainLooper())
                                            .post(
                                                    new Runnable() {
                                                        @Override
                                                        public void run() {
                                                            InputConnection ic =
                                                                    getCurrentInputConnection();
                                                            if (ic != null)
                                                                ic.commitText(gifUrl, 1);
                                                        }
                                                    });
                                }
                            }
                        })
                .start();
    }

    public boolean commitImageUri(Uri uri, String mime) {
        return commitImageUri(uri, mime, true);
    }

    private boolean commitImageContent(Uri uri, String mime) {
        return commitImageUri(uri, mime, false);
    }

    private boolean commitImageUri(Uri uri, String mime, boolean fallbackText) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || uri == null) return false;
        try {
            if (Build.VERSION.SDK_INT >= 25) {
                android.view.inputmethod.EditorInfo ei = getCurrentInputEditorInfo();
                String authority = (ei != null && ei.packageName != null) ? ei.packageName : null;
                android.content.ClipDescription desc =
                        new android.content.ClipDescription(
                                "image", new String[] {mime != null ? mime : "image/*"});
                android.view.inputmethod.InputContentInfo info =
                        new android.view.inputmethod.InputContentInfo(uri, desc);
                int flags = 0;
                if (authority != null) {
                    try {
                        grantUriPermission(authority, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        flags = 1; // InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
                    } catch (Exception ignored) {
                    }
                }
                android.os.Bundle opts = new android.os.Bundle();
                return (boolean)
                        ic.getClass()
                                .getMethod(
                                        "commitContent",
                                        android.view.inputmethod.InputContentInfo.class,
                                        int.class,
                                        android.os.Bundle.class)
                                .invoke(ic, info, Integer.valueOf(flags), opts);
            }
        } catch (Throwable ignored) {
        }
        if (!fallbackText) {
            return false;
        }
        // Fallback: insert URI as text
        try {
            ic.commitText(uri.toString(), 1);
            return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // ClipboardPanel.Listener
    // ---------------------------------------------------------------------

    @Override
    public void onPaste(ClipboardEntry entry) {
        invalidateSwipeRequests();
        if (entry == null) {
            return;
        }
        if (entry.isImage()) {
            pasteClipboardImage(entry);
        } else if (entry.isText() && entry.text != null && entry.text.length() > 0) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                pushUndoSnapshot();
                commitCurrentWord(false);
                ic.commitText(entry.text, 1);
            }
        }
        showKeyboardPanel();
        updateSuggestions();
    }

    private void pasteClipboardImage(ClipboardEntry entry) {
        String mime = entry.mime == null ? "image/*" : entry.mime;
        Uri uri = null;
        if (entry.path != null && entry.path.length() > 0) {
            java.io.File file = new java.io.File(entry.path);
            if (file.isFile()) {
                uri = ClipboardImageStore.contentUri(this, entry.path, mime);
            }
        }
        if (uri == null && entry.sourceUri != null && entry.sourceUri.length() > 0) {
            try {
                uri = Uri.parse(entry.sourceUri);
            } catch (Throwable ignored) {
            }
        }
        boolean pasted = uri != null && commitImageContent(uri, mime);
        if (!pasted) {
            copyImageEntryToClipboard(entry);
            Toast.makeText(this, R.string.clipboard_image_not_supported, Toast.LENGTH_SHORT).show();
        }
    }

    private void copyImageEntryToClipboard(ClipboardEntry entry) {
        if (entry == null || entry.path == null || entry.path.length() == 0) {
            return;
        }
        try {
            Uri uri = ClipboardImageStore.contentUri(this, entry.path, entry.mime);
            ClipboardManager manager =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null) {
                ClipData clip =
                        ClipData.newUri(
                                getContentResolver(),
                                getString(R.string.clipboard_image_label),
                                uri);
                manager.setPrimaryClip(clip);
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------------------------------------------------------------------
    // Shared actions
    // ---------------------------------------------------------------------

    private void recordCommittedWord(String word) {
        if (word == null) {
            return;
        }
        String clean = word.trim();
        if (clean.length() == 0) {
            return;
        }
        // Per-editor privacy is stricter than the global learning preference.
        // Never persist a transition when the active field opted out of learning.
        if (!noLearning && !isJapanese() && previousWord.length() > 0) {
            engine.learnTransition(language, previousWord, clean);
        }
        previousPreviousWord = previousWord;
        previousWord = clean;
    }

    private void commitCurrentWord(boolean trailingSpace) {
        InputConnection ic = getCurrentInputConnection();
        if (isJapanese()) {
            String jpWord = japaneseRawText();
            resetJapaneseState();
            if (ic != null) {
                if (jpWord.length() > 0) {
                    ic.commitText(trailingSpace ? jpWord + " " : jpWord, 1);
                } else if (trailingSpace) {
                    ic.commitText(" ", 1);
                } else {
                    ic.finishComposingText();
                }
            }
            if (viewsReady && suggestionBar != null) {
                suggestionBar.setSuggestions(null);
            }
            return;
        }
        if (isPhonetic()) {
            commitPhonetic(trailingSpace);
            suggestionsAreNextWord = false;
            if (viewsReady && suggestionBar != null) {
                suggestionBar.setSuggestions(null);
            }
            return;
        }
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
                if (!noLearning && !isAutoCorrectRejected(language, word)) {
                    engine.learn(language, word);
                }
                recordCommittedWord(word);
            } else if (trailingSpace) {
                ic.commitText(" ", 1);
            } else {
                ic.finishComposingText();
            }
        }
        suggestionsAreNextWord = false;
        if (viewsReady && suggestionBar != null) {
            suggestionBar.setSuggestions(null);
        }
    }

    private void resetComposing() {
        currentWord = "";
        koreanWord = "";
        phoneticBuffer = "";
        resetJapaneseState();
        composer.reset();
    }

    private void updateSuggestions() {
        mainHandler.removeCallbacks(suggestionsRunnable);
        mainHandler.postDelayed(suggestionsRunnable, 35);
    }

    private void updateSuggestionsNow() {
        if (!viewsReady) {
            return;
        }
        clearClipboardSuggestion();
        if (!Prefs.getSuggestions(this) || noSuggestions || mode != KeyboardLayout.MODE_LETTERS) {
            suggestionsAreNextWord = false;
            suggestionBar.setExpandable(false);
            suggestionBar.setSuggestions(null);
            if (candidateExpanded) {
                collapseCandidates();
            }
            return;
        }
        if (isPhonetic()) {
            if (phoneticBuffer.length() == 0) {
                suggestionBar.setExpandable(false);
                showIdleClipboardSuggestion();
                if (candidateExpanded) {
                    collapseCandidates();
                }
                return;
            }
            List<String> all =
                    engine.getPhoneticSuggestions(language, phoneticBuffer, CANDIDATE_MAX);
            if (all.isEmpty()) {
                suggestionBar.setExpandable(false);
                showIdleClipboardSuggestion();
                if (candidateExpanded) {
                    collapseCandidates();
                }
                return;
            }
            suggestionBar.setSuggestions(all);
            suggestionBar.setExpandable(true);
            suggestionBar.setExpanded(candidateExpanded);
            if (candidateExpanded) {
                candidatePanel.setData(phoneticBuffer, all);
                candidatePanel.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (isJapanese() && jpKanaMode()) {
            String reading = japaneseReadingForSuggestions();
            if (reading.length() == 0 || !JapaneseInput.containsKana(reading)) {
                japaneseCandidates.clear();
                suggestionBar.setExpandable(false);
                showIdleClipboardSuggestion();
                if (candidateExpanded) {
                    collapseCandidates();
                }
                return;
            }
            List<String> all = engine.getJapaneseSuggestions(language, reading, CANDIDATE_MAX);
            if (all.isEmpty()) {
                japaneseCandidates.clear();
                suggestionBar.setExpandable(false);
                showIdleClipboardSuggestion();
                if (candidateExpanded) {
                    collapseCandidates();
                }
                return;
            }
            japaneseCandidates.clear();
            japaneseCandidates.addAll(all);
            suggestionBar.setSuggestions(all);
            suggestionBar.setExpandable(true);
            suggestionBar.setExpanded(candidateExpanded);
            if (candidateExpanded) {
                candidatePanel.setData(reading, all);
                candidatePanel.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (candidateExpanded) {
            collapseCandidates();
        }
        suggestionBar.setExpandable(false);
        String prefix = isKorean() ? (koreanWord + composer.currentText()) : currentWord;
        if (prefix.length() == 0 && !isKorean()) {
            CursorWord cursorWord = cursorWordAtSelection();
            if (cursorWord != null) {
                prefix = cursorWord.word;
            }
        }
        if (prefix.length() > 0) {
            List<String> suggestions = engine.getSuggestions(language, prefix, SUGGESTION_MAX);
            if (Prefs.isEmojiSuggestionsEnabled(this)) {
                String emoji = emojiSuggestionFor(prefix);
                if (emoji != null && !suggestions.contains(emoji)) {
                    suggestions.add(0, emoji);
                }
            }
            suggestionsAreNextWord = false;
            suggestionBar.setExpanded(false);
            suggestionBar.setSuggestions(suggestions);
            return;
        }
        if (Prefs.isNextWordEnabled(this) && previousWord.length() > 0) {
            List<String> next =
                    engine.getNextWords(
                            language, previousPreviousWord, previousWord, SUGGESTION_MAX);
            suggestionsAreNextWord = true;
            suggestionBar.setExpanded(false);
            suggestionBar.setSuggestions(next);
            return;
        }
        suggestionsAreNextWord = false;
        showIdleClipboardSuggestion();
    }

    private void showIdleClipboardSuggestion() {
        List<String> onlyClipboard = new ArrayList<String>();
        if (previousWord.length() == 0 && editorIsEmpty()) {
            addClipboardSuggestion(onlyClipboard);
        }
        suggestionBar.setExpanded(false);
        suggestionBar.setSuggestions(onlyClipboard.isEmpty() ? null : onlyClipboard);
    }

    private boolean editorIsEmpty() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return false;
        }
        try {
            CharSequence before = ic.getTextBeforeCursor(1, 0);
            if (before != null && before.length() > 0) {
                return false;
            }
            CharSequence after = ic.getTextAfterCursor(1, 0);
            return after == null || after.length() == 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String[] getAddressKeywords() {
        String[] keywords = addressKeywords;
        if (keywords == null) {
            List<String> loaded = new ArrayList<String>();
            for (String line : Util.readAssetLines(this, "word_filters/address_keywords.txt")) {
                String clean = line.trim().toLowerCase(Locale.ROOT);
                if (clean.length() > 0 && clean.charAt(0) != '#') {
                    loaded.add(clean);
                }
            }
            keywords = loaded.toArray(new String[loaded.size()]);
            addressKeywords = keywords;
        }
        return keywords;
    }

    private boolean looksLikeContact(String text) {
        if (text == null) {
            return false;
        }
        String trimmed = text.trim();
        int digits = 0;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isDigit(c)) {
                digits++;
            }
        }
        if (digits >= 6 && digits >= trimmed.length() * 2 / 3) {
            return true;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        for (String keyword : getAddressKeywords()) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private void clearClipboardSuggestion() {
        clipboardSuggestionActive = false;
        clipboardSuggestionEntry = null;
        clipboardSuggestionDisplay = "";
    }

    private void addClipboardSuggestion(List<String> suggestions) {
        if (suggestions == null || !Prefs.isClipboardSuggestionsEnabled(this)) {
            return;
        }
        ClipboardEntry clip = null;
        for (ClipboardEntry entry : Prefs.getClipboardEntries(this)) {
            if (entry == null) {
                continue;
            }
            if (entry.isImage()) {
                if (entry.path == null || entry.path.length() == 0) {
                    continue;
                }
                if (!ClipboardImageStore.isCompleteImageFile(new File(entry.path), entry.mime)) {
                    continue;
                }
                clip = entry;
                break;
            }
            if (entry.isText() && entry.text != null) {
                String trimmed = entry.text.trim();
                if (trimmed.length() == 0) {
                    continue;
                }
                if (!Prefs.isClipboardAddressesEnabled(this) && looksLikeContact(trimmed)) {
                    continue;
                }
                clip = entry;
                break;
            }
        }
        if (clip == null) {
            return;
        }
        String display;
        if (clip.isImage()) {
            display = getString(R.string.clipboard_image_suggestion);
        } else {
            display = clip.text.trim().replace('\n', ' ').replace('\r', ' ').trim();
            if (display.length() > 30) {
                display = display.substring(0, 29) + "\u2026";
            }
        }
        if (display.length() == 0) {
            return;
        }
        clipboardSuggestionActive = true;
        clipboardSuggestionEntry = clip;
        clipboardSuggestionDisplay = display;
        if (!suggestions.contains(display)) {
            suggestions.add(display);
        }
    }

    private void collapseCandidates() {
        candidateExpanded = false;
        if (!viewsReady) {
            return;
        }
        if (candidatePanel != null) {
            candidatePanel.setVisibility(View.GONE);
        }
        if (suggestionBar != null) {
            suggestionBar.setExpanded(false);
        }
    }

    @Override
    public void onDictionaryReady(Language ready) {
        if (viewsReady && ready != null && ready.code.equals(language.code)) {
            updateSuggestions();
        }
    }

    private void switchToNextLanguage() {
        List<String> enabled = Prefs.getEnabledLanguages(this);
        if (enabled.size() <= 1) {
            Toast.makeText(this, R.string.enable_more_languages, Toast.LENGTH_SHORT).show();
            return;
        }
        int index = enabled.indexOf(language.code);
        int next = (index + 1) % enabled.size();
        Language nextLanguage = effectiveLanguage(enabled.get(next));
        if (nextLanguage != null) {
            setLanguage(nextLanguage);
        }
    }

    private void setLanguage(Language newLanguage) {
        long tStart = android.os.SystemClock.uptimeMillis();
        if (newLanguage == null) {
            return;
        }
        Language resolved = effectiveLanguage(newLanguage.code);
        if (resolved != null) {
            newLanguage = resolved;
        }
        if (newLanguage.code.equals(language.code) && newLanguage.layout == language.layout) {
            showKeyboardPanel();
            return;
        }
        invalidateSwipeRequests();
        cancelPendingSwipeDictionaryLoad();
        commitCurrentWord(false);
        resetJapaneseState();
        japaneseMode = JP_MODE_KANA;
        phoneticBuffer = "";
        language = newLanguage;
        Prefs.setLastLanguage(this, language.code);
        long tPre = android.os.SystemClock.uptimeMillis();
        engine.preload(language);
        mode = KeyboardLayout.MODE_LETTERS;
        capsLock = false;
        shift = shouldAutoShift();
        showKeyboardPanel();
        long tShow = android.os.SystemClock.uptimeMillis();
        applyKeyboardState(false);
        long tApply = android.os.SystemClock.uptimeMillis();
        updateSuggestions();
        Toast.makeText(this, language.nativeName, Toast.LENGTH_SHORT).show();
        long tEnd = android.os.SystemClock.uptimeMillis();
        android.util.Log.d(
                "MKPerf",
                "setLanguage "
                        + language.code
                        + " total="
                        + (tEnd - tStart)
                        + " start="
                        + (tPre - tStart)
                        + " preload="
                        + (tShow - tPre)
                        + " show="
                        + (tApply - tShow)
                        + " apply="
                        + (tEnd - tApply));
    }

    private void showLanguagePanel() {
        if (!viewsReady || languagePanel == null) {
            return;
        }
        List<String> enabled = Prefs.getEnabledLanguages(this);
        List<Language> languages = new ArrayList<Language>();
        for (int i = 0; i < enabled.size(); i++) {
            Language item = effectiveLanguage(enabled.get(i));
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
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        toolbarMenuPanel.cancelDrag();
        toolbarMenuPanel.setVisibility(View.GONE);
        suggestionBar.setToolbarEditMode(false);
        editTextPanel.setVisibility(View.GONE);
        resizePanel.setVisibility(View.GONE);
        collapseCandidates();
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
        if (toolbarMenuPanel != null) {
            toolbarMenuPanel.cancelDrag();
            toolbarMenuPanel.setVisibility(View.GONE);
        }
        if (suggestionBar != null) {
            suggestionBar.setToolbarEditMode(false);
        }
        keyboardView.setVisibility(View.VISIBLE);
        emojiPanel.setVisibility(View.GONE);
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        editTextPanel.setVisibility(View.GONE);
        resizePanel.setVisibility(View.GONE);
        languagePanel.setVisibility(View.GONE);
        collapseCandidates();
        overlay.hide();
    }

    private void hideAuxPanels() {
        if (toolbarMenuPanel != null) {
            toolbarMenuPanel.cancelDrag();
        }
        if (suggestionBar != null) {
            suggestionBar.setToolbarEditMode(false);
        }
        overlay.hide();
        languagePanel.setVisibility(View.GONE);
        emojiPanel.setVisibility(View.GONE);
        if (gifPanel != null) gifPanel.setVisibility(View.GONE);
        clipboardPanel.setVisibility(View.GONE);
        toolbarMenuPanel.setVisibility(View.GONE);
        editTextPanel.setVisibility(View.GONE);
        resizePanel.setVisibility(View.GONE);
        collapseCandidates();
    }

    private void showEmojiPanel() {
        if (!viewsReady) {
            return;
        }
        hideAuxPanels();
        emojiPanel.refreshRecents();
        emojiPanel.setVisibility(View.VISIBLE);
        keyboardView.setVisibility(View.GONE);
    }

    private void showClipboardPanel() {
        if (!viewsReady) {
            return;
        }
        hideAuxPanels();
        requestScreenshotPermissionIfNeeded();
        captureClipboardAsync(false);
        clipboardPanel.refresh();
        clipboardPanel.setVisibility(View.VISIBLE);
        keyboardView.setVisibility(View.GONE);
    }

    private void showToolbarMenuPanel() {
        if (!viewsReady) {
            return;
        }
        hideAuxPanels();
        suggestionBar.reloadToolbar();
        suggestionBar.setToolbarEditMode(true);
        toolbarMenuPanel.refresh();
        toolbarMenuPanel.setVisibility(View.VISIBLE);
        keyboardView.setVisibility(View.GONE);
    }

    private void showEditTextPanel() {
        if (!viewsReady) {
            return;
        }
        hideAuxPanels();
        editTextPanel.setVisibility(View.VISIBLE);
        keyboardView.setVisibility(View.GONE);
    }

    private void showResizePanel() {
        if (!viewsReady) {
            return;
        }
        hideAuxPanels();
        resizePanel.setVisibility(View.VISIBLE);
        keyboardView.setVisibility(View.GONE);
    }

    private boolean shouldAdoptWordAtCursor() {
        return viewsReady
                && !adoptingCursorWord
                && !undoApplying
                && !password
                && !noSuggestions
                && Prefs.getSuggestions(this)
                && mode == KeyboardLayout.MODE_LETTERS
                && !isJapanese()
                && !isPhonetic()
                && !isKorean();
    }

    /**
     * Re-enters the word already ending at the cursor as the active composition. This covers both
     * deleting the space after a partial word ("Ho" + space + backspace -> suggestions for "Ho"
     * again) and continuing to type after editing at the end of an existing word ("Ho" + "la" ->
     * "Hola"). Without a composing span the next key would start a fresh prefix instead of
     * continuing the word that is actually there.
     */
    private boolean adoptWordAtCursorForTyping() {
        if (currentWord.length() > 0 || !shouldAdoptWordAtCursor()) {
            return false;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return false;
        }
        try {
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                return false;
            }
            CharSequence before = ic.getTextBeforeCursor(64, 0);
            String word = Util.wordEndingAtCursor(before);
            if (word.length() == 0) {
                return false;
            }
            CharSequence after = ic.getTextAfterCursor(2, 0);
            if (after != null
                    && after.length() > 0
                    && Util.isWordCodePoint(Character.codePointAt(after, 0))) {
                // The cursor is inside an existing word; let normal insertion happen.
                return false;
            }
            String contextBefore =
                    before.toString().substring(0, before.toString().length() - word.length());
            boolean deleted = false;
            boolean ok = false;
            adoptingCursorWord = true;
            try {
                ic.beginBatchEdit();
                try {
                    deleted = ic.deleteSurroundingText(word.length(), 0);
                    if (deleted) {
                        if (ic.setComposingText(word, 1)) {
                            ok = true;
                        } else {
                            ic.commitText(word, 1);
                        }
                    }
                } finally {
                    ic.endBatchEdit();
                }
            } catch (Throwable ignored) {
                if (deleted && !ok) {
                    try {
                        ic.commitText(word, 1);
                    } catch (Throwable ignoredAgain) {
                    }
                }
            } finally {
                adoptingCursorWord = false;
            }
            if (!ok) {
                return false;
            }
            currentWord = word;
            String[] words = Util.previousWords(contextBefore);
            previousWord = words[0];
            previousPreviousWord = words[1];
            suggestionsAreNextWord = false;
            return true;
        } catch (Throwable ignored) {
            adoptingCursorWord = false;
            return false;
        }
    }

    private boolean hasActiveComposition() {
        return isJapaneseComposing()
                || isPhoneticComposing()
                || currentWord.length() > 0
                || composer.hasComposing()
                || koreanWord.length() > 0;
    }

    private void refreshContextFromCursor() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            previousWord = "";
            previousPreviousWord = "";
        } else {
            String[] words = Util.previousWords(ic.getTextBeforeCursor(160, 0));
            previousWord = words[0];
            previousPreviousWord = words[1];
        }
        suggestionsAreNextWord = false;
    }

    private static final class CursorWord {
        final String word;
        final int leftChars;
        final int rightChars;
        final boolean addSpace;

        CursorWord(String word, int leftChars, int rightChars, boolean addSpace) {
            this.word = word;
            this.leftChars = leftChars;
            this.rightChars = rightChars;
            this.addSpace = addSpace;
        }
    }

    /**
     * Finds the complete word under or touching the cursor so suggestions cover the whole word even
     * when the cursor is placed in the middle. When the cursor sits on whitespace after a
     * misspelled word, that word is also used (spaces are not counted as part of it); known words
     * keep showing next-word predictions instead.
     */
    private CursorWord cursorWordAtSelection() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return null;
        }
        String before;
        String after;
        try {
            CharSequence beforeSeq = ic.getTextBeforeCursor(CURSOR_WORD_WINDOW, 0);
            CharSequence afterSeq = ic.getTextAfterCursor(CURSOR_WORD_WINDOW, 0);
            before = beforeSeq == null ? "" : beforeSeq.toString();
            after = afterSeq == null ? "" : afterSeq.toString();
        } catch (Throwable ignored) {
            return null;
        }
        String left = Util.wordEndingAtCursor(before);
        String right = Util.wordStartingAtCursor(after);
        if (left.length() > 0 || right.length() > 0) {
            boolean addSpace = after.length() == right.length();
            return new CursorWord(left + right, left.length(), right.length(), addSpace);
        }

        int end = before.length();
        int pos = end;
        while (pos > 0) {
            int cp = before.codePointBefore(pos);
            if (!Character.isWhitespace(cp)) {
                break;
            }
            pos -= Character.charCount(cp);
        }
        if (pos == end) {
            return null;
        }
        String word = Util.wordEndingAtCursor(before.substring(0, pos));
        if (word.length() == 0 || engine.isKnownWord(language, word)) {
            return null;
        }
        int gapChars = end - pos;
        boolean addSpace = after.length() == 0 || !Character.isWhitespace(after.codePointAt(0));
        return new CursorWord(word, word.length() + gapChars, 0, addSpace);
    }

    private boolean replaceCursorWordWithSuggestion(String suggestion) {
        CursorWord cursorWord = cursorWordAtSelection();
        if (cursorWord == null || cursorWord.word.length() == 0) {
            return false;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return false;
        }
        boolean deleted = false;
        try {
            ic.beginBatchEdit();
            try {
                deleted = ic.deleteSurroundingText(cursorWord.leftChars, cursorWord.rightChars);
                if (deleted) {
                    ic.commitText(cursorWord.addSpace ? suggestion + " " : suggestion, 1);
                }
            } finally {
                ic.endBatchEdit();
            }
        } catch (Throwable ignored) {
        }
        if (!deleted) {
            return false;
        }
        resetComposing();
        if (!isEmojiSuggestion(suggestion) && !noLearning) {
            engine.learn(language, suggestion);
        }
        refreshContextFromCursor();
        suggestionsAreNextWord = false;
        suggestionBar.setSuggestions(null);
        lastWasSpace = cursorWord.addSpace;
        lastSpaceTap = cursorWord.addSpace ? SystemClock.uptimeMillis() : 0;
        if (!capsLock) {
            shift = shouldAutoShift();
            applyKeyboardState(false);
        }
        updateSuggestions();
        return true;
    }

    /**
     * Drops composing state that no longer belongs to the text before the cursor. Editors deliver
     * selection changes asynchronously, so a tap can move the cursor while the IME still thinks the
     * old word is being composed. Committing that old composing span first keeps the word where it
     * was typed and prevents the next space or letter from moving it.
     */
    private boolean discardStaleComposition() {
        if (!hasActiveComposition() || composingStillAtCursor()) {
            return false;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.finishComposingText();
        }
        resetComposing();
        lastAutoCorrectOriginal = null;
        lastAutoCorrectReplacement = null;
        lastWasSpace = false;
        lastSpaceTap = 0;
        return true;
    }

    @Override
    public void onUpdateSelection(
            int oldSelStart,
            int oldSelEnd,
            int newSelStart,
            int newSelEnd,
            int candidatesStart,
            int candidatesEnd) {
        super.onUpdateSelection(
                oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        if (!viewsReady
                || adoptingCursorWord
                || (newSelStart == oldSelStart && newSelEnd == oldSelEnd)) {
            return;
        }
        if (hasActiveComposition() && composingStillAtCursor()) {
            return;
        }
        discardStaleComposition();
        refreshContextFromCursor();
        updateSuggestions();
    }

    /**
     * Selection updates arrive asynchronously, so while typing fast one can describe the editor as
     * it was before the current word was started. Ask the editor for its present state before
     * discarding that word.
     */
    private boolean composingStillAtCursor() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) {
            return false;
        }
        String composing;
        if (isJapanese()) {
            composing = japaneseDisplay();
        } else if (isPhonetic()) {
            composing = phoneticBuffer;
        } else if (isKorean()) {
            composing = koreanWord + composer.currentText();
        } else {
            composing = currentWord;
        }
        if (composing.length() == 0) {
            return false;
        }
        CharSequence before = ic.getTextBeforeCursor(composing.length(), 0);
        return before != null && composing.contentEquals(before);
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        if (viewsReady) {
            engine.setLearningEnabled(Prefs.getLearning(this));
            engine.setFilterOffensive(Prefs.isFilterOffensiveEnabled(this));
            engine.setAutoCorrectEnabled(Prefs.isAutoCorrectEnabled(this));
            applyTheme();
            refreshCurrentLanguageLayout();
            if (recentEmojiBar != null) {
                recentEmojiBar.reload();
            }
            suggestionBar.reloadToolbar();
            if (toolbarMenuPanel != null) {
                toolbarMenuPanel.refresh();
            }
            emojiPanel.updateSettings();
            updateHeight();
            applyKeyboardState(false);
        }
    }

    @Override
    public void onFinishInput() {
        invalidateSwipeRequests();
        commitCurrentWord(false);
        resetComposing();
        undoStack.clear();
        undoThrottle.reset();
        updateUndoUi();
        if (viewsReady) {
            overlay.hide();
            showKeyboardPanel();
        }
        super.onFinishInput();
    }

    @Override
    public void onWindowHidden() {
        invalidateSwipeRequests();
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
    public void onComputeInsets(InputMethodService.Insets outInsets) {
        super.onComputeInsets(outInsets);
        if (popupHeadroomPx > 0) {
            // The transparent headroom above the keyboard is only a drawing canvas for popups:
            // keep the app's layout and touchable keyboard area where they were before.
            outInsets.contentTopInsets += popupHeadroomPx;
            outInsets.visibleTopInsets += popupHeadroomPx;
        }
    }

    @Override
    public void onDestroy() {
        clipboardServiceDestroyed = true;
        reopenClipboardAfterPermission = false;
        if (pendingScreenshotImport != null) {
            mainHandler.removeCallbacks(pendingScreenshotImport);
            pendingScreenshotImport = null;
        }
        if (screenshotObserver != null) {
            try {
                getContentResolver().unregisterContentObserver(screenshotObserver);
            } catch (Throwable ignored) {
            }
            screenshotObserver = null;
        }
        if (clipboardManager != null && clipboardListener != null) {
            try {
                clipboardManager.removePrimaryClipChangedListener(clipboardListener);
            } catch (Throwable ignored) {
            }
        }
        clipboardListener = null;
        try {
            clipboardExecutor.shutdownNow();
        } catch (Throwable ignored) {
        }
        swipeServiceDestroyed = true;
        invalidateSwipeRequests();
        cancelPendingSwipeDictionaryLoad();
        swipeDictionaryExecutor.shutdownNow();
        if (swipeEngine != null) {
            swipeEngine.shutdown();
            swipeEngine = null;
        }
        swipeEngineReady = false;
        if (engine != null) {
            engine.close();
        }
        super.onDestroy();
    }
}
