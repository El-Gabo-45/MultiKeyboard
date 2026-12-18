package com.elgabo45.multikeyboard.input;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;

/**
 * Reads compact binary dictionary assets without putting the whole payload on the Dalvik heap.
 *
 * <p>When the asset is stored uncompressed in the APK (aaptOptions noCompress "bin"), we memory-map
 * it for zero-copy access. Otherwise we fall back to reading into a direct ByteBuffer.
 */
final class AssetBuffers {
    static final int HEADER_BYTES = 64;

    private AssetBuffers() {}

    static ByteBuffer mapOrRead(
            Context context, String assetName, int expectedMagic, int expectedVersion, int maxBytes)
            throws IOException {
        // Preferred path: zero-copy mmap of an uncompressed asset.
        AssetFileDescriptor afd = null;
        FileInputStream fis = null;
        try {
            afd = context.getAssets().openFd(assetName);
            long length = afd.getLength();
            if (length >= HEADER_BYTES && length <= maxBytes) {
                fis = afd.createInputStream();
                FileChannel channel = fis.getChannel();
                ByteBuffer mapped =
                        channel.map(FileChannel.MapMode.READ_ONLY, afd.getStartOffset(), length);
                mapped.order(ByteOrder.BIG_ENDIAN);
                int magic = mapped.getInt(0);
                int version = mapped.getInt(4);
                int total = mapped.getInt(8);
                if (magic == expectedMagic
                        && version == expectedVersion
                        && total >= HEADER_BYTES
                        && total <= length) {
                    if (mapped.limit() != total) {
                        mapped.limit(total);
                    }
                    return mapped;
                }
            }
        } catch (Throwable ignored) {
            // Fall back to stream read below.
        } finally {
            closeQuietly(fis);
            closeQuietly(afd);
        }

        InputStream in = null;
        try {
            in = context.getAssets().open(assetName);
            return readDirect(in, expectedMagic, expectedVersion, maxBytes);
        } finally {
            closeQuietly(in);
        }
    }

    static ByteBuffer readDirect(
            InputStream in, int expectedMagic, int expectedVersion, int maxBytes)
            throws IOException {
        byte[] head = new byte[HEADER_BYTES];
        readFully(in, head, 0, HEADER_BYTES);
        ByteBuffer header = ByteBuffer.wrap(head).order(ByteOrder.BIG_ENDIAN);
        int magic = header.getInt(0);
        int version = header.getInt(4);
        int total = header.getInt(8);
        if (magic != expectedMagic || version != expectedVersion) {
            throw new IOException("Unexpected asset header");
        }
        if (total < HEADER_BYTES || total > maxBytes) {
            throw new IOException("Unexpected asset size " + total);
        }
        ByteBuffer out = ByteBuffer.allocateDirect(total);
        out.order(ByteOrder.BIG_ENDIAN);
        out.put(head, 0, HEADER_BYTES);
        byte[] chunk = new byte[16384];
        int remaining = total - HEADER_BYTES;
        while (remaining > 0) {
            int read = in.read(chunk, 0, Math.min(chunk.length, remaining));
            if (read <= 0) {
                throw new IOException("Truncated asset");
            }
            out.put(chunk, 0, read);
            remaining -= read;
        }
        out.limit(total);
        out.position(0);
        return out;
    }

    static ByteBuffer readHeap(InputStream in, int expectedMagic, int expectedVersion, int maxBytes)
            throws IOException {
        byte[] head = new byte[HEADER_BYTES];
        readFully(in, head, 0, HEADER_BYTES);
        ByteBuffer header = ByteBuffer.wrap(head).order(ByteOrder.BIG_ENDIAN);
        int magic = header.getInt(0);
        int version = header.getInt(4);
        int total = header.getInt(8);
        if (magic != expectedMagic || version != expectedVersion) {
            throw new IOException("Unexpected asset header");
        }
        if (total < HEADER_BYTES || total > maxBytes) {
            throw new IOException("Unexpected asset size " + total);
        }
        byte[] all = new byte[total];
        System.arraycopy(head, 0, all, 0, HEADER_BYTES);
        int offset = HEADER_BYTES;
        while (offset < total) {
            int read = in.read(all, offset, total - offset);
            if (read <= 0) {
                throw new IOException("Truncated asset");
            }
            offset += read;
        }
        return ByteBuffer.wrap(all).order(ByteOrder.BIG_ENDIAN);
    }

    private static void readFully(InputStream in, byte[] dst, int off, int len) throws IOException {
        int done = 0;
        while (done < len) {
            int read = in.read(dst, off + done, len - done);
            if (read <= 0) {
                throw new IOException("Truncated header");
            }
            done += read;
        }
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void closeQuietly(AssetFileDescriptor afd) {
        if (afd != null) {
            try {
                afd.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
