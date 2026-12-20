package com.elgabo45.multikeyboard.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import com.elgabo45.multikeyboard.input.Key;

/** Hand-drawn icons keep the APK tiny and consistent on API 19. */
public final class IconDrawer {

    private IconDrawer() {}

    public static void draw(
            Canvas canvas,
            int type,
            float cx,
            float cy,
            float size,
            Paint paint,
            int color,
            boolean active) {
        paint.setAntiAlias(true);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.6f, size * 0.075f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        float s = size * 0.5f;
        switch (type) {
            case Key.TYPE_SHIFT:
                drawShift(canvas, cx, cy, s, paint, active);
                break;
            case Key.TYPE_BACKSPACE:
                drawBackspace(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_ENTER:
                drawEnter(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_LANG:
                drawGlobe(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_EMOJI:
                drawSmiley(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_SETTINGS:
                drawGear(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_HIDE:
                drawHide(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_CLIPBOARD:
                drawClipboard(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_UNDO:
                drawUndo(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_MENU:
                drawMenu(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_EDIT:
                drawEdit(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_RESIZE:
                drawResize(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_CHEVRON_UP:
                drawChevronUp(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_BACK:
                drawBack(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_TRASH:
                drawTrash(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_PIN:
                drawPin(canvas, cx, cy, s, paint, active);
                break;
            case Key.TYPE_ONE_HANDED:
                drawOneHanded(canvas, cx, cy, s, paint, active);
                break;
            case Key.TYPE_CHECK:
                drawCheck(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_THEME:
                drawTheme(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_GIF:
                drawGif(canvas, cx, cy, s, paint);
                break;
            case Key.TYPE_STICKER:
                drawSticker(canvas, cx, cy, s, paint);
                break;
            default:
                break;
        }
    }

    private static void drawShift(Canvas c, float cx, float cy, float s, Paint p, boolean active) {
        Path path = new Path();
        path.moveTo(cx, cy - s * 0.62f);
        path.lineTo(cx - s * 0.62f, cy + s * 0.08f);
        path.lineTo(cx - s * 0.24f, cy + s * 0.08f);
        path.lineTo(cx - s * 0.24f, cy + s * 0.58f);
        path.lineTo(cx + s * 0.24f, cy + s * 0.58f);
        path.lineTo(cx + s * 0.24f, cy + s * 0.08f);
        path.lineTo(cx + s * 0.62f, cy + s * 0.08f);
        path.close();
        if (active) {
            p.setStyle(Paint.Style.FILL);
            c.drawPath(path, p);
        } else {
            p.setStyle(Paint.Style.STROKE);
            c.drawPath(path, p);
        }
    }

    private static void drawBackspace(Canvas c, float cx, float cy, float s, Paint p) {
        Path path = new Path();
        path.moveTo(cx - s * 0.78f, cy);
        path.lineTo(cx - s * 0.18f, cy - s * 0.62f);
        path.lineTo(cx + s * 0.78f, cy - s * 0.62f);
        path.lineTo(cx + s * 0.78f, cy + s * 0.62f);
        path.lineTo(cx - s * 0.18f, cy + s * 0.62f);
        path.close();
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(path, p);
        c.drawLine(cx - s * 0.05f, cy - s * 0.26f, cx + s * 0.42f, cy + s * 0.26f, p);
        c.drawLine(cx + s * 0.42f, cy - s * 0.26f, cx - s * 0.05f, cy + s * 0.26f, p);
    }

    private static void drawEnter(Canvas c, float cx, float cy, float s, Paint p) {
        Path path = new Path();
        path.moveTo(cx + s * 0.55f, cy - s * 0.55f);
        path.lineTo(cx + s * 0.55f, cy + s * 0.22f);
        path.lineTo(cx - s * 0.62f, cy + s * 0.22f);
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(path, p);
        Path arrow = new Path();
        arrow.moveTo(cx - s * 0.28f, cy - s * 0.08f);
        arrow.lineTo(cx - s * 0.68f, cy + s * 0.22f);
        arrow.lineTo(cx - s * 0.28f, cy + s * 0.52f);
        c.drawPath(arrow, p);
    }

    private static void drawGlobe(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        RectF oval = new RectF(cx - s * 0.72f, cy - s * 0.72f, cx + s * 0.72f, cy + s * 0.72f);
        c.drawOval(oval, p);
        c.drawLine(cx - s * 0.72f, cy, cx + s * 0.72f, cy, p);
        RectF inner = new RectF(cx - s * 0.30f, cy - s * 0.72f, cx + s * 0.30f, cy + s * 0.72f);
        c.drawOval(inner, p);
    }

    private static void drawSmiley(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        c.drawCircle(cx, cy, s * 0.72f, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - s * 0.25f, cy - s * 0.18f, s * 0.08f, p);
        c.drawCircle(cx + s * 0.25f, cy - s * 0.18f, s * 0.08f, p);
        p.setStyle(Paint.Style.STROKE);
        RectF mouth = new RectF(cx - s * 0.34f, cy - s * 0.05f, cx + s * 0.34f, cy + s * 0.42f);
        c.drawArc(mouth, 20f, 140f, false, p);
    }

    private static void drawGear(Canvas c, float cx, float cy, float s, Paint p) {
        // Sliders icon (settings).
        p.setStyle(Paint.Style.STROKE);
        float left = cx - s * 0.72f;
        float right = cx + s * 0.72f;
        float[] ys = {cy - s * 0.42f, cy, cy + s * 0.42f};
        float[] knobs = {cx + s * 0.18f, cx - s * 0.22f, cx + s * 0.32f};
        for (int i = 0; i < ys.length; i++) {
            float y = ys[i];
            c.drawLine(left, y, right, y, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(knobs[i], y, s * 0.12f, p);
            p.setStyle(Paint.Style.STROKE);
        }
    }

    private static void drawTheme(Canvas c, float cx, float cy, float s, Paint p) {
        // Palette icon.
        p.setStyle(Paint.Style.STROKE);
        RectF oval = new RectF(cx - s * 0.72f, cy - s * 0.58f, cx + s * 0.72f, cy + s * 0.62f);
        c.drawOval(oval, p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx - s * 0.34f, cy - s * 0.12f, s * 0.10f, p);
        c.drawCircle(cx - s * 0.02f, cy - s * 0.28f, s * 0.10f, p);
        c.drawCircle(cx + s * 0.32f, cy - s * 0.12f, s * 0.10f, p);
        p.setStyle(Paint.Style.STROKE);
        c.drawCircle(cx + s * 0.20f, cy + s * 0.22f, s * 0.12f, p);
    }

    private static void drawGif(Canvas c, float cx, float cy, float s, Paint p) {
        // Simple GIF badge.
        p.setStyle(Paint.Style.STROKE);
        RectF box = new RectF(cx - s * 0.78f, cy - s * 0.52f, cx + s * 0.78f, cy + s * 0.52f);
        c.drawRoundRect(box, s * 0.18f, s * 0.18f, p);
        // small "GIF" as strokes: G, I, F
        c.drawLine(cx - s * 0.40f, cy - s * 0.20f, cx - s * 0.16f, cy - s * 0.20f, p);
        c.drawLine(cx - s * 0.40f, cy - s * 0.20f, cx - s * 0.40f, cy + s * 0.20f, p);
        c.drawLine(cx - s * 0.40f, cy + s * 0.20f, cx - s * 0.16f, cy + s * 0.20f, p);
        c.drawLine(cx - s * 0.16f, cy + s * 0.20f, cx - s * 0.16f, cy + s * 0.02f, p);
        c.drawLine(cx - s * 0.16f, cy + s * 0.02f, cx - s * 0.26f, cy + s * 0.02f, p);
        c.drawLine(cx, cy - s * 0.20f, cx, cy + s * 0.20f, p);
        c.drawLine(cx + s * 0.18f, cy - s * 0.20f, cx + s * 0.18f, cy + s * 0.20f, p);
        c.drawLine(cx + s * 0.18f, cy - s * 0.20f, cx + s * 0.44f, cy - s * 0.20f, p);
        c.drawLine(cx + s * 0.18f, cy, cx + s * 0.36f, cy, p);
    }

    private static void drawSticker(Canvas c, float cx, float cy, float s, Paint p) {
        // Peeled sticker.
        p.setStyle(Paint.Style.STROKE);
        Path path = new Path();
        path.moveTo(cx - s * 0.62f, cy - s * 0.62f);
        path.lineTo(cx + s * 0.28f, cy - s * 0.62f);
        path.lineTo(cx + s * 0.62f, cy - s * 0.28f);
        path.lineTo(cx + s * 0.62f, cy + s * 0.62f);
        path.lineTo(cx - s * 0.62f, cy + s * 0.62f);
        path.close();
        c.drawPath(path, p);
        Path fold = new Path();
        fold.moveTo(cx + s * 0.28f, cy - s * 0.62f);
        fold.lineTo(cx + s * 0.28f, cy - s * 0.28f);
        fold.lineTo(cx + s * 0.62f, cy - s * 0.28f);
        c.drawPath(fold, p);
    }

    private static void drawHide(Canvas c, float cx, float cy, float s, Paint p) {
        Path path = new Path();
        path.moveTo(cx - s * 0.60f, cy - s * 0.12f);
        path.lineTo(cx, cy + s * 0.46f);
        path.lineTo(cx + s * 0.60f, cy - s * 0.12f);
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(path, p);
    }

    private static void drawUndo(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        Path arrow = new Path();
        arrow.moveTo(cx - s * 0.08f, cy - s * 0.50f);
        arrow.lineTo(cx - s * 0.62f, cy - s * 0.05f);
        arrow.lineTo(cx - s * 0.08f, cy + s * 0.40f);
        c.drawPath(arrow, p);
        Path curve = new Path();
        curve.moveTo(cx + s * 0.68f, cy + s * 0.52f);
        curve.quadTo(cx + s * 0.68f, cy - s * 0.06f, cx - s * 0.50f, cy - s * 0.05f);
        c.drawPath(curve, p);
    }

    private static void drawMenu(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.FILL);
        float box = s * 0.34f;
        float gap = s * 0.16f;
        float[] xs = {cx - gap - box, cx + gap};
        float[] ys = {cy - gap - box, cy + gap};
        for (float x : xs) {
            for (float y : ys) {
                c.drawRoundRect(new RectF(x, y, x + box, y + box), s * 0.10f, s * 0.10f, p);
            }
        }
    }

    private static void drawEdit(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx, cy - s * 0.62f, cx, cy + s * 0.62f, p);
        c.drawLine(cx - s * 0.28f, cy - s * 0.62f, cx + s * 0.28f, cy - s * 0.62f, p);
        c.drawLine(cx - s * 0.28f, cy + s * 0.62f, cx + s * 0.28f, cy + s * 0.62f, p);
        c.drawLine(cx - s * 0.14f, cy, cx + s * 0.14f, cy, p);
    }

    private static void drawResize(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx - s * 0.52f, cy + s * 0.52f, cx + s * 0.52f, cy - s * 0.52f, p);
        Path arrow = new Path();
        arrow.moveTo(cx + s * 0.14f, cy - s * 0.52f);
        arrow.lineTo(cx + s * 0.52f, cy - s * 0.52f);
        arrow.lineTo(cx + s * 0.52f, cy - s * 0.14f);
        c.drawPath(arrow, p);
        Path arrow2 = new Path();
        arrow2.moveTo(cx - s * 0.14f, cy + s * 0.52f);
        arrow2.lineTo(cx - s * 0.52f, cy + s * 0.52f);
        arrow2.lineTo(cx - s * 0.52f, cy + s * 0.14f);
        c.drawPath(arrow2, p);
    }

    private static void drawChevronUp(Canvas c, float cx, float cy, float s, Paint p) {
        Path path = new Path();
        path.moveTo(cx - s * 0.60f, cy + s * 0.16f);
        path.lineTo(cx, cy - s * 0.42f);
        path.lineTo(cx + s * 0.60f, cy + s * 0.16f);
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(path, p);
    }

    private static void drawBack(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx + s * 0.45f, cy, cx - s * 0.45f, cy, p);
        Path path = new Path();
        path.moveTo(cx - s * 0.08f, cy - s * 0.38f);
        path.lineTo(cx - s * 0.48f, cy);
        path.lineTo(cx - s * 0.08f, cy + s * 0.38f);
        c.drawPath(path, p);
    }

    private static void drawTrash(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx - s * 0.55f, cy - s * 0.42f, cx + s * 0.55f, cy - s * 0.42f, p);
        c.drawLine(cx - s * 0.22f, cy - s * 0.60f, cx + s * 0.22f, cy - s * 0.60f, p);
        Path body = new Path();
        body.moveTo(cx - s * 0.42f, cy - s * 0.34f);
        body.lineTo(cx - s * 0.32f, cy + s * 0.58f);
        body.lineTo(cx + s * 0.32f, cy + s * 0.58f);
        body.lineTo(cx + s * 0.42f, cy - s * 0.34f);
        c.drawPath(body, p);
        c.drawLine(cx - s * 0.12f, cy - s * 0.12f, cx - s * 0.08f, cy + s * 0.34f, p);
        c.drawLine(cx + s * 0.12f, cy - s * 0.12f, cx + s * 0.08f, cy + s * 0.34f, p);
    }

    private static void drawClipboard(Canvas c, float cx, float cy, float s, Paint p) {
        p.setStyle(Paint.Style.STROKE);
        RectF body = new RectF(cx - s * 0.52f, cy - s * 0.58f, cx + s * 0.52f, cy + s * 0.66f);
        c.drawRoundRect(body, s * 0.12f, s * 0.12f, p);
        RectF clip = new RectF(cx - s * 0.24f, cy - s * 0.78f, cx + s * 0.24f, cy - s * 0.48f);
        c.drawRoundRect(clip, s * 0.08f, s * 0.08f, p);
        c.drawLine(cx - s * 0.28f, cy - s * 0.06f, cx + s * 0.28f, cy - s * 0.06f, p);
        c.drawLine(cx - s * 0.28f, cy + s * 0.22f, cx + s * 0.28f, cy + s * 0.22f, p);
    }

    private static void drawPin(Canvas c, float cx, float cy, float s, Paint p, boolean active) {
        Path head = new Path();
        head.moveTo(cx - s * 0.52f, cy - s * 0.46f);
        head.lineTo(cx + s * 0.52f, cy - s * 0.46f);
        head.lineTo(cx + s * 0.26f, cy - s * 0.10f);
        head.lineTo(cx - s * 0.26f, cy - s * 0.10f);
        head.close();
        p.setStyle(active ? Paint.Style.FILL : Paint.Style.STROKE);
        c.drawPath(head, p);
        p.setStyle(Paint.Style.STROKE);
        c.drawLine(cx, cy - s * 0.08f, cx, cy + s * 0.72f, p);
    }

    private static void drawOneHanded(
            Canvas c, float cx, float cy, float s, Paint p, boolean active) {
        p.setStyle(Paint.Style.STROKE);
        RectF phone = new RectF(cx - s * 0.56f, cy - s * 0.72f, cx + s * 0.56f, cy + s * 0.72f);
        c.drawRoundRect(phone, s * 0.16f, s * 0.16f, p);
        c.drawLine(cx - s * 0.18f, cy - s * 0.56f, cx + s * 0.18f, cy - s * 0.56f, p);
        RectF keys = new RectF(cx + s * 0.02f, cy + s * 0.02f, cx + s * 0.40f, cy + s * 0.46f);
        p.setStyle(active ? Paint.Style.FILL : Paint.Style.STROKE);
        c.drawRoundRect(keys, s * 0.08f, s * 0.08f, p);
    }

    private static void drawCheck(Canvas c, float cx, float cy, float s, Paint p) {
        Path path = new Path();
        path.moveTo(cx - s * 0.58f, cy + s * 0.02f);
        path.lineTo(cx - s * 0.16f, cy + s * 0.44f);
        path.lineTo(cx + s * 0.62f, cy - s * 0.46f);
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(path, p);
    }
}
