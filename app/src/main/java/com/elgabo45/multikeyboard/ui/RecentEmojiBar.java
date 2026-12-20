package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;
import com.elgabo45.multikeyboard.input.EmojiData;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.List;

/** Small strip above the toolbar showing recently used emojis. */
public class RecentEmojiBar extends View {

    public interface Listener {
        void onEmoji(String emoji);
    }

    private static final int MAX_VISIBLE = 16;

    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint emojiPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final List<String> emojis = new ArrayList<String>();
    private final List<RectF> rects = new ArrayList<RectF>();
    private Theme theme;
    private Listener listener;
    private int pressedIndex = -1;

    public RecentEmojiBar(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        reload();
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void reload() {
        emojis.clear();
        if (Prefs.areEmojiRecentsEnabled(getContext())) {
            List<String> recents = Prefs.getEmojiRecents(getContext());
            for (int i = 0; i < recents.size() && i < MAX_VISIBLE; i++) {
                String value = recents.get(i);
                if (value != null && value.length() > 0) {
                    emojis.add(value);
                }
            }
        }
        layoutRects(getWidth(), getHeight());
        invalidate();
    }

    public boolean hasItems() {
        return !emojis.isEmpty();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = dp(34);
        int mode = MeasureSpec.getMode(heightMeasureSpec);
        if (mode == MeasureSpec.EXACTLY) {
            height = MeasureSpec.getSize(heightMeasureSpec);
        } else if (mode == MeasureSpec.AT_MOST) {
            height = Math.min(height, MeasureSpec.getSize(heightMeasureSpec));
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutRects(w, h);
    }

    private void layoutRects(int w, int h) {
        rects.clear();
        if (w <= 0 || h <= 0 || emojis.isEmpty()) {
            return;
        }
        float padding = dp(6);
        float available = Math.max(0, w - padding * 2);
        int count = Math.min(emojis.size(), MAX_VISIBLE);
        if (count <= 0) {
            return;
        }
        float cell = Math.min(dp(40), available / count);
        float total = cell * count;
        float startX = padding + (available - total) / 2f;
        for (int i = 0; i < count; i++) {
            RectF rect = new RectF();
            rect.set(startX + i * cell, dp(2), startX + (i + 1) * cell, h - dp(2));
            rects.add(rect);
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

        if (emojis.isEmpty() || rects.isEmpty()) {
            return;
        }
        emojiPaint.setTypeface(EmojiData.typeface(getContext()));
        emojiPaint.setTextSize(dp(20));
        emojiPaint.setTextAlign(Paint.Align.CENTER);
        emojiPaint.setColor(theme.dark ? 0xFFFFFFFF : theme.keyText);
        Paint.FontMetrics fm = emojiPaint.getFontMetrics();
        int count = Math.min(emojis.size(), rects.size());
        for (int i = 0; i < count; i++) {
            RectF rect = rects.get(i);
            if (pressedIndex == i) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Util.withAlpha(theme.accent, 38));
                canvas.drawRoundRect(
                        new RectF(
                                rect.left + dp(2),
                                rect.top + dp(2),
                                rect.right - dp(2),
                                rect.bottom - dp(2)),
                        dp(8),
                        dp(8),
                        paint);
            }
            float baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(emojis.get(i), rect.centerX(), baseline, emojiPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedIndex = findIndex(x, y);
                invalidate();
                return pressedIndex >= 0;
            case MotionEvent.ACTION_MOVE:
                int moveIndex = findIndex(x, y);
                if (moveIndex != pressedIndex) {
                    pressedIndex = -1;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                int upIndex = findIndex(x, y);
                int tapped = (upIndex >= 0 && upIndex == pressedIndex) ? upIndex : -1;
                pressedIndex = -1;
                invalidate();
                if (tapped >= 0 && tapped < emojis.size() && listener != null) {
                    listener.onEmoji(emojis.get(tapped));
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedIndex = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private int findIndex(float x, float y) {
        for (int i = 0; i < rects.size() && i < emojis.size(); i++) {
            if (rects.get(i).contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    private int dp(float value) {
        return Math.round(value * density);
    }
}
