package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Set;

/** Stores local copies of clipboard images so history entries survive URI permission expiry. */
public final class ClipboardImageStore {

    public static final String DIR_NAME = "clipboard_images";
    private static final long MAX_IMAGE_BYTES = 32L * 1024L * 1024L;

    private ClipboardImageStore() {}

    public static File directory(Context context) {
        File dir = new File(context.getFilesDir(), DIR_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    /**
     * Copies the stream at {@code uri} into the app's clipboard image cache and returns its
     * absolute path, or null when the URI cannot be read or the image is unreasonably large.
     */
    public static String copyFromUri(Context context, Uri uri, String mime) {
        if (context == null || uri == null) {
            return null;
        }
        String fileName = ClipboardEntry.stableImageFileName(uri.toString(), mime);
        File dir = directory(context);
        File dest = new File(dir, fileName);
        if (dest.isFile() && dest.length() > 0) {
            return dest.getAbsolutePath();
        }
        File temp = new File(dir, fileName + ".tmp");
        InputStream in = null;
        OutputStream out = null;
        boolean ok = false;
        try {
            in = context.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            out = new FileOutputStream(temp);
            byte[] buffer = new byte[16 * 1024];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_IMAGE_BYTES) {
                    break;
                }
                out.write(buffer, 0, read);
            }
            if (total > 0 && total <= MAX_IMAGE_BYTES) {
                out.flush();
                ok = true;
            }
        } catch (Throwable ignored) {
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
        if (!ok) {
            temp.delete();
            return null;
        }
        if (dest.exists()) {
            dest.delete();
        }
        if (!temp.renameTo(dest)) {
            temp.delete();
            return null;
        }
        return dest.getAbsolutePath();
    }

    public static Uri contentUri(Context context, String path, String mime) {
        String name = new File(path).getName();
        return new Uri.Builder()
                .scheme("content")
                .authority(context.getPackageName() + ".clipboardimages")
                .appendPath(name)
                .appendQueryParameter("mime", ClipboardEntry.normalizeImageMime(mime))
                .build();
    }

    /** Resolves a provider-supplied file name safely inside the clipboard image directory. */
    public static File resolve(Context context, String name) {
        if (context == null
                || name == null
                || name.length() == 0
                || name.indexOf('/') >= 0
                || name.indexOf('\\') >= 0
                || name.contains("..")) {
            return null;
        }
        File dir = directory(context);
        File file = new File(dir, name);
        try {
            File canonicalDir = dir.getCanonicalFile();
            File canonicalFile = file.getCanonicalFile();
            if (canonicalDir.equals(canonicalFile.getParentFile())) {
                return canonicalFile;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void delete(String path) {
        if (path == null || path.length() == 0) {
            return;
        }
        File file = new File(path);
        File parent = file.getParentFile();
        if (parent != null && DIR_NAME.equals(parent.getName())) {
            file.delete();
        }
    }

    public static void clearAll(Context context) {
        if (context == null) {
            return;
        }
        File dir = new File(context.getFilesDir(), DIR_NAME);
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
    }

    public static void pruneExcept(Context context, Set<String> keepPaths) {
        if (context == null) {
            return;
        }
        File dir = new File(context.getFilesDir(), DIR_NAME);
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (keepPaths == null || !keepPaths.contains(file.getAbsolutePath())) {
                file.delete();
            }
        }
    }
}
