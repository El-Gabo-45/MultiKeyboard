package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Vibrator;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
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
    private final float density;
    private final Handler handler = new Handler();
    private final List<KeyRect> keyRects = new ArrayList<KeyRect>();
    private final RectF tempRect = new RectF();
    private final int[] location = new int[2];
    private final int[] overlayLocation = new int[2];

    private Theme theme;
    private Listener listener;
    private OverlayView overlay;
    private Language language = Language.ENGLISH;
    private int mode = KeyboardLayout.MODE_LETTERS;
    private boolean shift;
    private boolean capsLock;
    private boolean numberRow;
    private boolean japaneseQwerty;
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

    private KeyRect pressedKey;
    private float downX;
    private float downY;
    private boolean longPressTriggered;
    private boolean alternativeMode;
    private boolean repeating;
    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            handleLongPress();
        }
    };
    private final Runnable repeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (repeating && pressedKey != null && pressedKey.key.type == Key.TYPE_BACKSPACE) {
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
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setOverlay(OverlayView overlay) {
        this.overlay = overlay;
    }

    public void setEnterLabel(String enterLabel) {
        this.enterLabel = enterLabel == null ? "" : enterLabel;
        invalidate();
    }

    public void setJapaneseComposing(boolean composing) {
        if (japaneseComposing != composing) {
            japaneseComposing = composing;
            invalidate();
        }
    }

    public void setKeyboard(Language language, int mode, boolean shift, boolean capsLock,
                            boolean numberRow, boolean japaneseQwerty) {
        this.language = language;
        this.mode = mode;
        this.shift = shift;
        this.capsLock = capsLock;
        this.numberRow = numberRow;
        this.japaneseQwerty = japaneseQwerty;
        keyRadius = Prefs.getKeyRadius(getContext());
        keyTextSize = Prefs.getKeyTextSize(getContext());
        longPressMs = Prefs.getLongPressMs(getContext());
        keyShadow = Prefs.getKeyShadow(getContext());
        spaceCursor = Prefs.isSpaceCursorEnabled(getContext());
        kanaHints = Prefs.getJapaneseKanaHints(getContext());
        String spaceLabel;
        if (Prefs.SPACE_LABEL_SPACE.equals(Prefs.getSpaceLabelMode(getContext()))) {
            spaceLabel = getContext().getString(R.string.emoji_space);
        } else if (language.layout == Language.LAYOUT_JAPANESE) {
            spaceLabel = "\u5909\u63db";
        } else {
            spaceLabel = language.nativeName;
        }
        rows = KeyboardLayout.build(language, mode, shift, numberRow, japaneseQwerty, spaceLabel);
        computeKeyRects(getWidth(), getHeight());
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
        if (width <= 0 || height <= 0 || rows.isEmpty()) {
            return;
        }
        float sidePad = dp(3);
        float topPad = dp(5);
        float bottomPad = dp(5);
        float rowGap = dp(6);
        float keyGap = dp(4);
        float availableHeight = height - topPad - bottomPad
                - rowGap * Math.max(0, rows.size() - 1);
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
                keyRect.rect.set(x + keyGap / 2f, y + keyGap / 2f,
                        x + keyWidth - keyGap / 2f, y + rowHeight - keyGap / 2f);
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
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.keyboardBg);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);

        for (KeyRect keyRect : keyRects) {
            drawKey(canvas, keyRect);
        }
    }

    private void drawKey(Canvas canvas, KeyRect keyRect) {
        Key key = keyRect.key;
        RectF rect = keyRect.rect;
        boolean pressed = pressedKey == keyRect;
        boolean special = key.type != Key.TYPE_CHAR;
        int background;
        int textColor;
        if (key.type == Key.TYPE_ENTER) {
            background = pressed ? Util.mix(theme.accent, 0xFF000000, 0.12f) : theme.accent;
            textColor = theme.accentText;
        } else if (key.type == Key.TYPE_SHIFT && (shift || capsLock)) {
            background = pressed ? Util.mix(theme.accent, theme.keyBg, 0.55f)
                    : Util.mix(theme.accent, theme.keyBg, 0.78f);
            textColor = theme.accent;
        } else if (special) {
            background = pressed ? theme.specialKeyPressedBg : theme.specialKeyBg;
            textColor = theme.specialKeyText;
        } else {
            background = pressed ? theme.keyPressedBg : theme.keyBg;
            textColor = theme.keyText;
        }

        float radius = key.type == Key.TYPE_ENTER
                ? rect.height() / 2f : dp(keyRadius);
        paint.setStyle(Paint.Style.FILL);
        if (keyShadow) {
            paint.setColor(theme.shadow);
            tempRect.set(rect);
            tempRect.offset(0, dp(1.5f));
            canvas.drawRoundRect(tempRect, radius, radius, paint);
        }
        paint.setColor(background);
        canvas.drawRoundRect(rect, radius, radius, paint);

        if (Prefs.getKeyBorders(getContext())) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(theme.keyBorder);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        drawKeyContent(canvas, key, rect, textColor, special);
    }

    private void drawKeyContent(Canvas canvas, Key key, RectF rect, int textColor,
                                boolean special) {
        float cx = rect.centerX();
        float cy = rect.centerY();
        if (key.type == Key.TYPE_SHIFT) {
            IconDrawer.draw(canvas, Key.TYPE_SHIFT, cx, cy, dp(23), paint, textColor, shift);
            if (capsLock) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(textColor);
                canvas.drawCircle(cx, rect.bottom - dp(7), dp(2), paint);
            }
            return;
        }
        if (key.type == Key.TYPE_BACKSPACE) {
            IconDrawer.draw(canvas, Key.TYPE_BACKSPACE, cx, cy, dp(23), paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_ENTER) {
            if (enterLabel.length() > 0 && rect.width() > dp(54)) {
                drawCenteredText(canvas, enterLabel, cx, cy, dp(13), textColor);
            } else {
                IconDrawer.draw(canvas, Key.TYPE_ENTER, cx, cy, dp(23), paint, textColor, false);
            }
            return;
        }
        if (key.type == Key.TYPE_LANG) {
            IconDrawer.draw(canvas, Key.TYPE_LANG, cx, cy, dp(22), paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_EMOJI) {
            IconDrawer.draw(canvas, Key.TYPE_EMOJI, cx, cy, dp(22), paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_CLIPBOARD) {
            IconDrawer.draw(canvas, Key.TYPE_CLIPBOARD, cx, cy, dp(22), paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_SETTINGS) {
            IconDrawer.draw(canvas, Key.TYPE_SETTINGS, cx, cy, dp(22), paint, textColor, false);
            return;
        }
        if (key.type == Key.TYPE_SPACE) {
            if (language != null && language.layout == Language.LAYOUT_JAPANESE) {
                if (japaneseComposing) {
                    drawCenteredText(canvas, "\u5909\u63db", cx, cy, dp(13),
                            Util.withAlpha(textColor, 235));
                } else {
                    drawSpaceIcon(canvas, rect, textColor);
                }
            } else {
                drawCenteredText(canvas, key.displayLabel(), cx, cy, dp(12),
                        Util.withAlpha(textColor, 190));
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
            drawDakutenContent(canvas, key, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_JP_PUNCT) {
            drawJapanesePunctContent(canvas, rect, textColor);
            return;
        }
        if (key.type == Key.TYPE_CHAR && key.flick && key.longPress != null
                && key.longPress.length >= 5) {
            if (kanaHints) {
                drawFlickKanaContent(canvas, key, rect, textColor);
            } else {
                float size = dp(Math.min(34, Math.max(24, keyTextSize + 5)));
                drawCenteredText(canvas, key.longPress[0], cx, cy, size, textColor);
            }
            return;
        }
        if (key.type == Key.TYPE_CHAR || key.type == Key.TYPE_COMMA || key.type == Key.TYPE_PERIOD) {
            String label = key.displayLabel();
            float size = label.length() > 1 ? dp(Math.max(12, keyTextSize - 5)) : dp(keyTextSize);
            drawCenteredText(canvas, label, cx, cy, size, textColor);
            return;
        }
        if (key.type == Key.TYPE_SMALL_KANA || key.type == Key.TYPE_LAYOUT_TOGGLE) {
            drawCenteredText(canvas, key.displayLabel(), cx, cy,
                    dp(Math.max(12, keyTextSize - 5)), textColor);
            return;
        }
        drawCenteredText(canvas, key.displayLabel(), cx, cy,
                dp(Math.max(11, keyTextSize - 8)), textColor);
    }

    private void drawSpaceIcon(Canvas canvas, RectF rect, int textColor) {
        float cx = rect.centerX();
        float cy = rect.centerY() + dp(2);
        float half = Math.min(dp(11), rect.width() * 0.22f);
        float tick = dp(4.5f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.8f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Util.withAlpha(textColor, 205));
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
        paint.setColor(Util.withAlpha(color, 215));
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

    private void drawDakutenContent(Canvas canvas, Key key, RectF rect, int textColor) {
        float cx = rect.centerX();
        float topY = rect.top + rect.height() * 0.34f;
        float markSize = dp(Math.max(14, Math.min(22, keyTextSize - 2)));
        drawCenteredText(canvas, "\u309b", cx - rect.width() * 0.17f, topY, markSize,
                Util.withAlpha(textColor, 225));
        drawCenteredText(canvas, "\u309c", cx + rect.width() * 0.17f, topY, markSize,
                Util.withAlpha(textColor, 225));
        drawCenteredText(canvas, "\u5927\u21c4\u5c0f", cx,
                rect.top + rect.height() * 0.72f, dp(8.5f),
                Util.withAlpha(textColor, 190));
    }

    private void drawJapanesePunctContent(Canvas canvas, RectF rect, int textColor) {
        float left = rect.left + rect.width() * 0.32f;
        float right = rect.left + rect.width() * 0.68f;
        float top = rect.top + rect.height() * 0.34f;
        float bottom = rect.top + rect.height() * 0.68f;
        float size = dp(Math.max(10, Math.min(14, keyTextSize - 8)));
        int color = Util.withAlpha(textColor, 210);
        drawCenteredText(canvas, "\u3001", left, bottom, size, color);
        drawCenteredText(canvas, "\u3002", left, top, size, color);
        drawCenteredText(canvas, "?", right, top, size, color);
        drawCenteredText(canvas, "!", right, bottom, size, color);
    }

    private void drawFlickKanaContent(Canvas canvas, Key key, RectF rect, int textColor) {
        String[] kana = key.longPress;
        float cx = rect.centerX();
        float baseCy = rect.top + rect.height() * 0.40f;
        float baseSize = dp(Math.max(18, keyTextSize));
        drawCenteredText(canvas, kana[0], cx, baseCy, baseSize, textColor);

        int count = Math.min(5, kana.length - 1);
        if (count <= 0) {
            return;
        }
        textPaint.setTextSize(dp(Math.max(8, keyTextSize - 13)));
        textPaint.setColor(Util.withAlpha(textColor, 165));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.create("sans-serif",
                android.graphics.Typeface.NORMAL));
        float rowY = rect.top + rect.height() * 0.80f;
        float inset = Math.max(dp(8), rect.width() * 0.10f);
        float usable = Math.max(1f, rect.width() - inset * 2f);
        for (int i = 0; i < count; i++) {
            float x = count == 1 ? cx : rect.left + inset + usable * i / (count - 1);
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = rowY - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(kana[i + 1], x, baseline, textPaint);
        }
    }

    private void drawCenteredText(Canvas canvas, String text, float cx, float cy, float size,
                                  int color) {
        if (text == null || text.length() == 0) {
            return;
        }
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.create("sans-serif",
                android.graphics.Typeface.NORMAL));
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float baseline = cy - (metrics.ascent + metrics.descent) / 2f;
        canvas.drawText(text, cx, baseline, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                handleDown(event);
                return pressedKey != null;
            case MotionEvent.ACTION_MOVE:
                handleMove(event);
                return true;
            case MotionEvent.ACTION_UP:
                handleUp(event);
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelPress();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void handleDown(MotionEvent event) {
        cancelPress();
        downX = event.getX();
        downY = event.getY();
        pressedKey = findKey(downX, downY);
        if (pressedKey == null) {
            return;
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
        if (Prefs.getPopup(getContext()) && (key.type == Key.TYPE_CHAR
                || key.type == Key.TYPE_COMMA || key.type == Key.TYPE_PERIOD)
                && key.displayLabel().length() > 0) {
            showPreview();
        }
        handler.postDelayed(longPressRunnable, longPressMs);
        invalidate();
    }

    private void handleMove(MotionEvent event) {
        if (pressedKey == null) {
            return;
        }
        if (alternativeMode && overlay != null) {
            getLocationOnScreen(location);
            overlay.getLocationOnScreen(overlayLocation);
            float overlayX = event.getX() + location[0] - overlayLocation[0];
            overlay.selectAlternative(overlay.alternativeIndexAt(overlayX));
            return;
        }
        float dx = event.getX() - downX;
        float dy = event.getY() - downY;
        if (pressedKey.key.flick && pressedKey.key.longPress != null
                && pressedKey.key.longPress.length >= 5 && !alternativeMode && !cursorDrag) {
            float flickThreshold = dp(18);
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
                    if (Prefs.getPopup(getContext()) && overlay != null) {
                        overlay.showPreview(absoluteRect(pressedKey.rect),
                                pressedKey.key.longPress[0]);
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
                    overlay.showPreview(absoluteRect(pressedKey.rect),
                            pressedKey.key.longPress[flickIndex]);
                }
            }
            return;
        }
        if (spaceCursor && pressedKey.key.type == Key.TYPE_SPACE && !alternativeMode) {
            if (!cursorDrag && Math.abs(dx) > dp(14) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                cursorDrag = true;
                cursorX = event.getX();
                longPressTriggered = true;
                handler.removeCallbacks(longPressRunnable);
                hideOverlay();
            }
            if (cursorDrag) {
                float step = dp(18);
                float delta = event.getX() - cursorX;
                while (delta >= step) {
                    if (listener != null) {
                        listener.onCursorMove(1);
                    }
                    cursorX += step;
                    delta = event.getX() - cursorX;
                }
                while (delta <= -step) {
                    if (listener != null) {
                        listener.onCursorMove(-1);
                    }
                    cursorX -= step;
                    delta = event.getX() - cursorX;
                }
                return;
            }
        }
        if (dx * dx + dy * dy > dp(34) * dp(34)
                && !pressedKey.rect.contains(event.getX(), event.getY())) {
            cancelPress();
        }
    }

    private void handleUp(MotionEvent event) {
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
            int selected = overlay.getSelectedAlternative();
            String[] values = pressedKey.key.longPress;
            if (selected >= 0 && selected < values.length) {
                if (listener != null) {
                    listener.onAlternatives(values[selected]);
                }
            }
            alternativeMode = false;
            hideOverlay();
            pressedKey = null;
            invalidate();
            return;
        }
        if (!longPressTriggered && pressedKey.rect.contains(event.getX(), event.getY())) {
            performKey(pressedKey.key);
        }
        hideOverlay();
        pressedKey = null;
        invalidate();
    }

    private void handleLongPress() {
        if (pressedKey == null || flickActive) {
            return;
        }
        Key key = pressedKey.key;
        if (key.flick) {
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
                listener.onLanguage();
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
                listener.onText("\u3002");
                break;
            default:
                break;
        }
    }

    private KeyRect findKey(float x, float y) {
        for (KeyRect keyRect : keyRects) {
            if (keyRect.rect.contains(x, y)) {
                return keyRect;
            }
        }
        return null;
    }

    private void cancelPress() {
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(repeatRunnable);
        repeating = false;
        alternativeMode = false;
        cursorDrag = false;
        flickActive = false;
        flickIndex = -1;
        flickDirection = 0;
        pressedKey = null;
        hideOverlay();
        invalidate();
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
        if (Prefs.getSound(getContext())) {
            playSoundEffect(SoundEffectConstants.CLICK);
        }
        if (Prefs.getVibrate(getContext())) {
            try {
                Vibrator vibrator = (Vibrator) getContext()
                        .getSystemService(Context.VIBRATOR_SERVICE);
                if (vibrator != null) {
                    vibrator.vibrate(Prefs.getVibrateMs(getContext()));
                }
            } catch (Exception ignored) {
            }
        }
    }
}
