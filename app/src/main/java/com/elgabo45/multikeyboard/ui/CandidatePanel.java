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
    private Theme theme;
    private Listener listener;
    private final List<String> candidates = new ArrayList<String>();
    private final List<RectF> cells = new ArrayList<RectF>();
    private final RectF headerRect = new RectF();
    private final RectF collapseRect = new RectF();
    private String reading = "";
    private int pressedCell = -1;
    private boolean collapsePressed;

    public CandidatePanel(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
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
        if (w <= 0 || h <= 0) {
            return;
        }
        float headerH = dp(30);
        headerRect.set(0, 0, w, headerH);
        float buttonW = dp(52);
        collapseRect.set(w - buttonW - dp(6), dp(3), w - dp(6), headerH - dp(3));
        float gridTop = headerH + dp(2);
        float gridHeight = Math.max(1f, h - gridTop - dp(3));
        float minRow = dp(46);
        int rows = Math.max(2, Math.min(6, (int) (gridHeight / minRow)));
        float rowH = gridHeight / rows;
        float side = dp(3);
        float gap = dp(4);
        float cellW = (w - side * 2 - gap * (COLUMNS - 1)) / COLUMNS;
        int maxCells = rows * COLUMNS;
        for (int i = 0; i < maxCells && i < candidates.size(); i++) {
            int row = i / COLUMNS;
            int col = i % COLUMNS;
            float left = side + col * (cellW + gap);
            float top = gridTop + row * rowH + gap / 2f;
            float right = left + cellW;
            float bottom = gridTop + (row + 1) * rowH - gap / 2f;
            cells.add(new RectF(left, top, right, bottom));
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

        paint.setColor(theme.divider);
        canvas.drawRect(0, headerRect.bottom, getWidth(), headerRect.bottom + dp(1), paint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setFakeBoldText(false);
        textPaint.setTextSize(dp(13));
        textPaint.setColor(theme.barText);
        Paint.FontMetrics headerMetrics = textPaint.getFontMetrics();
        String label = reading.length() > 0 ? "\u300c" + reading + "\u300d" : "\u5019\u88dc";
        float headerBaseline = headerRect.centerY()
                - (headerMetrics.ascent + headerMetrics.descent) / 2f;
        canvas.drawText(TextUtils.ellipsize(label, textPaint,
                        Math.max(0, collapseRect.left - dp(12)), TextUtils.TruncateAt.END).toString(),
                dp(10), headerBaseline, textPaint);

        paint.setColor(collapsePressed ? theme.keyPressedBg : theme.specialKeyBg);
        canvas.drawRoundRect(collapseRect, dp(8), dp(8), paint);
        paint.setColor(collapsePressed ? theme.accent : theme.specialKeyText);
        IconDrawer.draw(canvas, Key.TYPE_HIDE, collapseRect.centerX(), collapseRect.centerY(),
                dp(16), paint, collapsePressed ? theme.accent : theme.specialKeyText, false);

        for (int i = 0; i < cells.size(); i++) {
            RectF cell = cells.get(i);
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
            String shown = TextUtils.ellipsize(word, textPaint, available,
                    TextUtils.TruncateAt.END).toString();
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = cell.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(shown, cell.centerX(), baseline, textPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                collapsePressed = collapseRect.contains(event.getX(), event.getY());
                pressedCell = collapsePressed ? -1 : cellAt(event.getX(), event.getY());
                invalidate();
                return collapsePressed || pressedCell >= 0;
            case MotionEvent.ACTION_MOVE:
                boolean overCollapse = collapseRect.contains(event.getX(), event.getY());
                int overCell = overCollapse ? -1 : cellAt(event.getX(), event.getY());
                if (overCollapse != collapsePressed || overCell != pressedCell) {
                    collapsePressed = overCollapse;
                    pressedCell = overCell;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (collapsePressed && collapseRect.contains(event.getX(), event.getY())) {
                    collapsePressed = false;
                    pressedCell = -1;
                    invalidate();
                    if (listener != null) {
                        listener.onCollapse();
                    }
                    return true;
                }
                int cell = cellAt(event.getX(), event.getY());
                if (!collapsePressed && cell >= 0 && cell == pressedCell && cell < candidates.size()) {
                    String value = candidates.get(cell);
                    collapsePressed = false;
                    pressedCell = -1;
                    invalidate();
                    if (listener != null) {
                        listener.onCandidateSelected(value);
                    }
                    return true;
                }
                collapsePressed = false;
                pressedCell = -1;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                collapsePressed = false;
                pressedCell = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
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
