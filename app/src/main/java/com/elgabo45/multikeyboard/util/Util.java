package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.util.DisplayMetrics;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small, dependency-free helpers shared by the keyboard and settings UI. */
public final class Util {

    private Util() {}

    /** Reads a bundled UTF-8 word/phrase data file; returns empty on any error. */
    public static List<String> readAssetLines(Context context, String assetName) {
        List<String> lines = new ArrayList<String>();
        InputStream in = null;
        try {
            in = context.getAssets().open(assetName);
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return lines;
    }

    public static float dp(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    public static int dpi(Context context, float value) {
        return Math.round(dp(context, value));
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Lowercase + remove diacritics, so "cancion" can find "canción". */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                out.append(Character.toLowerCase(c));
            }
        }
        return out.toString();
    }

    public static String capitalize(String text) {
        if (text == null || text.length() == 0) {
            return text;
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public static boolean isLetter(String text) {
        if (text == null || text.length() == 0) {
            return false;
        }
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (!Character.isLetter(cp) && cp != '\'' && cp != '\u2019' && cp != '-') {
                return false;
            }
            i += Character.charCount(cp);
        }
        return true;
    }

    public static boolean isWordCodePoint(int cp) {
        return Character.isLetter(cp) || cp == '\'' || cp == '\u2019' || cp == '-';
    }

    /**
     * Returns the contiguous word characters immediately before the cursor, or an empty string when
     * the cursor is not directly after a word (for example after a space or punctuation).
     */
    public static String wordEndingAtCursor(CharSequence textBeforeCursor) {
        if (textBeforeCursor == null || textBeforeCursor.length() == 0) {
            return "";
        }
        String text = textBeforeCursor.toString();
        int start = text.length();
        while (start > 0) {
            int cp = text.codePointBefore(start);
            if (!isWordCodePoint(cp)) {
                break;
            }
            start -= Character.charCount(cp);
        }
        return text.substring(start);
    }

    /**
     * Returns the contiguous word characters immediately after the cursor, or an empty string when
     * the cursor is not directly before a word.
     */
    public static String wordStartingAtCursor(CharSequence textAfterCursor) {
        if (textAfterCursor == null || textAfterCursor.length() == 0) {
            return "";
        }
        String text = textAfterCursor.toString();
        int end = 0;
        while (end < text.length()) {
            int cp = text.codePointAt(end);
            if (!isWordCodePoint(cp)) {
                break;
            }
            end += Character.charCount(cp);
        }
        return text.substring(0, end);
    }

    /**
     * Returns the complete word touching the cursor, including the part on both sides when the
     * cursor is placed in the middle of a word. Whitespace itself is never part of the word.
     */
    public static String wordAtCursor(CharSequence textBeforeCursor, CharSequence textAfterCursor) {
        String left = wordEndingAtCursor(textBeforeCursor);
        String right = wordStartingAtCursor(textAfterCursor);
        if (left.length() == 0) {
            return right;
        }
        if (right.length() == 0) {
            return left;
        }
        return left + right;
    }

    /**
     * Extracts the word ending just before the cursor and the word before it.
     *
     * @return a two-element array: {@code [lastWord, previousWord]}; empty strings when absent.
     */
    public static String[] previousWords(CharSequence textBeforeCursor) {
        String absent = "";
        if (textBeforeCursor == null || textBeforeCursor.length() == 0) {
            return new String[] {absent, absent};
        }
        String text = textBeforeCursor.toString();
        int end = text.length();
        String last = "";
        String previous = "";
        for (int pass = 0; pass < 2; pass++) {
            while (end > 0) {
                int cp = text.codePointBefore(end);
                if (isWordCodePoint(cp)) {
                    break;
                }
                end -= Character.charCount(cp);
            }
            if (end <= 0) {
                break;
            }
            int start = end;
            while (start > 0) {
                int cp = text.codePointBefore(start);
                if (!isWordCodePoint(cp)) {
                    break;
                }
                start -= Character.charCount(cp);
            }
            String token = text.substring(start, end);
            if (pass == 0) {
                last = token;
            } else {
                previous = token;
            }
            end = start;
        }
        return new String[] {last, previous};
    }

    public static String lastCodePoint(String text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        int end = text.length();
        int start = end - Character.charCount(text.codePointBefore(end));
        return text.substring(start, end);
    }

    public static String removeLastCodePoint(String text) {
        if (text == null || text.length() == 0) {
            return "";
        }
        int end = text.length();
        int start = end - Character.charCount(text.codePointBefore(end));
        return text.substring(0, start);
    }

    /**
     * Returns the UTF-16 length of the last complete emoji or extended grapheme cluster ending at
     * {@code end}. Backspace uses this so deleting a surrogate pair, variation selector, skin tone,
     * flag or ZWJ sequence removes the whole emoji instead of leaving a broken symbol behind.
     */
    public static int graphemeClusterLengthBefore(CharSequence text, int end) {
        if (text == null || end <= 0) {
            return 0;
        }
        int limit = Math.min(end, text.length());
        int pos = limit;
        while (pos > 0) {
            int cp = Character.codePointBefore(text, pos);
            int cpStart = pos - Character.charCount(cp);
            if (isGraphemeExtend(cp)) {
                pos = cpStart;
                continue;
            }
            if (cp == 0x200D) {
                pos = cpStart;
                continue;
            }
            if (cp == '\n' && cpStart > 0 && text.charAt(cpStart - 1) == '\r') {
                pos = cpStart - 1;
                break;
            }
            pos = cpStart;
            if (isRegionalIndicator(cp) && pos > 0) {
                int previous = Character.codePointBefore(text, pos);
                if (isRegionalIndicator(previous)) {
                    pos -= Character.charCount(previous);
                }
                break;
            }
            if (pos > 0 && Character.codePointBefore(text, pos) == 0x200D) {
                continue;
            }
            break;
        }
        return limit - pos;
    }

    private static boolean isGraphemeExtend(int cp) {
        if ((cp >= 0xFE00 && cp <= 0xFE0F)
                || (cp >= 0xE0100 && cp <= 0xE01EF)
                || (cp >= 0x1F3FB && cp <= 0x1F3FF)
                || (cp >= 0xE0020 && cp <= 0xE007F)
                || cp == 0x20E3) {
            return true;
        }
        int type = Character.getType(cp);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    public static boolean isDarkColor(int color) {
        double luminance =
                (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color))
                        / 255.0;
        return luminance < 0.60;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int mix(int a, int b, float ratio) {
        ratio = clamp(ratio, 0f, 1f);
        int r = (int) (Color.red(a) * (1 - ratio) + Color.red(b) * ratio);
        int g = (int) (Color.green(a) * (1 - ratio) + Color.green(b) * ratio);
        int bl = (int) (Color.blue(a) * (1 - ratio) + Color.blue(b) * ratio);
        return Color.rgb(r, g, bl);
    }

    public static boolean isLandscape(Context context) {
        return context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    public static int screenHeightDp(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return Math.round(metrics.heightPixels / metrics.density);
    }

    public static int screenWidthDp(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return Math.round(metrics.widthPixels / metrics.density);
    }

    public static Locale localeFor(String code) {
        if ("es".equals(code)) {
            return new Locale("es", "ES");
        }
        if ("pt".equals(code)) {
            return new Locale("pt", "PT");
        }
        if ("ru".equals(code)) {
            return new Locale("ru", "RU");
        }
        if ("ko".equals(code)) {
            return new Locale("ko", "KR");
        }
        if ("ja".equals(code)) {
            return new Locale("ja", "JP");
        }
        return Locale.US;
    }
}
