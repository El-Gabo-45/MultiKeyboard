package com.elgabo45.multikeyboard.util;

import java.io.File;

/** Test double: the policy smoke checks MIME eligibility, not image decoding. */
public final class ClipboardImageStore {
    private ClipboardImageStore() {}

    public static boolean isCompleteImageFile(File file, String mime) {
        return file != null;
    }
}
