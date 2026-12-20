package com.elgabo45.multikeyboard.input;

import java.util.List;

/** Shared key-row and language-character construction for physical keyboard profiles. */
final class KeyRowBuilder {

    private KeyRowBuilder() {}

    static Key letterKey(Language language, char base, boolean shift) {
        char shiftedHangul = shiftHangul(base, shift);
        String output;
        String label;
        if (language.layout == Language.LAYOUT_HANGUL) {
            output = String.valueOf(shiftedHangul);
            label = output;
        } else {
            String lowerBase = String.valueOf(base);
            String value = shift ? upper(lowerBase) : lowerBase;
            output = value;
            label = value;
        }
        String[] alternatives =
                language.alternativesFor(
                        shift
                                ? String.valueOf(base).toUpperCase(java.util.Locale.ROOT)
                                : String.valueOf(base),
                        shift);
        if (language.layout == Language.LAYOUT_HANGUL) {
            // Shift already exposes the double consonants; keep them on long press as well.
            alternatives = language.alternativesFor(String.valueOf(base), false);
        }
        return Key.character(output, label, String.valueOf(base), alternatives, shift, 1f);
    }

    private static char shiftHangul(char value, boolean shift) {
        if (!shift) {
            return value;
        }
        switch (value) {
            case 'ㅂ':
                return 'ㅃ';
            case 'ㅈ':
                return 'ㅉ';
            case 'ㄷ':
                return 'ㄸ';
            case 'ㄱ':
                return 'ㄲ';
            case 'ㅅ':
                return 'ㅆ';
            case 'ㅐ':
                return 'ㅒ';
            case 'ㅔ':
                return 'ㅖ';
            default:
                return value;
        }
    }

    private static String upper(String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            result.append(Character.toUpperCase(value.charAt(i)));
        }
        return result.toString();
    }

    static void addStringRow(
            List<KeyboardLayout.Row> rows,
            Language language,
            String characters,
            boolean shift,
            float leftPad,
            float rightPad) {
        KeyboardLayout.Row row = new KeyboardLayout.Row();
        row.leftPad = leftPad;
        row.rightPad = rightPad;
        for (int i = 0; i < characters.length(); i++) {
            row.add(letterKey(language, characters.charAt(i), shift));
        }
        rows.add(row);
    }
}
