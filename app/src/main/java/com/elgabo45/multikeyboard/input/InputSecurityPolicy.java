package com.elgabo45.multikeyboard.input;

import android.text.InputType;

/** Decides suggestion/learning behavior for an EditorInfo inputType. */
public final class InputSecurityPolicy {
    public final boolean password;
    public final boolean noSuggestions;
    public final boolean noLearning;

    public InputSecurityPolicy(int inputType) {
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        int typeClass = inputType & InputType.TYPE_MASK_CLASS;
        password =
                typeClass == InputType.TYPE_CLASS_TEXT
                        && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
        boolean noSuggestFlag = (inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0;
        boolean sensitive =
                password
                        || (typeClass == InputType.TYPE_CLASS_TEXT
                                && (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                                        || variation
                                                == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS))
                        || typeClass == InputType.TYPE_CLASS_NUMBER
                        || typeClass == InputType.TYPE_CLASS_PHONE
                        || typeClass == InputType.TYPE_CLASS_DATETIME;
        // Treat this flag as a no-learning request, but keep this keyboard's own on-device
        // candidates visible in ordinary text fields.
        noSuggestions = password || (typeClass != InputType.TYPE_CLASS_TEXT && sensitive);
        noLearning = password || noSuggestFlag || sensitive;
    }
}
