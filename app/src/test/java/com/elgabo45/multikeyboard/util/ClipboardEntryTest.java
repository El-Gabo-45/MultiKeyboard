package com.elgabo45.multikeyboard.util;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import org.junit.Test;

public class ClipboardEntryTest {

    @Test
    public void textFactoryRejectsEmptyValues() {
        assertNull(ClipboardEntry.text(null));
        assertNull(ClipboardEntry.text(""));
        String token = TestTokens.letters(301, 5);
        ClipboardEntry entry = ClipboardEntry.text(token);
        assertNotNull(entry);
        assertTrue(entry.isText());
        assertFalse(entry.isImage());
        assertEquals(token, entry.text);
    }

    @Test
    public void imageMimeClassificationIsCaseInsensitive() {
        assertTrue(ClipboardEntry.isImageMime("image/png"));
        assertTrue(ClipboardEntry.isImageMime("IMAGE/JPEG; charset=binary"));
        assertFalse(ClipboardEntry.isImageMime("text/plain"));
        assertFalse(ClipboardEntry.isImageMime(""));
        assertFalse(ClipboardEntry.isImageMime(null));
        assertEquals("image/*", ClipboardEntry.normalizeImageMime("text/plain"));
    }

    @Test
    public void imageExtensionsAndMimeRoundTrip() {
        assertEquals("png", ClipboardEntry.imageExtension("image/png"));
        assertEquals("jpg", ClipboardEntry.imageExtension("image/jpeg"));
        assertEquals("gif", ClipboardEntry.imageExtension("image/gif"));
        assertEquals("webp", ClipboardEntry.imageExtension("image/webp"));
        assertEquals("img", ClipboardEntry.imageExtension("application/octet-stream"));
        assertEquals("image/png", ClipboardEntry.mimeForFileName("clip_abc.png"));
        assertEquals("image/jpeg", ClipboardEntry.mimeForFileName("clip_abc.JPG"));
        assertEquals("image/*", ClipboardEntry.mimeForFileName("clip_abc.unknown"));
    }

    @Test
    public void stableImageFileNameIsDeterministicAndSafe() {
        String first = TestTokens.letters(302, 6);
        String second = TestTokens.letters(303, 6);
        String a = ClipboardEntry.stableImageFileName("content://provider/" + first, "image/png");
        String b = ClipboardEntry.stableImageFileName("content://provider/" + first, "image/png");
        String c = ClipboardEntry.stableImageFileName("content://provider/" + second, "image/png");
        String jpeg =
                ClipboardEntry.stableImageFileName("content://provider/" + first, "image/jpeg");
        assertEquals(a, b);
        assertNotEquals(a, c);
        assertTrue(a.endsWith(".png"));
        assertTrue(jpeg.endsWith(".jpg"));
        assertFalse(a.contains("/"));
        assertFalse(a.contains(".."));
        assertFalse(a.contains("content:"));
    }

    @Test
    public void imageEntriesMatchByCachedPath() {
        String path = "/tmp/" + TestTokens.letters(304, 8) + ".png";
        ClipboardEntry primary = ClipboardEntry.image(path, "image/png", "content://screenshot/1");
        ClipboardEntry history = ClipboardEntry.image(path, "image/png", null);
        assertEquals(primary, history);
        assertEquals(primary.hashCode(), history.hashCode());
        ClipboardEntry other = ClipboardEntry.image(path + ".other", "image/png", null);
        assertNotEquals(primary, other);
        assertNull(ClipboardEntry.image(null, "image/png", null));
    }
}
