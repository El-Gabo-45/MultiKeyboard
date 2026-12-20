package com.elgabo45.multikeyboard;

import com.elgabo45.multikeyboard.input.Language;

/** Resource mapping for selectable Latin keyboard layouts. */
public final class LanguageLayoutChoices {

    private LanguageLayoutChoices() {}

    public static int[] layouts() {
        return new int[] {
            Language.LAYOUT_LATIN,
            Language.LAYOUT_AZERTY,
            Language.LAYOUT_QWERTZ,
            Language.LAYOUT_COLEMAK,
            Language.LAYOUT_DVORAK
        };
    }

    public static int[] labels() {
        return new int[] {
            R.string.languages_layout_qwerty,
            R.string.languages_layout_azerty,
            R.string.languages_layout_qwertz,
            R.string.languages_layout_colemak,
            R.string.languages_layout_dvorak
        };
    }
}
