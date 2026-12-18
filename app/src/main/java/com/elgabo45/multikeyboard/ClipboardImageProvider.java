package com.elgabo45.multikeyboard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import com.elgabo45.multikeyboard.util.ClipboardEntry;
import com.elgabo45.multikeyboard.util.ClipboardImageStore;
import java.io.File;
import java.io.FileNotFoundException;

/** Read-only provider that lets editors read cached clipboard images via temporary URI grants. */
public class ClipboardImageProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        if (uri == null) {
            return "image/*";
        }
        String mime = uri.getQueryParameter("mime");
        if (ClipboardEntry.isImageMime(mime)) {
            return ClipboardEntry.normalizeImageMime(mime);
        }
        return ClipboardEntry.mimeForFileName(uri.getLastPathSegment());
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri == null || getContext() == null) {
            throw new FileNotFoundException("No clipboard image");
        }
        File file = ClipboardImageStore.resolve(getContext(), uri.getLastPathSegment());
        if (file == null || !file.isFile()) {
            throw new FileNotFoundException("Clipboard image not found");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
