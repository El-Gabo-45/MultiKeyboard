package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import com.elgabo45.multikeyboard.util.Util;

/** Transparent overlay that draws Gboard-style key previews and accent pickers. */
public class OverlayView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Theme theme;
    private final float density;

    private boolean previewVisible;
    private String previewText = "";
    private final RectF previewRect = new RectF();

    private boolean alternativesVisible;
    private String[] alternatives = new String[0];
    private int selectedAlternative = -1;
    private int defaultAlternative = -1;
    private final RectF alternativesRect = new RectF();
    private float alternativeCellWidth;
    private float alternativeCellHeight;
    private float alternativeTextSize;
    private float alternativePadding;
    private int alternativeColumns;
    private int alternativeRows;
    private int alternativeCount;

    private boolean dragGhostVisible;
    private float dragGhostX;
    private float dragGhostY;
    private int dragGhostIcon;
    private String dragGhostLabel = "";

    public OverlayView(Context context) {
        this(context, null);
    }

    public OverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        invalidate();
    }

    public void showPreview(RectF keyRect, String text) {
        if (theme == null || text == null || text.length() == 0) {
            return;
        }
        previewVisible = true;
        alternativesVisible = false;
        previewText = text;
        float width = Math.max(keyRect.width() + dp(12), dp(48));
        float gap = dp(7);
        float height = dp(54);
        float top;
        float above = keyRect.top - dp(2) - gap;
        if (above >= dp(30)) {
            // Shrink (and reduce the gap) when the page sits above a tall key
            // such as the number row, so the popup always renders above it.
            height = Math.min(height, above);
            gap = Math.min(gap, Math.max(dp(2), keyRect.top - dp(2) - height));
            top = keyRect.top - height - gap;
        } else {
            top = keyRect.bottom + gap;
        }
        float left = keyRect.centerX() - width / 2f;
        left = Util.clamp(left, dp(4), Math.max(dp(4), getWidth() - width - dp(4)));
        previewRect.set(left, top, left + width, top + height);
        invalidate();
    }

    public void showAlternatives(RectF keyRect, String[] values) {
        if (theme == null || values == null || values.length == 0) {
            return;
        }
        alternatives = values;
        alternativeCount = values.length;
        previewVisible = false;
        alternativesVisible = true;

        alternativePadding = dp(5);
        float baseTextSize = dp(22);
        float maxText = 0;
        textPaint.setTextSize(baseTextSize);
        for (String value : values) {
            if (value != null) {
                maxText = Math.max(maxText, textPaint.measureText(value));
            }
        }
        float cellWidth = Math.max(dp(38), maxText + dp(18));
        float availableWidth = Math.max(dp(120), Math.min(getWidth() - dp(16), dp(320)));
        float contentMax = Math.max(dp(24), availableWidth - alternativePadding * 2f);
        alternativeTextSize = baseTextSize;
        if (cellWidth > contentMax) {
            alternativeTextSize = Math.max(dp(12), baseTextSize * (contentMax / cellWidth));
            cellWidth = contentMax;
        }
        alternativeCellWidth = cellWidth;
        alternativeCellHeight = dp(44);

        int maxColumns = Math.max(1, (int) Math.floor(contentMax / cellWidth));
        maxColumns = Math.min(maxColumns, 9);
        maxColumns = Math.min(maxColumns, alternativeCount);
        int rows = (alternativeCount + maxColumns - 1) / maxColumns;
        int columns = (alternativeCount + rows - 1) / rows;
        alternativeRows = Math.max(1, rows);
        alternativeColumns = Math.max(1, columns);

        float totalWidth = alternativeColumns * alternativeCellWidth + alternativePadding * 2f;
        float totalHeight = alternativeRows * alternativeCellHeight + alternativePadding * 2f;

        float gap = dp(7);
        float top = alternativesTop(keyRect.top, totalHeight, gap, dp(4));
        float left = keyRect.centerX() - totalWidth / 2f;
        left = Util.clamp(left, dp(4), Math.max(dp(4), getWidth() - totalWidth - dp(4)));
        alternativesRect.set(left, top, left + totalWidth, top + totalHeight);

        int anchor =
                defaultAlternativeIndex(
                        keyRect.centerX(),
                        true,
                        left,
                        alternativePadding,
                        alternativeCellWidth,
                        alternativeColumns,
                        alternativeRows,
                        alternativeCount);
        alternatives = orderWithPrimaryAt(values, anchor);
        defaultAlternative = anchor;
        selectedAlternative = anchor;
        invalidate();
    }

    static float alternativesTop(float keyTop, float totalHeight, float gap, float minTop) {
        return Math.max(minTop, keyTop - totalHeight - gap);
    }

    /**
     * Extra space above the suggestion bar needed so a two-row popup anchored over a top-row key
     * still fits above that key instead of being clamped down over it.
     */
    public static float requiredTopHeadroom(float barHeight, float density) {
        float maxPopupHeight = (2f * 44f + 2f * 5f) * density;
        float gap = 7f * density;
        float minTop = 4f * density;
        float keyTopInset = 5f * density;
        return Math.max(0f, maxPopupHeight + gap + minTop - keyTopInset - barHeight);
    }

    static String[] orderWithPrimaryAt(String[] values, int anchor) {
        if (values == null || values.length == 0) {
            return new String[0];
        }
        if (anchor < 0 || anchor >= values.length) {
            anchor = 0;
        }
        String[] ordered = new String[values.length];
        ordered[anchor] = values[0];
        int next = 1;
        for (int slot = 0; slot < ordered.length; slot++) {
            if (slot == anchor) {
                continue;
            }
            ordered[slot] = values[next++];
        }
        return ordered;
    }

    static int defaultAlternativeIndex(
            float keyCenterX,
            boolean popupAbove,
            float left,
            float padding,
            float cellWidth,
            int columns,
            int rows,
            int count) {
        if (count <= 0 || columns <= 0 || rows <= 0 || cellWidth <= 0) {
            return 0;
        }
        float contentLeft = left + padding;
        int column = Math.round((keyCenterX - contentLeft - cellWidth / 2f) / cellWidth);
        int row = popupAbove ? rows - 1 : 0;
        int firstIndex = row * columns;
        if (firstIndex >= count) {
            return count - 1;
        }
        int maxColumn = Math.min(columns, count - firstIndex) - 1;
        if (column < 0) {
            column = 0;
        } else if (column > maxColumn) {
            column = maxColumn;
        }
        return firstIndex + column;
    }

    public void selectAlternative(int index) {
        if (!alternativesVisible) {
            return;
        }
        if (index < 0 || index >= alternativeCount) {
            index = -1;
        }
        if (index != selectedAlternative) {
            selectedAlternative = index;
            invalidate();
        }
    }

    public int getSelectedAlternative() {
        return selectedAlternative;
    }

    public String getSelectedAlternativeValue() {
        if (!alternativesVisible
                || selectedAlternative < 0
                || selectedAlternative >= alternatives.length) {
            return null;
        }
        return alternatives[selectedAlternative];
    }

    public boolean isShowingAlternatives() {
        return alternativesVisible;
    }

    public int getDefaultAlternative() {
        return defaultAlternative;
    }

    public boolean isPointInAlternatives(float x, float y) {
        return alternativesVisible && alternativesRect.contains(x, y);
    }

    public int alternativeIndexAt(float x) {
        return alternativeIndexAt(
                x, alternativesRect.top + alternativePadding + alternativeCellHeight / 2f);
    }

    public int alternativeIndexAt(float x, float y) {
        if (!alternativesVisible) {
            return -1;
        }
        return alternativeIndexAt(
                x,
                y,
                alternativesRect.left,
                alternativesRect.top,
                alternativesRect.right,
                alternativesRect.bottom,
                alternativePadding,
                alternativeCellWidth,
                alternativeCellHeight,
                alternativeColumns,
                alternativeRows,
                alternativeCount);
    }

    /**
     * Resolves the selection while dragging during a long press. Touches inside the popup map
     * directly to the displayed cell; drags outside it move directionally from the default cell, so
     * holding a key and sliding left/right/up works without landing on the popup first.
     */
    public int alternativeIndexForDrag(float x, float y, float dx, float dy) {
        if (!alternativesVisible) {
            return -1;
        }
        int direct = alternativeIndexAt(x, y);
        if (direct >= 0) {
            return direct;
        }
        return directionalAlternativeIndex(
                dx,
                dy,
                alternativeCellWidth,
                alternativeCellHeight,
                alternativeColumns,
                alternativeRows,
                alternativeCount,
                defaultAlternative);
    }

    static int directionalAlternativeIndex(
            float dx,
            float dy,
            float cellWidth,
            float cellHeight,
            int columns,
            int rows,
            int count,
            int defaultIndex) {
        if (count <= 0 || columns <= 0 || rows <= 0 || cellWidth <= 0 || cellHeight <= 0) {
            return -1;
        }
        if (defaultIndex < 0 || defaultIndex >= count) {
            defaultIndex = 0;
        }
        int baseRow = defaultIndex / columns;
        int baseColumn = defaultIndex % columns;
        int rowOffset = Math.round(dy / cellHeight);
        int columnOffset = Math.round(dx / cellWidth);
        int row = Math.max(0, Math.min(rows - 1, baseRow + rowOffset));
        int column = Math.max(0, Math.min(columns - 1, baseColumn + columnOffset));
        int firstInRow = row * columns;
        if (firstInRow >= count) {
            return count - 1;
        }
        int index = firstInRow + column;
        if (index >= count) {
            index = count - 1;
        }
        return index;
    }

    static int alternativeIndexAt(
            float x,
            float y,
            float left,
            float top,
            float right,
            float bottom,
            float padding,
            float cellWidth,
            float cellHeight,
            int columns,
            int rows,
            int count) {
        if (count <= 0 || columns <= 0 || rows <= 0 || cellWidth <= 0 || cellHeight <= 0) {
            return -1;
        }
        if (x < left || x >= right || y < top || y >= bottom) {
            return -1;
        }
        float contentLeft = left + padding;
        float contentTop = top + padding;
        float contentRight = contentLeft + columns * cellWidth;
        float contentBottom = contentTop + rows * cellHeight;
        if (x < contentLeft || x >= contentRight || y < contentTop || y >= contentBottom) {
            return -1;
        }
        int column = (int) ((x - contentLeft) / cellWidth);
        int row = (int) ((y - contentTop) / cellHeight);
        if (column < 0 || column >= columns || row < 0 || row >= rows) {
            return -1;
        }
        int index = row * columns + column;
        if (index < 0 || index >= count) {
            return -1;
        }
        return index;
    }

    public void hide() {
        previewVisible = false;
        alternativesVisible = false;
        alternatives = new String[0];
        selectedAlternative = -1;
        defaultAlternative = -1;
        invalidate();
    }

    /** Shows a small floating chip while a tools-menu item is dragged to the toolbar. */
    public void showToolbarDragGhost(float screenX, float screenY, int iconType, String label) {
        if (theme == null) {
            return;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        dragGhostVisible = true;
        dragGhostX = screenX - location[0];
        dragGhostY = screenY - location[1];
        dragGhostIcon = iconType;
        dragGhostLabel = label == null ? "" : label;
        invalidate();
    }

    public void hideToolbarDragGhost() {
        if (dragGhostVisible) {
            dragGhostVisible = false;
            invalidate();
        }
    }

    public boolean isToolbarDragGhostVisible() {
        return dragGhostVisible;
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (theme == null) {
            return;
        }
        if (alternativesVisible) {
            drawAlternatives(canvas);
        } else if (previewVisible) {
            drawPreview(canvas);
        }
        if (dragGhostVisible) {
            drawToolbarDragGhost(canvas);
        }
    }

    private void drawToolbarDragGhost(Canvas canvas) {
        textPaint.setTextSize(dp(14));
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT);
        float textWidth = dragGhostLabel.length() == 0 ? 0 : textPaint.measureText(dragGhostLabel);
        float width = Math.min(getWidth() - dp(8), dp(46) + textWidth);
        float height = dp(42);
        float left =
                Util.clamp(
                        dragGhostX - width / 2f,
                        dp(4),
                        Math.max(dp(4), getWidth() - width - dp(4)));
        float top = dragGhostY - height - dp(18);
        if (top < dp(4)) {
            top = dragGhostY + dp(18);
        }
        top = Util.clamp(top, dp(4), Math.max(dp(4), getHeight() - height - dp(4)));
        RectF rect = new RectF(left, top, left + width, top + height);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.shadow);
        canvas.drawRoundRect(
                new RectF(rect.left, rect.top + dp(2), rect.right, rect.bottom + dp(2)),
                dp(12),
                dp(12),
                paint);
        paint.setColor(theme.popupBg);
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        paint.setColor(Util.withAlpha(theme.accent, 80));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        IconDrawer.draw(
                canvas,
                dragGhostIcon,
                rect.left + dp(22),
                rect.centerY(),
                dp(21),
                paint,
                theme.accent,
                false);
        if (dragGhostLabel.length() > 0) {
            textPaint.setColor(theme.popupText);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setFakeBoldText(false);
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(dragGhostLabel, rect.left + dp(40), baseline, textPaint);
        }
    }

    private void drawPreview(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.shadow);
        RectF shadow = new RectF(previewRect);
        shadow.offset(0, dp(2));
        canvas.drawRoundRect(shadow, dp(12), dp(12), paint);

        paint.setColor(theme.popupBg);
        canvas.drawRoundRect(previewRect, dp(12), dp(12), paint);

        textPaint.setColor(theme.popupText);
        float previewTextSize =
                Math.min(previewText.length() > 2 ? dp(22) : dp(28), previewRect.height() * 0.62f);
        textPaint.setTextSize(previewTextSize);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(false);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float baseline = previewRect.centerY() - (metrics.ascent + metrics.descent) / 2f;
        textPaint.setTypeface(
                com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                        getContext(), android.graphics.Typeface.DEFAULT, previewText));
        canvas.drawText(previewText, previewRect.centerX(), baseline, textPaint);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT);
    }

    private void drawAlternatives(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.shadow);
        RectF shadow = new RectF(alternativesRect);
        shadow.offset(0, dp(2));
        canvas.drawRoundRect(shadow, dp(14), dp(14), paint);

        paint.setColor(theme.popupBg);
        canvas.drawRoundRect(alternativesRect, dp(14), dp(14), paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(alternativeTextSize > 0 ? alternativeTextSize : dp(22));
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float contentLeft = alternativesRect.left + alternativePadding;
        float contentTop = alternativesRect.top + alternativePadding;
        for (int i = 0; i < alternativeCount; i++) {
            int column = i % alternativeColumns;
            int row = i / alternativeColumns;
            float cellLeft = contentLeft + column * alternativeCellWidth;
            float cellTop = contentTop + row * alternativeCellHeight;
            RectF item =
                    new RectF(
                            cellLeft,
                            cellTop,
                            cellLeft + alternativeCellWidth,
                            cellTop + alternativeCellHeight);
            if (i == selectedAlternative) {
                float inset = dp(4);
                float size = Math.min(item.width(), item.height()) - inset * 2f;
                float cx = item.centerX();
                float cy = item.centerY();
                paint.setColor(theme.accent);
                canvas.drawRoundRect(
                        new RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f),
                        size / 2f,
                        size / 2f,
                        paint);
                textPaint.setColor(theme.accentText);
            } else {
                textPaint.setColor(theme.popupText);
            }
            String value = alternatives[i] == null ? "" : alternatives[i];
            float baseline = item.centerY() - (metrics.ascent + metrics.descent) / 2f;
            textPaint.setTypeface(
                    com.elgabo45.multikeyboard.util.GlyphFallback.pick(
                            getContext(), android.graphics.Typeface.DEFAULT, value));
            canvas.drawText(value, item.centerX(), baseline, textPaint);
        }
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT);
    }
}
