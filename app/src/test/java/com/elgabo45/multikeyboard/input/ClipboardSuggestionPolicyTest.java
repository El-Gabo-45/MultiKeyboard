package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.elgabo45.multikeyboard.util.ClipboardEntry;
import java.util.Arrays;
import org.junit.Test;

public class ClipboardSuggestionPolicyTest {

    @Test
    public void unsupportedImageIsSkippedAndTextSuggestionIsSelected() {
        ClipboardEntry image = ClipboardEntry.image("/missing/image.png", "image/png", null);
        ClipboardEntry text = ClipboardEntry.text("Hello from clipboard", 10L);
        ClipboardEntry selected =
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(image, text), new String[0], true, new String[0]);
        assertEquals(text, selected);
    }

    @Test
    public void unsupportedImageDoesNotBecomeClipboardSuggestion() {
        ClipboardEntry image = ClipboardEntry.image("/missing/image.png", "image/png", null);
        assertNull(
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(image), new String[] {"image/gif"}, true, new String[0]));
    }

    @Test
    public void sensitiveAddressTextIsSkippedWithoutDisablingOtherText() {
        ClipboardEntry address = ClipboardEntry.text("123456789, Main Street", 10L);
        ClipboardEntry ordinary = ClipboardEntry.text("ordinary note", 9L);
        ClipboardEntry selected =
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(address, ordinary),
                        new String[0],
                        false,
                        new String[] {"street"});
        assertEquals(ordinary, selected);
    }
}
