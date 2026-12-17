package com.elgabo45.multikeyboard.input;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Reads compact binary dictionary assets straight into off-heap buffers.
 *
 * <p>The first 16 bytes of every binary asset are the magic number, format
 * version and total byte length (all big-endian ints), so the exact native
 * allocation size is known before reading the rest of the stream.</p>
 */
final class AssetBuffers {
    static final int HEADER_BYTES = 64;

    private AssetBuffers() {
    }

    static ByteBuffer readDirect(InputStream in, int expectedMagic, int expectedVersion,
                                 int maxBytes) throws IOException {
        byte[] head = new byte[HEADER_BYTES];
        readFully(in, head, 0, HEADER_BYTES);
        ByteBuffer header = ByteBuffer.wrap(head);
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
        return out;
    }

    static ByteBuffer readHeap(InputStream in, int expectedMagic, int expectedVersion,
                               int maxBytes) throws IOException {
        byte[] head = new byte[HEADER_BYTES];
        readFully(in, head, 0, HEADER_BYTES);
        ByteBuffer header = ByteBuffer.wrap(head);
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
        return ByteBuffer.wrap(all);
    }

    private static void readFully(InputStream in, byte[] dst, int off, int len)
            throws IOException {
        int done = 0;
        while (done < len) {
            int read = in.read(dst, off + done, len - done);
            if (read <= 0) {
                throw new IOException("Truncated header");
            }
            done += read;
        }
    }
}
