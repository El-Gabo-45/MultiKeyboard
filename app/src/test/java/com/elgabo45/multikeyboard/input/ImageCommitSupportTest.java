package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ImageCommitSupportTest {

    @Test
    public void emptyOrTextOnlyMimeListsDoNotAdvertiseImagePaste() {
        assertFalse(ImageCommitSupport.acceptsImageMimeTypes(null));
        assertFalse(ImageCommitSupport.acceptsImageMimeTypes(new String[0]));
        assertFalse(ImageCommitSupport.acceptsImageMimeTypes(new String[] {"text/plain"}));
        assertFalse(ImageCommitSupport.acceptsImageMimeTypes(new String[] {"*/*"}));
    }

    @Test
    public void wildcardOrExplicitImageMimeEnablesImagePaste() {
        assertTrue(ImageCommitSupport.acceptsImageMimeTypes(new String[] {"image/*"}));
        assertTrue(ImageCommitSupport.acceptsImageMimeTypes(new String[] {"image/png"}));
        assertTrue(
                ImageCommitSupport.acceptsImageMimeTypes(
                        new String[] {"text/plain", "image/jpeg"}));
    }

    @Test
    public void offeredMimeMustMatchAdvertisedImageType() {
        assertTrue(ImageCommitSupport.acceptsMimeType(new String[] {"image/*"}, "image/png"));
        assertTrue(ImageCommitSupport.acceptsMimeType(new String[] {"image/png"}, "image/png"));
        assertFalse(ImageCommitSupport.acceptsMimeType(new String[] {"image/png"}, "image/gif"));
        assertFalse(ImageCommitSupport.acceptsMimeType(new String[] {"text/plain"}, "image/png"));
    }
}
