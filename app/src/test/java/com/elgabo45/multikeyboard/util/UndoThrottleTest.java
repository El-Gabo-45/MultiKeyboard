package com.elgabo45.multikeyboard.util;

import static org.junit.Assert.*;

import org.junit.Test;

public class UndoThrottleTest {

    @Test
    public void rapidTyping_coalescesSnapshotsIntoOneBurst() {
        UndoThrottle throttle = new UndoThrottle();
        long base = 10_000L;
        assertTrue(throttle.shouldSnapshotTyping(base));
        // Fast key presses (50-100ms apart) must not trigger binder snapshots.
        assertFalse(throttle.shouldSnapshotTyping(base + 50));
        assertFalse(throttle.shouldSnapshotTyping(base + 100));
        assertFalse(throttle.shouldSnapshotTyping(base + 250));
        // Once the burst is long enough, snapshot again.
        assertTrue(throttle.shouldSnapshotTyping(base + 300));
        assertFalse(throttle.shouldSnapshotTyping(base + 350));
    }

    @Test
    public void discreteAction_allowsNextTypingBurstSnapshot() {
        UndoThrottle throttle = new UndoThrottle();
        long base = 20_000L;
        assertTrue(throttle.shouldSnapshotTyping(base));
        throttle.onDiscreteAction();
        assertTrue(throttle.shouldSnapshotTyping(base + 20));
    }

    @Test
    public void reset_clearsPreviousBurstTiming() {
        UndoThrottle throttle = new UndoThrottle();
        long base = 30_000L;
        assertTrue(throttle.shouldSnapshotTyping(base));
        assertFalse(throttle.shouldSnapshotTyping(base + 20));
        throttle.reset();
        assertTrue(throttle.shouldSnapshotTyping(base + 30));
    }
}
