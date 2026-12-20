package com.elgabo45.multikeyboard.input;

import android.content.ClipDescription;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;

/** Owns the native image-content handshake with the currently focused editor. */
public final class ImageContentCommitter {

    private final Context context;
    private final EditorSession editorSession;

    public ImageContentCommitter(Context context, EditorSession editorSession) {
        this.context = context.getApplicationContext();
        this.editorSession = editorSession;
    }

    /**
     * Commit an image only when the active editor explicitly accepts its MIME type. Never turn an
     * image URI into text: returning false lets the caller keep the image in clipboard history.
     */
    public boolean commit(
            InputConnection connection, EditorInfo activeEditor, Uri uri, String offeredMime) {
        if (connection == null || uri == null || Build.VERSION.SDK_INT < 25) {
            return false;
        }
        EditorInfo editor = activeEditor != null ? activeEditor : editorSession.editorInfo();
        String[] acceptedTypes =
                editor != null
                        ? ImageCommitSupport.acceptedImageMimeTypes(editor)
                        : editorSession.acceptedImageMimeTypes();
        String mime = offeredMime == null ? "image/gif" : offeredMime;
        if (!editorSession.isActive() || !ImageCommitSupport.acceptsMimeType(acceptedTypes, mime)) {
            return false;
        }

        try {
            String targetPackage = editor == null ? null : editor.packageName;
            ClipDescription description = new ClipDescription("image", new String[] {mime});
            InputContentInfo contentInfo = new InputContentInfo(uri, description);
            int flags = 0;
            if (targetPackage != null && targetPackage.length() > 0) {
                try {
                    context.grantUriPermission(
                            targetPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    flags = 1; // InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
                } catch (SecurityException ignored) {
                    // Some providers already granted access through their content URI.
                }
            }
            Bundle options = new Bundle();
            Object result =
                    connection
                            .getClass()
                            .getMethod(
                                    "commitContent",
                                    InputContentInfo.class,
                                    int.class,
                                    Bundle.class)
                            .invoke(connection, contentInfo, Integer.valueOf(flags), options);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
