package dev.dettmer.swipetype.android;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/** Android/JNI facade for the native swipe recognizer. */
public class SwipeTypeEngine {

    private static final String TAG = "SwipeTypeEngine";
    private static final String NATIVE_LIB = "glide_jni";
    private static final int DEFAULT_MAX_CANDIDATES = 8;

    private long nativeHandle;
    private SwipeTypeAdapter adapter;
    private boolean initialized;
    private boolean closed;
    private Context appContext;
    private ExecutorService gestureExecutor;

    static {
        System.loadLibrary(NATIVE_LIB);
    }

    public interface GestureCallback {
        void onCandidatesReady(long requestId, List<SwipeTypeCandidate> candidates);
    }

    private static native long nativeInit(
            float[] keyPositionsX,
            float[] keyPositionsY,
            float[] keyWidths,
            float[] keyHeights,
            int[] keyCodePoints,
            int keyCount,
            float layoutWidth,
            float layoutHeight,
            String languageTag,
            String dictPath);

    private static native long nativeInitWithData(
            float[] keyPositionsX,
            float[] keyPositionsY,
            float[] keyWidths,
            float[] keyHeights,
            int[] keyCodePoints,
            int keyCount,
            float layoutWidth,
            float layoutHeight,
            String languageTag,
            byte[] dictData);

    private static native int nativeRecognize(
            long handle,
            float[] xCoords,
            float[] yCoords,
            long[] timestamps,
            int pointCount,
            int maxCandidates,
            String[] outWords,
            float[] outScores,
            int[] outFlags);

    private static native boolean nativeUpdateLayout(
            long handle,
            float[] keyPositionsX,
            float[] keyPositionsY,
            float[] keyWidths,
            float[] keyHeights,
            int[] keyCodePoints,
            int keyCount,
            float layoutWidth,
            float layoutHeight);

    private static native void nativeShutdown(long handle);

    private static native boolean nativeIsInitialized(long handle);

    public synchronized void init(Context context, SwipeTypeAdapter adapter) {
        if (context == null) throw new IllegalArgumentException("Context must not be null");
        if (adapter == null)
            throw new IllegalArgumentException("SwipeTypeAdapter must not be null");
        this.appContext = context.getApplicationContext();
        this.adapter = adapter;
        this.closed = false;
        if (gestureExecutor == null || gestureExecutor.isShutdown()) {
            gestureExecutor = Executors.newSingleThreadExecutor();
        }
        Log.i(TAG, "SwipeTypeEngine initialized (dictionary not yet loaded)");
    }

    /** Load a dictionary using the current layout supplied by the adapter. */
    public synchronized boolean loadDictionary(String languageTag, InputStream dictStream) {
        KeyboardLayoutDescriptor layout = adapter == null ? null : adapter.getKeyboardLayout();
        return loadDictionary(languageTag, dictStream, layout);
    }

    /**
     * Load a dictionary with an immutable layout snapshot. The input stream is always closed. This
     * overload is useful when dictionary loading runs on a worker thread.
     */
    public synchronized boolean loadDictionary(
            String languageTag, InputStream dictStream, KeyboardLayoutDescriptor layout) {
        if (closed) {
            closeQuietly(dictStream);
            return false;
        }
        releaseNative();
        if (appContext == null || adapter == null) {
            closeQuietly(dictStream);
            Log.e(TAG, "loadDictionary called before init()");
            return false;
        }
        if (dictStream == null) {
            notifyError(SwipeTypeError.DICT_NOT_FOUND);
            return false;
        }
        if (layout == null || layout.keys == null || layout.keys.isEmpty()) {
            closeQuietly(dictStream);
            notifyError(SwipeTypeError.LAYOUT_INVALID);
            return false;
        }

        String safeTag =
                languageTag == null ? "default" : languageTag.replaceAll("[^A-Za-z0-9_-]", "_");
        File dictFile = new File(appContext.getCacheDir(), safeTag + ".glide");
        File temporaryFile = new File(appContext.getCacheDir(), safeTag + ".glide.tmp");
        try (InputStream input = dictStream;
                FileOutputStream output = new FileOutputStream(temporaryFile)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            output.flush();
            if (dictFile.exists() && !dictFile.delete()) {
                throw new IOException("Unable to replace cached dictionary");
            }
            if (!temporaryFile.renameTo(dictFile)) {
                throw new IOException("Unable to move dictionary into cache");
            }
        } catch (IOException e) {
            temporaryFile.delete();
            Log.e(TAG, "Failed to cache dictionary", e);
            notifyError(SwipeTypeError.DICT_NOT_FOUND);
            return false;
        }

        LayoutArrays arrays = new LayoutArrays(layout);
        nativeHandle =
                nativeInit(
                        arrays.keyX,
                        arrays.keyY,
                        arrays.keyW,
                        arrays.keyH,
                        arrays.keyCps,
                        arrays.keyCount,
                        layout.layoutWidth,
                        layout.layoutHeight,
                        languageTag,
                        dictFile.getAbsolutePath());

        if (nativeHandle == 0) {
            initialized = false;
            Log.e(TAG, "Native engine initialization failed");
            notifyError(SwipeTypeError.DICT_CORRUPT);
            return false;
        }

        initialized = true;
        Log.i(TAG, "Dictionary loaded: " + languageTag);
        adapter.onInit(this);
        return true;
    }

    /** Unload the current native dictionary without shutting down the async executor. */
    public synchronized void unloadDictionary() {
        releaseNative();
    }

    /** Synchronous compatibility API. Prefer processGestureAsync() from UI code. */
    public void processGesture(List<GesturePoint> points) {
        List<SwipeTypeCandidate> candidates = recognizeGesture(points);
        SwipeTypeAdapter currentAdapter;
        synchronized (this) {
            currentAdapter = adapter;
        }
        if (currentAdapter != null && candidates != null) {
            currentAdapter.onCandidatesReady(candidates);
        }
    }

    /**
     * Recognize on a dedicated worker. Returns false if the engine is not ready or the task cannot
     * be queued; otherwise the callback receives the request ID and candidates.
     */
    public boolean processGestureAsync(
            List<GesturePoint> points, final long requestId, final GestureCallback callback) {
        if (callback == null)
            throw new IllegalArgumentException("GestureCallback must not be null");
        final List<GesturePoint> snapshot =
                points == null ? Collections.<GesturePoint>emptyList() : new ArrayList<>(points);
        final ExecutorService executor;
        synchronized (this) {
            if (closed
                    || !initialized
                    || nativeHandle == 0
                    || gestureExecutor == null
                    || gestureExecutor.isShutdown()) return false;
            executor = gestureExecutor;
        }
        try {
            executor.execute(
                    new Runnable() {
                        @Override
                        public void run() {
                            List<SwipeTypeCandidate> candidates = recognizeGesture(snapshot);
                            callback.onCandidatesReady(
                                    requestId,
                                    candidates == null
                                            ? Collections.<SwipeTypeCandidate>emptyList()
                                            : candidates);
                        }
                    });
            return true;
        } catch (RejectedExecutionException rejected) {
            return false;
        }
    }

    private synchronized List<SwipeTypeCandidate> recognizeGesture(List<GesturePoint> points) {
        if (closed || !initialized || nativeHandle == 0) {
            notifyError(SwipeTypeError.ENGINE_NOT_INITIALIZED);
            return Collections.emptyList();
        }
        if (points == null || points.size() < 2) {
            notifyError(SwipeTypeError.PATH_TOO_SHORT);
            return Collections.emptyList();
        }

        int countPoints = points.size();
        float[] xCoords = new float[countPoints];
        float[] yCoords = new float[countPoints];
        long[] timestamps = new long[countPoints];
        for (int i = 0; i < countPoints; i++) {
            GesturePoint point = points.get(i);
            xCoords[i] = point.x;
            yCoords[i] = point.y;
            timestamps[i] = point.timestamp;
        }

        String[] outWords = new String[DEFAULT_MAX_CANDIDATES];
        float[] outScores = new float[DEFAULT_MAX_CANDIDATES];
        int[] outFlags = new int[DEFAULT_MAX_CANDIDATES];
        int count =
                nativeRecognize(
                        nativeHandle,
                        xCoords,
                        yCoords,
                        timestamps,
                        countPoints,
                        DEFAULT_MAX_CANDIDATES,
                        outWords,
                        outScores,
                        outFlags);
        if (count < 0) {
            notifyError(SwipeTypeError.JNI_ERROR);
            return Collections.emptyList();
        }

        List<SwipeTypeCandidate> candidates = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            if (outWords[i] != null) {
                candidates.add(new SwipeTypeCandidate(outWords[i], outScores[i], outFlags[i]));
            }
        }
        return candidates;
    }

    public synchronized void notifyLayoutChanged() {
        if (closed || !initialized || nativeHandle == 0 || adapter == null) return;
        KeyboardLayoutDescriptor layout = adapter.getKeyboardLayout();
        if (layout == null || layout.keys == null || layout.keys.isEmpty()) {
            notifyError(SwipeTypeError.LAYOUT_INVALID);
            return;
        }
        LayoutArrays arrays = new LayoutArrays(layout);
        boolean updated =
                nativeUpdateLayout(
                        nativeHandle,
                        arrays.keyX,
                        arrays.keyY,
                        arrays.keyW,
                        arrays.keyH,
                        arrays.keyCps,
                        arrays.keyCount,
                        layout.layoutWidth,
                        layout.layoutHeight);
        Log.i(TAG, "Layout updated: " + (updated ? "success" : "failed"));
        if (!updated) notifyError(SwipeTypeError.LAYOUT_INVALID);
    }

    /** Shut down the engine and all its worker/native resources. Safe to call more than once. */
    public synchronized void shutdown() {
        closed = true;
        releaseNative();
        if (gestureExecutor != null) {
            gestureExecutor.shutdownNow();
            gestureExecutor = null;
        }
        Log.i(TAG, "SwipeTypeEngine shut down");
    }

    public synchronized boolean isInitialized() {
        return !closed && initialized && nativeHandle != 0;
    }

    private void releaseNative() {
        if (nativeHandle != 0) {
            nativeShutdown(nativeHandle);
            nativeHandle = 0;
        }
        initialized = false;
    }

    private void notifyError(SwipeTypeError error) {
        if (adapter != null) adapter.onError(error);
    }

    private static void closeQuietly(InputStream stream) {
        if (stream == null) return;
        try {
            stream.close();
        } catch (IOException ignored) {
            // Best-effort cleanup.
        }
    }

    private static final class LayoutArrays {
        final int keyCount;
        final float[] keyX;
        final float[] keyY;
        final float[] keyW;
        final float[] keyH;
        final int[] keyCps;

        LayoutArrays(KeyboardLayoutDescriptor layout) {
            keyCount = layout.keys.size();
            keyX = new float[keyCount];
            keyY = new float[keyCount];
            keyW = new float[keyCount];
            keyH = new float[keyCount];
            keyCps = new int[keyCount];
            for (int i = 0; i < keyCount; i++) {
                KeyboardLayoutDescriptor.KeyInfo key = layout.keys.get(i);
                keyX[i] = key.centerX;
                keyY[i] = key.centerY;
                keyW[i] = key.width;
                keyH[i] = key.height;
                keyCps[i] = key.codePoint;
            }
        }
    }
}
