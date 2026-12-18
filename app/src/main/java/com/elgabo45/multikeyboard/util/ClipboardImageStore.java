package com.elgabo45.multikeyboard.util;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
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
        String own = resolveOwnContentUri(context, uri.toString());
        if (own != null) {
            return own;
        }
        String fileName = ClipboardEntry.stableImageFileName(uri.toString(), mime);
        File dir = directory(context);
        File dest = new File(dir, fileName);
        if (dest.isFile() && dest.length() > 0 && isCompleteImageFile(dest, mime)) {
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
                ok = isCompleteImageFile(temp, mime);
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

    /** Returns a cached image path for {@code sourceUri}, regardless of its image extension. */
    public static String findCached(Context context, String sourceUri) {
        if (context == null || sourceUri == null || sourceUri.length() == 0) {
            return null;
        }
        String sample = ClipboardEntry.stableImageFileName(sourceUri, "image/png");
        int dot = sample.lastIndexOf('.');
        if (dot <= 0) {
            return null;
        }
        String prefix = sample.substring(0, dot + 1);
        File dir = directory(context);
        File[] files = dir.listFiles();
        if (files == null) {
            return null;
        }
        for (File file : files) {
            if (file == null
                    || !file.isFile()
                    || file.length() <= 0
                    || file.getName().endsWith(".tmp")
                    || !file.getName().startsWith(prefix)) {
                continue;
            }
            if (!isCompleteImageFile(file, ClipboardEntry.mimeForFileName(file.getName()))) {
                continue;
            }
            return file.getAbsolutePath();
        }
        return null;
    }

    /** Downloads an HTTP(S) image into the local clipboard cache, rejecting non-images. */
    public static String copyFromUrl(Context context, String urlString, String mimeHint) {
        if (context == null || urlString == null || urlString.length() == 0) {
            return null;
        }
        String cached = findCached(context, urlString);
        if (cached != null) {
            return cached;
        }
        HttpURLConnection connection = null;
        InputStream in = null;
        File temp = null;
        try {
            URL url = new URL(urlString);
            String scheme = url.getProtocol().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            connection = (HttpURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(true);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty(
                    "User-Agent", "Mozilla/5.0 (Linux; Android) MultiKeyboard/1.0");
            connection.setRequestProperty("Accept", "image/*,*/*;q=0.8");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                return null;
            }
            long declaredLength = connection.getContentLength();
            if (declaredLength > MAX_IMAGE_BYTES) {
                return null;
            }
            String mime = normalizeContentType(connection.getContentType());
            if (!ClipboardEntry.isImageMime(mime)) {
                String guessed = ClipboardEntry.mimeForFileName(url.getPath());
                if (ClipboardEntry.isImageMime(guessed)) {
                    mime = guessed;
                }
            }
            if (!ClipboardEntry.isImageMime(mime) && ClipboardEntry.isImageMime(mimeHint)) {
                mime = ClipboardEntry.normalizeImageMime(mimeHint);
            }
            if (!ClipboardEntry.isImageMime(mime)) {
                return null;
            }
            File dir = directory(context);
            temp = File.createTempFile("clip_url_", ".tmp", dir);
            in = connection.getInputStream();
            OutputStream out = new FileOutputStream(temp);
            long total = 0;
            boolean tooLarge = false;
            try {
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_IMAGE_BYTES) {
                        tooLarge = true;
                        break;
                    }
                    out.write(buffer, 0, read);
                }
                out.flush();
            } finally {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (tooLarge || total <= 0 || !isCompleteImageFile(temp, mime)) {
                return null;
            }
            File dest = new File(dir, ClipboardEntry.stableImageFileName(urlString, mime));
            if (dest.exists()) {
                dest.delete();
            }
            if (!temp.renameTo(dest)) {
                return null;
            }
            temp = null;
            return dest.getAbsolutePath();
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
            if (temp != null) {
                temp.delete();
            }
        }
    }

    /** Decodes a data:image/... URI into the local clipboard cache. */
    public static String copyFromDataUri(Context context, String dataUri, String mimeHint) {
        if (context == null || dataUri == null || !dataUri.startsWith("data:image/")) {
            return null;
        }
        String cached = findCached(context, dataUri);
        if (cached != null) {
            return cached;
        }
        try {
            int comma = dataUri.indexOf(',');
            if (comma <= 5) {
                return null;
            }
            String meta = dataUri.substring(5, comma);
            boolean base64 = false;
            String mime = meta;
            int semicolon = meta.indexOf(';');
            if (semicolon >= 0) {
                mime = meta.substring(0, semicolon);
                base64 = meta.toLowerCase(Locale.ROOT).indexOf("base64") >= 0;
            }
            if (!ClipboardEntry.isImageMime(mime) && ClipboardEntry.isImageMime(mimeHint)) {
                mime = ClipboardEntry.normalizeImageMime(mimeHint);
            }
            if (!ClipboardEntry.isImageMime(mime)) {
                return null;
            }
            String payload = dataUri.substring(comma + 1);
            byte[] bytes = decodeDataPayload(payload, base64);
            if (bytes == null || bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                return null;
            }
            File dir = directory(context);
            File temp = File.createTempFile("clip_data_", ".tmp", dir);
            OutputStream out = new FileOutputStream(temp);
            try {
                out.write(bytes);
                out.flush();
            } finally {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (!isCompleteImageFile(temp, mime)) {
                temp.delete();
                return null;
            }
            File dest = new File(dir, ClipboardEntry.stableImageFileName(dataUri, mime));
            if (dest.exists()) {
                dest.delete();
            }
            if (!temp.renameTo(dest)) {
                temp.delete();
                return null;
            }
            return dest.getAbsolutePath();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final int KIND_UNKNOWN = 0;
    private static final int KIND_JPEG = 1;
    private static final int KIND_PNG = 2;
    private static final int KIND_GIF = 3;
    private static final int KIND_BMP = 4;
    private static final int KIND_WEBP = 5;

    /** Resolves a URI served by this app's clipboard image provider to its cached file. */
    public static String resolveOwnContentUri(Context context, String source) {
        if (context == null || source == null || source.length() == 0) {
            return null;
        }
        try {
            Uri uri = Uri.parse(source);
            if (!"content".equals(uri.getScheme())) {
                return null;
            }
            if (!(context.getPackageName() + ".clipboardimages").equals(uri.getAuthority())) {
                return null;
            }
            File file = resolve(context, uri.getLastPathSegment());
            if (file == null || !file.isFile() || file.length() <= 0) {
                return null;
            }
            if (!isCompleteImageFile(file, uri.getQueryParameter("mime"))) {
                return null;
            }
            return file.getAbsolutePath();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isCompleteImageFile(File file, String mimeHint) {
        if (file == null || !file.isFile() || file.length() <= 0) {
            return false;
        }
        RandomAccessFile raf = null;
        try {
            raf = new RandomAccessFile(file, "r");
            long length = raf.length();
            byte[] head = new byte[(int) Math.min(32L, length)];
            raf.readFully(head);
            int kind = detectImageKind(head);
            if (kind == KIND_JPEG) {
                return readTailContains(raf, length, new byte[] {(byte) 0xFF, (byte) 0xD9});
            }
            if (kind == KIND_PNG) {
                return readTailContains(raf, length, new byte[] {0x49, 0x45, 0x4E, 0x44});
            }
            if (kind == KIND_GIF) {
                int tailLength = (int) Math.min(64L, length);
                byte[] tail = new byte[tailLength];
                raf.seek(length - tailLength);
                raf.readFully(tail);
                return tail[tailLength - 1] == 0x3B;
            }
            if (kind == KIND_BMP) {
                long declared =
                        (head[2] & 0xffL)
                                | ((head[3] & 0xffL) << 8)
                                | ((head[4] & 0xffL) << 16)
                                | ((head[5] & 0xffL) << 24);
                return declared > 0L && declared >= 26L && declared <= length;
            }
            if (kind == KIND_WEBP) {
                long declared =
                        (head[4] & 0xffL)
                                | ((head[5] & 0xffL) << 8)
                                | ((head[6] & 0xffL) << 16)
                                | ((head[7] & 0xffL) << 24);
                return declared > 0L && declared + 8L <= length;
            }
            if (looksLikeSvg(raf, length)) {
                return true;
            }
            if (mimeHint != null && mimeHint.toLowerCase(Locale.ROOT).startsWith("image/svg")) {
                return false;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            return options.outWidth > 0 && options.outHeight > 0;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (raf != null) {
                try {
                    raf.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static int detectImageKind(byte[] head) {
        if (head == null) {
            return KIND_UNKNOWN;
        }
        if (head.length >= 8
                && (head[0] & 0xff) == 0x89
                && head[1] == 0x50
                && head[2] == 0x4E
                && head[3] == 0x47
                && head[4] == 0x0D
                && head[5] == 0x0A
                && head[6] == 0x1A
                && head[7] == 0x0A) {
            return KIND_PNG;
        }
        if (head.length >= 2 && (head[0] & 0xff) == 0xFF && (head[1] & 0xff) == 0xD8) {
            return KIND_JPEG;
        }
        if (head.length >= 6
                && head[0] == 'G'
                && head[1] == 'I'
                && head[2] == 'F'
                && head[3] == '8'
                && (head[4] == '7' || head[4] == '9')
                && head[5] == 'a') {
            return KIND_GIF;
        }
        if (head.length >= 2 && head[0] == 'B' && head[1] == 'M') {
            return KIND_BMP;
        }
        if (head.length >= 12
                && head[0] == 'R'
                && head[1] == 'I'
                && head[2] == 'F'
                && head[3] == 'F'
                && head[8] == 'W'
                && head[9] == 'E'
                && head[10] == 'B'
                && head[11] == 'P') {
            return KIND_WEBP;
        }
        return KIND_UNKNOWN;
    }

    private static boolean readTailContains(RandomAccessFile raf, long length, byte[] needle)
            throws Exception {
        int tailLength = (int) Math.min(65536L, length);
        byte[] tail = new byte[tailLength];
        raf.seek(length - tailLength);
        raf.readFully(tail);
        outer:
        for (int i = 0; i <= tail.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (tail[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean looksLikeSvg(RandomAccessFile raf, long length) {
        try {
            int size = (int) Math.min(4096L, length);
            byte[] text = new byte[size];
            raf.seek(0L);
            raf.readFully(text);
            String value = new String(text, "UTF-8").toLowerCase(Locale.ROOT);
            return value.contains("<svg");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String normalizeContentType(String value) {
        if (value == null) {
            return null;
        }
        String lower = value.trim().toLowerCase(Locale.ROOT);
        int semicolon = lower.indexOf(';');
        if (semicolon >= 0) {
            lower = lower.substring(0, semicolon).trim();
        }
        return lower;
    }

    private static byte[] decodeDataPayload(String payload, boolean base64) {
        try {
            if (base64) {
                return Base64.decode(payload, Base64.DEFAULT);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(payload.length());
            for (int i = 0; i < payload.length(); i++) {
                char c = payload.charAt(i);
                if (c == '%' && i + 2 < payload.length()) {
                    int high = Character.digit(payload.charAt(i + 1), 16);
                    int low = Character.digit(payload.charAt(i + 2), 16);
                    if (high >= 0 && low >= 0) {
                        out.write((high << 4) | low);
                        i += 2;
                        continue;
                    }
                }
                byte[] encoded = String.valueOf(c).getBytes("UTF-8");
                out.write(encoded, 0, encoded.length);
            }
            return out.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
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
