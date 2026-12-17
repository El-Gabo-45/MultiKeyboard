package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Scroller;

import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.Prefs;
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

        void onLanguages();

        void onUndo();

        void onOneHanded();

        void onSettings();

        void onHide();

        void onExpandCandidates();
    }

    private static final int MAX_SUGGESTIONS = 64;
    private static final int TARGET_NONE = -1;
    private static final int TARGET_MENU = 100;
    private static final int TARGET_EMOJI = 101;
    private static final int TARGET_CLIPBOARD = 102;
    private static final int TARGET_EDIT = 103;
    private static final int TARGET_RESIZE = 104;
    private static final int TARGET_SETTINGS = 105;
    private static final int TARGET_HIDE = 106;
    private static final int TARGET_EXPAND = 107;
    private static final int TARGET_LANGUAGES = 108;
    private static final int TARGET_UNDO = 109;
    private static final int TARGET_ONE_HANDED = 110;

    private final Context context;
    private int toolbarCount;
    private final int[] toolbarIcons = new int[Prefs.TOOLBAR_ALL.length];
    private final int[] toolbarTargets = new int[Prefs.TOOLBAR_ALL.length];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final float touchSlop;
    private final Scroller scroller;
    private VelocityTracker velocityTracker;
    private Theme theme;
    private Listener listener;
    private final List<String> suggestions = new ArrayList<String>();
    private final List<RectF> suggestionRects = new ArrayList<RectF>();
    private final RectF[] toolbarRects = new RectF[Prefs.TOOLBAR_ALL.length];
    private final RectF menuRect = new RectF();
    private final RectF actionRect = new RectF();
    private final RectF expandRect = new RectF();
    private final RectF suggestionViewport = new RectF();
    private boolean expandable;
    private boolean expanded;
    private int pressedTarget = TARGET_NONE;
    private int stripScrollX;
    private int maxScrollX;
    private int startScrollX;
    private float downX;
    private float downY;
    private float lastTouchX;
    private boolean dragging;

    public SuggestionBar(Context context) {
        super(context);
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        scroller = new Scroller(context);
        for (int i = 0; i < toolbarRects.length; i++) {
            toolbarRects[i] = new RectF();
        }
        setWillNotDraw(false);
        reloadToolbar();
    }

    /** Reloads the user-configured top toolbar order and visibility. */
    public void reloadToolbar() {
        toolbarCount = 0;
        java.util.List<String> items = Prefs.getToolbarItems(context);
        for (int i = 0; i < items.size() && toolbarCount < toolbarIcons.length; i++) {
            String id = items.get(i);
            int icon;
            int target;
            if (Prefs.TOOLBAR_MENU.equals(id)) {
                icon = Key.TYPE_MENU;
                target = TARGET_MENU;
            } else if (Prefs.TOOLBAR_EMOJI.equals(id)) {
                icon = Key.TYPE_EMOJI;
                target = TARGET_EMOJI;
            } else if (Prefs.TOOLBAR_CLIPBOARD.equals(id)) {
                icon = Key.TYPE_CLIPBOARD;
                target = TARGET_CLIPBOARD;
            } else if (Prefs.TOOLBAR_EDIT.equals(id)) {
                icon = Key.TYPE_EDIT;
                target = TARGET_EDIT;
            } else if (Prefs.TOOLBAR_RESIZE.equals(id)) {
                icon = Key.TYPE_RESIZE;
                target = TARGET_RESIZE;
            } else if (Prefs.TOOLBAR_SETTINGS.equals(id)) {
                icon = Key.TYPE_SETTINGS;
                target = TARGET_SETTINGS;
            } else if (Prefs.TOOLBAR_HIDE.equals(id)) {
                icon = Key.TYPE_HIDE;
                target = TARGET_HIDE;
            } else if (Prefs.TOOLBAR_LANGUAGES.equals(id)) {
                icon = Key.TYPE_LANG;
                target = TARGET_LANGUAGES;
            } else if (Prefs.TOOLBAR_UNDO.equals(id)) {
                icon = Key.TYPE_UNDO;
                target = TARGET_UNDO;
            } else if (Prefs.TOOLBAR_ONE_HANDED.equals(id)) {
                icon = Key.TYPE_ONE_HANDED;
                target = TARGET_ONE_HANDED;
            } else {
                icon = Key.TYPE_MENU;
                target = TARGET_MENU;
            }
            toolbarIcons[toolbarCount] = icon;
            toolbarTargets[toolbarCount] = target;
            toolbarCount++;
        }
        if (getWidth() > 0 && getHeight() > 0) {
            layoutRects(getWidth(), getHeight());
        }
        invalidate();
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
        stripScrollX = 0;
        if (scroller != null) {
            scroller.forceFinished(true);
        }
        dragging = false;
        recycleVelocityTracker();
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
        suggestionRects.clear();
        maxScrollX = 0;
        if (suggestions.isEmpty()) {
            suggestionViewport.setEmpty();
            if (toolbarCount <= 0) {
                return;
            }
            float cell = w / (float) toolbarCount;
            for (int i = 0; i < toolbarCount; i++) {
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
        suggestionViewport.set(start, 0, Math.max(start, end), h);

        final int count = suggestions.size();
        textPaint.setTextSize(dp(15));
        float[] widths = new float[count];
        float contentWidth = 0;
        for (int i = 0; i < count; i++) {
            float natural = textPaint.measureText(suggestions.get(i)) + dp(30);
            widths[i] = Math.max(dp(60), natural);
            contentWidth += widths[i];
        }
        boolean fits = contentWidth <= available || available <= 0;
        float x = start;
        for (int i = 0; i < count; i++) {
            float width = fits ? available / count : widths[i];
            RectF rect = new RectF();
            rect.set(x, dp(2), x + width, h - dp(2));
            suggestionRects.add(rect);
            x += width;
        }
        if (fits) {
            maxScrollX = 0;
            stripScrollX = 0;
        } else {
            maxScrollX = Math.max(0, Math.round(contentWidth - available));
            stripScrollX = Util.clamp(stripScrollX, 0, maxScrollX);
        }
    }

    private void clearRects() {
        menuRect.setEmpty();
        actionRect.setEmpty();
        expandRect.setEmpty();
        suggestionViewport.setEmpty();
        for (int i = 0; i < toolbarRects.length; i++) {
            toolbarRects[i].setEmpty();
        }
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private void updateStripScroll(int value) {
        int clamped = Util.clamp(value, 0, maxScrollX);
        if (clamped != stripScrollX) {
            stripScrollX = clamped;
            invalidate();
        }
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            int next = Util.clamp(scroller.getCurrX(), 0, maxScrollX);
            if (next != stripScrollX) {
                stripScrollX = next;
                invalidate();
            }
            if (!scroller.isFinished()) {
                postInvalidateOnAnimation();
            }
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
            for (int i = 0; i < toolbarCount; i++) {
                int target = toolbarTargets[i];
                drawIcon(canvas, toolbarIcons[i], toolbarRects[i], iconSize, target);
            }
            return;
        }

        if (toolbarCount > 0) {
            drawIcon(canvas, toolbarIcons[0], menuRect, iconSize, toolbarTargets[0]);
        } else {
            drawIcon(canvas, Key.TYPE_MENU, menuRect, iconSize, TARGET_MENU);
        }
        if (expandable) {
            drawIcon(canvas, expanded ? Key.TYPE_CHEVRON_UP : Key.TYPE_HIDE,
                    expandRect, dp(20), TARGET_EXPAND);
        } else if (toolbarCount > 1) {
            drawIcon(canvas, toolbarIcons[1], actionRect, iconSize, toolbarTargets[1]);
        } else {
            drawIcon(canvas, Key.TYPE_EMOJI, actionRect, iconSize, TARGET_EMOJI);
        }

        textPaint.setTextSize(dp(15));
        textPaint.setColor(theme.dark ? 0xFFFFFFFF : theme.keyText);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(false);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        canvas.save();
        canvas.clipRect(suggestionViewport);
        canvas.translate(-stripScrollX, 0);
        int firstVisible = stripScrollX + (int) suggestionViewport.left;
        int lastVisible = stripScrollX + (int) suggestionViewport.right;
        for (int i = 0; i < suggestionRects.size(); i++) {
            RectF rect = suggestionRects.get(i);
            if (rect.right < firstVisible || rect.left > lastVisible) {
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
                    Math.max(0, rect.width() - dp(18)), TextUtils.TruncateAt.END).toString();
            float baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(text, rect.centerX(), baseline, textPaint);
        }
        canvas.restore();

        // Slim horizontal scrollbar when more suggestions than fit are available.
        if (maxScrollX > 0) {
            float trackLeft = suggestionViewport.left + dp(6);
            float trackRight = suggestionViewport.right - dp(6);
            float trackWidth = Math.max(0, trackRight - trackLeft);
            if (trackWidth > 0) {
                float viewportWidth = Math.max(0, suggestionViewport.width());
                float totalWidth = viewportWidth + maxScrollX;
                float thumbWidth = Math.max(dp(22), trackWidth * viewportWidth / totalWidth);
                thumbWidth = Math.min(trackWidth, thumbWidth);
                float fraction = maxScrollX > 0 ? (float) stripScrollX / (float) maxScrollX : 0f;
                float thumbLeft = trackLeft + (trackWidth - thumbWidth) * fraction;
                float y = getHeight() - dp(3);
                paint.setColor(Util.withAlpha(theme.dark ? 0xFFFFFFFF : theme.barText, 45));
                canvas.drawRoundRect(new RectF(trackLeft, y, trackRight, y + dp(2)),
                        dp(1), dp(1), paint);
                paint.setColor(Util.withAlpha(theme.accent, 190));
                canvas.drawRoundRect(new RectF(thumbLeft, y, thumbLeft + thumbWidth, y + dp(2)),
                        dp(1), dp(1), paint);
            }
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
        boolean active = type == Key.TYPE_ONE_HANDED
                && !Prefs.ONE_HANDED_OFF.equals(Prefs.getOneHanded(context));
        IconDrawer.draw(canvas, type, rect.centerX(), rect.centerY(), size, paint, color,
                active);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (scroller != null) {
                    scroller.forceFinished(true);
                }
                downX = event.getX();
                downY = event.getY();
                lastTouchX = downX;
                startScrollX = stripScrollX;
                dragging = false;
                if (velocityTracker == null) {
                    velocityTracker = VelocityTracker.obtain();
                } else {
                    velocityTracker.clear();
                }
                velocityTracker.addMovement(event);
                pressedTarget = findTarget(downX, downY);
                boolean inScrollableStrip = !suggestions.isEmpty() && maxScrollX > 0
                        && suggestionViewport.contains(downX, downY);
                if (pressedTarget == TARGET_NONE && !inScrollableStrip) {
                    invalidate();
                    return false;
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (velocityTracker != null) {
                    velocityTracker.addMovement(event);
                }
                if (!suggestions.isEmpty() && !menuRect.contains(downX, downY)
                        && !actionRect.contains(downX, downY)
                        && !expandRect.contains(downX, downY)) {
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (!dragging && maxScrollX > 0 && Math.abs(dx) > touchSlop
                            && Math.abs(dx) > Math.abs(dy)) {
                        dragging = true;
                        pressedTarget = TARGET_NONE;
                        lastTouchX = event.getX();
                        invalidate();
                        return true;
                    }
                    if (dragging) {
                        float delta = lastTouchX - event.getX();
                        lastTouchX = event.getX();
                        updateStripScroll(stripScrollX + Math.round(delta));
                        return true;
                    }
                }
                if (!dragging) {
                    int target = findTarget(event.getX(), event.getY());
                    if (target != pressedTarget) {
                        pressedTarget = target;
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    int velocityX = 0;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        velocityX = Math.round(velocityTracker.getXVelocity());
                    }
                    dragging = false;
                    pressedTarget = TARGET_NONE;
                    if (maxScrollX > 0 && Math.abs(velocityX) > dp(80)) {
                        scroller.fling(stripScrollX, 0, -velocityX, 0, 0, maxScrollX, 0, 0);
                        postInvalidateOnAnimation();
                    }
                    invalidate();
                    recycleVelocityTracker();
                    return true;
                }
                int upTarget = findTarget(event.getX(), event.getY());
                if (upTarget == pressedTarget) {
                    dispatch(upTarget);
                }
                pressedTarget = TARGET_NONE;
                dragging = false;
                invalidate();
                recycleVelocityTracker();
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressedTarget = TARGET_NONE;
                dragging = false;
                invalidate();
                recycleVelocityTracker();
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
        } else if (target == TARGET_LANGUAGES) {
            listener.onLanguages();
        } else if (target == TARGET_UNDO) {
            listener.onUndo();
        } else if (target == TARGET_ONE_HANDED) {
            listener.onOneHanded();
        } else if (target == TARGET_EXPAND) {
            listener.onExpandCandidates();
        }
    }

    private int findTarget(float x, float y) {
        if (suggestions.isEmpty()) {
            for (int i = 0; i < toolbarCount; i++) {
                if (toolbarRects[i].contains(x, y)) {
                    return toolbarTargets[i];
                }
            }
            return TARGET_NONE;
        }
        if (menuRect.contains(x, y)) {
            return toolbarCount > 0 ? toolbarTargets[0] : TARGET_MENU;
        }
        if (expandable && expandRect.contains(x, y)) {
            return TARGET_EXPAND;
        }
        if (!expandable && actionRect.contains(x, y)) {
            return toolbarCount > 1 ? toolbarTargets[1] : TARGET_EMOJI;
        }
        if (suggestionViewport.contains(x, y)) {
            float contentX = x + stripScrollX;
            for (int i = 0; i < suggestionRects.size(); i++) {
                if (suggestionRects.get(i).contains(contentX, y)) {
                    return i;
                }
            }
        }
        return TARGET_NONE;
    }
}
