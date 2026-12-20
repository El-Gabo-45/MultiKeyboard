package com.elgabo45.multikeyboard.input;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;

/**
 * Per-editor capabilities and privacy rules, reset atomically whenever the focused field changes.
 */
public final class EditorSession {

    private EditorInfo editorInfo;
    private boolean active;
    private boolean password;
    private boolean noSuggestions;
    private boolean noLearning;
    private String[] acceptedImageMimeTypes = new String[0];

    public void start(EditorInfo info) {
        editorInfo = info;
        active = info != null;
        int inputType = info == null ? InputType.TYPE_CLASS_TEXT : info.inputType;
        InputSecurityPolicy security = new InputSecurityPolicy(inputType);
        password = security.password;
        noSuggestions = !active || security.noSuggestions;
        noLearning = !active || security.noLearning;
        acceptedImageMimeTypes = ImageCommitSupport.acceptedImageMimeTypes(info);
    }

    public void finish() {
        editorInfo = null;
        active = false;
        password = false;
        noSuggestions = false;
        noLearning = false;
        acceptedImageMimeTypes = new String[0];
    }

    public EditorInfo editorInfo() {
        return editorInfo;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isPassword() {
        return password;
    }

    public boolean hidesSuggestions() {
        return noSuggestions;
    }

    public boolean disablesLearning() {
        return noLearning;
    }

    public String[] acceptedImageMimeTypes() {
        return acceptedImageMimeTypes.clone();
    }
}
