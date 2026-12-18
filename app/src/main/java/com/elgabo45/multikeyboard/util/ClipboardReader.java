package com.elgabo45.multikeyboard.util;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;

/** Reads the system clipboard as a text or image entry without turning image URIs into text. */
public final class ClipboardReader {

    private ClipboardReader() {}

    public static ClipboardEntry readPrimary(Context context) {
        if (context == null) {
            return null;
        }
        try {
            ClipData clip = primaryClip(context);
            if (clip == null || clip.getItemCount() == 0) {
                return null;
            }
            ClipDescription description = clip.getDescription();
            ClipData.Item item = clip.getItemAt(0);
            if (item == null) {
                return null;
            }
            Uri uri = item.getUri();
            String imageMime = description == null ? null : firstImageMime(description);
            String uriListText = null;
            if (uri == null && description != null && hasMimeType(description, "text/uri-list")) {
                CharSequence raw = item.getText();
                if (raw == null) {
                    raw = item.coerceToText(context);
                }
                if (raw != null) {
                    String trimmed = raw.toString().trim();
                    if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) {
                        try {
                            uri = Uri.parse(trimmed);
                            uriListText = trimmed;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
            if (uri != null) {
                if (imageMime == null) {
                    try {
                        String resolved = context.getContentResolver().getType(uri);
                        if (ClipboardEntry.isImageMime(resolved)) {
                            imageMime = resolved;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                if (imageMime != null) {
                    String mime = ClipboardEntry.normalizeImageMime(imageMime);
                    String path = ClipboardImageStore.copyFromUri(context, uri, mime);
                    return ClipboardEntry.image(path, mime, uri.toString());
                }
            }
            if (uriListText != null) {
                return ClipboardEntry.text(uriListText);
            }
            CharSequence value = item.getText();
            if (value == null) {
                value = item.coerceToText(context);
            }
            if (value != null && value.length() > 0) {
                return ClipboardEntry.text(value.toString());
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Returns clipboard text; image clips deliberately yield an empty string. */
    public static String readText(Context context) {
        if (context == null) {
            return "";
        }
        try {
            ClipData clip = primaryClip(context);
            if (clip == null || clip.getItemCount() == 0) {
                return "";
            }
            ClipDescription description = clip.getDescription();
            ClipData.Item item = clip.getItemAt(0);
            if (item == null) {
                return "";
            }
            if (looksLikeImage(context, description, item)) {
                return "";
            }
            CharSequence value = item.getText();
            if (value == null) {
                value = item.coerceToText(context);
            }
            return value == null ? "" : value.toString();
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static boolean hasPrimaryImage(Context context) {
        if (context == null) {
            return false;
        }
        try {
            ClipData clip = primaryClip(context);
            if (clip == null || clip.getItemCount() == 0) {
                return false;
            }
            return looksLikeImage(context, clip.getDescription(), clip.getItemAt(0));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static ClipData primaryClip(Context context) {
        ClipboardManager manager =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null || !manager.hasPrimaryClip()) {
            return null;
        }
        return manager.getPrimaryClip();
    }

    private static boolean looksLikeImage(
            Context context, ClipDescription description, ClipData.Item item) {
        if (item == null) {
            return false;
        }
        String imageMime = description == null ? null : firstImageMime(description);
        Uri uri = item.getUri();
        if (uri == null && description != null && hasMimeType(description, "text/uri-list")) {
            CharSequence raw = item.getText();
            if (raw == null) {
                raw = item.coerceToText(context);
            }
            if (raw != null) {
                String trimmed = raw.toString().trim();
                if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) {
                    try {
                        uri = Uri.parse(trimmed);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        if (imageMime != null) {
            return true;
        }
        if (uri != null) {
            try {
                return ClipboardEntry.isImageMime(context.getContentResolver().getType(uri));
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static String firstImageMime(ClipDescription description) {
        int count = description.getMimeTypeCount();
        for (int i = 0; i < count; i++) {
            String mime = description.getMimeType(i);
            if (ClipboardEntry.isImageMime(mime)) {
                return mime;
            }
        }
        return null;
    }

    private static boolean hasMimeType(ClipDescription description, String wanted) {
        int count = description.getMimeTypeCount();
        for (int i = 0; i < count; i++) {
            String mime = description.getMimeType(i);
            if (mime != null && mime.equalsIgnoreCase(wanted)) {
                return true;
            }
        }
        return false;
    }
}
