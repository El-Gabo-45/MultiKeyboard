package android.view.inputmethod;

import android.os.Bundle;

public interface InputConnection {
    public boolean commitContent(InputContentInfo info, int flags, Bundle options);
}
