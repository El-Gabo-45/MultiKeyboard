package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.Util;

import java.util.ArrayList;
import java.util.List;

/** Gboard-inspired suggestion strip with quick actions. */
public class SuggestionBar extends View {

    public interface Listener {
        void onSuggestion(String suggestion);

        void onEmoji();

        void onClipboard();

        void onSettings();

        void onHide();
    }

    private static final int TARGET_NONE = -1;
    private static final int TARGET_EMOJI = 100;
    private static final int TARGET_CLIPBOARD = 101;
    private static final int TARGET_SETTINGS = 102;
    private static final int TARGET_HIDE = 103;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private Theme theme;
    private Listener listener;
    private final List<String> suggestions = new ArrayList<String>();
    private final RectF[] suggestionRects = new RectF[4];
    private final RectF emojiRect = new RectF();
    private final RectF clipboardRect = new RectF();
    private final RectF settingsRect = new RectF();
    private final RectF hideRect = new RectF();
    private int pressedTarget = TARGET_NONE;

    public SuggestionBar(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        for (int i = 0; i < suggestionRects.length; i++) {
            suggestionRects[i] = new RectF();
        }
        setWillNotDraw(false);
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setSuggestions(List<String> values) {
        suggestions.clear();
        if (values != null) {
            for (int i = 0; i < values.size() && i < 4; i++) {
                String value = values.get(i);
                if (value != null && value.length() > 0) {
                    suggestions.add(value);
                }
            }
        }
        if (getWidth() > 0 && getHeight() > 0) {
            layoutRects(getWidth(), getHeight());
        }
        invalidate();
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = (int) dp(42);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        if (heightMode == MeasureSpec.EXACTLY) {
            height = MeasureSpec.getSize(heightMeasureSpec);
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutRects(w, h);
    }

    private void layoutRects(int w, int h) {
        float icon = dp(38);
        float pad = dp(4);
        emojiRect.set(pad, pad, pad + icon, h - pad);
        hideRect.set(w - pad - icon, pad, w - pad, h - pad);
        settingsRect.set(hideRect.left - icon, pad, hideRect.left, h - pad);
        clipboardRect.set(settingsRect.left - icon, pad, settingsRect.left, h - pad);

        float start = emojiRect.right + dp(4);
        float end = clipboardRect.left - dp(4);
        float available = Math.max(0, end - start);
        int count = suggestions.size();
        for (int i = 0; i < suggestionRects.length; i++) {
            suggestionRects[i].setEmpty();
        }
        for (int i = 0; i < count; i++) {
            float left = start + available * i / count;
            float right = start + available * (i + 1) / count;
            suggestionRects[i].set(left, pad, right, h - pad);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (theme == null) {
            return;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.barBg);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);

        paint.setColor(theme.divider);
        canvas.drawRect(0, getHeight() - dp(1), getWidth(), getHeight(), paint);

        float iconSize = dp(21);
        drawIcon(canvas, Key.TYPE_EMOJI, emojiRect, iconSize, TARGET_EMOJI);
        drawIcon(canvas, Key.TYPE_CLIPBOARD, clipboardRect, iconSize, TARGET_CLIPBOARD);
        drawIcon(canvas, Key.TYPE_SETTINGS, settingsRect, iconSize, TARGET_SETTINGS);
        drawIcon(canvas, Key.TYPE_HIDE, hideRect, iconSize, TARGET_HIDE);

        if (suggestions.isEmpty()) {
            return;
        }
        textPaint.setTextSize(dp(15));
        textPaint.setColor(theme.dark ? 0xFFFFFFFF : theme.barText);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        for (int i = 0; i < suggestions.size(); i++) {
            RectF rect = suggestionRects[i];
            if (rect.isEmpty()) {
                continue;
            }
            if (pressedTarget == i) {
                paint.setColor(Util.withAlpha(theme.accent, 28));
                canvas.drawRoundRect(new RectF(rect.left + dp(2), rect.top + dp(2),
                        rect.right - dp(2), rect.bottom - dp(2)), dp(8), dp(8), paint);
            }
            if (i > 0) {
                paint.setColor(theme.divider);
                canvas.drawRect(rect.left, rect.top + dp(9), rect.left + dp(1),
                        rect.bottom - dp(9), paint);
            }
            String text = TextUtils.ellipsize(suggestions.get(i), textPaint,
                    rect.width() - dp(10), TextUtils.TruncateAt.END).toString();
            float baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(text, rect.centerX(), baseline, textPaint);
        }
    }

    private void drawIcon(Canvas canvas, int type, RectF rect, float size, int target) {
        if (pressedTarget == target) {
            paint.setColor(Util.withAlpha(theme.accent, 30));
            canvas.drawRoundRect(new RectF(rect.left + dp(2), rect.top + dp(2),
                    rect.right - dp(2), rect.bottom - dp(2)), dp(8), dp(8), paint);
        }
        int iconColor = theme.dark ? 0xFF9EA1A4 : theme.barText;
        int color = pressedTarget == target ? theme.accent : iconColor;
        IconDrawer.draw(canvas, type, rect.centerX(), rect.centerY(), size, paint, color, false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedTarget = findTarget(event.getX(), event.getY());
                invalidate();
                return pressedTarget != TARGET_NONE;
            case MotionEvent.ACTION_MOVE:
                int target = findTarget(event.getX(), event.getY());
                if (target != pressedTarget) {
                    pressedTarget = target;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                int upTarget = findTarget(event.getX(), event.getY());
                if (upTarget == pressedTarget) {
                    dispatch(upTarget);
                }
                pressedTarget = TARGET_NONE;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedTarget = TARGET_NONE;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void dispatch(int target) {
        if (listener == null) {
            return;
        }
        if (target >= 0 && target < suggestions.size()) {
            listener.onSuggestion(suggestions.get(target));
        } else if (target == TARGET_EMOJI) {
            listener.onEmoji();
        } else if (target == TARGET_CLIPBOARD) {
            listener.onClipboard();
        } else if (target == TARGET_SETTINGS) {
            listener.onSettings();
        } else if (target == TARGET_HIDE) {
            listener.onHide();
        }
    }

    private int findTarget(float x, float y) {
        if (emojiRect.contains(x, y)) {
            return TARGET_EMOJI;
        }
        if (clipboardRect.contains(x, y)) {
            return TARGET_CLIPBOARD;
        }
        if (settingsRect.contains(x, y)) {
            return TARGET_SETTINGS;
        }
        if (hideRect.contains(x, y)) {
            return TARGET_HIDE;
        }
        for (int i = 0; i < suggestions.size(); i++) {
            if (suggestionRects[i].contains(x, y)) {
                return i;
            }
        }
        return TARGET_NONE;
    }
}
