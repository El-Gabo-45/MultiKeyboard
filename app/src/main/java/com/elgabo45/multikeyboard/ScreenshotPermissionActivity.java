package com.elgabo45.multikeyboard;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import com.elgabo45.multikeyboard.util.ScreenshotImporter;

/** Transparent activity that asks for media access so screenshots can be imported. */
public class ScreenshotPermissionActivity extends Activity {

    private static final int REQUEST_MEDIA = 7101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (ScreenshotImporter.hasPermission(this) || Build.VERSION.SDK_INT < 23) {
            notifyService();
            finish();
            return;
        }
        String[] permissions = ScreenshotImporter.requiredPermissions(this);
        if (permissions.length == 0) {
            notifyService();
            finish();
            return;
        }
        requestPermissions(permissions, REQUEST_MEDIA);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        notifyService();
        finish();
    }

    private void notifyService() {
        MultiKeyboardService.onScreenshotPermissionResult();
    }
}
