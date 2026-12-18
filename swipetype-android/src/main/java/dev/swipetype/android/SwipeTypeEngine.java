package dev.swipetype.android;

import android.content.Context;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Backwards-compatible facade for the original package name. JNI is owned exclusively by
 * dev.dettmer.swipetype.android.SwipeTypeEngine.
 */
@Deprecated
public final class SwipeTypeEngine {

    private final dev.dettmer.swipetype.android.SwipeTypeEngine delegate =
            new dev.dettmer.swipetype.android.SwipeTypeEngine();
    private SwipeTypeAdapter adapter;

    public synchronized void init(Context context, final SwipeTypeAdapter adapter) {
        if (adapter == null)
            throw new IllegalArgumentException("SwipeTypeAdapter must not be null");
        this.adapter = adapter;
        delegate.init(
                context,
                new dev.dettmer.swipetype.android.SwipeTypeAdapter() {
                    @Override
                    public void onInit(dev.dettmer.swipetype.android.SwipeTypeEngine engine) {
                        adapter.onInit(SwipeTypeEngine.this);
                    }

                    @Override
                    public dev.dettmer.swipetype.android.KeyboardLayoutDescriptor
                            getKeyboardLayout() {
                        return convertLayout(adapter.getKeyboardLayout());
                    }

                    @Override
                    public void onCandidatesReady(
                            List<dev.dettmer.swipetype.android.SwipeTypeCandidate> candidates) {
                        List<SwipeTypeCandidate> converted = new ArrayList<SwipeTypeCandidate>();
                        if (candidates != null) {
                            for (dev.dettmer.swipetype.android.SwipeTypeCandidate candidate :
                                    candidates) {
                                converted.add(
                                        new SwipeTypeCandidate(
                                                candidate.word,
                                                candidate.confidence,
                                                candidate.sourceFlags));
                            }
                        }
                        adapter.onCandidatesReady(converted);
                    }

                    @Override
                    public void onError(dev.dettmer.swipetype.android.SwipeTypeError error) {
                        try {
                            adapter.onError(SwipeTypeError.valueOf(error.name()));
                        } catch (IllegalArgumentException unknown) {
                            adapter.onError(SwipeTypeError.UNKNOWN);
                        }
                    }
                });
    }

    public synchronized boolean loadDictionary(String languageTag, InputStream dictStream) {
        return delegate.loadDictionary(languageTag, dictStream);
    }

    public void processGesture(List<GesturePoint> points) {
        if (points == null) {
            delegate.processGesture(null);
            return;
        }
        List<dev.dettmer.swipetype.android.GesturePoint> converted =
                new ArrayList<dev.dettmer.swipetype.android.GesturePoint>(points.size());
        for (GesturePoint point : points) {
            converted.add(
                    new dev.dettmer.swipetype.android.GesturePoint(
                            point.x, point.y, point.timestamp));
        }
        delegate.processGesture(converted);
    }

    public synchronized void notifyLayoutChanged() {
        delegate.notifyLayoutChanged();
    }

    public synchronized void unloadDictionary() {
        delegate.unloadDictionary();
    }

    public synchronized boolean isInitialized() {
        return delegate.isInitialized();
    }

    public synchronized void shutdown() {
        delegate.shutdown();
        adapter = null;
    }

    private static dev.dettmer.swipetype.android.KeyboardLayoutDescriptor convertLayout(
            KeyboardLayoutDescriptor layout) {
        if (layout == null || layout.keys == null) return null;
        List<dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo> keys =
                new ArrayList<dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo>();
        for (KeyboardLayoutDescriptor.KeyInfo key : layout.keys) {
            keys.add(
                    new dev.dettmer.swipetype.android.KeyboardLayoutDescriptor.KeyInfo(
                            key.label,
                            key.codePoint,
                            key.centerX,
                            key.centerY,
                            key.width,
                            key.height));
        }
        return new dev.dettmer.swipetype.android.KeyboardLayoutDescriptor(
                layout.languageTag, keys, layout.layoutWidth, layout.layoutHeight);
    }
}
