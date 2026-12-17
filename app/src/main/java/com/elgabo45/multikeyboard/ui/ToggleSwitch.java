package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Material-style pill switch drawn without support libraries (API 19 safe). */
public class ToggleSwitch extends View {

    private boolean checked;
    private int trackOn;
    private int thumbOn;
    private int trackOff;
    private int thumbOff;
    private int outlineOff;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public ToggleSwitch(Context context) {
        super(context);
    }

    public void setColors(int trackOn, int thumbOn, int trackOff, int thumbOff, int outlineOff) {
        this.trackOn = trackOn;
        this.thumbOn = thumbOn;
        this.trackOff = trackOff;
        this.thumbOff = thumbOff;
        this.outlineOff = outlineOff;
        invalidate();
    }

    public void setChecked(boolean checked) {
        if (this.checked != checked) {
            this.checked = checked;
            invalidate();
        }
    }

    public boolean isChecked() {
        return checked;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float insetY = h * 0.09f;
        float radius = (h - insetY * 2f) / 2f;
        rect.set(1f, insetY, w - 1f, h - insetY);

        if (checked) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackOn);
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setColor(thumbOn);
            canvas.drawCircle(w - radius - 1f, h / 2f, radius * 0.68f, paint);
        } else {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackOff);
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, h * 0.045f));
            paint.setColor(outlineOff);
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(thumbOff);
            canvas.drawCircle(radius + 1f, h / 2f, radius * 0.56f, paint);
        }
    }
}
