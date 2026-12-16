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

    public final int type;
    public String label;
    public String output;
    public String base;
    public float weight;
    public String[] longPress;
    public boolean shifted;

    private Key(int type, String label, float weight) {
        this.type = type;
        this.label = label;
        this.weight = weight;
        this.longPress = new String[0];
    }

    public static Key character(String output, String label, String base, String[] longPress,
                                boolean shifted, float weight) {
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

    public boolean isVisibleChar() {
        return type == TYPE_CHAR || type == TYPE_COMMA || type == TYPE_PERIOD;
    }

    public String displayLabel() {
        return label == null ? "" : label;
    }
}
