package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import org.junit.Test;

public class EditorSessionTest {

    @Test
    public void startCapturesPrivacyAndImageCapabilities() {
        EditorSession session = new EditorSession();
        EditorInfo info = new EditorInfo();
        info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        info.contentMimeTypes = new String[] {"text/plain", "image/png"};

        session.start(info);

        assertFalse(session.isPassword());
        assertFalse(session.hidesSuggestions());
        assertTrue(session.disablesLearning());
        assertArrayEquals(new String[] {"image/png"}, session.acceptedImageMimeTypes());
    }

    @Test
    public void missingEditorMetadataFailsClosed() {
        EditorSession session = new EditorSession();
        session.start(null);

        assertFalse(session.isActive());
        assertTrue(session.hidesSuggestions());
        assertTrue(session.disablesLearning());
        assertArrayEquals(new String[0], session.acceptedImageMimeTypes());
    }

    @Test
    public void finishClearsEditorCapabilitiesBeforeNextField() {
        EditorSession session = new EditorSession();
        EditorInfo imageEditor = new EditorInfo();
        imageEditor.inputType = InputType.TYPE_CLASS_TEXT;
        imageEditor.contentMimeTypes = new String[] {"image/*"};
        session.start(imageEditor);
        session.finish();

        assertFalse(session.isPassword());
        assertFalse(session.hidesSuggestions());
        assertFalse(session.disablesLearning());
        assertArrayEquals(new String[0], session.acceptedImageMimeTypes());
    }
}
