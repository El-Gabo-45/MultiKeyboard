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
    private final RectF alternativesRect = new RectF();
    private float alternativeItemWidth;
    private float alternativeTextSize;
    private int alternativeCount;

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
        selectedAlternative = 0;

        alternativeTextSize = dp(23);
        textPaint.setTextSize(alternativeTextSize);
        float itemWidth = dp(38);
        for (String value : values) {
            itemWidth = Math.max(itemWidth, textPaint.measureText(value) + dp(18));
        }
        alternativeItemWidth = itemWidth;
        float total = itemWidth * values.length;
        float maxWidth = Math.max(dp(120), getWidth() - dp(8));
        if (total > maxWidth) {
            alternativeItemWidth = maxWidth / values.length;
            total = maxWidth;
            alternativeTextSize = Math.max(dp(13),
                    Math.min(dp(23), alternativeItemWidth * 0.72f));
        }
        float gap = dp(7);
        float height = dp(52);
        float above = keyRect.top - dp(2) - gap;
        float top;
        if (above >= dp(30)) {
            height = Math.min(height, above);
            gap = Math.min(gap, Math.max(dp(2), keyRect.top - dp(2) - height));
            top = keyRect.top - height - gap;
        } else {
            height = dp(44);
            top = keyRect.bottom + gap;
        }
        float left = keyRect.centerX() - total / 2f;
        left = Util.clamp(left, dp(4), Math.max(dp(4), getWidth() - total - dp(4)));
        alternativesRect.set(left, top, left + total, top + height);
        invalidate();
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

    public boolean isShowingAlternatives() {
        return alternativesVisible;
    }

    public int alternativeIndexAt(float x) {
        if (!alternativesVisible || alternativeItemWidth <= 0) {
            return -1;
        }
        int index = (int) ((x - alternativesRect.left) / alternativeItemWidth);
        if (index < 0 || index >= alternativeCount) {
            return -1;
        }
        return index;
    }

    public void hide() {
        previewVisible = false;
        alternativesVisible = false;
        alternatives = new String[0];
        selectedAlternative = -1;
        invalidate();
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
        float previewTextSize = Math.min(previewText.length() > 2 ? dp(22) : dp(28),
                previewRect.height() * 0.62f);
        textPaint.setTextSize(previewTextSize);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(false);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float baseline = previewRect.centerY() - (metrics.ascent + metrics.descent) / 2f;
        canvas.drawText(previewText, previewRect.centerX(), baseline, textPaint);
    }

    private void drawAlternatives(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.shadow);
        RectF shadow = new RectF(alternativesRect);
        shadow.offset(0, dp(2));
        canvas.drawRoundRect(shadow, dp(12), dp(12), paint);

        paint.setColor(theme.popupBg);
        canvas.drawRoundRect(alternativesRect, dp(12), dp(12), paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        float altSize = alternativeTextSize > 0 ? alternativeTextSize : dp(23);
        altSize = Math.min(altSize, alternativesRect.height() * 0.58f);
        textPaint.setTextSize(altSize);
        for (int i = 0; i < alternativeCount; i++) {
            float left = alternativesRect.left + i * alternativeItemWidth;
            RectF item = new RectF(left, alternativesRect.top,
                    left + alternativeItemWidth, alternativesRect.bottom);
            if (i == selectedAlternative) {
                paint.setColor(Util.withAlpha(theme.accent, 40));
                canvas.drawRoundRect(item, dp(10), dp(10), paint);
                textPaint.setColor(theme.accent);
            } else {
                textPaint.setColor(theme.popupText);
            }
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = item.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(alternatives[i], item.centerX(), baseline, textPaint);
        }
    }
}
