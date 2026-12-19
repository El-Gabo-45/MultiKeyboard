package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import org.junit.Test;

public class AutoCorrectRejectionCacheTest {

    @Test
    public void rejectionExpiresAfterTtlToAllowLaterCorrections() {
        AutoCorrectRejectionCache cache = new AutoCorrectRejectionCache(1000L, 8);
        cache.reject("es\u0000holaa", 100L);
        assertTrue(cache.isRejected("es\u0000holaa", 1099L));
        assertFalse(cache.isRejected("es\u0000holaa", 1100L));
        assertFalse(cache.isRejected("es\u0000holaa", 2000L));
        assertFalse(cache.isRejected("es\u0000otra", 500L));
        assertFalse(cache.isRejected(null, 500L));
    }

    @Test
    public void rejectingAgainExtendsWindowAndEvictsOldestEntries() {
        AutoCorrectRejectionCache cache = new AutoCorrectRejectionCache(1000L, 2);
        cache.reject("a", 100L);
        cache.reject("a", 900L);
        cache.reject("b", 950L);
        assertTrue(cache.isRejected("a", 1800L));
        assertTrue(cache.isRejected("b", 1800L));

        cache.reject("c", 1000L);
        assertFalse(cache.isRejected("a", 1100L));
        assertTrue(cache.isRejected("b", 1100L));
        assertTrue(cache.isRejected("c", 1100L));
    }

    @Test
    public void clearForgetsRejectionsImmediately() {
        AutoCorrectRejectionCache cache = new AutoCorrectRejectionCache(1000L, 8);
        cache.reject("x", 10L);
        assertTrue(cache.isRejected("x", 20L));
        cache.clear();
        assertFalse(cache.isRejected("x", 20L));
    }
}
