package com.elgabo45.multikeyboard.input;

import android.os.Build;
import android.view.inputmethod.EditorInfo;
import java.util.Locale;

/** Checks whether the active editor explicitly advertises native image-content support. */
public final class ImageCommitSupport {

    private ImageCommitSupport() {}

    /**
     * API 25 introduced InputConnection.commitContent and EditorInfo.contentMimeTypes. This IME
     * uses that native contract, so older editors must not be offered image-paste UI.
     */
    public static boolean acceptsImages(EditorInfo editorInfo) {
        return acceptsImageMimeTypes(acceptedImageMimeTypes(editorInfo));
    }

    public static String[] acceptedImageMimeTypes(EditorInfo editorInfo) {
        if ((Build.VERSION.SDK_INT > 0 && Build.VERSION.SDK_INT < 25)
                || editorInfo == null
                || editorInfo.contentMimeTypes == null) {
            return new String[0];
        }
        String[] source = editorInfo.contentMimeTypes;
        java.util.ArrayList<String> imageTypes = new java.util.ArrayList<String>();
        for (String value : source) {
            if (isImageMime(value)) {
                imageTypes.add(value.trim());
            }
        }
        return imageTypes.toArray(new String[imageTypes.size()]);
    }

    /** Pure MIME check used by tests and by content-commit preflight validation. */
    public static boolean acceptsImageMimeTypes(String[] acceptedTypes) {
        if (acceptedTypes == null || acceptedTypes.length == 0) {
            return false;
        }
        for (String value : acceptedTypes) {
            if (value == null) {
                continue;
            }
            String mime = value.trim().toLowerCase(Locale.ROOT);
            if ("image/*".equals(mime) || mime.matches("image/[a-z0-9.+-]+")) {
                return true;
            }
        }
        return false;
    }

    /** True when the active editor's advertised list accepts this particular image MIME. */
    public static boolean acceptsMimeType(String[] acceptedTypes, String offeredType) {
        if (!isImageMime(offeredType) || acceptedTypes == null) {
            return false;
        }
        String offered = offeredType.trim().toLowerCase(Locale.ROOT);
        for (String value : acceptedTypes) {
            if (value == null) {
                continue;
            }
            String accepted = value.trim().toLowerCase(Locale.ROOT);
            if ("image/*".equals(accepted) || accepted.equals(offered)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isImageMime(String mime) {
        if (mime == null) {
            return false;
        }
        String value = mime.trim().toLowerCase(Locale.ROOT);
        return "image/*".equals(value) || value.matches("image/[a-z0-9.+-]+");
    }
}
