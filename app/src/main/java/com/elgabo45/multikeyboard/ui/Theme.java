package com.elgabo45.multikeyboard.ui;

import android.graphics.Color;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;

/** Color palette for the keyboard, suggestion strip and settings cards. */
public final class Theme {

    public static final int[] ACCENTS =
            new int[] {
                0xFF5E97F6, // Gboard blue
                0xFF1A73E8, // Google blue
                0xFF1E8E3E, // green
                0xFF7B1FA2, // purple
                0xFFD01884, // pink
                0xFFF29900, // amber
                0xFFD93025, // red
                0xFF00897B // teal
            };

    public String name;
    public boolean dark;
    public int keyboardBg;
    public int keyBg;
    public int keyPressedBg;
    public int keyText;
    public int specialKeyBg;
    public int specialKeyPressedBg;
    public int specialKeyText;
    public int accent;
    public int accentText;
    public int barBg;
    public int barText;
    public int divider;
    public int keyBorder;
    public int shadow;
    public int popupBg;
    public int popupText;
    public int customBg;

    private Theme() {}

    public static Theme forName(String name, int accent) {
        return forName(name, accent, 0xFF1F2933);
    }

    public static Theme forName(String name, int accent, int customBg) {
        Theme t = new Theme();
        t.name = name;
        t.accent = accent;
        t.customBg = customBg;
        t.accentText = Util.isDarkColor(accent) ? Color.WHITE : 0xFF202124;

        if (Prefs.THEME_CUSTOM.equals(name)) {
            boolean dark = Util.isDarkColor(customBg);
            t.dark = dark;
            t.keyboardBg = customBg;
            if (dark) {
                t.keyBg = Util.mix(customBg, 0xFFFFFFFF, 0.14f);
                t.keyPressedBg = Util.mix(customBg, 0xFFFFFFFF, 0.24f);
                t.keyText = 0xFFF5F5F5;
                t.specialKeyBg = Util.mix(customBg, 0xFFFFFFFF, 0.08f);
                t.specialKeyPressedBg = Util.mix(customBg, 0xFFFFFFFF, 0.17f);
                t.specialKeyText = 0xFFDADCE0;
                t.barBg = Util.mix(customBg, 0xFF000000, 0.30f);
                t.barText = 0xFFE8EAED;
                t.divider = Util.mix(customBg, 0xFFFFFFFF, 0.12f);
                t.keyBorder = 0x22FFFFFF;
                t.shadow = 0x50000000;
                t.popupBg = Util.mix(customBg, 0xFFFFFFFF, 0.20f);
                t.popupText = 0xFFF1F3F4;
            } else {
                t.keyBg = Util.mix(customBg, 0xFFFFFFFF, 0.82f);
                t.keyPressedBg = Util.mix(customBg, 0xFF000000, 0.10f);
                t.keyText = 0xFF202124;
                t.specialKeyBg = Util.mix(customBg, 0xFF000000, 0.08f);
                t.specialKeyPressedBg = Util.mix(customBg, 0xFF000000, 0.14f);
                t.specialKeyText = 0xFF3C4043;
                t.barBg = Util.mix(customBg, 0xFFFFFFFF, 0.55f);
                t.barText = 0xFF5F6368;
                t.divider = Util.mix(customBg, 0xFF000000, 0.12f);
                t.keyBorder = 0x14000000;
                t.shadow = 0x14000000;
                t.popupBg = 0xFFFFFFFF;
                t.popupText = 0xFF202124;
            }
        } else if (Prefs.THEME_DARK.equals(name)) {
            t.dark = true;
            t.keyboardBg = 0xFF292E33;
            t.keyBg = 0xFF484C4F;
            t.keyPressedBg = 0xFF5B6064;
            t.keyText = 0xFFFFFFFF;
            t.specialKeyBg = 0xFF373C41;
            t.specialKeyPressedBg = 0xFF474C51;
            t.specialKeyText = 0xFFC9CBCC;
            t.barBg = 0xFF1F1F24;
            t.barText = 0xFFE8EAED;
            t.divider = 0xFF3A3F44;
            t.keyBorder = 0x22FFFFFF;
            t.shadow = 0x50000000;
            t.popupBg = 0xFF3C4146;
            t.popupText = 0xFFF1F3F4;
        } else if (Prefs.THEME_AMOLED.equals(name)) {
            t.dark = true;
            t.keyboardBg = 0xFF000000;
            t.keyBg = 0xFF101012;
            t.keyPressedBg = 0xFF1E1F23;
            t.keyText = 0xFFF1F3F4;
            t.specialKeyBg = 0xFF0A0A0C;
            t.specialKeyPressedBg = 0xFF1A1A1D;
            t.specialKeyText = 0xFFE8EAED;
            t.barBg = 0xFF000000;
            t.barText = 0xFF9AA0A6;
            t.divider = 0xFF222327;
            t.keyBorder = 0x22FFFFFF;
            t.shadow = 0x60000000;
            t.popupBg = 0xFF2A2B2F;
            t.popupText = 0xFFF1F3F4;
        } else if (Prefs.THEME_MINT.equals(name)) {
            t.keyboardBg = 0xFFE3F2EA;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFD2EADB;
            t.keyText = 0xFF123A2B;
            t.specialKeyBg = 0xFFCBE7D7;
            t.specialKeyPressedBg = 0xFFBCDFC9;
            t.specialKeyText = 0xFF20523D;
            t.barBg = 0xFFF1FAF5;
            t.barText = 0xFF47705B;
            t.divider = 0xFFD3E7DC;
            t.keyBorder = 0x14000000;
            t.shadow = 0x16000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF123A2B;
        } else if (Prefs.THEME_LAVENDER.equals(name)) {
            t.keyboardBg = 0xFFEDE9F8;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFE0D8F2;
            t.keyText = 0xFF2B2140;
            t.specialKeyBg = 0xFFDCD3F0;
            t.specialKeyPressedBg = 0xFFCFC3E8;
            t.specialKeyText = 0xFF463A62;
            t.barBg = 0xFFF7F4FC;
            t.barText = 0xFF655A7D;
            t.divider = 0xFFE3DCF2;
            t.keyBorder = 0x14000000;
            t.shadow = 0x16000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF2B2140;
        } else if (Prefs.THEME_SUNSET.equals(name)) {
            t.keyboardBg = 0xFFFBE9E2;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFF6D8CC;
            t.keyText = 0xFF3D211A;
            t.specialKeyBg = 0xFFF4D2C4;
            t.specialKeyPressedBg = 0xFFEDC3B1;
            t.specialKeyText = 0xFF5C382C;
            t.barBg = 0xFFFEF4F0;
            t.barText = 0xFF7A4A3A;
            t.divider = 0xFFF0DAD0;
            t.keyBorder = 0x14000000;
            t.shadow = 0x16000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF3D211A;
        } else if (Prefs.THEME_OCEAN.equals(name)) {
            t.keyboardBg = 0xFFE1F0FB;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFCFE5F5;
            t.keyText = 0xFF0C2C44;
            t.specialKeyBg = 0xFFBEDDF1;
            t.specialKeyPressedBg = 0xFFAED1E8;
            t.specialKeyText = 0xFF17425E;
            t.barBg = 0xFFF0F8FD;
            t.barText = 0xFF456A82;
            t.divider = 0xFFD0E4F2;
            t.keyBorder = 0x14000000;
            t.shadow = 0x16000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF0C2C44;
        } else if (Prefs.THEME_ROSE.equals(name)) {
            t.keyboardBg = 0xFFFBE4EC;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFF5D2DF;
            t.keyText = 0xFF3E1C2A;
            t.specialKeyBg = 0xFFF2C7D8;
            t.specialKeyPressedBg = 0xFFEBB8CD;
            t.specialKeyText = 0xFF5B3042;
            t.barBg = 0xFFFEF2F6;
            t.barText = 0xFF7B4B5F;
            t.divider = 0xFFF0D4DF;
            t.keyBorder = 0x14000000;
            t.shadow = 0x16000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF3E1C2A;
        } else {
            t.keyboardBg = 0xFFEEF1F6;
            t.keyBg = 0xFFFFFFFF;
            t.keyPressedBg = 0xFFE5E9F0;
            t.keyText = 0xFF202124;
            t.specialKeyBg = 0xFFE1E5EC;
            t.specialKeyPressedBg = 0xFFD4DAE3;
            t.specialKeyText = 0xFF3C4043;
            t.barBg = 0xFFF7F8FA;
            t.barText = 0xFF5F6368;
            t.divider = 0xFFE2E5EA;
            t.keyBorder = 0x14000000;
            t.shadow = 0x14000000;
            t.popupBg = 0xFFFFFFFF;
            t.popupText = 0xFF202124;
        }
        return t;
    }

    public static Theme fromPrefs(android.content.Context context) {
        return forName(
                Prefs.getTheme(context),
                Prefs.getAccent(context),
                Prefs.getCustomBackground(context));
    }
}
