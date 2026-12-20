package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.graphics.Typeface;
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
