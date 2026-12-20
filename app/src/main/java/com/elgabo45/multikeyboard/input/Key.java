package com.elgabo45.multikeyboard.input;

/** One key in a keyboard layout. */
public class Key {

    public static final int TYPE_CHAR = 0;
    public static final int TYPE_SHIFT = 1;
    public static final int TYPE_BACKSPACE = 2;
    public static final int TYPE_ENTER = 3;
    public static final int TYPE_SPACE = 4;
    public static final int TYPE_SYMBOLS = 5;
    public static final int TYPE_ABC = 6;
    public static final int TYPE_LANG = 7;
    public static final int TYPE_EMOJI = 8;
    public static final int TYPE_COMMA = 9;
    public static final int TYPE_PERIOD = 10;
    public static final int TYPE_SETTINGS = 11;
    public static final int TYPE_HIDE = 12;
    public static final int TYPE_CLIPBOARD = 13;
    public static final int TYPE_MORE_SYMBOLS = 14;
    public static final int TYPE_LAYOUT_TOGGLE = 15;
    public static final int TYPE_DAKUTEN = 16;
    public static final int TYPE_SMALL_KANA = 17;
    public static final int TYPE_CURSOR_LEFT = 18;
    public static final int TYPE_CURSOR_RIGHT = 19;
    public static final int TYPE_JP_PUNCT = 20;
    public static final int TYPE_UNDO = 21;
    public static final int TYPE_MENU = 22;
    public static final int TYPE_EDIT = 23;
    public static final int TYPE_RESIZE = 24;
    public static final int TYPE_CHEVRON_UP = 25;
    public static final int TYPE_BACK = 26;
    public static final int TYPE_TRASH = 27;
    public static final int TYPE_PIN = 28;
    public static final int TYPE_ONE_HANDED = 29;
    public static final int TYPE_CHECK = 30;
    public static final int TYPE_THEME = 31;
    public static final int TYPE_GIF = 32;
    public static final int TYPE_STICKER = 33;

    public final int type;
    public String label;
    public String subLabel;
    public String hintLeft;
    public String hintRight;
    public String hintBottom;
    public String output;
    public String base;
    public float weight;
    public String[] longPress;
    public boolean shifted;
    public boolean flick;

    private Key(int type, String label, float weight) {
        this.type = type;
        this.label = label;
        this.weight = weight;
        this.longPress = new String[0];
    }

    public static Key character(
            String output,
            String label,
            String base,
            String[] longPress,
            boolean shifted,
            float weight) {
        Key key = new Key(TYPE_CHAR, label, weight);
        key.output = output;
        key.base = base;
        key.longPress = longPress == null ? new String[0] : longPress;
        key.shifted = shifted;
        return key;
    }

    public static Key special(int type, String label, float weight) {
        return new Key(type, label, weight);
    }

    public Key withLongPress(String... alternatives) {
        this.longPress = alternatives == null ? new String[0] : alternatives;
        return this;
    }

    public Key withFlick(boolean flick) {
        this.flick = flick;
        return this;
    }

    public Key withSubLabel(String subLabel) {
        this.subLabel = subLabel;
        return this;
    }

    public Key withHints(String left, String right, String bottom) {
        this.hintLeft = left;
        this.hintRight = right;
        this.hintBottom = bottom;
        return this;
    }

    public boolean isVisibleChar() {
        return type == TYPE_CHAR || type == TYPE_COMMA || type == TYPE_PERIOD;
    }

    public String displayLabel() {
        return label == null ? "" : label;
    }
    /** Returns an independent copy so callers cannot mutate a cached keyboard layout. */
    public Key copy() {
        Key copy = new Key(type, label, weight);
        copy.subLabel = subLabel;
        copy.hintLeft = hintLeft;
        copy.hintRight = hintRight;
        copy.hintBottom = hintBottom;
        copy.output = output;
        copy.base = base;
        copy.longPress = longPress == null ? new String[0] : longPress.clone();
        copy.shifted = shifted;
        copy.flick = flick;
        return copy;
    }

}
