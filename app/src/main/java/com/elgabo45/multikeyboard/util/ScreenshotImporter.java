package com.elgabo45.multikeyboard.util;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Imports recently taken screenshots into the persistent clipboard history. */
public final class ScreenshotImporter {

    private static final int MAX_IMPORTS = 5;
    private static final int MAX_SCAN = 120;
    private static final long RECENT_WINDOW_MS = 24L * 60L * 60L * 1000L;

    private ScreenshotImporter() {}

    public static boolean hasPermission(Context context) {
        if (context == null) {
            return false;
        }
        return isGranted(context, mediaPermission(context));
    }

    public static String[] requiredPermissions(Context context) {
        if (Build.VERSION.SDK_INT < 23) {
            return new String[0];
        }
        return new String[] {mediaPermission(context)};
    }

    private static String mediaPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33
                && context != null
                && context.getApplicationInfo().targetSdkVersion >= 33) {
            return Manifest.permission.READ_MEDIA_IMAGES;
        }
        return Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    public static int importRecent(Context context) {
        if (context == null || !hasPermission(context)) {
            return 0;
        }
        long windowStart = System.currentTimeMillis() - RECENT_WINDOW_MS;
        List<String[]> pending = new ArrayList<String[]>();
        Cursor cursor = null;
        try {
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String pathColumn = Build.VERSION.SDK_INT >= 29 ? "relative_path" : "_data";
            String[] projection = {
                "_id", "_display_name", "mime_type", "date_modified", pathColumn
            };
            cursor =
                    context.getContentResolver()
                            .query(collection, projection, null, null, "date_modified DESC");
            int scanned = 0;
            int candidates = 0;
            while (cursor != null
                    && cursor.moveToNext()
                    && scanned < MAX_SCAN
                    && candidates < MAX_IMPORTS) {
                scanned++;
                long id = cursor.getLong(0);
                String name = cursor.isNull(1) ? "" : cursor.getString(1);
                String mime = cursor.isNull(2) ? null : cursor.getString(2);
                long modified = normalizeTime(cursor.getLong(3));
                if (modified > 0L && modified < windowStart) {
                    break;
                }
                String path = cursor.isNull(4) ? "" : cursor.getString(4);
                if (!isScreenshot(name, path)) {
                    continue;
                }
                candidates++;
                if (!ClipboardEntry.isImageMime(mime)) {
                    mime = imageMimeForName(name, path);
                }
                if (!ClipboardEntry.isImageMime(mime)) {
                    continue;
                }
                Uri itemUri = ContentUris.withAppendedId(collection, id);
                if (ClipboardImageStore.findCached(context, itemUri.toString()) != null) {
                    continue;
                }
                String local = ClipboardImageStore.copyFromUri(context, itemUri, mime);
                if (local != null) {
                    long time = modified > 0L ? modified : System.currentTimeMillis();
                    pending.add(new String[] {local, mime, String.valueOf(time)});
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Throwable ignored) {
                }
            }
        }
        int imported = 0;
        for (int i = pending.size() - 1; i >= 0; i--) {
            String[] item = pending.get(i);
            if (item != null && item.length >= 3) {
                long time;
                try {
                    time = Long.parseLong(item[2]);
                } catch (Exception ignored) {
                    time = System.currentTimeMillis();
                }
                Prefs.addClipboardImage(context, item[0], item[1], time);
                imported++;
            }
        }
        return imported;
    }

    private static boolean isGranted(Context context, String permission) {
        try {
            return context.checkPermission(
                            permission, android.os.Process.myPid(), android.os.Process.myUid())
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static long normalizeTime(long value) {
        if (value <= 0L) {
            return 0L;
        }
        return value < 100000000000L ? value * 1000L : value;
    }

    private static boolean isScreenshot(String name, String path) {
        String value =
                ((name == null ? "" : name) + " " + (path == null ? "" : path))
                        .toLowerCase(Locale.ROOT);
        return value.contains("screenshot")
                || value.contains("screen_shot")
                || value.contains("screen-shot")
                || value.contains("screen shot")
                || value.contains("captura")
                || value.contains("capture d")
                || value.contains("bildschirmfoto");
    }

    private static String imageMimeForName(String name, String path) {
        String mime = ClipboardEntry.mimeForFileName(name);
        if (ClipboardEntry.isImageMime(mime) && !"image/*".equals(mime)) {
            return mime;
        }
        mime = ClipboardEntry.mimeForFileName(path);
        if (ClipboardEntry.isImageMime(mime) && !"image/*".equals(mime)) {
            return mime;
        }
        String combined =
                ((name == null ? "" : name) + " " + (path == null ? "" : path))
                        .toLowerCase(Locale.ROOT);
        if (combined.contains(".jpg") || combined.contains(".jpeg")) {
            return "image/jpeg";
        }
        if (combined.contains(".png")) {
            return "image/png";
        }
        if (combined.contains(".webp")) {
            return "image/webp";
        }
        if (combined.contains(".gif")) {
            return "image/gif";
        }
        if (combined.contains(".bmp")) {
            return "image/bmp";
        }
        return null;
    }
}
