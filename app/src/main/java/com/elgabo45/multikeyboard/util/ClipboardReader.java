package com.elgabo45.multikeyboard.util;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Parcelable;
import java.util.Locale;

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
            String descriptionImageMime = description == null ? null : firstImageMime(description);
            String fallbackText = null;
            String fallbackSource = null;
            for (int i = 0; i < clip.getItemCount(); i++) {
                ClipData.Item item = clip.getItemAt(i);
                if (item == null) {
                    continue;
                }
                String directUri = uriFromItem(item);
                if (directUri != null) {
                    ClipboardEntry entry =
                            localImageEntry(context, directUri, descriptionImageMime, false);
                    if (entry != null) {
                        return entry;
                    }
                    if (isHttpUrl(directUri)) {
                        entry = cachedRemoteEntry(context, directUri, descriptionImageMime);
                        if (entry != null) {
                            return entry;
                        }
                        if (fallbackSource == null) {
                            fallbackSource = directUri;
                        }
                    }
                }
                String source = imageSourceFromItem(item);
                if (source != null) {
                    ClipboardEntry entry =
                            imageEntryFromSource(context, source, descriptionImageMime, true);
                    if (entry != null) {
                        return entry;
                    }
                    if (fallbackSource == null
                            && (isHttpUrl(source)
                                    || source.startsWith("data:image/")
                                    || source.startsWith("content://")
                                    || source.startsWith("file://"))) {
                        fallbackSource = source;
                    }
                }
                String text = itemText(context, item);
                if (text != null && text.length() > 0 && fallbackText == null) {
                    fallbackText = text;
                }
            }
            if (fallbackSource != null
                    && (fallbackText == null
                            || looksLikeHtml(fallbackText)
                            || fallbackText.trim().equals(fallbackSource))) {
                return ClipboardEntry.text(fallbackSource);
            }
            if (fallbackText != null) {
                return ClipboardEntry.text(fallbackText);
            }
            if (fallbackSource != null) {
                return ClipboardEntry.text(fallbackSource);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Resolves the primary clip into an image that can be shown in the clipboard panel and saved
     * locally. May download an image URL, so call it from a background thread.
     */
    public static ClipboardEntry capturePrimaryImage(Context context) {
        if (context == null) {
            return null;
        }
        try {
            ClipboardEntry local = readPrimary(context);
            if (local != null && local.isImage()) {
                return local;
            }
            ClipData clip = primaryClip(context);
            if (clip == null || clip.getItemCount() == 0) {
                return null;
            }
            ClipDescription description = clip.getDescription();
            String descriptionImageMime = description == null ? null : firstImageMime(description);
            String source = findRemoteImageSource(context, clip, descriptionImageMime);
            if (source == null) {
                return null;
            }
            if (source.startsWith("data:image/")) {
                return imageEntryFromSource(context, source, descriptionImageMime, true);
            }
            if (source.startsWith("content://") || source.startsWith("file://")) {
                return localImageEntry(context, source, descriptionImageMime, true);
            }
            if (!isHttpUrl(source)) {
                return null;
            }
            String path = ClipboardImageStore.copyFromUrl(context, source, descriptionImageMime);
            if (path == null) {
                return null;
            }
            String mime =
                    ClipboardEntry.isImageMime(descriptionImageMime)
                            ? descriptionImageMime
                            : ClipboardEntry.mimeForFileName(path);
            return ClipboardEntry.image(path, ClipboardEntry.normalizeImageMime(mime), source);
        } catch (Throwable ignored) {
            return null;
        }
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
            String descriptionImageMime = description == null ? null : firstImageMime(description);
            for (int i = 0; i < clip.getItemCount(); i++) {
                ClipData.Item item = clip.getItemAt(i);
                if (item == null || looksLikeImage(context, descriptionImageMime, item)) {
                    continue;
                }
                CharSequence value = item.getText();
                if ((value == null || value.length() == 0) && item.getHtmlText() != null) {
                    String html = item.getHtmlText().toString();
                    String source = extractImageSourceFromHtml(html);
                    if (source != null) {
                        continue;
                    }
                    value = html;
                }
                if (value == null || value.length() == 0) {
                    value = item.coerceToText(context);
                }
                if (value != null && value.length() > 0) {
                    return value.toString();
                }
            }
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
            ClipDescription description = clip.getDescription();
            String descriptionImageMime = description == null ? null : firstImageMime(description);
            for (int i = 0; i < clip.getItemCount(); i++) {
                if (looksLikeImage(context, descriptionImageMime, clip.getItemAt(i))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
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
            Context context, String descriptionImageMime, ClipData.Item item) {
        if (item == null) {
            return false;
        }
        if (ClipboardEntry.isImageMime(descriptionImageMime)) {
            return true;
        }
        String directUri = uriFromItem(item);
        if (directUri != null) {
            if (ClipboardEntry.isImageMime(imageMimeForUri(context, Uri.parse(directUri), null))) {
                return true;
            }
            if (isHttpUrl(directUri)
                    && (looksLikeImageUrl(directUri)
                            || ClipboardImageStore.findCached(context, directUri) != null)) {
                return true;
            }
        }
        String source = imageSourceFromItem(item);
        if (source == null) {
            return false;
        }
        if (source.startsWith("data:image/")) {
            return true;
        }
        if (source.startsWith("content://") || source.startsWith("file://")) {
            return ClipboardEntry.isImageMime(imageMimeForUri(context, Uri.parse(source), null))
                    || looksLikeImageFile(source);
        }
        return isHttpUrl(source)
                && (looksLikeImageUrl(source)
                        || ClipboardImageStore.findCached(context, source) != null);
    }

    private static String uriFromItem(ClipData.Item item) {
        Uri uri = item.getUri();
        if (uri != null) {
            return uri.toString();
        }
        Intent intent = item.getIntent();
        if (intent == null) {
            return null;
        }
        try {
            Parcelable stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream instanceof Uri) {
                return stream.toString();
            }
        } catch (Throwable ignored) {
        }
        ClipData intentClip = intent.getClipData();
        if (intentClip != null && intentClip.getItemCount() > 0) {
            ClipData.Item nested = intentClip.getItemAt(0);
            if (nested != null && nested.getUri() != null) {
                return nested.getUri().toString();
            }
        }
        Uri data = intent.getData();
        if (data != null) {
            String type = intent.getType();
            if (Intent.ACTION_SEND.equals(intent.getAction())
                    || (type != null && type.startsWith("image/"))) {
                return data.toString();
            }
        }
        return null;
    }

    private static String imageSourceFromItem(ClipData.Item item) {
        CharSequence html = item.getHtmlText();
        if (html != null) {
            String source = extractImageSourceFromHtml(html.toString());
            if (source != null) {
                return source;
            }
        }
        CharSequence text = item.getText();
        if (text != null) {
            return extractImageSourceFromText(text.toString());
        }
        return null;
    }

    private static String findRemoteImageSource(
            Context context, ClipData clip, String descriptionImageMime) {
        for (int i = 0; i < clip.getItemCount(); i++) {
            ClipData.Item item = clip.getItemAt(i);
            if (item == null) {
                continue;
            }
            String source = null;
            boolean fromHtml = false;
            CharSequence html = item.getHtmlText();
            if (html != null) {
                source = extractImageSourceFromHtml(html.toString());
                fromHtml = source != null;
            }
            if (source == null) {
                CharSequence text = item.getText();
                if (text != null) {
                    source = extractImageSourceFromText(text.toString());
                    fromHtml = source != null && looksLikeHtml(text.toString());
                }
            }
            if (source == null) {
                source = uriFromItem(item);
            }
            if (source == null) {
                continue;
            }
            if (isHttpUrl(source)) {
                if (fromHtml
                        || ClipboardEntry.isImageMime(descriptionImageMime)
                        || looksLikeImageUrl(source)
                        || ClipboardImageStore.findCached(context, source) != null) {
                    return source;
                }
                continue;
            }
            if (source.startsWith("content://") || source.startsWith("file://")) {
                String mime = imageMimeForUri(context, Uri.parse(source), descriptionImageMime);
                if (ClipboardEntry.isImageMime(mime) || looksLikeImageFile(source)) {
                    return source;
                }
            }
        }
        return null;
    }

    private static ClipboardEntry imageEntryFromSource(
            Context context, String source, String descriptionImageMime, boolean allowUnknown) {
        if (source == null || source.length() == 0) {
            return null;
        }
        if (source.startsWith("data:image/")) {
            String mime = mimeFromDataUri(source);
            if (!ClipboardEntry.isImageMime(mime)) {
                mime = descriptionImageMime;
            }
            String path = ClipboardImageStore.copyFromDataUri(context, source, mime);
            if (path == null) {
                return null;
            }
            if (!ClipboardEntry.isImageMime(mime)) {
                mime = ClipboardEntry.mimeForFileName(path);
            }
            return ClipboardEntry.image(path, ClipboardEntry.normalizeImageMime(mime), source);
        }
        if (source.startsWith("content://") || source.startsWith("file://")) {
            return localImageEntry(context, source, descriptionImageMime, allowUnknown);
        }
        if (isHttpUrl(source)) {
            return cachedRemoteEntry(context, source, descriptionImageMime);
        }
        return null;
    }

    private static ClipboardEntry localImageEntry(
            Context context, String source, String descriptionImageMime, boolean allowUnknown) {
        if (source == null || source.length() == 0) {
            return null;
        }
        String own = ClipboardImageStore.resolveOwnContentUri(context, source);
        if (own != null) {
            String mime =
                    ClipboardEntry.isImageMime(descriptionImageMime)
                            ? descriptionImageMime
                            : ClipboardEntry.mimeForFileName(own);
            return ClipboardEntry.image(own, ClipboardEntry.normalizeImageMime(mime), source);
        }
        String cached = ClipboardImageStore.findCached(context, source);
        if (cached != null) {
            String mime =
                    ClipboardEntry.isImageMime(descriptionImageMime)
                            ? descriptionImageMime
                            : ClipboardEntry.mimeForFileName(cached);
            return ClipboardEntry.image(cached, ClipboardEntry.normalizeImageMime(mime), source);
        }
        Uri uri;
        try {
            uri = Uri.parse(source);
        } catch (Throwable ignored) {
            return null;
        }
        String mime = imageMimeForUri(context, uri, descriptionImageMime);
        if (!ClipboardEntry.isImageMime(mime)) {
            if (!allowUnknown) {
                return null;
            }
            mime = "image/*";
        }
        String path = ClipboardImageStore.copyFromUri(context, uri, mime);
        if (path == null) {
            return ClipboardEntry.image(null, ClipboardEntry.normalizeImageMime(mime), source);
        }
        if (!ClipboardEntry.isImageMime(descriptionImageMime)
                && "image/*".equals(ClipboardEntry.normalizeImageMime(mime))) {
            String guessed = ClipboardEntry.mimeForFileName(path);
            if (ClipboardEntry.isImageMime(guessed)) {
                mime = guessed;
            }
        }
        return ClipboardEntry.image(path, ClipboardEntry.normalizeImageMime(mime), source);
    }

    private static ClipboardEntry cachedRemoteEntry(
            Context context, String source, String descriptionImageMime) {
        String cached = ClipboardImageStore.findCached(context, source);
        if (cached == null) {
            return null;
        }
        String mime =
                ClipboardEntry.isImageMime(descriptionImageMime)
                        ? descriptionImageMime
                        : ClipboardEntry.mimeForFileName(cached);
        return ClipboardEntry.image(cached, ClipboardEntry.normalizeImageMime(mime), source);
    }

    private static String imageMimeForUri(Context context, Uri uri, String descriptionImageMime) {
        if (ClipboardEntry.isImageMime(descriptionImageMime)) {
            return descriptionImageMime;
        }
        if (uri == null) {
            return null;
        }
        try {
            String resolved = context.getContentResolver().getType(uri);
            if (ClipboardEntry.isImageMime(resolved)) {
                return resolved;
            }
        } catch (Throwable ignored) {
        }
        String path = uri.getPath();
        if (path != null) {
            String guessed = ClipboardEntry.mimeForFileName(path);
            if (ClipboardEntry.isImageMime(guessed)) {
                return guessed;
            }
        }
        return null;
    }

    private static String itemText(Context context, ClipData.Item item) {
        CharSequence value = item.getText();
        if (value == null || value.length() == 0) {
            value = item.coerceToText(context);
        }
        return value == null ? null : value.toString();
    }

    private static String extractImageSourceFromText(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() == 0) {
            return null;
        }
        if (trimmed.startsWith("data:image/")) {
            int newline = trimmed.indexOf('\n');
            return newline >= 0 ? trimmed.substring(0, newline).trim() : trimmed;
        }
        String fromHtml = extractImageSourceFromHtml(trimmed);
        if (fromHtml != null) {
            return fromHtml;
        }
        String single = extractSingleUriOrUrl(trimmed);
        if (single == null) {
            return null;
        }
        if (single.startsWith("content://")
                || single.startsWith("file://")
                || single.startsWith("http://")
                || single.startsWith("https://")) {
            return single;
        }
        return null;
    }

    private static String extractSingleUriOrUrl(String raw) {
        String[] lines = raw.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.length() == 0 || trimmed.charAt(0) == '#') {
                continue;
            }
            if ((trimmed.startsWith("content://")
                            || trimmed.startsWith("file://")
                            || trimmed.startsWith("http://")
                            || trimmed.startsWith("https://"))
                    && trimmed.indexOf(' ') < 0) {
                return trimmed;
            }
        }
        return null;
    }

    private static String extractImageSourceFromHtml(String html) {
        if (html == null || html.length() == 0) {
            return null;
        }
        String lower = html.toLowerCase(Locale.ROOT);
        int from = 0;
        while (true) {
            int index = lower.indexOf("<img", from);
            if (index < 0) {
                break;
            }
            int tagEnd = html.indexOf('>', index + 4);
            if (tagEnd < 0) {
                tagEnd = html.length();
            }
            String tag = html.substring(index, tagEnd);
            String src = extractAttribute(tag, "src");
            if (src == null) {
                src = extractAttribute(tag, "data-src");
            }
            if (src != null) {
                src = unescapeHtml(src.trim());
                if (isImageSource(src)) {
                    return src;
                }
            }
            from = tagEnd + 1;
        }
        int meta = lower.indexOf("og:image");
        if (meta >= 0) {
            int tagStart = lower.lastIndexOf("<meta", meta);
            if (tagStart >= 0) {
                int tagEnd = html.indexOf('>', meta);
                if (tagEnd < 0) {
                    tagEnd = html.length();
                }
                String tag = html.substring(tagStart, tagEnd);
                String content = extractAttribute(tag, "content");
                if (content != null) {
                    content = unescapeHtml(content.trim());
                    if (isImageSource(content)) {
                        return content;
                    }
                }
            }
        }
        return null;
    }

    private static String extractAttribute(String tag, String name) {
        if (tag == null || name == null) {
            return null;
        }
        String lower = tag.toLowerCase(Locale.ROOT);
        String wanted = name.toLowerCase(Locale.ROOT);
        int from = 0;
        while (true) {
            int index = lower.indexOf(wanted, from);
            if (index < 0) {
                return null;
            }
            int before = index - 1;
            if (before >= 0) {
                char c = lower.charAt(before);
                if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                    from = index + wanted.length();
                    continue;
                }
            }
            int pos = index + wanted.length();
            while (pos < tag.length() && Character.isWhitespace(tag.charAt(pos))) {
                pos++;
            }
            if (pos >= tag.length() || tag.charAt(pos) != '=') {
                from = index + wanted.length();
                continue;
            }
            pos++;
            while (pos < tag.length() && Character.isWhitespace(tag.charAt(pos))) {
                pos++;
            }
            if (pos >= tag.length()) {
                return null;
            }
            char quote = tag.charAt(pos);
            if (quote == '"' || quote == '\'') {
                int end = tag.indexOf(quote, pos + 1);
                if (end < 0) {
                    return tag.substring(pos + 1).trim();
                }
                return tag.substring(pos + 1, end).trim();
            }
            int end = pos;
            while (end < tag.length()
                    && !Character.isWhitespace(tag.charAt(end))
                    && tag.charAt(end) != '>') {
                end++;
            }
            return tag.substring(pos, end).trim();
        }
    }

    private static boolean isImageSource(String source) {
        if (source == null) {
            return false;
        }
        return source.startsWith("data:image/")
                || source.startsWith("content://")
                || source.startsWith("file://")
                || source.startsWith("http://")
                || source.startsWith("https://");
    }

    private static String unescapeHtml(String value) {
        if (value == null || value.indexOf('&') < 0) {
            return value;
        }
        return value.replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&apos;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">");
    }

    private static boolean looksLikeHtml(String value) {
        if (value == null) {
            return false;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.indexOf("<img") >= 0 || lower.indexOf("<html") >= 0;
    }

    private static boolean isHttpUrl(String value) {
        return value != null && (value.startsWith("http://") || value.startsWith("https://"));
    }

    private static boolean looksLikeImageUrl(String value) {
        if (value == null) {
            return false;
        }
        int end = value.length();
        int query = value.indexOf('?');
        if (query >= 0) {
            end = query;
        }
        int hash = value.indexOf('#');
        if (hash >= 0 && hash < end) {
            end = hash;
        }
        String path = value.substring(0, end).toLowerCase(Locale.ROOT);
        return path.endsWith(".png")
                || path.endsWith(".jpg")
                || path.endsWith(".jpeg")
                || path.endsWith(".gif")
                || path.endsWith(".webp")
                || path.endsWith(".bmp")
                || path.endsWith(".heic")
                || path.endsWith(".heif")
                || path.endsWith(".svg");
    }

    private static boolean looksLikeImageFile(String source) {
        if (source == null) {
            return false;
        }
        int end = source.length();
        int query = source.indexOf('?');
        if (query >= 0) {
            end = query;
        }
        int hash = source.indexOf('#');
        if (hash >= 0 && hash < end) {
            end = hash;
        }
        String path = source.substring(0, end).toLowerCase(Locale.ROOT);
        return path.endsWith(".png")
                || path.endsWith(".jpg")
                || path.endsWith(".jpeg")
                || path.endsWith(".gif")
                || path.endsWith(".webp")
                || path.endsWith(".bmp")
                || path.endsWith(".heic")
                || path.endsWith(".heif")
                || path.endsWith(".svg");
    }

    private static String mimeFromDataUri(String source) {
        if (source == null || !source.startsWith("data:")) {
            return null;
        }
        int comma = source.indexOf(',');
        int semicolon = source.indexOf(';');
        int end = comma < 0 ? source.length() : comma;
        if (semicolon >= 0 && semicolon < end) {
            end = semicolon;
        }
        return source.substring(5, end).trim();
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
}
