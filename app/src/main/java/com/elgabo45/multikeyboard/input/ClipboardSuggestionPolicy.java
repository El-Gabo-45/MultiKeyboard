package com.elgabo45.multikeyboard.input;

import com.elgabo45.multikeyboard.util.ClipboardEntry;
import com.elgabo45.multikeyboard.util.ClipboardImageStore;
import java.io.File;
import java.util.List;
import java.util.Locale;

/** Selects a safe clipboard suggestion for the current editor. */
public final class ClipboardSuggestionPolicy {

    private ClipboardSuggestionPolicy() {}

    public static ClipboardEntry choose(
            List<ClipboardEntry> entries,
            String[] acceptedImageMimeTypes,
            boolean addressesAllowed,
            String[] addressKeywords) {
        if (entries == null) {
            return null;
        }
        for (ClipboardEntry entry : entries) {
            if (entry == null) {
                continue;
            }
            if (entry.isImage()) {
                if (!ImageCommitSupport.acceptsMimeType(acceptedImageMimeTypes, entry.mime)
                        || entry.path == null
                        || entry.path.length() == 0
                        || !ClipboardImageStore.isCompleteImageFile(
                                new File(entry.path), entry.mime)) {
                    continue;
                }
                return entry;
            }
            if (entry.isText() && entry.text != null) {
                String trimmed = entry.text.trim();
                if (trimmed.length() == 0
                        || (!addressesAllowed && looksLikeContact(trimmed, addressKeywords))) {
                    continue;
                }
                return entry;
            }
        }
        return null;
    }

    static boolean looksLikeContact(String text, String[] addressKeywords) {
        if (text == null) {
            return false;
        }
        String trimmed = text.trim();
        int digits = 0;
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isDigit(trimmed.charAt(i))) {
                digits++;
            }
        }
        if (digits >= 6 && digits >= trimmed.length() * 2 / 3) {
            return true;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (addressKeywords != null) {
            for (String keyword : addressKeywords) {
                if (keyword != null && keyword.length() > 0 && lower.contains(keyword)) {
                    return true;
                }
            }
        }
        return false;
    }
}
