package com.elgabo45.multikeyboard.input;

import java.util.List;

/** Builds non-Latin-script rows without mixing script rules into the layout dispatcher. */
final class ScriptLayoutBuilder {

    private ScriptLayoutBuilder() {}

    /** Returns true when the language uses one of the script-specific layouts below. */
    static boolean build(List<KeyboardLayout.Row> rows, Language language, boolean shift) {
        switch (language.layout) {
            case Language.LAYOUT_HANGUL:
                buildHangul(rows, language, shift);
                return true;
            case Language.LAYOUT_CYRILLIC:
                buildCyrillic(rows, language, shift);
                return true;
            case Language.LAYOUT_GREEK:
                buildGreek(rows, language, shift);
                return true;
            case Language.LAYOUT_BOPOMOFO:
                buildBopomofo(rows, language);
                return true;
            default:
                return false;
        }
    }

    private static void buildCyrillic(
            List<KeyboardLayout.Row> rows, Language language, boolean shift) {
        String row1;
        String row2;
        String row3;
        float pad = 0.5f;
        if (Language.SR.equals(language.code)) {
            row1 = "љњертзуиопш";
            row2 = "асдфгхјклчћ";
            row3 = "џцвбнмђж";
            pad = 0f;
        } else if (Language.UK.equals(language.code)) {
            row1 = "йцукенгшщзхї";
            row2 = "фівапролджє";
            row3 = "ячсмитьбю";
        } else {
            row1 = "йцукенгшщзхъ";
            row2 = "фывапролджэ";
            row3 = "ячсмитьбю";
        }
        KeyRowBuilder.addStringRow(rows, language, row1, shift, 0f, 0f);
        KeyRowBuilder.addStringRow(rows, language, row2, shift, pad, pad);
        KeyboardLayout.Row third = new KeyboardLayout.Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        for (int i = 0; i < row3.length(); i++) {
            third.add(KeyRowBuilder.letterKey(language, row3.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildBopomofo(List<KeyboardLayout.Row> rows, Language language) {
        KeyRowBuilder.addStringRow(rows, language, "ㄅㄉˇˋㄓˊ˙ㄚㄞㄢㄦ", false, 0f, 0f);
        KeyRowBuilder.addStringRow(rows, language, "ㄆㄊㄍㄐㄔㄗㄧㄛㄟㄣ", false, 0f, 0f);
        KeyRowBuilder.addStringRow(rows, language, "ㄇㄋㄎㄑㄕㄘㄨㄜㄠㄤ", false, 0f, 0f);
        KeyboardLayout.Row fourth = new KeyboardLayout.Row();
        fourth.add(Key.special(Key.TYPE_SHIFT, "", 1.2f));
        String row = "ㄈㄌㄏㄒㄖㄙㄩㄝㄡㄥ";
        for (int i = 0; i < row.length(); i++) {
            fourth.add(KeyRowBuilder.letterKey(language, row.charAt(i), false));
        }
        fourth.add(Key.special(Key.TYPE_BACKSPACE, "", 1.2f));
        rows.add(fourth);
    }

    private static void buildGreek(
            List<KeyboardLayout.Row> rows, Language language, boolean shift) {
        KeyRowBuilder.addStringRow(rows, language, "ςερτυθιοπ", shift, 0f, 0f);
        KeyRowBuilder.addStringRow(rows, language, "ασδφγηξκλ", shift, 0.5f, 0.5f);
        KeyboardLayout.Row third = new KeyboardLayout.Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "ζχψωβνμ";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(KeyRowBuilder.letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }

    private static void buildHangul(
            List<KeyboardLayout.Row> rows, Language language, boolean shift) {
        KeyRowBuilder.addStringRow(rows, language, "ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ", shift, 0f, 0f);
        KeyRowBuilder.addStringRow(rows, language, "ㅁㄴㄷㄹㅎㅗㅓㅏㅣ", shift, 0.5f, 0.5f);
        KeyboardLayout.Row third = new KeyboardLayout.Row();
        third.add(Key.special(Key.TYPE_SHIFT, "", 1.5f));
        String bottom = "ㅋㅌㅊㅍㅠㅜㅡ";
        for (int i = 0; i < bottom.length(); i++) {
            third.add(KeyRowBuilder.letterKey(language, bottom.charAt(i), shift));
        }
        third.add(Key.special(Key.TYPE_BACKSPACE, "", 1.5f));
        rows.add(third);
    }
}
