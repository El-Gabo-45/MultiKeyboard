package com.elgabo45.multikeyboard.util;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Finds out whether a font can really draw a string by drawing it. Paint.hasGlyph() only
 * exists from Android 6 and is not always reliable, and older devices simply draw nothing
 * (or an empty box) for characters their fonts lack.
 */
public final class GlyphCheck {

    private static final int SIZE = 48;
    private static final String MISSING = "\uDBFF\uDFFD"; // private use: no font has it

    private static Bitmap bitmap;
    private static Canvas canvas;
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] PIXELS = new int[SIZE * SIZE];
    private static final Map<Typeface, int[]> MISSING_PIXELS = new HashMap<Typeface, int[]>();

    private GlyphCheck() {
    }

    /** True if {@code face} draws something for {@code text} that is not a missing-glyph mark. */
    public static synchronized boolean canDraw(Typeface face, String text) {
        return canDraw(face, text, false);
    }

    /**
     * @param sequence true for emoji: a ZWJ, flag or skin tone sequence that the font does not
     *                 support is drawn as several separate glyphs, which is detected by width.
     */
    public static synchronized boolean canDraw(Typeface face, String text, boolean sequence) {
        if (text == null || text.length() == 0) {
            return true;
        }
        try {
            ensure();
            PAINT.setTypeface(face);
            PAINT.setTextSize(32f);
            if (!render(text, PIXELS)) {
                return false;
            }
            int[] missing = MISSING_PIXELS.get(face);
            if (missing == null) {
                int[] ref = new int[SIZE * SIZE];
                missing = render(MISSING, ref) ? ref : new int[0];
                MISSING_PIXELS.put(face, missing);
            }
            if (missing.length > 0 && Arrays.equals(missing, PIXELS)) {
                return false;
            }
            if (sequence && text.codePointCount(0, text.length()) > 1) {
                int first = text.codePointAt(0);
                float one = PAINT.measureText(new String(Character.toChars(first)));
                if (one > 0 && PAINT.measureText(text) > one * 1.6f) {
                    return false;
                }
            }
            return true;
        } catch (Throwable t) {
            return true; // cannot tell: do not hide anything
        }
    }

    private static void ensure() {
        if (bitmap == null) {
            bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
        }
    }

    /** Draws the text and reports whether any pixel was painted. */
    private static boolean render(String text, int[] out) {
        bitmap.eraseColor(0);
        PAINT.setColor(0xFF000000);
        canvas.drawText(text, 4f, 36f, PAINT);
        bitmap.getPixels(out, 0, SIZE, 0, 0, SIZE, SIZE);
        for (int i = 0; i < out.length; i++) {
            if ((out[i] >>> 24) != 0) {
                return true;
            }
        }
        return false;
    }
}
