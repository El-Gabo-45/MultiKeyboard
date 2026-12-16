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

/** Gboard-inspired suggestion strip, candidate strip and quick toolbar. */
public class SuggestionBar extends View {

    public interface Listener {
        void onSuggestion(String suggestion);

        void onMenu();

        void onEmoji();

        void onClipboard();

        void onEditText();

        void onResize();

        void onSettings();

        void onHide();

        void onExpandCandidates();
    }

    private static final int MAX_SUGGESTIONS = 5;
    private static final int TARGET_NONE = -1;
    private static final int TARGET_MENU = 100;
    private static final int TARGET_EMOJI = 101;
    private static final int TARGET_CLIPBOARD = 102;
    private static final int TARGET_EDIT = 103;
    private static final int TARGET_RESIZE = 104;
    private static final int TARGET_SETTINGS = 105;
    private static final int TARGET_HIDE = 106;
    private static final int TARGET_EXPAND = 107;

    private static final int[] TOOLBAR_ICONS = {
            Key.TYPE_MENU, Key.TYPE_EMOJI, Key.TYPE_CLIPBOARD, Key.TYPE_EDIT,
            Key.TYPE_RESIZE, Key.TYPE_SETTINGS, Key.TYPE_HIDE
    };
    private static final int[] TOOLBAR_TARGETS = {
            TARGET_MENU, TARGET_EMOJI, TARGET_CLIPBOARD, TARGET_EDIT,
            TARGET_RESIZE, TARGET_SETTINGS, TARGET_HIDE
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private Theme theme;
    private Listener listener;
    private final List<String> suggestions = new ArrayList<String>();
    private final RectF[] suggestionRects = new RectF[MAX_SUGGESTIONS];
    private final RectF[] toolbarRects = new RectF[TOOLBAR_ICONS.length];
    private final RectF menuRect = new RectF();
    private final RectF actionRect = new RectF();
    private final RectF expandRect = new RectF();
    private boolean expandable;
    private boolean expanded;
    private int pressedTarget = TARGET_NONE;

    public SuggestionBar(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        for (int i = 0; i < suggestionRects.length; i++) {
            suggestionRects[i] = new RectF();
        }
        for (int i = 0; i < toolbarRects.length; i++) {
            toolbarRects[i] = new RectF();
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
            for (int i = 0; i < values.size() && i < MAX_SUGGESTIONS; i++) {
                String value = values.get(i);
                if (value != null && value.length() > 0) {
                    suggestions.add(value);
                }
            }
        }
        if (suggestions.isEmpty()) {
            expandable = false;
            expanded = false;
        }
        if (getWidth() > 0 && getHeight() > 0) {
            layoutRects(getWidth(), getHeight());
        }
        invalidate();
    }

    public void setExpandable(boolean value) {
        if (expandable != value) {
            expandable = value;
            if (!value) {
                expanded = false;
            }
            if (getWidth() > 0 && getHeight() > 0) {
                layoutRects(getWidth(), getHeight());
            }
            invalidate();
        }
    }

    public void setExpanded(boolean value) {
        if (expanded != value) {
            expanded = value;
            invalidate();
        }
    }

    public boolean hasSuggestions() {
        return !suggestions.isEmpty();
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
        clearRects();
        if (suggestions.isEmpty()) {
            float cell = w / (float) TOOLBAR_ICONS.length;
            for (int i = 0; i < toolbarRects.length; i++) {
                toolbarRects[i].set(i * cell, 0, (i + 1) * cell, h);
            }
            return;
        }
        float button = dp(42);
        menuRect.set(0, 0, button, h);
        boolean expandArrow = expandable;
        if (expandArrow) {
            expandRect.set(w - button, 0, w, h);
            actionRect.setEmpty();
        } else {
            actionRect.set(w - button, 0, w, h);
            expandRect.setEmpty();
        }
        float start = menuRect.right + dp(2);
        float end = (expandArrow ? expandRect.left : actionRect.left) - dp(2);
        float available = Math.max(0, end - start);
        int count = suggestions.size();
        for (int i = 0; i < count; i++) {
            float left = start + available * i / count;
            float right = start + available * (i + 1) / count;
            suggestionRects[i].set(left, dp(2), right, h - dp(2));
        }
    }

    private void clearRects() {
        menuRect.setEmpty();
        actionRect.setEmpty();
        expandRect.setEmpty();
        for (int i = 0; i < suggestionRects.length; i++) {
            suggestionRects[i].setEmpty();
        }
        for (int i = 0; i < toolbarRects.length; i++) {
            toolbarRects[i].setEmpty();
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
        if (suggestions.isEmpty()) {
            for (int i = 0; i < toolbarRects.length; i++) {
                int target = TOOLBAR_TARGETS[i];
                drawIcon(canvas, TOOLBAR_ICONS[i], toolbarRects[i], iconSize, target);
            }
            return;
        }

        drawIcon(canvas, Key.TYPE_MENU, menuRect, iconSize, TARGET_MENU);
        if (expandable) {
            drawIcon(canvas, expanded ? Key.TYPE_CHEVRON_UP : Key.TYPE_HIDE,
                    expandRect, dp(20), TARGET_EXPAND);
        } else {
            drawIcon(canvas, Key.TYPE_EMOJI, actionRect, iconSize, TARGET_EMOJI);
        }

        textPaint.setTextSize(dp(15));
        textPaint.setColor(theme.dark ? 0xFFFFFFFF : theme.keyText);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(false);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        for (int i = 0; i < suggestions.size(); i++) {
            RectF rect = suggestionRects[i];
            if (rect.isEmpty()) {
                continue;
            }
            if (pressedTarget == i) {
                paint.setColor(Util.withAlpha(theme.accent, 34));
                canvas.drawRoundRect(rect, dp(8), dp(8), paint);
            }
            if (i > 0) {
                paint.setColor(theme.divider);
                canvas.drawRect(rect.left, rect.top + dp(8), rect.left + dp(1),
                        rect.bottom - dp(8), paint);
            }
            String text = TextUtils.ellipsize(suggestions.get(i), textPaint,
                    Math.max(0, rect.width() - dp(10)), TextUtils.TruncateAt.END).toString();
            float baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(text, rect.centerX(), baseline, textPaint);
        }
    }

    private void drawIcon(Canvas canvas, int type, RectF rect, float size, int target) {
        if (rect.isEmpty()) {
            return;
        }
        if (pressedTarget == target) {
            paint.setColor(Util.withAlpha(theme.accent, 38));
            canvas.drawRoundRect(new RectF(rect.left + dp(4), rect.top + dp(4),
                    rect.right - dp(4), rect.bottom - dp(4)), dp(10), dp(10), paint);
        }
        int iconColor = theme.dark ? 0xFFAEB1B4 : theme.barText;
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
        if (listener == null || target == TARGET_NONE) {
            return;
        }
        if (target >= 0 && target < suggestions.size()) {
            listener.onSuggestion(suggestions.get(target));
        } else if (target == TARGET_MENU) {
            listener.onMenu();
        } else if (target == TARGET_EMOJI) {
            listener.onEmoji();
        } else if (target == TARGET_CLIPBOARD) {
            listener.onClipboard();
        } else if (target == TARGET_EDIT) {
            listener.onEditText();
        } else if (target == TARGET_RESIZE) {
            listener.onResize();
        } else if (target == TARGET_SETTINGS) {
            listener.onSettings();
        } else if (target == TARGET_HIDE) {
            listener.onHide();
        } else if (target == TARGET_EXPAND) {
            listener.onExpandCandidates();
        }
    }

    private int findTarget(float x, float y) {
        if (suggestions.isEmpty()) {
            for (int i = 0; i < toolbarRects.length; i++) {
                if (toolbarRects[i].contains(x, y)) {
                    return TOOLBAR_TARGETS[i];
                }
            }
            return TARGET_NONE;
        }
        if (menuRect.contains(x, y)) {
            return TARGET_MENU;
        }
        if (expandable && expandRect.contains(x, y)) {
            return TARGET_EXPAND;
        }
        if (!expandable && actionRect.contains(x, y)) {
            return TARGET_EMOJI;
        }
        for (int i = 0; i < suggestions.size(); i++) {
            if (suggestionRects[i].contains(x, y)) {
                return i;
            }
        }
        return TARGET_NONE;
    }
}
