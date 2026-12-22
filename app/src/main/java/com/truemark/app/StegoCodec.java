package com.truemark.app;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/**
 * Invisible LSB (Least Significant Bit) steganography codec.
 *
 * Embeds the TrueMark Owner Certificate JSON starting from the BOTTOM row
 * moving upward (R, G, B LSBs = 3 bits per pixel). Writing from the bottom
 * ensures the visible verification logo stamped at the TOP-LEFT or TOP-RIGHT
 * corner never collides with or corrupts the embedded certificate.
 *
 * Frame format:
 *   [4 bytes magic "TMRK"] [1 byte version=1] [4 bytes payloadLen] [payload bytes] [4 bytes CRC32]
 */
public class StegoCodec {
    private static final byte[] MAGIC = new byte[]{'T', 'M', 'R', 'K'};
    private static final byte VERSION = 0x01;
    private static final int HEADER_LEN = 4 + 1 + 4; // 9 bytes
    private static final int FOOTER_LEN = 4;         // CRC32
    private static final int MAX_PAYLOAD_LEN = 16 * 1024; // 16 KB safety cap

    /**
     * Returns a mutable ARGB_8888 copy with the certificate invisibly embedded,
     * or null if the bitmap is too small to hold the payload.
     */
    public static Bitmap embed(Bitmap source, String jsonPayload) {
        byte[] payload = jsonPayload.getBytes(StandardCharsets.UTF_8);
        if (payload.length > MAX_PAYLOAD_LEN) return null;

        int totalBytes = HEADER_LEN + payload.length + FOOTER_LEN;
        int totalBits = totalBytes * 8;
        int width = source.getWidth();
        int height = source.getHeight();
        int capacityBits = width * height * 3;
        if (totalBits > capacityBits) return null;

        CRC32 crc = new CRC32();
        crc.update(payload);
        int crcVal = (int) crc.getValue();

        byte[] frame = new byte[totalBytes];
        System.arraycopy(MAGIC, 0, frame, 0, 4);
        frame[4] = VERSION;
        writeInt(frame, 5, payload.length);
        System.arraycopy(payload, 0, frame, HEADER_LEN, payload.length);
        writeInt(frame, HEADER_LEN + payload.length, crcVal);

        Bitmap out = source.copy(Bitmap.Config.ARGB_8888, true);
        int bitIdx = 0;

        for (int y = height - 1; y >= 0 && bitIdx < totalBits; y--) {
            int[] row = new int[width];
            out.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width && bitIdx < totalBits; x++) {
                int p = row[x];
                int a = Color.alpha(p);
                int r = Color.red(p);
                int g = Color.green(p);
                int b = Color.blue(p);

                if (bitIdx < totalBits) {
                    r = (r & 0xFE) | getBit(frame, bitIdx++);
                }
                if (bitIdx < totalBits) {
                    g = (g & 0xFE) | getBit(frame, bitIdx++);
                }
                if (bitIdx < totalBits) {
                    b = (b & 0xFE) | getBit(frame, bitIdx++);
                }
                row[x] = Color.argb(a, r, g, b);
            }
            out.setPixels(row, 0, width, 0, y, width, 1);
        }

        return out;
    }

    /**
     * Attempts to extract a verified Owner Certificate JSON string from pixel LSBs.
     * Returns null if no valid magic header or CRC32 match is found.
     */
    public static String extract(Bitmap bitmap) {
        if (bitmap == null) return null;
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int capacityBytes = (width * height * 3) / 8;
        if (capacityBytes < HEADER_LEN + FOOTER_LEN) return null;

        // Read header first (9 bytes = 72 bits)
        byte[] header = readBytesFromBottom(bitmap, 0, HEADER_LEN);
        if (header == null) return null;

        for (int i = 0; i < 4; i++) {
            if (header[i] != MAGIC[i]) return null;
        }
        if (header[4] != VERSION) return null;

        int payloadLen = readInt(header, 5);
        if (payloadLen <= 0 || payloadLen > MAX_PAYLOAD_LEN) return null;
        int totalLen = HEADER_LEN + payloadLen + FOOTER_LEN;
        if (totalLen > capacityBytes) return null;

        byte[] full = readBytesFromBottom(bitmap, 0, totalLen);
        if (full == null) return null;

        byte[] payload = new byte[payloadLen];
        System.arraycopy(full, HEADER_LEN, payload, 0, payloadLen);
        int expectedCrc = readInt(full, HEADER_LEN + payloadLen);

        CRC32 crc = new CRC32();
        crc.update(payload);
        if ((int) crc.getValue() != expectedCrc) return null;

        return new String(payload, StandardCharsets.UTF_8);
    }

    private static byte[] readBytesFromBottom(Bitmap bitmap, int byteOffset, int length) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int startBit = byteOffset * 8;
        int endBit = startBit + (length * 8);
        byte[] result = new byte[length];

        int bitCursor = 0;
        for (int y = height - 1; y >= 0 && bitCursor < endBit; y--) {
            int[] row = new int[width];
            bitmap.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width && bitCursor < endBit; x++) {
                int p = row[x];
                int[] channels = new int[]{Color.red(p) & 1, Color.green(p) & 1, Color.blue(p) & 1};
                for (int c : channels) {
                    if (bitCursor >= endBit) break;
                    if (bitCursor >= startBit) {
                        int rel = bitCursor - startBit;
                        result[rel / 8] |= (byte) (c << (7 - (rel % 8)));
                    }
                    bitCursor++;
                }
            }
        }
        return result;
    }

    private static int getBit(byte[] data, int bitIndex) {
        return (data[bitIndex / 8] >>> (7 - (bitIndex % 8))) & 1;
    }

    private static void writeInt(byte[] dst, int offset, int v) {
        dst[offset] = (byte) ((v >>> 24) & 0xFF);
        dst[offset + 1] = (byte) ((v >>> 16) & 0xFF);
        dst[offset + 2] = (byte) ((v >>> 8) & 0xFF);
        dst[offset + 3] = (byte) (v & 0xFF);
    }

    private static int readInt(byte[] src, int offset) {
        return ((src[offset] & 0xFF) << 24)
                | ((src[offset + 1] & 0xFF) << 16)
                | ((src[offset + 2] & 0xFF) << 8)
                | (src[offset + 3] & 0xFF);
    }
}
