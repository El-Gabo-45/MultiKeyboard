package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Scroller;
import com.elgabo45.multikeyboard.R;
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

        /** Called when an item is dropped onto the main toolbar in edit mode. */
        void onToolbarDrop(String item, int index);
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

    private boolean editMode;
    private int editCount;
    private final String[] editIds = new String[Prefs.TOOLBAR_ALL.length];
    private final int[] editIcons = new int[Prefs.TOOLBAR_ALL.length];
    private final int[] editTargets = new int[Prefs.TOOLBAR_ALL.length];
    private final RectF[] editRects = new RectF[Prefs.TOOLBAR_ALL.length];
    private final RectF editCheckRect = new RectF();
    private OverlayView overlay;
    private final Handler handler = new Handler();
    private int editPressIndex = -1;
    private boolean editCheckPressed;
    private boolean toolbarDragging;
    private String toolbarDragId;
    private int toolbarDragIcon;
    private int toolbarDropIndex = -1;
    private boolean toolbarDropOver;
    private float toolbarDownRawX;
    private float toolbarDownRawY;
    private float toolbarRawX;
    private float toolbarRawY;
    private final Runnable toolbarLongPress =
            new Runnable() {
                @Override
                public void run() {
                    if (!editMode || editPressIndex < 0 || editPressIndex >= editCount) {
                        return;
                    }
                    toolbarDragging = true;
                    toolbarDragId = editIds[editPressIndex];
                    toolbarDragIcon = editIcons[editPressIndex];
                    editPressIndex = -1;
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    if (overlay != null) {
                        overlay.showToolbarDragGhost(
                                toolbarRawX, toolbarRawY, toolbarDragIcon, null);
                    }
                    updateToolbarDrop(toolbarRawX, toolbarRawY);
                    invalidate();
                }
            };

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
    private final List<String> suggestionLabels = new ArrayList<String>();
    private final float[] suggestionWidths = new float[MAX_SUGGESTIONS];
    private final RectF scrollTrackRect = new RectF();
    private final RectF scrollThumbRect = new RectF();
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
            editRects[i] = new RectF();
        }
        setWillNotDraw(false);
        reloadToolbar();
    }

    public void setOverlay(OverlayView overlay) {
        this.overlay = overlay;
    }

    /** Gboard-style customize mode: the strip becomes a full-width toolbar. */
    public void setToolbarEditMode(boolean enabled) {
        if (editMode == enabled) {
            return;
        }
        editMode = enabled;
        editPressIndex = -1;
        editCheckPressed = false;
        toolbarDragging = false;
        toolbarDropIndex = -1;
        toolbarDropOver = false;
        handler.removeCallbacks(toolbarLongPress);
        if (overlay != null) {
            overlay.hideToolbarDragGhost();
        }
        reloadToolbar();
        if (getWidth() > 0 && getHeight() > 0) {
            layoutRects(getWidth(), getHeight());
        }
        invalidate();
    }

    public boolean isToolbarEditMode() {
        return editMode;
    }

    private int iconFor(String id) {
        if (Prefs.TOOLBAR_MENU.equals(id)) {
            return Key.TYPE_MENU;
        } else if (Prefs.TOOLBAR_EMOJI.equals(id)) {
            return Key.TYPE_EMOJI;
        } else if (Prefs.TOOLBAR_CLIPBOARD.equals(id)) {
            return Key.TYPE_CLIPBOARD;
        } else if (Prefs.TOOLBAR_EDIT.equals(id)) {
            return Key.TYPE_EDIT;
        } else if (Prefs.TOOLBAR_RESIZE.equals(id)) {
            return Key.TYPE_RESIZE;
        } else if (Prefs.TOOLBAR_SETTINGS.equals(id)) {
            return Key.TYPE_SETTINGS;
        } else if (Prefs.TOOLBAR_HIDE.equals(id)) {
            return Key.TYPE_HIDE;
        } else if (Prefs.TOOLBAR_LANGUAGES.equals(id)) {
            return Key.TYPE_LANG;
        } else if (Prefs.TOOLBAR_UNDO.equals(id)) {
            return Key.TYPE_UNDO;
        } else if (Prefs.TOOLBAR_ONE_HANDED.equals(id)) {
            return Key.TYPE_ONE_HANDED;
        }
        return Key.TYPE_MENU;
    }

    private int targetFor(String id) {
        if (Prefs.TOOLBAR_MENU.equals(id)) {
            return TARGET_MENU;
        } else if (Prefs.TOOLBAR_EMOJI.equals(id)) {
            return TARGET_EMOJI;
        } else if (Prefs.TOOLBAR_CLIPBOARD.equals(id)) {
            return TARGET_CLIPBOARD;
        } else if (Prefs.TOOLBAR_EDIT.equals(id)) {
            return TARGET_EDIT;
        } else if (Prefs.TOOLBAR_RESIZE.equals(id)) {
            return TARGET_RESIZE;
        } else if (Prefs.TOOLBAR_SETTINGS.equals(id)) {
            return TARGET_SETTINGS;
        } else if (Prefs.TOOLBAR_HIDE.equals(id)) {
            return TARGET_HIDE;
        } else if (Prefs.TOOLBAR_LANGUAGES.equals(id)) {
            return TARGET_LANGUAGES;
        } else if (Prefs.TOOLBAR_UNDO.equals(id)) {
            return TARGET_UNDO;
        } else if (Prefs.TOOLBAR_ONE_HANDED.equals(id)) {
            return TARGET_ONE_HANDED;
        }
        return TARGET_MENU;
    }

    /** Reloads the user-configured top toolbar order and visibility. */
    public void reloadToolbar() {
        toolbarCount = 0;
        editCount = 0;
        java.util.List<String> items = Prefs.getToolbarItems(context);
        for (int i = 0; i < items.size() && toolbarCount < toolbarIcons.length; i++) {
            String id = items.get(i);
            toolbarIcons[toolbarCount] = iconFor(id);
            toolbarTargets[toolbarCount] = targetFor(id);
            toolbarCount++;
            // The tools button is replaced by a fixed check button while
            // customizing, exactly like Gboard's edit mode.
            if (!Prefs.TOOLBAR_MENU.equals(id) && editCount < editIds.length) {
                editIds[editCount] = id;
                editIcons[editCount] = iconFor(id);
                editTargets[editCount] = targetFor(id);
                editCount++;
            }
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
        if (sameSuggestions(values)) {
            return;
        }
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

    /** Avoids relayout/invalidate churn when the strip content did not change. */
    private boolean sameSuggestions(List<String> values) {
        int matched = 0;
        if (values != null) {
            for (int i = 0; i < values.size() && matched < MAX_SUGGESTIONS; i++) {
                String value = values.get(i);
                if (value == null || value.length() == 0) {
                    continue;
                }
                if (matched >= suggestions.size() || !value.equals(suggestions.get(matched))) {
                    return false;
                }
                matched++;
            }
        }
        return matched == suggestions.size();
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
        suggestionLabels.clear();
        maxScrollX = 0;
        if (editMode) {
            suggestionViewport.setEmpty();
            editCheckRect.set(0, 0, dp(42), h);
            float startX = editCheckRect.right;
            if (editCount > 0) {
                float cell = (w - startX) / editCount;
                for (int i = 0; i < editCount; i++) {
                    editRects[i].set(startX + i * cell, 0, startX + (i + 1) * cell, h);
                }
            }
            for (int i = editCount; i < editRects.length; i++) {
                editRects[i].setEmpty();
            }
            return;
        }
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

        final int count = Math.min(suggestions.size(), suggestionWidths.length);
        textPaint.setTextSize(dp(15));
        float contentWidth = 0;
        for (int i = 0; i < count; i++) {
            float natural = textPaint.measureText(suggestions.get(i)) + dp(30);
            suggestionWidths[i] = Math.max(dp(60), natural);
            contentWidth += suggestionWidths[i];
        }
        boolean fits = contentWidth <= available || available <= 0;
        float x = start;
        for (int i = 0; i < count; i++) {
            float width = fits ? available / count : suggestionWidths[i];
            RectF rect;
            if (i < suggestionRects.size()) {
                rect = suggestionRects.get(i);
            } else {
                rect = new RectF();
                suggestionRects.add(rect);
            }
            rect.set(x, dp(2), x + width, h - dp(2));
            float labelWidth = Math.max(0, width - dp(18));
            CharSequence label =
                    TextUtils.ellipsize(
                            suggestions.get(i), textPaint, labelWidth, TextUtils.TruncateAt.END);
            suggestionLabels.add(label == null ? "" : label.toString());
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

        if (editMode) {
            drawEditToolbar(canvas);
            return;
        }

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
            drawIcon(
                    canvas,
                    expanded ? Key.TYPE_CHEVRON_UP : Key.TYPE_HIDE,
                    expandRect,
                    dp(20),
                    TARGET_EXPAND);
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
        for (int i = 0; i < suggestionRects.size() && i < suggestionLabels.size(); i++) {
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
                canvas.drawRect(
                        rect.left, rect.top + dp(8), rect.left + dp(1), rect.bottom - dp(8), paint);
            }
            String text = suggestionLabels.get(i);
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
                scrollTrackRect.set(trackLeft, y, trackRight, y + dp(2));
                canvas.drawRoundRect(scrollTrackRect, dp(1), dp(1), paint);
                paint.setColor(Util.withAlpha(theme.accent, 190));
                scrollThumbRect.set(thumbLeft, y, thumbLeft + thumbWidth, y + dp(2));
                canvas.drawRoundRect(scrollThumbRect, dp(1), dp(1), paint);
            }
        }
    }

    private void drawEditToolbar(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        // Gboard-style outlined customization band.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Util.withAlpha(theme.accent, toolbarDropOver ? 34 : 14));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Util.withAlpha(theme.accent, 190));
        paint.setStrokeWidth(dp(1.5f));
        canvas.drawRect(dp(1), dp(1), w - dp(1), h - dp(1), paint);
        paint.setStyle(Paint.Style.FILL);

        // Done button replaces the tools button while editing.
        if (editCheckPressed) {
            paint.setColor(Util.withAlpha(theme.accent, 45));
            canvas.drawRoundRect(
                    new RectF(
                            editCheckRect.left + dp(4),
                            dp(4),
                            editCheckRect.right - dp(4),
                            h - dp(4)),
                    dp(12),
                    dp(12),
                    paint);
        }
        int iconColor = theme.dark ? 0xFFAEB1B4 : theme.barText;
        IconDrawer.draw(
                canvas,
                Key.TYPE_CHECK,
                editCheckRect.centerX(),
                editCheckRect.centerY(),
                dp(21),
                paint,
                editCheckPressed ? theme.accent : iconColor,
                false);

        float iconSize = dp(21);
        for (int i = 0; i < editCount; i++) {
            RectF rect = editRects[i];
            if (rect.isEmpty()) {
                continue;
            }
            boolean isDragSource = toolbarDragging && editIds[i].equals(toolbarDragId);
            if (isDragSource || (toolbarDropOver && toolbarDropIndex == i && toolbarDragging)) {
                paint.setColor(Util.withAlpha(theme.accent, 40));
                canvas.drawRoundRect(
                        new RectF(rect.left + dp(4), dp(4), rect.right - dp(4), h - dp(4)),
                        dp(12),
                        dp(12),
                        paint);
            }
            int color = isDragSource || toolbarDropOver ? theme.accent : iconColor;
            boolean oneHandedActive =
                    editIcons[i] == Key.TYPE_ONE_HANDED
                            && !Prefs.ONE_HANDED_OFF.equals(Prefs.getOneHanded(context));
            IconDrawer.draw(
                    canvas,
                    editIcons[i],
                    rect.centerX(),
                    rect.centerY(),
                    iconSize,
                    paint,
                    color,
                    oneHandedActive);
        }

        // Insertion marker while dragging a tool or reordering the toolbar.
        if (toolbarDropOver && toolbarDropIndex >= 0) {
            float startX = editCheckRect.right;
            float cell = editCount > 0 ? (w - startX) / editCount : 0;
            float markerX = startX + toolbarDropIndex * cell;
            markerX = Util.clamp(markerX, startX + dp(2), w - dp(2));
            paint.setColor(theme.accent);
            canvas.drawRoundRect(
                    new RectF(markerX - dp(2), dp(3), markerX + dp(2), h - dp(3)),
                    dp(2),
                    dp(2),
                    paint);
        }

        if (editCount == 0) {
            textPaint.setTextSize(dp(13));
            textPaint.setColor(theme.dark ? 0xFFAEB1B4 : theme.barText);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setFakeBoldText(false);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(
                    context.getString(R.string.toolbar_empty_hint),
                    editCheckRect.right + (w - editCheckRect.right) / 2f,
                    h / 2f - (fm.ascent + fm.descent) / 2f,
                    textPaint);
        }
    }

    /** Starts a drag originating from the tools menu grid. */
    public void startExternalDrag(String item) {
        toolbarDropIndex = -1;
        toolbarDropOver = false;
        toolbarDragId = item;
        invalidate();
    }

    /** Updates the insertion preview for a drag from the tools menu. */
    public void updateExternalDrag(float rawX, float rawY) {
        updateToolbarDrop(rawX, rawY);
    }

    /** Finishes an external drag and returns the target index, or -1. */
    public int endExternalDrag(float rawX, float rawY) {
        updateToolbarDrop(rawX, rawY);
        int result = toolbarDropOver ? adjustedDropIndex(toolbarDragId, toolbarDropIndex) : -1;
        toolbarDragId = null;
        toolbarDropIndex = -1;
        toolbarDropOver = false;
        if (overlay != null) {
            overlay.hideToolbarDragGhost();
        }
        invalidate();
        return result;
    }

    private int adjustedDropIndex(String id, int dropIndex) {
        if (id == null) {
            return dropIndex;
        }
        for (int i = 0; i < editCount; i++) {
            if (id.equals(editIds[i])) {
                if (i < dropIndex) {
                    return dropIndex - 1;
                }
                return dropIndex;
            }
        }
        return dropIndex;
    }

    public void cancelExternalDrag() {
        toolbarDragId = null;
        toolbarDropIndex = -1;
        toolbarDropOver = false;
        if (overlay != null) {
            overlay.hideToolbarDragGhost();
        }
        invalidate();
    }

    private void updateToolbarDrop(float rawX, float rawY) {
        if (!editMode || toolbarDragId == null) {
            toolbarDropOver = false;
            toolbarDropIndex = -1;
            return;
        }
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        float lx = rawX - loc[0];
        float ly = rawY - loc[1];
        boolean over = lx >= 0 && lx <= getWidth() && ly >= -dp(28) && ly <= getHeight() + dp(28);
        int index = computeToolbarDropIndex(lx);
        if (over != toolbarDropOver || index != toolbarDropIndex) {
            toolbarDropOver = over;
            toolbarDropIndex = index;
            invalidate();
        }
    }

    private int computeToolbarDropIndex(float lx) {
        float startX = editCheckRect.right;
        if (editCount <= 0) {
            return 0;
        }
        float cell = (getWidth() - startX) / editCount;
        if (cell <= 0) {
            return 0;
        }
        int index = Math.round((lx - startX) / cell);
        return Util.clamp(index, 0, editCount);
    }

    private void drawIcon(Canvas canvas, int type, RectF rect, float size, int target) {
        if (rect.isEmpty()) {
            return;
        }
        if (pressedTarget == target) {
            paint.setColor(Util.withAlpha(theme.accent, 38));
            canvas.drawRoundRect(
                    new RectF(
                            rect.left + dp(4),
                            rect.top + dp(4),
                            rect.right - dp(4),
                            rect.bottom - dp(4)),
                    dp(10),
                    dp(10),
                    paint);
        }
        int iconColor = theme.dark ? 0xFFAEB1B4 : theme.barText;
        int color = pressedTarget == target ? theme.accent : iconColor;
        boolean active =
                type == Key.TYPE_ONE_HANDED
                        && !Prefs.ONE_HANDED_OFF.equals(Prefs.getOneHanded(context));
        IconDrawer.draw(canvas, type, rect.centerX(), rect.centerY(), size, paint, color, active);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (editMode) {
            return handleEditTouch(event);
        }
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
                boolean inScrollableStrip =
                        !suggestions.isEmpty()
                                && maxScrollX > 0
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
                if (!suggestions.isEmpty()
                        && !menuRect.contains(downX, downY)
                        && !actionRect.contains(downX, downY)
                        && !expandRect.contains(downX, downY)) {
                    float dx = event.getX() - downX;
                    float dy = event.getY() - downY;
                    if (!dragging
                            && maxScrollX > 0
                            && Math.abs(dx) > touchSlop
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

    private boolean handleEditTouch(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        float rawX = event.getRawX();
        float rawY = event.getRawY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                toolbarDownRawX = rawX;
                toolbarDownRawY = rawY;
                toolbarRawX = rawX;
                toolbarRawY = rawY;
                editCheckPressed = editCheckRect.contains(x, y);
                editPressIndex = -1;
                toolbarDragging = false;
                toolbarDropOver = false;
                toolbarDropIndex = -1;
                if (!editCheckPressed) {
                    for (int i = 0; i < editCount; i++) {
                        if (editRects[i].contains(x, y)) {
                            editPressIndex = i;
                            break;
                        }
                    }
                }
                handler.removeCallbacks(toolbarLongPress);
                if (editPressIndex >= 0) {
                    handler.postDelayed(toolbarLongPress, ViewConfiguration.getLongPressTimeout());
                }
                invalidate();
                return editCheckPressed || editPressIndex >= 0;
            case MotionEvent.ACTION_MOVE:
                toolbarRawX = rawX;
                toolbarRawY = rawY;
                if (toolbarDragging) {
                    if (overlay != null) {
                        overlay.showToolbarDragGhost(rawX, rawY, toolbarDragIcon, null);
                    }
                    updateToolbarDrop(rawX, rawY);
                    return true;
                }
                float dx = rawX - toolbarDownRawX;
                float dy = rawY - toolbarDownRawY;
                if (editCheckPressed) {
                    if (!editCheckRect.contains(x, y)) {
                        editCheckPressed = false;
                        invalidate();
                    }
                } else if (editPressIndex >= 0 && dx * dx + dy * dy > touchSlop * touchSlop) {
                    handler.removeCallbacks(toolbarLongPress);
                    editPressIndex = -1;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(toolbarLongPress);
                if (toolbarDragging) {
                    updateToolbarDrop(rawX, rawY);
                    boolean dropped = toolbarDropOver;
                    int dropIndex = adjustedDropIndex(toolbarDragId, toolbarDropIndex);
                    String item = toolbarDragId;
                    toolbarDragging = false;
                    toolbarDragId = null;
                    toolbarDropOver = false;
                    toolbarDropIndex = -1;
                    if (overlay != null) {
                        overlay.hideToolbarDragGhost();
                    }
                    invalidate();
                    if (dropped && item != null && listener != null) {
                        listener.onToolbarDrop(item, dropIndex);
                    }
                    return true;
                }
                boolean wasCheck = editCheckPressed && editCheckRect.contains(x, y);
                editCheckPressed = false;
                editPressIndex = -1;
                invalidate();
                if (wasCheck && listener != null) {
                    listener.onMenu();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(toolbarLongPress);
                editCheckPressed = false;
                editPressIndex = -1;
                toolbarDragging = false;
                toolbarDragId = null;
                toolbarDropOver = false;
                toolbarDropIndex = -1;
                if (overlay != null) {
                    overlay.hideToolbarDragGhost();
                }
                invalidate();
                return true;
            default:
                return true;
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
