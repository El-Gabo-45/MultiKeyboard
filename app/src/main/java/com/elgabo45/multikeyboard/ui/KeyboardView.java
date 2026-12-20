package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Vibrator;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.List;

/** Custom-drawn keyboard: rounded keys, previews, accent popups and dark themes. */
public class KeyboardView extends View {

    public interface Listener {
        void onText(String text);

        void onAlternatives(String text);

        void onLayoutToggle();

        void onDakuten();

        void onSmallKana();

        void onCursorMove(int direction);

        void onBackspace();

        void onEnter();

        void onSpace();

        void onShift();

        void onMode(int mode);

        void onLanguage();

        void onLanguageLongPress();

        void onEmoji();

        void onSettings();

        void onHide();

        void onClipboard();

        void onUndo();

        default void onSwipe(java.util.List<float[]> path) {}
    }

    private static class KeyRect {
        final Key key;
        final RectF rect = new RectF();

        KeyRect(Key key) {
            this.key = key;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private android.graphics.Typeface bopomofoTypeface;
    private android.graphics.Typeface symbolTypeface;
    private boolean symbolTypefaceTried;
    private final android.graphics.Typeface defaultTypeface =
            android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL);
    private final float density;
    private final Handler handler = new Handler();
    private final List<KeyRect> keyRects = new ArrayList<KeyRect>();
    private final RectF tempRect = new RectF();
    private final int[] location = new int[2];
    private final int[] overlayLocation = new int[2];

    // Cached preferences: drawing/touch handlers must not hit SharedPreferences
    // on every key/frame (fast typing on old devices stutters otherwise).
    private boolean popupEnabled;
    private boolean keyBorders;
    private boolean soundEnabled;
    private boolean vibrateEnabled;
    private int vibrateMs;
    private int flickSensitivityDp;
    private String prefSpaceLabelMode = Prefs.SPACE_LABEL_LANGUAGE;
    private boolean prefEmojiKey;
    private boolean prefLanguageKey = true;
    private boolean prefCommaKey = true;
    private boolean prefPeriodKey = true;
    private boolean prefLongPressSymbols = true;
    private boolean prefEmojiOnSymbols;
    private Vibrator vibrator;

    // The unpressed keyboard is rendered once into a bitmap and reused on every
    // key press. Only the pressed key and the swipe trail are redrawn per frame.
    private Bitmap baseBitmap;
    private Canvas baseCanvas;
    private boolean baseCacheDirty = true;
    private long perfBgNs;
    private long perfContentNs;

    private Theme theme;
    private Listener listener;
    private OverlayView overlay;
    private Language language = Language.ENGLISH;
    private int mode = KeyboardLayout.MODE_LETTERS;
    private boolean shift;
    private boolean capsLock;
    private boolean numberRow;
    private boolean japaneseQwerty;
    private boolean japaneseNumber;
    private boolean japaneseAlphabet;
    private boolean japaneseAlphabetKeypad;
    private boolean hasUndo;
    private String enterLabel = "";
    private List<KeyboardLayout.Row> rows = new ArrayList<KeyboardLayout.Row>();
    private int keyRadius = 9;
    private int keyTextSize = 21;
    private int longPressMs = 360;
    private boolean keyShadow = true;
    private boolean spaceCursor = true;
    private boolean kanaHints = true;
    private boolean japaneseComposing;
    private boolean cursorDrag;
    private float cursorX;
    private boolean flickActive;
    private int flickDirection;
    private int flickIndex = -1;
    private boolean swipeMode;
    private final java.util.ArrayList<float[]> swipePath = new java.util.ArrayList<float[]>();
    private int swipeLastKeyIndex = -1;

    private KeyRect pressedKey;
    private float downX;
    private float downY;
    private boolean longPressTriggered;
    private boolean alternativeMode;
    private boolean repeating;
    private int activePointerId = -1;

    private final Runnable longPressRunnable =
            new Runnable() {
                @Override
                public void run() {
                    handleLongPress();
                }
            };
    private final Runnable repeatRunnable =
            new Runnable() {
                @Override
                public void run() {
                    if (repeating
                            && pressedKey != null
                            && pressedKey.key.type == Key.TYPE_BACKSPACE) {
                        if (listener != null) {
                            listener.onBackspace();
                        }
                        handler.postDelayed(this, 55);
                    }
                }
            };

    public KeyboardView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        baseCacheDirty = true;
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setOverlay(OverlayView overlay) {
        this.overlay = overlay;
    }

    public void setEnterLabel(String enterLabel) {
        String next = enterLabel == null ? "" : enterLabel;
        if (!this.enterLabel.equals(next)) {
            this.enterLabel = next;
            baseCacheDirty = true;
            invalidate();
        }
    }

    public void setJapaneseComposing(boolean composing) {
        if (japaneseComposing != composing) {
            japaneseComposing = composing;
            baseCacheDirty = true;
            invalidate();
        }
    }

    public void setUndoAvailable(boolean available) {
        if (hasUndo != available) {
            hasUndo = available;
            baseCacheDirty = true;
            invalidate();
        }
    }

    private boolean loadPrefs() {
        Context ctx = getContext();
        boolean changed = false;
        int nextKeyRadius = Prefs.getKeyRadius(ctx);
        if (nextKeyRadius != keyRadius) {
            keyRadius = nextKeyRadius;
            changed = true;
        }
        int nextTextSize = Prefs.getKeyTextSize(ctx);
        if (nextTextSize != keyTextSize) {
            keyTextSize = nextTextSize;
            changed = true;
        }
        int nextLongPressMs = Prefs.getLongPressMs(ctx);
        if (nextLongPressMs != longPressMs) {
            longPressMs = nextLongPressMs;
            changed = true;
        }
        boolean nextShadow = Prefs.getKeyShadow(ctx);
        if (nextShadow != keyShadow) {
            keyShadow = nextShadow;
            changed = true;
        }
        boolean nextSpaceCursor = Prefs.isSpaceCursorEnabled(ctx);
        if (nextSpaceCursor != spaceCursor) {
            spaceCursor = nextSpaceCursor;
            changed = true;
        }
        boolean nextKanaHints = Prefs.getJapaneseKanaHints(ctx);
        if (nextKanaHints != kanaHints) {
            kanaHints = nextKanaHints;
            changed = true;
        }
        boolean nextBorders = Prefs.getKeyBorders(ctx);
        if (nextBorders != keyBorders) {
            keyBorders = nextBorders;
            changed = true;
        }
        boolean nextPopup = Prefs.getPopup(ctx);
        if (nextPopup != popupEnabled) {
            popupEnabled = nextPopup;
            changed = true;
        }
        boolean nextSound = Prefs.getSound(ctx);
        if (nextSound != soundEnabled) {
            soundEnabled = nextSound;
            changed = true;
        }
        boolean nextVibrate = Prefs.getVibrate(ctx);
        if (nextVibrate != vibrateEnabled) {
            vibrateEnabled = nextVibrate;
            changed = true;
        }
        int nextVibrateMs = Prefs.getVibrateMs(ctx);
        if (nextVibrateMs != vibrateMs) {
            vibrateMs = nextVibrateMs;
            changed = true;
        }
        int nextFlick = Prefs.getJapaneseFlickSensitivity(ctx);
        if (nextFlick != flickSensitivityDp) {
            flickSensitivityDp = nextFlick;
            changed = true;
        }
        String nextSpaceLabel = Prefs.getSpaceLabelMode(ctx);
        if (!prefSpaceLabelMode.equals(nextSpaceLabel)) {
            prefSpaceLabelMode =
                    nextSpaceLabel == null ? Prefs.SPACE_LABEL_LANGUAGE : nextSpaceLabel;
            changed = true;
        }
        boolean nextEmojiKey = Prefs.isEmojiKeyEnabled(ctx);
        if (nextEmojiKey != prefEmojiKey) {
            prefEmojiKey = nextEmojiKey;
            changed = true;
        }
        boolean nextLanguageKey = Prefs.isLanguageSwitchKeyEnabled(ctx);
        if (nextLanguageKey != prefLanguageKey) {
            prefLanguageKey = nextLanguageKey;
            changed = true;
        }
        boolean nextCommaKey = Prefs.isCommaKeyEnabled(ctx);
        if (nextCommaKey != prefCommaKey) {
            prefCommaKey = nextCommaKey;
            changed = true;
        }
        boolean nextPeriodKey = Prefs.isPeriodKeyEnabled(ctx);
        if (nextPeriodKey != prefPeriodKey) {
            prefPeriodKey = nextPeriodKey;
            changed = true;
        }
        boolean nextLongPress = Prefs.isLongPressSymbolsEnabled(ctx);
        if (nextLongPress != prefLongPressSymbols) {
            prefLongPressSymbols = nextLongPress;
            changed = true;
        }
        boolean nextEmojiOnSymbols = Prefs.isEmojiOnSymbolsEnabled(ctx);
        if (nextEmojiOnSymbols != prefEmojiOnSymbols) {
            prefEmojiOnSymbols = nextEmojiOnSymbols;
            changed = true;
        }
        return changed;
    }

    public void setKeyboard(
            Language language,
            int mode,
            boolean shift,
            boolean capsLock,
            boolean numberRow,
            boolean japaneseQwerty,
            boolean japaneseNumber,
            boolean japaneseAlphabet,
            boolean japaneseAlphabetKeypad) {
        long t0 = android.os.SystemClock.uptimeMillis();
        boolean prefsChanged = loadPrefs();
        boolean changed =
                rows.isEmpty()
                        || prefsChanged
                        || this.language != language
                        || this.mode != mode
                        || this.shift != shift
                        || this.capsLock != capsLock
                        || this.numberRow != numberRow
                        || this.japaneseQwerty != japaneseQwerty
                        || this.japaneseNumber != japaneseNumber
                        || this.japaneseAlphabet != japaneseAlphabet
                        || this.japaneseAlphabetKeypad != japaneseAlphabetKeypad;
        this.language = language;
        this.mode = mode;
        this.shift = shift;
        this.capsLock = capsLock;
        this.numberRow = numberRow;
        this.japaneseQwerty = japaneseQwerty;
        this.japaneseNumber = japaneseNumber;
        this.japaneseAlphabet = japaneseAlphabet;
        this.japaneseAlphabetKeypad = japaneseAlphabetKeypad;
        if (!changed) {
            long ms = android.os.SystemClock.uptimeMillis() - t0;
            if (ms >= 2)
                android.util.Log.d("MKPerf", "KeyboardView.setKeyboard nochange " + ms + "ms");
            return;
        }
        long tPrefs = android.os.SystemClock.uptimeMillis();
        String spaceLabel;
        if (Prefs.SPACE_LABEL_SPACE.equals(prefSpaceLabelMode)) {
            spaceLabel = getContext().getString(R.string.emoji_space);
        } else if (language.layout == Language.LAYOUT_JAPANESE) {
            spaceLabel = "\u5909\u63db";
        } else {
            spaceLabel = language.nativeName;
        }
        KeyboardLayout.Options options = new KeyboardLayout.Options();
        options.numberRow = numberRow;
        options.japaneseQwerty = japaneseQwerty;
        options.japaneseNumber = japaneseNumber;
        options.japaneseAlphabet = japaneseAlphabet;
        options.japaneseAlphabetKeypad = japaneseAlphabetKeypad;
        options.spaceLabel = spaceLabel;
        options.emojiKey = prefEmojiKey;
        options.languageKey = prefLanguageKey;
        options.commaKey = prefCommaKey;
        options.periodKey = prefPeriodKey;
        options.longPressSymbols = prefLongPressSymbols;
        options.emojiOnSymbols = prefEmojiOnSymbols;
        rows = KeyboardLayout.build(language, mode, shift, options);
        long tBuild = android.os.SystemClock.uptimeMillis();
        computeKeyRects(getWidth(), getHeight());
        long tEnd = android.os.SystemClock.uptimeMillis();
        android.util.Log.d(
                "MKPerf",
                "KeyboardView.setKeyboard changed total="
                        + (tEnd - t0)
                        + " prefs="
                        + (tPrefs - t0)
                        + " build="
                        + (tBuild - tPrefs)
                        + " rects="
                        + (tEnd - tBuild)
                        + " rows="
                        + rows.size());
        invalidate();
    }

    public boolean isShifted() {
        return shift;
    }

    public boolean isCapsLock() {
        return capsLock;
    }

    public int getMode() {
        return mode;
    }

    public Language getLanguage() {
        return language;
    }

    private boolean japanese12Key() {
        return language != null
                && language.layout == Language.LAYOUT_JAPANESE
                && !japaneseQwerty
                && !japaneseNumber
                && !japaneseAlphabet
                && !japaneseAlphabetKeypad
                && mode == KeyboardLayout.MODE_LETTERS;
    }

    private boolean dynamicDakutenKey(Key key) {
        return key != null && key.type == Key.TYPE_LANG && japanese12Key() && japaneseComposing;
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeKeyRects(w, h);
    }

    private void computeKeyRects(int width, int height) {
        keyRects.clear();
        baseCacheDirty = true;
        if (width <= 0 || height <= 0 || rows.isEmpty()) {
            return;
        }
        float sidePad = dp(2);
        float topPad = dp(3);
        float bottomPad = dp(3);
        float rowGap = dp(2);
        float keyGap = dp(4);
        float availableHeight = height - topPad - bottomPad - rowGap * Math.max(0, rows.size() - 1);
        float rowHeight = availableHeight / rows.size();
        float availableWidth = width - sidePad * 2;
        float y = topPad;
        for (KeyboardLayout.Row row : rows) {
            float totalWeight = row.leftPad + row.rightPad;
            for (Key key : row.keys) {
                totalWeight += key.weight;
            }
            if (totalWeight <= 0) {
                y += rowHeight + rowGap;
                continue;
            }
            float segment = availableWidth / totalWeight;
            float x = sidePad + row.leftPad * segment;
            for (Key key : row.keys) {
                float keyWidth = key.weight * segment;
                KeyRect keyRect = new KeyRect(key);
                keyRect.rect.set(
                        x + keyGap / 2f,
                        y + keyGap / 2f,
                        x + keyWidth - keyGap / 2f,
                        y + rowHeight - keyGap / 2f);
                keyRects.add(keyRect);
                x += keyWidth;
            }
            y += rowHeight + rowGap;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (theme == null) {
            return;
        }
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (baseCacheDirty
                || baseBitmap == null
                || baseBitmap.getWidth() != width
                || baseBitmap.getHeight() != height) {
            rebuildBaseBitmap(width, height);
        }
        if (baseBitmap != null) {
            canvas.drawBitmap(baseBitmap, 0f, 0f, null);
            if (pressedKey != null) {
                drawKey(canvas, pressedKey, true);
            }
        } else {
            // Bitmap allocation failed: still draw correctly, just uncached.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.keyboardBg);
            canvas.drawRect(0, 0, width, height, paint);
            for (KeyRect keyRect : keyRects) {
                drawKey(canvas, keyRect, keyRect == pressedKey);
            }
        }
        drawSwipeTrail(canvas);
    }

    private void rebuildBaseBitmap(int width, int height) {
        long t0 = android.os.SystemClock.uptimeMillis();
        perfBgNs = 0;
        perfContentNs = 0;
        baseCacheDirty = false;
        if (baseBitmap == null
                || baseBitmap.isRecycled()
                || baseBitmap.getWidth() != width
                || baseBitmap.getHeight() != height) {
            if (baseBitmap != null) {
                baseBitmap.recycle();
            }
            baseBitmap = null;
            baseCanvas = null;
            try {
                baseBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                baseCanvas = new Canvas(baseBitmap);
            } catch (Throwable t) {
                baseBitmap = null;
                baseCanvas = null;
            }
        }
        if (baseBitmap != null && theme != null) {
            // Reuse the same backing bitmap across layout/shift changes: a
            // fresh 600x335 ARGB bitmap can trigger a 300ms+ GC pause on API 19.
            baseBitmap.eraseColor(theme.keyboardBg);
            for (KeyRect keyRect : keyRects) {
                drawKey(baseCanvas, keyRect, false);
            }
        }
        long ms = android.os.SystemClock.uptimeMillis() - t0;
        if (ms >= 2)
            android.util.Log.d(
                    "MKPerf",
                    "rebuildBaseBitmap "
                            + ms
                            + "ms "
                            + width
                            + "x"
                            + height
                            + " bg="
                            + (perfBgNs / 1000000)
                            + " content="
                            + (perfContentNs / 1000000));
    }

    private void drawSwipeTrail(Canvas canvas) {
        if (!swipeMode || swipePath.size() < 2) return;
        int color = theme != null ? theme.accent : 0xFF4A90E2;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(6));
        paint.setColor((color & 0x00FFFFFF) | 0x99000000);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 1; i < swipePath.size(); i++) {
            float[] a = swipePath.get(i - 1);
            float[] b = swipePath.get(i);
            canvas.drawLine(a[0], a[1], b[0], b[1], paint);
        }
        float[] last = swipePath.get(swipePath.size() - 1);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((color & 0x00FFFFFF) | 0xCC000000);
        canvas.drawCircle(last[0], last[1], dp(6), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawKey(Canvas canvas, KeyRect keyRect, boolean pressed) {
        Key key = keyRect.key;
        RectF rect = keyRect.rect;
        boolean special =
                key.type != Key.TYPE_CHAR
                        && key.type != Key.TYPE_JP_PUNCT
                        && !dynamicDakutenKey(key);
        int background;
        int textColor;
        if (key.type == Key.TYPE_ENTER) {
            background = pressed ? Util.mix(theme.accent, 0xFF000000, 0.12f) : theme.accent;
            textColor = theme.accentText;
        } else if (key.type == Key.TYPE_SHIFT && (shift || capsLock)) {
            background =
                    pressed
                            ? Util.mix(theme.accent, theme.keyBg, 0.55f)
                            : Util.mix(theme.accent, theme.keyBg, 0.78f);
            textColor = theme.accent;
        } else if (special) {
            background = pressed ? theme.specialKeyPressedBg : theme.specialKeyBg;
            textColor = theme.specialKeyText;
        } else {
            background = pressed ? theme.keyPressedBg : theme.keyBg;
            textColor = theme.keyText;
        }

        boolean pill =
                key.type == Key.TYPE_ENTER
                        || (key.type == Key.TYPE_LAYOUT_TOGGLE
                                && language != null
                                && language.layout == Language.LAYOUT_JAPANESE);
        float radius = pill ? rect.height() / 2f : dp(keyRadius);
        paint.setStyle(Paint.Style.FILL);
        if (keyShadow) {
            paint.setColor(theme.shadow);
            tempRect.set(rect);
            tempRect.offset(0, dp(1.5f));
            canvas.drawRoundRect(tempRect, radius, radius, paint);
        }
        long tBg0 = System.nanoTime();
        paint.setColor(background);
        canvas.drawRoundRect(rect, radius, radius, paint);

        if (keyBorders) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(theme.keyBorder);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        long tContent0 = System.nanoTime();
        drawKeyContent(canvas, key, rect, textColor, special);
        if (baseCanvas != null && canvas == baseCanvas) {
            perfBgNs += tContent0 - tBg0;
            perfContentNs += System.nanoTime() - tContent0;
        }
    }

    private void drawKeyContent(
            Canvas canvas, Key key, RectF rect, int textColor, boolean special) {
        float cx = rect.centerX();
        float cy = rect.centerY();
        float iconSize = Math.max(dp(22), Math.min(dp(30), rect.height() * 0.38f));
        if (key.type == Key.TYPE_UNDO) {
            int color = hasUndo ? Util.withAlpha(textColor, 225) : Util.withAlpha(textColor, 70);
            IconDrawer.draw(canvas, Key.TYPE_UNDO, cx, cy, iconSize, paint, color, false);
            return;
        }
        if (key.type == Key.TYPE_SHIFT) {
            IconDrawer.draw(canvas, Key.TYPE_SHIFT, cx, cy, iconSize, paint, textColor, shift);
            if (capsLock) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(textColor);
                canvas.drawCircle(cx, rect.bottom - dp(7), dp(2), paint);
            }
            return;
        }
        if (key.type == Key.TYPE_BACKSPACE) {
            IconDrawer.draw(canvas, Key.TYPE_BACKSPACE, cx, cy, iconSize, paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_ENTER) {
            if (enterLabel.length() > 0 && rect.width() > dp(54)) {
                drawCenteredText(canvas, enterLabel, cx, cy, dp(13), textColor);
            } else {
                IconDrawer.draw(canvas, Key.TYPE_ENTER, cx, cy, iconSize, paint, textColor, false);
            }
            return;
        }
        if (dynamicDakutenKey(key)) {
            drawDakutenContent(canvas, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_LANG) {
            IconDrawer.draw(canvas, Key.TYPE_LANG, cx, cy, iconSize, paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_EMOJI) {
            if (japanese12Key()) {
                drawJapaneseSymbolsContent(canvas, rect, textColor);
            } else {
                IconDrawer.draw(canvas, Key.TYPE_EMOJI, cx, cy, iconSize, paint, textColor, false);
            }
            return;
        }
        if (key.type == Key.TYPE_CLIPBOARD) {
            IconDrawer.draw(canvas, Key.TYPE_CLIPBOARD, cx, cy, iconSize, paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_SETTINGS) {
            IconDrawer.draw(canvas, Key.TYPE_SETTINGS, cx, cy, iconSize, paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_SPACE) {
            if (language != null && language.layout == Language.LAYOUT_JAPANESE) {
                if (japaneseComposing) {
                    float size = Math.max(dp(13), Math.min(dp(22), rect.height() * 0.25f));
                    drawCenteredText(
                            canvas, "\u5909\u63db", cx, cy, size, Util.withAlpha(textColor, 235));
                } else if (japanese12Key() || japaneseNumber) {
                    drawSpaceIcon(canvas, rect, textColor);
                } else {
                    float size = Math.max(dp(12), Math.min(dp(20), rect.height() * 0.22f));
                    drawCenteredText(
                            canvas,
                            "\u65e5\u672c\u8a9e",
                            cx,
                            cy,
                            size,
                            Util.withAlpha(textColor, 230));
                }
            } else {
                drawCenteredText(
                        canvas, key.displayLabel(), cx, cy, dp(12), Util.withAlpha(textColor, 190));
            }
            return;
        }
        if (key.type == Key.TYPE_CURSOR_LEFT) {
            drawCursorArrow(canvas, cx, cy, true, textColor);
            return;
        }
        if (key.type == Key.TYPE_CURSOR_RIGHT) {
            drawCursorArrow(canvas, cx, cy, false, textColor);
            return;
        }
        if (key.type == Key.TYPE_DAKUTEN) {
            drawDakutenContent(canvas, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_JP_PUNCT) {
            drawJapanesePunctContent(canvas, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_SYMBOLS && japanese12Key()) {
            drawJapaneseSymbolsContent(canvas, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_LAYOUT_TOGGLE
                && language != null
                && language.layout == Language.LAYOUT_JAPANESE) {
            drawJapaneseLayoutToggleContent(canvas, rect, textColor);
            return;
        }
        if (isJapaneseNumberHintKey(key)) {
            drawJapaneseNumberKeyContent(canvas, key, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_CHAR
                && key.flick
                && key.longPress != null
                && key.longPress.length >= 5
                && (key.subLabel == null || key.subLabel.length() == 0)) {
            if (kanaHints) {
                drawFlickKanaContent(canvas, key, rect, textColor);
            } else {
                float size = Math.max(rect.height() * 0.42f, dp(keyTextSize));
                size = Math.min(size, dp(40));
                drawCenteredText(canvas, key.longPress[0], cx, cy, size, textColor);
            }
            return;
        }
        if (key.type == Key.TYPE_CHAR
                && key.label != null
                && key.label.length() > 1
                && key.subLabel != null
                && key.subLabel.length() > 0) {
            float big = Math.max(dp(16), rect.height() * 0.40f);
            drawCenteredText(
                    canvas,
                    key.displayLabel(),
                    cx,
                    rect.top + rect.height() * 0.38f,
                    big,
                    Util.withAlpha(textColor, 240));
            float smallSize = Math.max(dp(7), rect.height() * 0.165f);
            drawCenteredText(
                    canvas,
                    key.subLabel,
                    cx,
                    rect.top + rect.height() * 0.73f,
                    smallSize,
                    Util.withAlpha(textColor, 155));
            drawLongPressHint(canvas, key, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_CHAR
                || key.type == Key.TYPE_COMMA
                || key.type == Key.TYPE_PERIOD) {
            String label = key.displayLabel();
            float size;
            if (label.length() > 1) {
                size = Math.max(dp(11), Math.min(dp(20), rect.height() * 0.28f));
            } else {
                size = Math.max(rect.height() * 0.24f, Math.min(dp(30), dp(keyTextSize)));
            }
            drawCenteredText(canvas, label, cx, cy, size, textColor);
            drawLongPressHint(canvas, key, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_SMALL_KANA) {
            drawCenteredText(
                    canvas,
                    key.displayLabel(),
                    cx,
                    cy,
                    Math.max(dp(12), rect.height() * 0.25f),
                    textColor);
            drawLongPressHint(canvas, key, rect, textColor);
            return;
        }
        float defaultSize = Math.max(dp(11), Math.min(dp(22), rect.height() * 0.25f));
        drawCenteredText(canvas, key.displayLabel(), cx, cy, defaultSize, textColor);
    }

    /** Draws small hints (top-right/top-left/bottom) like Gboard-style labels. */
    private void drawLongPressHint(Canvas canvas, Key key, RectF rect, int textColor) {
        if (key == null) {
            return;
        }
        if (language != null && language.layout == Language.LAYOUT_JAPANESE && key.flick) {
            return;
        }
        boolean alphabetGroup =
                key.type == Key.TYPE_CHAR && key.label != null && key.label.length() > 1;
        String right = key.hintRight;
        if (right == null
                && !alphabetGroup
                && key.subLabel != null
                && key.subLabel.length() > 0
                && (key.hintLeft != null || key.hintBottom != null)) {
            right = key.subLabel;
        }
        if (right != null) {
            int space = right.indexOf(' ');
            if (space > 0) right = right.substring(0, space);
        }
        if ((right == null || right.length() == 0)
                && !(language != null && language.layout == Language.LAYOUT_JAPANESE)
                && key.longPress != null
                && key.longPress.length > 0) {
            right = key.longPress[0];
            if (right != null && right.length() > 0) {
                int cp = right.codePointAt(0);
                right = new String(Character.toChars(cp));
            }
        }
        String left = alphabetGroup ? null : key.hintLeft;
        String bottom = alphabetGroup ? null : key.hintBottom;

        float size = Math.max(dp(7), Math.min(dp(10), rect.height() * 0.17f));
        float margin = dp(4);
        if (rect.width() < dp(24)) margin = dp(2);
        textPaint.setTypeface(defaultTypeface);
        textPaint.setTextSize(size);
        textPaint.setColor(Util.withAlpha(textColor, 145));
        textPaint.getFontMetrics(fontMetrics);
        Paint.FontMetrics fm = fontMetrics;
        float topBaseline = rect.top + dp(2) - fm.ascent;

        if (right != null
                && right.length() > 0
                && !right.equals(key.label)
                && !right.equals(key.output)) {
            textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setTypeface(
                    com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                            getContext(), defaultTypeface, right));
            canvas.drawText(right, rect.right - margin, topBaseline, textPaint);
        }
        if (left != null
                && left.length() > 0
                && !left.equals(key.label)
                && !left.equals(key.output)
                && !left.equals(right)) {
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setTypeface(
                    com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                            getContext(), defaultTypeface, left));
            canvas.drawText(left, rect.left + margin, topBaseline, textPaint);
        }
        if (bottom != null
                && bottom.length() > 0
                && !bottom.equals(key.label)
                && !bottom.equals(key.output)
                && !bottom.equals(right)
                && !bottom.equals(left)) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            float bottomBaseline = rect.bottom - dp(2) - fm.descent;
            // Keep bottom hint out of the main label area on small keys.
            if (bottomBaseline > rect.centerY() + dp(8)) {
                textPaint.setTypeface(
                        com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                                getContext(), defaultTypeface, bottom));
                canvas.drawText(bottom, rect.centerX(), bottomBaseline, textPaint);
            }
        }
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawSpaceIcon(Canvas canvas, RectF rect, int textColor) {
        float cx = rect.centerX();
        float cy = rect.centerY() + dp(1);
        float half = Math.min(dp(11), rect.width() * 0.22f);
        float tick = Math.min(dp(5.5f), rect.height() * 0.10f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1.5f), dp(1.9f)));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Util.withAlpha(textColor, 200));
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(cx - half, cy - tick);
        path.lineTo(cx - half, cy);
        path.lineTo(cx + half, cy);
        path.lineTo(cx + half, cy - tick);
        canvas.drawPath(path, paint);
    }

    private void drawCursorArrow(Canvas canvas, float cx, float cy, boolean left, int color) {
        float s = dp(7);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Util.withAlpha(color, 220));
        android.graphics.Path path = new android.graphics.Path();
        if (left) {
            path.moveTo(cx - s, cy);
            path.lineTo(cx + s * 0.75f, cy - s);
            path.lineTo(cx + s * 0.75f, cy + s);
        } else {
            path.moveTo(cx + s, cy);
            path.lineTo(cx - s * 0.75f, cy - s);
            path.lineTo(cx - s * 0.75f, cy + s);
        }
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawDakutenContent(Canvas canvas, RectF rect, int textColor) {
        float w = rect.width();
        float h = rect.height();
        float cx = rect.centerX();
        float box = Math.min(h * 0.27f, w * 0.24f);
        float boxCy = rect.top + h * 0.42f;
        float offset = w * 0.155f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1), h * 0.018f));
        paint.setColor(Util.withAlpha(textColor, 85));
        RectF leftBox =
                new RectF(
                        cx - offset - box / 2f,
                        boxCy - box / 2f,
                        cx - offset + box / 2f,
                        boxCy + box / 2f);
        RectF rightBox =
                new RectF(
                        cx + offset - box / 2f,
                        boxCy - box / 2f,
                        cx + offset + box / 2f,
                        boxCy + box / 2f);
        canvas.drawRoundRect(leftBox, dp(2), dp(2), paint);
        canvas.drawRoundRect(rightBox, dp(2), dp(2), paint);

        // Draw the dakuten strokes and handakuten ring by hand so they stay crisp.
        int markColor = Util.withAlpha(textColor, 245);
        paint.setColor(markColor);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(dp(1.8f), box * 0.13f));
        float len = box * 0.55f;
        float slant = len * 0.42f;
        float topY = leftBox.top - box * 0.06f;
        float bottomY = topY + len;
        float x1 = leftBox.right - box * 0.02f;
        float x2 = x1 + box * 0.30f;
        canvas.drawLine(x1 - slant / 2f, bottomY, x1 + slant / 2f, topY, paint);
        canvas.drawLine(x2 - slant / 2f, bottomY, x2 + slant / 2f, topY, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1.6f), box * 0.12f));
        canvas.drawCircle(
                rightBox.right - box * 0.05f, rightBox.top - box * 0.14f, box * 0.24f, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);

        float labelSize = Math.max(dp(9), h * 0.185f);
        drawCenteredText(
                canvas,
                "\u5927\u21c4\u5c0f",
                cx,
                rect.top + h * 0.78f,
                labelSize,
                Util.withAlpha(textColor, 200));
    }

    private void drawJapanesePunctContent(Canvas canvas, RectF rect, int textColor) {
        float w = rect.width();
        float h = rect.height();
        float cx = rect.centerX();
        int primary = Util.withAlpha(textColor, 235);
        int boxColor = Util.withAlpha(textColor, 85);
        float bigSize = Math.max(dp(14), h * 0.40f);
        drawCenteredText(canvas, "?", cx + w * 0.01f, rect.top + h * 0.25f, bigSize, primary);
        float midY = rect.top + h * 0.56f;
        float box = Math.min(h * 0.20f, w * 0.19f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1), h * 0.016f));
        paint.setColor(boxColor);
        RectF b1 =
                new RectF(cx - w * 0.26f, midY - box / 2f, cx - w * 0.26f + box, midY + box / 2f);
        RectF b2 =
                new RectF(cx - w * 0.02f, midY - box / 2f, cx - w * 0.02f + box, midY + box / 2f);
        canvas.drawRoundRect(b1, dp(1.5f), dp(1.5f), paint);
        canvas.drawRoundRect(b2, dp(1.5f), dp(1.5f), paint);
        float smallSize = Math.max(dp(11), h * 0.29f);
        drawCenteredText(
                canvas,
                "\u3001",
                b1.left + box * 0.18f,
                b1.bottom - box * 0.05f,
                smallSize,
                primary);
        drawCenteredText(
                canvas,
                "\u3002",
                b2.left + box * 0.18f,
                b2.bottom - box * 0.05f,
                smallSize,
                primary);
        drawCenteredText(canvas, "!", cx + w * 0.28f, midY, bigSize * 0.95f, primary);
        float dotsSize = Math.max(dp(10), h * 0.22f);
        drawCenteredText(canvas, "\u2026", cx + w * 0.01f, rect.top + h * 0.82f, dotsSize, primary);
    }

    private void drawJapaneseSymbolsContent(Canvas canvas, RectF rect, int textColor) {
        float w = rect.width();
        float h = rect.height();
        float cy = rect.centerY();
        float r = Math.min(h * 0.16f, w * 0.15f);
        float scx = rect.centerX() - w * 0.17f;
        int color = Util.withAlpha(textColor, 225);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(dp(1.5f), h * 0.026f));
        paint.setColor(color);
        canvas.drawCircle(scx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawCircle(scx - r * 0.36f, cy - r * 0.22f, r * 0.14f, paint);
        canvas.drawCircle(scx + r * 0.36f, cy - r * 0.22f, r * 0.14f, paint);
        paint.setStyle(Paint.Style.STROKE);
        RectF mouth = new RectF(scx - r * 0.48f, cy - r * 0.12f, scx + r * 0.48f, cy + r * 0.62f);
        canvas.drawArc(mouth, 20f, 140f, false, paint);
        drawCenteredText(canvas, "\u8a18", rect.centerX() + w * 0.17f, cy, h * 0.36f, color);
    }

    private void drawJapaneseLayoutToggleContent(Canvas canvas, RectF rect, int textColor) {
        float h = rect.height();
        float activeSize = Math.min(h * 0.44f, dp(33));
        float inactiveSize = activeSize * 0.76f;
        // Highlight the active input mode: あ = hiragana/kana, a = Latin
        // alphabet mode, 1 = number pad. The QWERTY romaji layout is still
        // hiragana input, so it highlights あ until the user toggles to a.
        int active = japaneseNumber ? 2 : (japaneseAlphabet ? 1 : 0);
        String[] labels = {"\u3042", "a", "1"};
        float gap = Math.max(dp(1), rect.width() * 0.025f);
        float[] widths = new float[labels.length];
        float total = gap * (labels.length - 1);
        textPaint.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < labels.length; i++) {
            textPaint.setTextSize(i == active ? activeSize : inactiveSize);
            widths[i] = textPaint.measureText(labels[i]);
            total += widths[i];
        }
        float x = rect.centerX() - total / 2f;
        int primaryA = theme != null && theme.dark ? 0xFFECEDEE : textColor;
        int activeColor = theme != null ? theme.accent : primaryA;
        for (int i = 0; i < labels.length; i++) {
            float size = i == active ? activeSize : inactiveSize;
            textPaint.setTypeface(
                    android.graphics.Typeface.create(
                            "sans-serif",
                            i == active
                                    ? android.graphics.Typeface.BOLD
                                    : android.graphics.Typeface.NORMAL));
            textPaint.setTextSize(size);
            textPaint.setColor(
                    i == active ? Util.withAlpha(activeColor, 255) : Util.withAlpha(primaryA, 105));
            textPaint.getFontMetrics(fontMetrics);
            Paint.FontMetrics fm = fontMetrics;
            float baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(labels[i], x, baseline, textPaint);
            x += widths[i] + gap;
        }
        textPaint.setTypeface(defaultTypeface);
    }

    private boolean isJapaneseNumberHintKey(Key key) {
        return key != null
                && key.type == Key.TYPE_CHAR
                && key.flick
                && language != null
                && language.layout == Language.LAYOUT_JAPANESE
                && key.label != null
                && key.label.length() == 1
                && Character.isDigit(key.label.charAt(0))
                && key.subLabel != null
                && key.subLabel.length() > 0;
    }

    /** Draws the Japanese number pad's kana-style digit + visible symbol hints. */
    private void drawJapaneseNumberKeyContent(
            Canvas canvas, Key key, RectF rect, int textColor) {
        float cx = rect.centerX();
        float digitSize = Math.max(dp(16), rect.height() * 0.40f);
        drawCenteredText(
                canvas,
                key.displayLabel(),
                cx,
                rect.top + rect.height() * 0.38f,
                digitSize,
                textColor);
        float hintSize = Math.max(dp(7), rect.height() * 0.165f);
        drawCenteredText(
                canvas,
                key.subLabel,
                cx,
                rect.top + rect.height() * 0.73f,
                hintSize,
                Util.withAlpha(textColor, 155));
    }

    private void drawFlickKanaContent(Canvas canvas, Key key, RectF rect, int textColor) {
        String[] kana = key.longPress;
        float cx = rect.centerX();
        float cy = rect.centerY();
        float baseSize = Math.max(rect.height() * 0.30f, dp(Math.max(14, keyTextSize - 2)));
        drawCenteredText(canvas, kana[0], cx, cy, baseSize, textColor);

        int count = Math.min(4, kana.length - 1);
        if (count <= 0) {
            return;
        }
        float hintSize = dp(Math.max(8, keyTextSize - 14));
        textPaint.setTextSize(hintSize);
        textPaint.setColor(Util.withAlpha(textColor, 150));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(defaultTypeface);
        Paint.FontMetrics m = textPaint.getFontMetrics();

        // Order: 1=left, 2=up, 3=right, 4=down (matches flick directions)
        float padX = Math.max(dp(6), rect.width() * 0.16f);
        float padY = Math.max(dp(6), rect.height() * 0.18f);
        for (int i = 0; i < count; i++) {
            String s = kana[i + 1];
            if (s == null || s.length() == 0) continue;
            float x = cx;
            float y = cy;
            if (i == 0) { // left
                x = rect.left + padX;
                y = cy;
            } else if (i == 1) { // up
                x = cx;
                y = rect.top + padY;
            } else if (i == 2) { // right
                x = rect.right - padX;
                y = cy;
            } else { // down
                x = cx;
                y = rect.bottom - padY;
            }
            float baseline = y - (m.ascent + m.descent) / 2f;
            textPaint.setTypeface(
                    com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                            getContext(), defaultTypeface, s));
            canvas.drawText(s, x, baseline, textPaint);
        }
    }

    private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();

    private void ensureSymbolTypeface() {
        if (symbolTypefaceTried) return;
        symbolTypefaceTried = true;
        String[] paths = {
            "/system/fonts/NotoSansSymbols-Regular-Subsetted2.ttf",
            "/system/fonts/NotoSansSymbols-Regular-Subsetted.ttf",
            "/system/fonts/NotoSansSymbols-Regular.ttf",
            "/system/fonts/SamsungSymbol.ttf",
            "/system/fonts/DroidSansFallback.ttf",
            "/system/fonts/AndroidEmoji.ttf"
        };
        for (int i = 0; i < paths.length; i++) {
            try {
                java.io.File f = new java.io.File(paths[i]);
                if (f.exists()) {
                    symbolTypeface = android.graphics.Typeface.createFromFile(f);
                    if (symbolTypeface != null) return;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean needsSymbolFont(String text) {
        if (text == null || text.length() == 0) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            // common symbols that often miss on API19 device fonts
            if (c >= 0x2000 && c <= 0x2BFF) return true; // punctuation/symbols/arrows/math
            if (c >= 0x20A0 && c <= 0x20CF) return true; // currency
            if (c >= 0x2100 && c <= 0x27FF) return true; // letterlike, arrows, math, dingbats
            if (c >= 0x2900 && c <= 0x297F) return true; // supplemental arrows
            if (c >= 0x3000 && c <= 0x303F) return true; // CJK symbols/punct
            if (c >= 0xFE00 && c <= 0xFE0F) return true; // variation selectors
            if (c >= 0xFF00 && c <= 0xFF65) return true; // fullwidth
            if (c == 0x2026 || c == 0x221E || c == 0x2260 || c == 0x2248 || c == 0x00B7)
                return true;
        }
        return false;
    }

    private void drawCenteredText(
            Canvas canvas, String text, float cx, float cy, float size, int color) {
        if (text == null || text.length() == 0) {
            return;
        }
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        textPaint.setTextAlign(Paint.Align.CENTER);
        if (bopomofoTypeface != null && needsBopomofoFont(text)) {
            textPaint.setTypeface(bopomofoTypeface);
        } else {
            textPaint.setTypeface(
                    com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                            getContext(), defaultTypeface, text));
        }
        textPaint.getFontMetrics(fontMetrics);
        float baseline = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(text, cx, baseline, textPaint);
    }

    public static class KeyInfo {
        public final String label;
        public final float cx, cy, w, h; // px

        public KeyInfo(String label, float cx, float cy, float w, float h) {
            this.label = label;
            this.cx = cx;
            this.cy = cy;
            this.w = w;
            this.h = h;
        }
    }

    public java.util.List<KeyInfo> getLetterKeyInfos() {
        java.util.ArrayList<KeyInfo> out = new java.util.ArrayList<KeyInfo>();
        for (KeyRect kr : keyRects) {
            if (kr == null || kr.key == null || kr.key.type != Key.TYPE_CHAR) continue;
            String label = kr.key.displayLabel();
            if (label == null || label.length() != 1 || !Character.isLetter(label.charAt(0)))
                continue;
            RectF r = kr.rect;
            out.add(
                    new KeyInfo(
                            label.toLowerCase(java.util.Locale.ROOT),
                            r.centerX(),
                            r.centerY(),
                            r.width(),
                            r.height()));
        }
        return out;
    }

    private boolean needsBopomofoFont(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0x3100 && c <= 0x312F)
                    || (c >= 0x02C7 && c <= 0x02CB)
                    || c == 0x02CA
                    || c == 0x02D9) return true;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                activePointerId = event.getPointerId(0);
                handleDown(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                {
                    // Fast typing: new finger down commits previous key and becomes active.
                    int idx = event.getActionIndex();
                    activePointerId = event.getPointerId(idx);
                    handleDown(event.getX(idx), event.getY(idx));
                    return true;
                }
            case MotionEvent.ACTION_MOVE:
                {
                    int idx = event.findPointerIndex(activePointerId);
                    if (idx < 0) return true;
                    // Include batched historical samples so quick swipes keep their
                    // corners instead of collapsing into a few coarse segments.
                    int historySize = event.getHistorySize();
                    for (int h = 0; h < historySize; h++) {
                        handleMove(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h));
                    }
                    handleMove(event.getX(idx), event.getY(idx));
                    return true;
                }
            case MotionEvent.ACTION_UP:
                if (event.getPointerId(0) == activePointerId) {
                    int historySize = event.getHistorySize();
                    for (int h = 0; h < historySize; h++) {
                        handleMove(event.getHistoricalX(0, h), event.getHistoricalY(0, h));
                    }
                    handleUp(event.getX(0), event.getY(0));
                    activePointerId = -1;
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                {
                    int idx = event.getActionIndex();
                    if (event.getPointerId(idx) == activePointerId) {
                        handleUp(event.getX(idx), event.getY(idx));
                        activePointerId = -1;
                    }
                    return true;
                }
            case MotionEvent.ACTION_CANCEL:
                cancelPress(true);
                activePointerId = -1;
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void handleDown(float x, float y) {
        // If a previous key is still pending (fast typing), commit it instead of dropping it.
        // This also covers a pending flick or accent selection.
        if (pressedKey != null) {
            handleUp(downX, downY);
        }
        cancelPress(false);
        downX = x;
        downY = y;
        swipeMode = false;
        swipePath.clear();
        swipeLastKeyIndex = -1;
        pressedKey = findKey(downX, downY);
        if (pressedKey == null) {
            return;
        }
        if (isSwipeEligible(pressedKey)) {
            swipePath.add(new float[] {downX, downY});
            swipeLastKeyIndex = keyIndexFor(pressedKey);
        }
        longPressTriggered = false;
        alternativeMode = false;
        repeating = false;
        cursorDrag = false;
        cursorX = downX;
        flickActive = false;
        flickDirection = 0;
        flickIndex = -1;
        feedback();
        Key key = pressedKey.key;
        boolean showPopup =
                popupEnabled
                        && (key.type == Key.TYPE_CHAR
                                || key.type == Key.TYPE_COMMA
                                || key.type == Key.TYPE_PERIOD)
                        && key.displayLabel().length() > 0;
        if (showPopup) {
            showPreview();
        }
        if ((key.longPress != null && key.longPress.length > 0)
                || key.type == Key.TYPE_BACKSPACE
                || key.type == Key.TYPE_SPACE
                || key.type == Key.TYPE_LANG) {
            handler.postDelayed(longPressRunnable, longPressMs);
        }
        invalidate();
    }

    private void handleMove(float x, float y) {
        if (pressedKey == null) {
            return;
        }
        float dx = x - downX;
        float dy = y - downY;
        float moveDist = dx * dx + dy * dy;
        if (alternativeMode && overlay != null) {
            getLocationOnScreen(location);
            overlay.getLocationOnScreen(overlayLocation);
            float overlayX = x + location[0] - overlayLocation[0];
            float overlayY = y + location[1] - overlayLocation[1];
            int alternative = overlay.alternativeIndexForDrag(overlayX, overlayY, dx, dy);
            if (alternative >= 0) {
                overlay.selectAlternative(alternative);
            }
            return;
        }
        // Once the finger starts moving over a swipe-eligible key, cancel the
        // pending long-press timer. Slow swipes used to sit long enough to
        // trigger the accent/symbol popup and never started gesture typing.
        if (isSwipeEligible(pressedKey) && moveDist > dp(6) * dp(6)) {
            handler.removeCallbacks(longPressRunnable);
        }
        if (pressedKey.key.flick
                && pressedKey.key.longPress != null
                && pressedKey.key.longPress.length >= 5
                && !alternativeMode
                && !cursorDrag) {
            float flickThreshold = dp(flickSensitivityDp);
            int direction = 0;
            if (dx * dx + dy * dy > flickThreshold * flickThreshold) {
                if (Math.abs(dx) > Math.abs(dy)) {
                    direction = dx < 0 ? 1 : 3; // left = index 1, right = index 3
                } else {
                    direction = dy < 0 ? 2 : 4; // up = index 2, down = index 4
                }
            }
            if (direction == 0) {
                if (flickActive) {
                    flickActive = false;
                    flickIndex = -1;
                    flickDirection = 0;
                    longPressTriggered = false;
                    if (popupEnabled && overlay != null) {
                        overlay.showPreview(
                                absoluteRect(pressedKey.rect), pressedKey.key.longPress[0]);
                    } else {
                        hideOverlay();
                    }
                }
                return;
            }
            int index = direction;
            if (index >= pressedKey.key.longPress.length) {
                index = pressedKey.key.longPress.length - 1;
            }
            if (!flickActive || direction != flickDirection) {
                flickActive = true;
                flickDirection = direction;
                flickIndex = index;
                longPressTriggered = true;
                handler.removeCallbacks(longPressRunnable);
                if (overlay != null) {
                    overlay.showPreview(
                            absoluteRect(pressedKey.rect), pressedKey.key.longPress[flickIndex]);
                }
            }
            return;
        }
        if (spaceCursor && pressedKey.key.type == Key.TYPE_SPACE && !alternativeMode) {
            if (!cursorDrag && Math.abs(dx) > dp(14) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                cursorDrag = true;
                cursorX = x;
                longPressTriggered = true;
                handler.removeCallbacks(longPressRunnable);
                hideOverlay();
            }
            if (cursorDrag) {
                float step = dp(18);
                float delta = x - cursorX;
                while (delta >= step) {
                    if (listener != null) {
                        listener.onCursorMove(1);
                    }
                    cursorX += step;
                    delta = x - cursorX;
                }
                while (delta <= -step) {
                    if (listener != null) {
                        listener.onCursorMove(-1);
                    }
                    cursorX -= step;
                    delta = x - cursorX;
                }
                return;
            }
        }
        // Swipe typing: collect path when sliding across letter keys.
        if (!alternativeMode && !cursorDrag && !flickActive && isSwipeEligible(pressedKey)) {
            KeyRect current = findKey(x, y);
            if (swipeMode) {
                swipePath.add(new float[] {x, y});
                if (isSwipeEligible(current)) {
                    int idx = keyIndexFor(current);
                    if (idx != swipeLastKeyIndex) swipeLastKeyIndex = idx;
                }
                invalidate();
                return;
            }
            // Activate gesture typing as soon as the drag is unambiguous.
            // Do not require the current sample to land on another letter key:
            // fast swipes can jump over gaps/special keys, and slow swipes can
            // move a fair distance before crossing a key boundary. Otherwise the
            // large-move cancel below would swallow the whole gesture.
            boolean crossedKey = current != null && current != pressedKey;
            boolean farEnough =
                    moveDist > dp(20) * dp(20) && (crossedKey || moveDist > dp(30) * dp(30));
            if (farEnough) {
                swipeMode = true;
                handler.removeCallbacks(longPressRunnable);
                longPressTriggered = true; // prevent normal key commit
                hideOverlay();
                swipePath.add(new float[] {x, y});
                swipeLastKeyIndex = isSwipeEligible(current) ? keyIndexFor(current) : -1;
                invalidate();
                return;
            }
        }
        if (moveDist > dp(34) * dp(34)
                && !pressedKey.rect.contains(x, y)
                && !isSwipeEligible(pressedKey)) {
            cancelPress();
        }
    }

    private void handleUp(float x, float y) {
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(repeatRunnable);
        repeating = false;
        if (pressedKey == null) {
            hideOverlay();
            return;
        }
        if (flickActive) {
            int index = flickIndex;
            String[] values = pressedKey.key.longPress;
            if (index >= 0 && values != null && index < values.length && listener != null) {
                listener.onAlternatives(values[index]);
            }
            flickActive = false;
            flickIndex = -1;
            flickDirection = 0;
            hideOverlay();
            pressedKey = null;
            invalidate();
            return;
        }
        if (cursorDrag) {
            cursorDrag = false;
            hideOverlay();
            pressedKey = null;
            invalidate();
            return;
        }
        if (alternativeMode && overlay != null) {
            String selected = overlay.getSelectedAlternativeValue();
            if (selected != null && listener != null) {
                listener.onAlternatives(selected);
            }
            alternativeMode = false;
            hideOverlay();
            pressedKey = null;
            invalidate();
            return;
        }
        if (swipeMode) {
            // Include the release point: fast flicks may have their last
            // ACTION_MOVE sample well before the final key.
            if (swipePath.size() == 1) {
                swipePath.add(new float[] {(downX + x) * 0.5f, (downY + y) * 0.5f});
            }
            swipePath.add(new float[] {x, y});
        }
        if (swipeMode && swipePath.size() >= 3) {
            java.util.ArrayList<float[]> path = new java.util.ArrayList<float[]>(swipePath);
            swipeMode = false;
            swipePath.clear();
            hideOverlay();
            pressedKey = null;
            invalidate();
            if (listener != null) {
                listener.onSwipe(path);
            }
            return;
        }
        // Small slides are allowed; handleMove() already cancels the large ones.
        if (!longPressTriggered) {
            performKey(pressedKey.key);
        }
        hideOverlay();
        pressedKey = null;
        swipeMode = false;
        swipePath.clear();
        invalidate();
    }

    private void handleLongPress() {
        if (pressedKey == null || flickActive) {
            return;
        }
        Key key = pressedKey.key;
        if (dynamicDakutenKey(key)) {
            longPressTriggered = true;
            feedback();
            if (listener != null) {
                listener.onSmallKana();
            }
            return;
        }
        if (key.type == Key.TYPE_DAKUTEN) {
            longPressTriggered = true;
            feedback();
            if (listener != null) {
                listener.onSmallKana();
            }
            return;
        }
        if (key.longPress != null && key.longPress.length > 0 && overlay != null) {
            alternativeMode = true;
            longPressTriggered = true;
            feedback();
            showAlternatives();
            return;
        }
        if (key.type == Key.TYPE_BACKSPACE) {
            longPressTriggered = true;
            repeating = true;
            if (listener != null) {
                listener.onBackspace();
            }
            handler.postDelayed(repeatRunnable, 55);
            return;
        }
        if (key.type == Key.TYPE_SPACE || key.type == Key.TYPE_LANG) {
            longPressTriggered = true;
            if (listener != null) {
                listener.onLanguageLongPress();
            }
        }
    }

    private void performKey(Key key) {
        if (listener == null) {
            return;
        }
        switch (key.type) {
            case Key.TYPE_CHAR:
                listener.onText(key.output != null ? key.output : key.displayLabel());
                break;
            case Key.TYPE_COMMA:
            case Key.TYPE_PERIOD:
                listener.onText(key.output != null ? key.output : key.displayLabel());
                break;
            case Key.TYPE_SHIFT:
                listener.onShift();
                break;
            case Key.TYPE_BACKSPACE:
                listener.onBackspace();
                break;
            case Key.TYPE_ENTER:
                listener.onEnter();
                break;
            case Key.TYPE_SPACE:
                listener.onSpace();
                break;
            case Key.TYPE_SYMBOLS:
                listener.onMode(KeyboardLayout.MODE_SYMBOLS);
                break;
            case Key.TYPE_MORE_SYMBOLS:
                listener.onMode(KeyboardLayout.MODE_SYMBOLS2);
                break;
            case Key.TYPE_ABC:
                listener.onMode(KeyboardLayout.MODE_LETTERS);
                break;
            case Key.TYPE_LANG:
                if (dynamicDakutenKey(key)) {
                    listener.onDakuten();
                } else {
                    listener.onLanguage();
                }
                break;
            case Key.TYPE_UNDO:
                listener.onUndo();
                break;
            case Key.TYPE_EMOJI:
                listener.onEmoji();
                break;
            case Key.TYPE_SETTINGS:
                listener.onSettings();
                break;
            case Key.TYPE_HIDE:
                listener.onHide();
                break;
            case Key.TYPE_CLIPBOARD:
                listener.onClipboard();
                break;
            case Key.TYPE_LAYOUT_TOGGLE:
                listener.onLayoutToggle();
                break;
            case Key.TYPE_DAKUTEN:
                listener.onDakuten();
                break;
            case Key.TYPE_SMALL_KANA:
                listener.onSmallKana();
                break;
            case Key.TYPE_CURSOR_LEFT:
                listener.onCursorMove(-1);
                break;
            case Key.TYPE_CURSOR_RIGHT:
                listener.onCursorMove(1);
                break;
            case Key.TYPE_JP_PUNCT:
                listener.onText("\u3001");
                break;
            default:
                break;
        }
    }

    private boolean isSwipeEligible(KeyRect kr) {
        if (kr == null || kr.key == null) return false;
        if (japaneseAlphabet || mode != KeyboardLayout.MODE_LETTERS) return false;
        if (kr.key.type != Key.TYPE_CHAR) return false;
        String label = kr.key.displayLabel();
        if (label == null || label.length() != 1) return false;
        char c = label.charAt(0);
        return Character.isLetter(c);
    }

    private int keyIndexFor(KeyRect target) {
        for (int i = 0; i < keyRects.size(); i++) {
            if (keyRects.get(i) == target) return i;
        }
        return -1;
    }

    private KeyRect findKey(float x, float y) {
        for (KeyRect keyRect : keyRects) {
            if (keyRect.rect.contains(x, y)) {
                return keyRect;
            }
        }
        // The touch fell in a gap or margin: use the closest key instead of losing it.
        KeyRect closest = null;
        float best = Float.MAX_VALUE;
        for (KeyRect keyRect : keyRects) {
            RectF r = keyRect.rect;
            float dx = Math.max(0, Math.max(r.left - x, x - r.right));
            float dy = Math.max(0, Math.max(r.top - y, y - r.bottom));
            float distance = dx * dx + dy * dy;
            if (distance < best) {
                best = distance;
                closest = keyRect;
            }
        }
        return closest;
    }

    private void cancelPress() {
        cancelPress(true);
    }

    private void cancelPress(boolean redraw) {
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(repeatRunnable);
        boolean hadState =
                pressedKey != null
                        || repeating
                        || alternativeMode
                        || cursorDrag
                        || flickActive
                        || swipeMode;
        repeating = false;
        alternativeMode = false;
        cursorDrag = false;
        flickActive = false;
        flickIndex = -1;
        flickDirection = 0;
        swipeMode = false;
        swipePath.clear();
        swipeLastKeyIndex = -1;
        pressedKey = null;
        hideOverlay();
        if (redraw && hadState) invalidate();
    }

    private void hideOverlay() {
        if (overlay != null) {
            overlay.hide();
        }
    }

    private void showPreview() {
        if (overlay == null || pressedKey == null) {
            return;
        }
        overlay.showPreview(absoluteRect(pressedKey.rect), pressedKey.key.displayLabel());
    }

    private void showAlternatives() {
        if (overlay == null || pressedKey == null) {
            return;
        }
        overlay.showAlternatives(absoluteRect(pressedKey.rect), pressedKey.key.longPress);
    }

    private RectF absoluteRect(RectF rect) {
        RectF result = new RectF(rect);
        if (overlay == null) {
            return result;
        }
        getLocationOnScreen(location);
        overlay.getLocationOnScreen(overlayLocation);
        result.offset(location[0] - overlayLocation[0], location[1] - overlayLocation[1]);
        return result;
    }

    private void feedback() {
        if (soundEnabled) {
            playSoundEffect(SoundEffectConstants.CLICK);
        }
        if (vibrateEnabled) {
            try {
                if (vibrator == null) {
                    vibrator = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
                }
                if (vibrator != null) {
                    vibrator.vibrate(vibrateMs);
                }
            } catch (Exception ignored) {
            }
        }
    }
}
