package com.elgabo45.multikeyboard.input;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers auto-corrections the user just rejected so the same typo is not corrected again right
 * away. Entries expire after a short while, allowing later occurrences to be corrected normally.
 */
public final class AutoCorrectRejectionCache {

    private final long ttlMs;
    private final int maxEntries;
    private final Map<String, Long> expiresAt = new LinkedHashMap<String, Long>();

    public AutoCorrectRejectionCache(long ttlMs, int maxEntries) {
        if (ttlMs <= 0) {
            throw new IllegalArgumentException("ttlMs must be positive");
        }
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be positive");
        }
        this.ttlMs = ttlMs;
        this.maxEntries = maxEntries;
    }

    public boolean isRejected(String key, long now) {
        if (key == null) {
            return false;
        }
        Long expiry = expiresAt.get(key);
        if (expiry == null) {
            return false;
        }
        if (now >= expiry) {
            expiresAt.remove(key);
            return false;
        }
        return true;
    }

    public void reject(String key, long now) {
        if (key == null) {
            return;
        }
        removeExpired(now);
        expiresAt.remove(key);
        expiresAt.put(key, now + ttlMs);
        while (expiresAt.size() > maxEntries) {
            Iterator<String> iterator = expiresAt.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }

    public void clear() {
        expiresAt.clear();
    }

    private void removeExpired(long now) {
        Iterator<Map.Entry<String, Long>> iterator = expiresAt.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (now >= entry.getValue()) {
                iterator.remove();
            }
        }
    }
}
