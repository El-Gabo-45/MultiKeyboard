package android.text;

public final class InputType {
    public static final int TYPE_MASK_VARIATION = 0xff0, TYPE_MASK_CLASS = 0xf;
    public static final int TYPE_CLASS_TEXT = 1,
            TYPE_CLASS_NUMBER = 2,
            TYPE_CLASS_PHONE = 3,
            TYPE_CLASS_DATETIME = 4;
    public static final int TYPE_TEXT_VARIATION_PASSWORD = 0x80,
            TYPE_TEXT_VARIATION_VISIBLE_PASSWORD = 0x90,
            TYPE_TEXT_VARIATION_WEB_PASSWORD = 0xe0;
    public static final int TYPE_TEXT_VARIATION_EMAIL_ADDRESS = 0x20,
            TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS = 0xd0;
    public static final int TYPE_TEXT_FLAG_NO_SUGGESTIONS = 0x80000;
}
