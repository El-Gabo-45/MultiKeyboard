package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small monochrome line icons drawn on canvas (compatible with API 19). */
public class IconView extends View {

    public static final int KEYBOARD = 0;
    public static final int GLOBE = 1;
    public static final int SLIDERS = 2;
    public static final int PALETTE = 3;
    public static final int CHECK = 4;
    public static final int GRID = 5;
    public static final int TOOLBAR = 6;
    public static final int SMILEY = 7;
    public static final int CLIPBOARD = 8;
    public static final int JAPANESE = 9;
    public static final int CHINESE = 10;
    public static final int BOOK = 11;
    public static final int SHIELD = 12;
    public static final int INFO = 13;
    public static final int BACK = 14;
    public static final int UP = 15;
    public static final int DOWN = 16;
    public static final int TRASH = 17;
    public static final int PLUS = 18;

    private int type;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public IconView(Context context) {
        super(context);
        init();
    }

    public IconView(Context context, int type) {
        super(context);
        this.type = type;
        init();
    }

    private void init() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        glyph.setTextAlign(Paint.Align.CENTER);
        glyph.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    }

    public void setType(int type) {
        this.type = type;
        invalidate();
    }

    public void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        glyph.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h);
        if (s <= 0) {
            return;
        }
        float cx = w / 2f;
        float cy = h / 2f;
        stroke.setStrokeWidth(Math.max(1f, s * 0.075f));
        glyph.setTextSize(s * 0.86f);
        switch (type) {
            case KEYBOARD:
                {
                    rect.set(cx - 0.42f * s, cy - 0.30f * s, cx + 0.42f * s, cy + 0.30f * s);
                    canvas.drawRoundRect(rect, 0.10f * s, 0.10f * s, stroke);
                    for (int i = 0; i < 4; i++) {
                        canvas.drawCircle(
                                cx + (i - 1.5f) * 0.16f * s, cy - 0.08f * s, 0.035f * s, fill);
                    }
                    canvas.drawLine(
                            cx - 0.20f * s, cy + 0.14f * s, cx + 0.20f * s, cy + 0.14f * s, stroke);
                    break;
                }
            case GLOBE:
                {
                    canvas.drawCircle(cx, cy, 0.38f * s, stroke);
                    rect.set(cx - 0.17f * s, cy - 0.38f * s, cx + 0.17f * s, cy + 0.38f * s);
                    canvas.drawOval(rect, stroke);
                    canvas.drawLine(
                            cx - 0.35f * s, cy - 0.14f * s, cx + 0.35f * s, cy - 0.14f * s, stroke);
                    canvas.drawLine(
                            cx - 0.35f * s, cy + 0.14f * s, cx + 0.35f * s, cy + 0.14f * s, stroke);
                    break;
                }
            case SLIDERS:
                {
                    float[] ys = new float[] {cy - 0.26f * s, cy, cy + 0.26f * s};
                    float[] ks = new float[] {cx - 0.16f * s, cx + 0.18f * s, cx - 0.04f * s};
                    for (int i = 0; i < 3; i++) {
                        canvas.drawLine(cx - 0.38f * s, ys[i], cx + 0.38f * s, ys[i], stroke);
                        canvas.drawCircle(ks[i], ys[i], 0.075f * s, fill);
                    }
                    break;
                }
            case PALETTE:
                {
                    canvas.drawCircle(cx, cy, 0.39f * s, stroke);
                    canvas.drawCircle(cx + 0.16f * s, cy - 0.15f * s, 0.045f * s, fill);
                    canvas.drawCircle(cx - 0.16f * s, cy - 0.18f * s, 0.045f * s, fill);
                    canvas.drawCircle(cx - 0.19f * s, cy + 0.09f * s, 0.045f * s, fill);
                    canvas.drawCircle(cx - 0.02f * s, cy + 0.22f * s, 0.045f * s, fill);
                    break;
                }
            case CHECK:
                {
                    Path path = new Path();
                    path.moveTo(cx - 0.36f * s, cy + 0.02f * s);
                    path.lineTo(cx - 0.10f * s, cy + 0.26f * s);
                    path.lineTo(cx + 0.40f * s, cy - 0.28f * s);
                    canvas.drawPath(path, stroke);
                    break;
                }
            case GRID:
                {
                    float half = 0.085f * s;
                    float radius = 0.035f * s;
                    for (int row = 0; row < 2; row++) {
                        for (int col = 0; col < 3; col++) {
                            float x = cx + (col - 1) * 0.27f * s;
                            float y = cy + (row == 0 ? -0.17f : 0.17f) * s;
                            rect.set(x - half, y - half, x + half, y + half);
                            canvas.drawRoundRect(rect, radius, radius, stroke);
                        }
                    }
                    break;
                }
            case TOOLBAR:
                {
                    rect.set(cx - 0.40f * s, cy - 0.36f * s, cx + 0.40f * s, cy - 0.10f * s);
                    canvas.drawRoundRect(rect, 0.08f * s, 0.08f * s, stroke);
                    for (int i = 0; i < 3; i++) {
                        canvas.drawCircle(
                                cx + (i - 1) * 0.22f * s, cy + 0.18f * s, 0.045f * s, fill);
                    }
                    break;
                }
            case SMILEY:
                {
                    canvas.drawCircle(cx, cy, 0.40f * s, stroke);
                    canvas.drawCircle(cx - 0.14f * s, cy - 0.11f * s, 0.042f * s, fill);
                    canvas.drawCircle(cx + 0.14f * s, cy - 0.11f * s, 0.042f * s, fill);
                    rect.set(cx - 0.22f * s, cy - 0.12f * s, cx + 0.22f * s, cy + 0.25f * s);
                    canvas.drawArc(rect, 20, 140, false, stroke);
                    break;
                }
            case CLIPBOARD:
                {
                    rect.set(cx - 0.30f * s, cy - 0.34f * s, cx + 0.30f * s, cy + 0.40f * s);
                    canvas.drawRoundRect(rect, 0.07f * s, 0.07f * s, stroke);
                    rect.set(cx - 0.13f * s, cy - 0.44f * s, cx + 0.13f * s, cy - 0.25f * s);
                    canvas.drawRoundRect(rect, 0.05f * s, 0.05f * s, stroke);
                    canvas.drawLine(
                            cx - 0.16f * s, cy - 0.02f * s, cx + 0.16f * s, cy - 0.02f * s, stroke);
                    canvas.drawLine(
                            cx - 0.16f * s, cy + 0.17f * s, cx + 0.16f * s, cy + 0.17f * s, stroke);
                    break;
                }
            case JAPANESE:
                {
                    canvas.drawText("\u3042", cx, cy + 0.30f * s, glyph);
                    break;
                }
            case CHINESE:
                {
                    canvas.drawText("\u6587", cx, cy + 0.30f * s, glyph);
                    break;
                }
            case BOOK:
                {
                    Path left = new Path();
                    left.moveTo(cx, cy - 0.24f * s);
                    left.lineTo(cx - 0.38f * s, cy - 0.32f * s);
                    left.lineTo(cx - 0.38f * s, cy + 0.26f * s);
                    left.lineTo(cx, cy + 0.34f * s);
                    left.close();
                    canvas.drawPath(left, stroke);
                    Path right = new Path();
                    right.moveTo(cx, cy - 0.24f * s);
                    right.lineTo(cx + 0.38f * s, cy - 0.32f * s);
                    right.lineTo(cx + 0.38f * s, cy + 0.26f * s);
                    right.lineTo(cx, cy + 0.34f * s);
                    right.close();
                    canvas.drawPath(right, stroke);
                    canvas.drawLine(cx, cy - 0.24f * s, cx, cy + 0.34f * s, stroke);
                    break;
                }
            case SHIELD:
                {
                    Path path = new Path();
                    path.moveTo(cx, cy - 0.40f * s);
                    path.lineTo(cx + 0.32f * s, cy - 0.26f * s);
                    path.lineTo(cx + 0.30f * s, cy + 0.05f * s);
                    path.quadTo(cx + 0.25f * s, cy + 0.28f * s, cx, cy + 0.42f * s);
                    path.quadTo(cx - 0.25f * s, cy + 0.28f * s, cx - 0.30f * s, cy + 0.05f * s);
                    path.lineTo(cx - 0.32f * s, cy - 0.26f * s);
                    path.close();
                    canvas.drawPath(path, stroke);
                    canvas.drawLine(
                            cx - 0.12f * s, cy + 0.02f * s, cx - 0.02f * s, cy + 0.13f * s, stroke);
                    canvas.drawLine(
                            cx - 0.02f * s, cy + 0.13f * s, cx + 0.16f * s, cy - 0.10f * s, stroke);
                    break;
                }
            case INFO:
                {
                    canvas.drawCircle(cx, cy, 0.40f * s, stroke);
                    canvas.drawCircle(cx, cy - 0.17f * s, 0.045f * s, fill);
                    canvas.drawLine(cx, cy - 0.02f * s, cx, cy + 0.22f * s, stroke);
                    break;
                }
            case BACK:
                {
                    canvas.drawLine(cx + 0.18f * s, cy, cx - 0.20f * s, cy, stroke);
                    Path path = new Path();
                    path.moveTo(cx - 0.02f * s, cy - 0.20f * s);
                    path.lineTo(cx - 0.22f * s, cy);
                    path.lineTo(cx - 0.02f * s, cy + 0.20f * s);
                    canvas.drawPath(path, stroke);
                    break;
                }
            case UP:
                {
                    Path path = new Path();
                    path.moveTo(cx - 0.22f * s, cy + 0.12f * s);
                    path.lineTo(cx, cy - 0.14f * s);
                    path.lineTo(cx + 0.22f * s, cy + 0.12f * s);
                    canvas.drawPath(path, stroke);
                    break;
                }
            case DOWN:
                {
                    Path path = new Path();
                    path.moveTo(cx - 0.22f * s, cy - 0.12f * s);
                    path.lineTo(cx, cy + 0.14f * s);
                    path.lineTo(cx + 0.22f * s, cy - 0.12f * s);
                    canvas.drawPath(path, stroke);
                    break;
                }
            case TRASH:
                {
                    canvas.drawLine(
                            cx - 0.30f * s, cy - 0.22f * s, cx + 0.30f * s, cy - 0.22f * s, stroke);
                    canvas.drawLine(
                            cx - 0.11f * s, cy - 0.32f * s, cx + 0.11f * s, cy - 0.32f * s, stroke);
                    Path body = new Path();
                    body.moveTo(cx - 0.23f * s, cy - 0.18f * s);
                    body.lineTo(cx - 0.17f * s, cy + 0.32f * s);
                    body.lineTo(cx + 0.17f * s, cy + 0.32f * s);
                    body.lineTo(cx + 0.23f * s, cy - 0.18f * s);
                    canvas.drawPath(body, stroke);
                    canvas.drawLine(
                            cx - 0.07f * s, cy - 0.05f * s, cx - 0.05f * s, cy + 0.19f * s, stroke);
                    canvas.drawLine(
                            cx + 0.07f * s, cy - 0.05f * s, cx + 0.05f * s, cy + 0.19f * s, stroke);
                    break;
                }
            case PLUS:
                {
                    canvas.drawLine(cx - 0.30f * s, cy, cx + 0.30f * s, cy, stroke);
                    canvas.drawLine(cx, cy - 0.30f * s, cx, cy + 0.30f * s, stroke);
                    break;
                }
            default:
                break;
        }
    }
}
