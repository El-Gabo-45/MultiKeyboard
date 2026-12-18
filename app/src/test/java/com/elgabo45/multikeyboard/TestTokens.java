package com.elgabo45.multikeyboard;

/**
 * Deterministic synthetic tokens for unit tests.
 *
 * <p>Tests must not rely on hardcoded natural-language words: they exercise
 * generic string behaviour (edit distance, prefix lookup, paths) and any
 * alphabetically valid token works.</p>
 */
public final class TestTokens {

    private TestTokens() {
    }

    /** Returns a deterministic lowercase ASCII token of the requested length. */
    public static String letters(int seed, int length) {
        StringBuilder out = new StringBuilder(length);
        long state = (seed * 2654435761L) ^ 0x9E3779B97F4A7C15L;
        for (int i = 0; i < length; i++) {
            state = state * 6364136223846793005L + 1442695040888963407L;
            int index = (int) (((state >>> 33) & 0x7FFFFFFFL) % 26);
            out.append((char) ('a' + index));
        }
        return out.toString();
    }

    /** Replaces the character at {@code index} with a different letter. */
    public static String replaceOne(String text, int index) {
        return replaceAt(text, index, otherLetter(text.charAt(index)));
    }

    public static String replaceAt(String text, int index, char replacement) {
        char[] chars = text.toCharArray();
        chars[index] = replacement;
        return new String(chars);
    }

    public static String removeAt(String text, int index) {
        return text.substring(0, index) + text.substring(index + 1);
    }

    public static String swap(String text, int first, int second) {
        char[] chars = text.toCharArray();
        char tmp = chars[first];
        chars[first] = chars[second];
        chars[second] = tmp;
        return new String(chars);
    }

    public static char otherLetter(char c) {
        return (char) ('a' + ((c - 'a' + 7) % 26));
    }
}
