package android.content;

import android.net.Uri;

public class Context {
    public Context getApplicationContext() {
        return this;
    }

    public void grantUriPermission(String pkg, Uri uri, int flags) {}
}
