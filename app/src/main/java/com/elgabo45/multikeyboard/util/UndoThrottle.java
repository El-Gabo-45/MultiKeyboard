package com.elgabo45.multikeyboard.util;

/**
 * Coalesces per-character undo snapshots during fast typing. Snapshotting
 * calls InputConnection.getTextBeforeCursor(), which is a binder round-trip
 * to the editor; doing that on every key causes visible lag on old devices.
 */
public class UndoThrottle {
    public static final long TYPING_INTERVAL_MS = 300;

    private long lastTypingSnapshotMs = -TYPING_INTERVAL_MS;

    public boolean shouldSnapshotTyping(long nowMs) {
        if (nowMs - lastTypingSnapshotMs < TYPING_INTERVAL_MS) {
            return false;
        }
        lastTypingSnapshotMs = nowMs;
        return true;
    }

    public void onDiscreteAction() {
        lastTypingSnapshotMs = -TYPING_INTERVAL_MS;
    }

    public void reset() {
        lastTypingSnapshotMs = -TYPING_INTERVAL_MS;
    }
}
