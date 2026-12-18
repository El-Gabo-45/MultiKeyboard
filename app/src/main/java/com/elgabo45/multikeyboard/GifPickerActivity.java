package com.elgabo45.multikeyboard;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

/** Small picker that lets the user choose a GIF/sticker/image and commits it to the IME. */
public class GifPickerActivity extends Activity {

    private static final int REQ_PICK = 901;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            String[] mimes = new String[] {"image/gif", "image/png", "image/webp", "image/jpeg"};
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
            if (Build.VERSION.SDK_INT >= 19) {
                intent.addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            }
            startActivityForResult(intent, REQ_PICK);
        } catch (Exception e) {
            // Fallback
            try {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                startActivityForResult(Intent.createChooser(intent, "GIF / Sticker"), REQ_PICK);
            } catch (Exception e2) {
                Toast.makeText(this, R.string.gif_not_supported, Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK) {
            if (resultCode == RESULT_OK && data != null) {
                Uri uri = data.getData();
                if (uri != null) {
                    try {
                        final int takeFlags =
                                data.getFlags()
                                        & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        if (Build.VERSION.SDK_INT >= 19
                                && (takeFlags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                            getContentResolver()
                                    .takePersistableUriPermission(
                                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        }
                    } catch (Exception ignored) {
                    }
                    MultiKeyboardService svc = MultiKeyboardService.getInstance();
                    boolean ok = false;
                    if (svc != null) {
                        ok = svc.commitImageUri(uri, null);
                    }
                    if (!ok) {
                        Toast.makeText(this, R.string.gif_not_supported, Toast.LENGTH_SHORT).show();
                    }
                }
            }
            finish();
        }
    }
}
