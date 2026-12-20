package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.SubscriptSpan;
import android.text.style.SuperscriptSpan;
import android.text.style.TypefaceSpan;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

/**
 * Picks a typeface that can draw a symbol. Devices ship different fonts (tablets in particular), so
 * a symbol that is fine on one phone can be blank on another. When the device fonts cannot draw a
 * symbol, a small bundled Noto font is used instead.
 */
public final class GlyphFallback {

    private static final String[] FONT_FILES = {
        "fonts/symbols/NotoSans-Subset.ttf",
        "fonts/symbols/NotoSansSymbols-Subset.ttf",
        "fonts/symbols/NotoSansSymbols2-Subset.ttf",
        "fonts/symbols/NotoSansMath-Subset.ttf"
    };

    private static final Object LOCK = new Object();
    private static Typeface[] fonts;
    private static final Map<String, Typeface> CACHE = new HashMap<String, Typeface>();
    private static final Typeface NONE = Typeface.create("sans-serif", Typeface.NORMAL);

    private GlyphFallback() {}

    /** Returns {@code base} when the device can draw {@code text}, otherwise a bundled font. */
    public static Typeface pick(Context context, Typeface base, String text) {
        if (text == null || text.length() == 0 || isPlain(text)) {
            return base;
        }
        String key = System.identityHashCode(base) + ":" + text;
        synchronized (LOCK) {
            Typeface cached = CACHE.get(key);
            if (cached != null) {
                return cached == NONE ? base : cached;
            }
            Typeface result = resolve(context, base, text);
            CACHE.put(key, result == null ? NONE : result);
            return result == null ? base : result;
        }
    }

    private static boolean isPlain(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) >= 0xA0) {
                return false;
            }
        }
        return true;
    }

    private static boolean skip(int cp) {
        return cp < 0xA0
                || cp == 0x200D
                || (cp >= 0xFE00 && cp <= 0xFE0F)
                || Character.getType(cp) == Character.NON_SPACING_MARK
                || Character.getType(cp) == Character.ENCLOSING_MARK;
    }

    private static boolean covers(Typeface face, String text) {
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (!skip(cp) && !GlyphCheck.canDraw(face, new String(Character.toChars(cp)))) {
                return false;
            }
        }
        return true;
    }

    private static Typeface resolve(Context context, Typeface base, String text) {
        // Older Android releases silently substitute ASCII characters when a superscript or
        // fraction is missing (for example U+2075 is drawn as a full-size "5"), which defeats the
        // pixel check below. Always source these glyphs from the bundled font so the small forms
        // and true fractions render consistently on every API level.
        boolean preferBundled = prefersBundled(text);
        if (!preferBundled && covers(base, text)) {
            return null;
        }
        if (fonts == null) {
            Typeface[] loaded = new Typeface[FONT_FILES.length];
            for (int i = 0; i < FONT_FILES.length; i++) {
                try {
                    loaded[i] =
                            Typeface.createFromAsset(
                                    context.getApplicationContext().getAssets(), FONT_FILES[i]);
                } catch (Throwable ignored) {
                    loaded[i] = null;
                }
            }
            fonts = loaded;
        }
        for (int i = 0; i < fonts.length; i++) {
            if (fonts[i] != null && covers(fonts[i], text)) {
                return fonts[i];
            }
        }
        return null;
    }

    /**
     * Some old system fonts silently substitute a full-size ASCII digit when asked for a
     * superscript (for example Android 4.4 draws U+2075 as "5"), or split a fraction into separate
     * ASCII digits ("1/5"). Style those characters when committing so they still appear small in
     * the target editor; superscript code points are kept in the text.
     */
    public static CharSequence styleForCommit(CharSequence text) {
        if (text == null || text.length() == 0) {
            return text;
        }
        SpannableStringBuilder out = null;
        int copied = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = Character.codePointAt(text, i);
            int count = Character.charCount(cp);
            String glyph = new String(Character.toChars(cp));
            int digit = superscriptDigit(cp);
            boolean missingSuperscript =
                    digit >= 0
                            && GlyphCheck.rendersSame(
                                    Typeface.DEFAULT, glyph, String.valueOf((char) ('0' + digit)));
            String decomposition = fractionDecomposition(cp, glyph);
            boolean missingFraction =
                    decomposition != null
                            && (GlyphCheck.rendersSame(Typeface.DEFAULT, glyph, decomposition)
                                    || GlyphCheck.rendersSame(
                                            Typeface.DEFAULT,
                                            glyph,
                                            decomposition.replace('\u2044', '/')));
            if (missingSuperscript || missingFraction) {
                if (out == null) {
                    out = new SpannableStringBuilder();
                }
                if (i > copied) {
                    out.append(text.subSequence(copied, i));
                }
                int flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
                if (missingFraction) {
                    int start = out.length();
                    out.append(decomposition);
                    int numeratorEnd = start + 1;
                    out.setSpan(new RelativeSizeSpan(0.68f), start, numeratorEnd, flags);
                    out.setSpan(new SuperscriptSpan(), start, numeratorEnd, flags);
                    int slashEnd = start + 2;
                    out.setSpan(new RelativeSizeSpan(0.80f), numeratorEnd, slashEnd, flags);
                    int denominatorEnd = start + decomposition.length();
                    out.setSpan(new RelativeSizeSpan(0.68f), slashEnd, denominatorEnd, flags);
                    out.setSpan(new SubscriptSpan(), slashEnd, denominatorEnd, flags);
                } else {
                    int start = out.length();
                    out.append(text, i, i + count);
                    int end = out.length();
                    Typeface serif = serifTypeface();
                    if (serif != null
                            && GlyphCheck.canDraw(serif, glyph)
                            && !GlyphCheck.rendersSame(
                                    serif, glyph, String.valueOf((char) ('0' + digit)))) {
                        out.setSpan(new TypefaceSpan("serif"), start, end, flags);
                    } else {
                        out.setSpan(new RelativeSizeSpan(0.68f), start, end, flags);
                        out.setSpan(new SuperscriptSpan(), start, end, flags);
                    }
                }
                copied = i + count;
            }
            i += count;
        }
        if (out == null) {
            return text;
        }
        if (copied < text.length()) {
            out.append(text.subSequence(copied, text.length()));
        }
        return out;
    }

    private static String fractionDecomposition(int cp, String glyph) {
        if (cp < 0x00BC || (cp > 0x00BE && cp < 0x2150) || cp > 0x215E) {
            return null;
        }
        String decomposition = Normalizer.normalize(glyph, Normalizer.Form.NFKD);
        if (decomposition.equals(glyph) || decomposition.length() < 3) {
            return null;
        }
        return decomposition;
    }

    private static Typeface serifTypeface() {
        try {
            return Typeface.create("serif", Typeface.NORMAL);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int superscriptDigit(int cp) {
        switch (cp) {
            case 0x2070:
                return 0;
            case 0x00B9:
                return 1;
            case 0x00B2:
                return 2;
            case 0x00B3:
                return 3;
            case 0x2074:
                return 4;
            case 0x2075:
                return 5;
            case 0x2076:
                return 6;
            case 0x2077:
                return 7;
            case 0x2078:
                return 8;
            case 0x2079:
                return 9;
            default:
                return -1;
        }
    }

    private static boolean prefersBundled(String text) {
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if ((cp >= 0x00B2 && cp <= 0x00B3)
                    || cp == 0x00B9
                    || (cp >= 0x00BC && cp <= 0x00BE)
                    || (cp >= 0x2070 && cp <= 0x209F)
                    || (cp >= 0x2100 && cp <= 0x214F)
                    || (cp >= 0x2150 && cp <= 0x215F)) {
                return true;
            }
        }
        return false;
    }
}
