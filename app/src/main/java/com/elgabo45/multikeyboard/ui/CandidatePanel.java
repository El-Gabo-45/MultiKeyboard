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
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.List;

/** Expanded Japanese conversion grid shown in place of the keyboard. */
public class CandidatePanel extends View {

    public interface Listener {
        void onCandidateSelected(String candidate);

        void onCollapse();
    }

    private static final int COLUMNS = 4;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final float touchSlop;
    private Theme theme;
    private Listener listener;
    private final List<String> candidates = new ArrayList<String>();
    private final List<RectF> cells = new ArrayList<RectF>();
    private final RectF headerRect = new RectF();
    private final RectF collapseRect = new RectF();
    private final RectF gridViewport = new RectF();
    private final Scroller scroller;
    private VelocityTracker velocityTracker;
    private String reading = "";
    private int pressedCell = -1;
    private boolean collapsePressed;
    private int scrollY;
    private int maxScroll;
    private float downX;
    private float downY;
    private float lastTouchY;
    private int scrollStartY;
    private boolean dragging;

    public CandidatePanel(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        scroller = new Scroller(context);
        setWillNotDraw(false);
        setBackgroundColor(0x00000000);
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setData(String reading, List<String> values) {
        this.reading = reading == null ? "" : reading;
        candidates.clear();
        if (values != null) {
            for (int i = 0; i < values.size(); i++) {
                String value = values.get(i);
                if (value != null && value.length() > 0) {
                    candidates.add(value);
                }
            }
        }
        pressedCell = -1;
        collapsePressed = false;
        dragging = false;
        scrollY = 0;
        if (scroller != null) {
            scroller.forceFinished(true);
        }
        layoutCells(getWidth(), getHeight());
        invalidate();
    }

    public List<String> getCandidates() {
        return candidates;
    }

    private float dp(float value) {
        return value * density;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutCells(w, h);
    }

    private void layoutCells(int w, int h) {
        cells.clear();
        maxScroll = 0;
        if (w <= 0 || h <= 0) {
            return;
        }
        float headerH = dp(30);
        headerRect.set(0, 0, w, headerH);
        float buttonW = dp(52);
        collapseRect.set(w - buttonW - dp(6), dp(3), w - dp(6), headerH - dp(3));
        float gridTop = headerH + dp(2);
        float gridBottom = Math.max(gridTop, h - dp(3));
        gridViewport.set(0, gridTop, w, gridBottom);

        float rowH = dp(50);
        float side = dp(3);
        float gap = dp(4);
        float cellW = (w - side * 2 - gap * (COLUMNS - 1)) / COLUMNS;
        int count = candidates.size();
        for (int i = 0; i < count; i++) {
            int row = i / COLUMNS;
            int col = i % COLUMNS;
            float left = side + col * (cellW + gap);
            float top = gridTop + row * rowH + gap / 2f;
            float right = left + cellW;
            float bottom = gridTop + (row + 1) * rowH - gap / 2f;
            cells.add(new RectF(left, top, right, bottom));
        }
        int rows = (count + COLUMNS - 1) / COLUMNS;
        float contentHeight = rows * rowH + gap;
        float viewportHeight = gridBottom - gridTop;
        maxScroll = Math.max(0, Math.round(contentHeight - viewportHeight));
        scrollY = Util.clamp(scrollY, 0, maxScroll);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            int nextY = Util.clamp(scroller.getCurrY(), 0, maxScroll);
            if (nextY != scrollY) {
                scrollY = nextY;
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
        paint.setColor(theme.keyboardBg);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);

        // Draw the scrollable candidate grid first, clipped below the header.
        canvas.save();
        canvas.clipRect(0, gridViewport.top, getWidth(), gridViewport.bottom);
        canvas.translate(0, -scrollY);
        for (int i = 0; i < cells.size(); i++) {
            RectF cell = cells.get(i);
            if (cell.bottom < gridViewport.top + scrollY
                    || cell.top > gridViewport.bottom + scrollY) {
                continue;
            }
            paint.setColor(i == pressedCell ? theme.keyPressedBg : theme.keyBg);
            canvas.drawRoundRect(cell, dp(8), dp(8), paint);
            if (i == pressedCell) {
                paint.setColor(Util.withAlpha(theme.accent, 60));
                canvas.drawRoundRect(cell, dp(8), dp(8), paint);
            }
            String word = candidates.get(i);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(dp(17));
            textPaint.setColor(theme.keyText);
            float available = Math.max(0, cell.width() - dp(10));
            float width = textPaint.measureText(word);
            if (width > available && available > 0) {
                float scaled = dp(17) * available / width;
                textPaint.setTextSize(Math.max(dp(11), scaled));
            }
            String shown =
                    TextUtils.ellipsize(word, textPaint, available, TextUtils.TruncateAt.END)
                            .toString();
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = cell.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(shown, cell.centerX(), baseline, textPaint);
        }
        canvas.restore();

        // Header bar with reading and collapse button.
        paint.setColor(theme.keyboardBg);
        canvas.drawRect(0, 0, getWidth(), headerRect.bottom, paint);
        paint.setColor(theme.divider);
        canvas.drawRect(0, headerRect.bottom, getWidth(), headerRect.bottom + dp(1), paint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setFakeBoldText(false);
        textPaint.setTextSize(dp(13));
        textPaint.setColor(theme.barText);
        Paint.FontMetrics headerMetrics = textPaint.getFontMetrics();
        String label = reading.length() > 0 ? "\u300c" + reading + "\u300d" : "\u5019\u88dc";
        float headerBaseline =
                headerRect.centerY() - (headerMetrics.ascent + headerMetrics.descent) / 2f;
        canvas.drawText(
                TextUtils.ellipsize(
                                label,
                                textPaint,
                                Math.max(0, collapseRect.left - dp(12)),
                                TextUtils.TruncateAt.END)
                        .toString(),
                dp(10),
                headerBaseline,
                textPaint);

        paint.setColor(collapsePressed ? theme.keyPressedBg : theme.specialKeyBg);
        canvas.drawRoundRect(collapseRect, dp(8), dp(8), paint);
        IconDrawer.draw(
                canvas,
                Key.TYPE_HIDE,
                collapseRect.centerX(),
                collapseRect.centerY(),
                dp(16),
                paint,
                collapsePressed ? theme.accent : theme.specialKeyText,
                false);

        // Slim scroll indicator when more candidates exist below the fold.
        if (maxScroll > 0) {
            float trackTop = gridViewport.top + dp(4);
            float trackBottom = gridViewport.bottom - dp(4);
            float trackH = Math.max(1f, trackBottom - trackTop);
            float thumbH = Math.max(dp(26), trackH * trackH / (trackH + maxScroll));
            float fraction = maxScroll > 0 ? (float) scrollY / (float) maxScroll : 0f;
            float thumbTop = trackTop + (trackH - thumbH) * fraction;
            paint.setColor(Util.withAlpha(theme.barText, 150));
            canvas.drawRoundRect(
                    new RectF(getWidth() - dp(4), thumbTop, getWidth() - dp(2), thumbTop + thumbH),
                    dp(1),
                    dp(1),
                    paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                scroller.forceFinished(true);
                downX = event.getX();
                downY = event.getY();
                lastTouchY = downY;
                scrollStartY = scrollY;
                dragging = false;
                collapsePressed = collapseRect.contains(downX, downY);
                pressedCell = collapsePressed ? -1 : cellAt(downX, downY + scrollY);
                if (velocityTracker == null) {
                    velocityTracker = VelocityTracker.obtain();
                } else {
                    velocityTracker.clear();
                }
                velocityTracker.addMovement(event);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (velocityTracker != null) {
                    velocityTracker.addMovement(event);
                }
                if (collapsePressed) {
                    collapsePressed = collapseRect.contains(event.getX(), event.getY());
                    invalidate();
                    return true;
                }
                float dy = event.getY() - downY;
                float dx = event.getX() - downX;
                if (!dragging && Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                    dragging = true;
                    pressedCell = -1;
                    lastTouchY = event.getY();
                    invalidate();
                    return true;
                }
                if (dragging) {
                    int delta = Math.round(lastTouchY - event.getY());
                    lastTouchY = event.getY();
                    int next = Util.clamp(scrollY + delta, 0, maxScroll);
                    if (next != scrollY) {
                        scrollY = next;
                        invalidate();
                    }
                    return true;
                }
                int overCell = cellAt(event.getX(), event.getY() + scrollY);
                if (overCell != pressedCell) {
                    pressedCell = overCell;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    int velocityY = 0;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000);
                        velocityY = Math.round(velocityTracker.getYVelocity());
                    }
                    dragging = false;
                    collapsePressed = false;
                    pressedCell = -1;
                    if (maxScroll > 0 && Math.abs(velocityY) > dp(80)) {
                        scroller.fling(0, scrollY, 0, -velocityY, 0, 0, 0, maxScroll);
                        postInvalidateOnAnimation();
                    }
                    invalidate();
                    recycleVelocityTracker();
                    return true;
                }
                if (collapsePressed && collapseRect.contains(event.getX(), event.getY())) {
                    collapsePressed = false;
                    pressedCell = -1;
                    invalidate();
                    recycleVelocityTracker();
                    if (listener != null) {
                        listener.onCollapse();
                    }
                    return true;
                }
                int cell = cellAt(event.getX(), event.getY() + scrollY);
                if (!collapsePressed
                        && cell >= 0
                        && cell == pressedCell
                        && cell < candidates.size()) {
                    String value = candidates.get(cell);
                    collapsePressed = false;
                    pressedCell = -1;
                    invalidate();
                    recycleVelocityTracker();
                    if (listener != null) {
                        listener.onCandidateSelected(value);
                    }
                    return true;
                }
                collapsePressed = false;
                pressedCell = -1;
                invalidate();
                recycleVelocityTracker();
                return true;
            case MotionEvent.ACTION_CANCEL:
                collapsePressed = false;
                pressedCell = -1;
                dragging = false;
                invalidate();
                recycleVelocityTracker();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private int cellAt(float x, float y) {
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).contains(x, y)) {
                return i;
            }
        }
        return -1;
    }
}
