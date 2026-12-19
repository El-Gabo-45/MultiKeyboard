package com.elgabo45.multikeyboard.util;

import java.security.MessageDigest;
import java.util.Locale;

/** Immutable clipboard item: either plain text or a locally cached image file. */
public final class ClipboardEntry {

    public static final int TYPE_TEXT = 0;
    public static final int TYPE_IMAGE = 1;

    public final int type;
    public final String text;
    public final String path;
    public final String mime;
    public final String sourceUri;
    public final long time;

    private ClipboardEntry(
            int type, String text, String path, String mime, String sourceUri, long time) {
        this.type = type;
        this.text = text;
        this.path = path;
        this.mime = mime;
        this.sourceUri = sourceUri;
        this.time = time;
    }

    public static ClipboardEntry text(String text) {
        return text(text, 0L);
    }

    public static ClipboardEntry text(String text, long time) {
        if (text == null || text.length() == 0) {
            return null;
        }
        return new ClipboardEntry(TYPE_TEXT, text, null, null, null, time);
    }

    public static ClipboardEntry image(String path, String mime, String sourceUri) {
        return image(path, mime, sourceUri, 0L);
    }

    public static ClipboardEntry image(String path, String mime, String sourceUri, long time) {
        if ((path == null || path.length() == 0)
                && (sourceUri == null || sourceUri.length() == 0)) {
            return null;
        }
        return new ClipboardEntry(
                TYPE_IMAGE, null, path, normalizeImageMime(mime), sourceUri, time);
    }

    public boolean isText() {
        return type == TYPE_TEXT;
    }

    public boolean isImage() {
        return type == TYPE_IMAGE;
    }

    public static boolean isImageMime(String mime) {
        if (mime == null) {
            return false;
        }
        String value = mime.trim().toLowerCase(Locale.ROOT);
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon).trim();
        }
        return value.startsWith("image/");
    }

    public static String firstImageMime(String[] mimeTypes) {
        if (mimeTypes == null) {
            return null;
        }
        for (String mime : mimeTypes) {
            if (isImageMime(mime)) {
                return mime;
            }
        }
        return null;
    }

    public static String normalizeImageMime(String mime) {
        if (!isImageMime(mime)) {
            return "image/*";
        }
        String value = mime.trim().toLowerCase(Locale.ROOT);
        int semicolon = value.indexOf(';');
        return semicolon >= 0 ? value.substring(0, semicolon).trim() : value;
    }

    public static String imageExtension(String mime) {
        String normalized = normalizeImageMime(mime);
        if ("image/png".equals(normalized)) {
            return "png";
        }
        if ("image/jpeg".equals(normalized) || "image/jpg".equals(normalized)) {
            return "jpg";
        }
        if ("image/gif".equals(normalized)) {
            return "gif";
        }
        if ("image/webp".equals(normalized)) {
            return "webp";
        }
        if ("image/bmp".equals(normalized) || "image/x-ms-bmp".equals(normalized)) {
            return "bmp";
        }
        if ("image/heic".equals(normalized)) {
            return "heic";
        }
        if ("image/heif".equals(normalized)) {
            return "heif";
        }
        if ("image/svg+xml".equals(normalized)) {
            return "svg";
        }
        return "img";
    }

    public static String mimeForFileName(String fileName) {
        if (fileName == null) {
            return "image/*";
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        String ext = dot >= 0 ? lower.substring(dot + 1) : "";
        if ("png".equals(ext)) {
            return "image/png";
        }
        if ("jpg".equals(ext) || "jpeg".equals(ext)) {
            return "image/jpeg";
        }
        if ("gif".equals(ext)) {
            return "image/gif";
        }
        if ("webp".equals(ext)) {
            return "image/webp";
        }
        if ("bmp".equals(ext)) {
            return "image/bmp";
        }
        if ("heic".equals(ext)) {
            return "image/heic";
        }
        if ("heif".equals(ext)) {
            return "image/heif";
        }
        if ("svg".equals(ext)) {
            return "image/svg+xml";
        }
        return "image/*";
    }

    /** Deterministic, filesystem-safe cache name derived from the source URI and MIME type. */
    public static String stableImageFileName(String sourceUri, String mime) {
        String identity = sourceUri == null ? "" : sourceUri;
        String hex;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] bytes = digest.digest(identity.getBytes("UTF-8"));
            StringBuilder out = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                out.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            hex = out.toString();
        } catch (Exception ignored) {
            hex = Integer.toHexString(identity.hashCode());
        }
        return "clip_" + hex + "." + imageExtension(mime);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ClipboardEntry)) {
            return false;
        }
        ClipboardEntry entry = (ClipboardEntry) other;
        if (type != entry.type) {
            return false;
        }
        if (type == TYPE_TEXT) {
            return text == null ? entry.text == null : text.equals(entry.text);
        }
        if (path != null || entry.path != null) {
            return path != null && path.equals(entry.path);
        }
        return nullSafeEquals(sourceUri, entry.sourceUri) && nullSafeEquals(mime, entry.mime);
    }

    @Override
    public int hashCode() {
        if (type == TYPE_TEXT) {
            return 31 + (text == null ? 0 : text.hashCode());
        }
        if (path != null) {
            return 37 + path.hashCode();
        }
        int result = 31 + (sourceUri == null ? 0 : sourceUri.hashCode());
        result = 31 * result + (mime == null ? 0 : mime.hashCode());
        return result;
    }

    private static boolean nullSafeEquals(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }
}
