package com.truemark.app;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

/**
 * Pure-Java PNG chunk reader & writer for:
 *  1) Embedding & reading TrueMark Owner Certificates in a PNG tEXt chunk.
 *  2) Extracting text chunks (tEXt / iTXt / zTXt keywords) to inspect for AI generation tags.
 */
public class PngChunkCodec {

    private static final byte[] PNG_SIG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    public static final String CERT_KEYWORD = "TrueMarkCert";

    public static boolean isPng(byte[] data) {
        if (data == null || data.length < 8) return false;
        for (int i = 0; i < 8; i++) {
            if (data[i] != PNG_SIG[i]) return false;
        }
        return true;
    }

    /**
     * Inserts a tEXt chunk with the TrueMarkCert keyword immediately before IEND.
     */
    public static byte[] embedCertificate(byte[] pngBytes, String jsonPayload) {
        if (!isPng(pngBytes)) return pngBytes;

        byte[] keywordBytes = CERT_KEYWORD.getBytes(StandardCharsets.ISO_8859_1);
        byte[] textBytes = jsonPayload.getBytes(StandardCharsets.UTF_8);
        byte[] chunkData = new byte[keywordBytes.length + 1 + textBytes.length];
        System.arraycopy(keywordBytes, 0, chunkData, 0, keywordBytes.length);
        chunkData[keywordBytes.length] = 0; // null separator
        System.arraycopy(textBytes, 0, chunkData, keywordBytes.length + 1, textBytes.length);

        byte[] typeBytes = "tEXt".getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(chunkData);
        int crcVal = (int) crc.getValue();

        return insertBeforeIend(pngBytes, buildChunk(typeBytes, chunkData, crcVal));
    }

    private static byte[] buildChunk(byte[] typeBytes, byte[] chunkData, int crcVal) {
        ByteBuffer buf = ByteBuffer.allocate(4 + 4 + chunkData.length + 4);
        buf.putInt(chunkData.length);
        buf.put(typeBytes);
        buf.put(chunkData);
        buf.putInt(crcVal);
        return buf.array();
    }

    private static byte[] insertBeforeIend(byte[] pngBytes, byte[] newChunk) {
        int pos = 8;
        while (pos + 12 <= pngBytes.length) {
            int length = readInt(pngBytes, pos);
            if (length < 0 || pos + 12 + length > pngBytes.length) break;
            String type = new String(pngBytes, pos + 4, 4, StandardCharsets.US_ASCII);
            if ("IEND".equals(type)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(pngBytes.length + newChunk.length);
                out.write(pngBytes, 0, pos);
                out.write(newChunk, 0, newChunk.length);
                out.write(pngBytes, pos, pngBytes.length - pos);
                return out.toByteArray();
            }
            pos += 12 + length;
        }
        return pngBytes;
    }

    /**
     * Extracts the TrueMarkCert JSON payload if present in a PNG tEXt chunk.
     */
    public static String extractCertificate(byte[] pngBytes) {
        if (!isPng(pngBytes)) return null;
        int pos = 8;
        while (pos + 12 <= pngBytes.length) {
            int length = readInt(pngBytes, pos);
            if (length < 0 || pos + 12 + length > pngBytes.length) break;
            String type = new String(pngBytes, pos + 4, 4, StandardCharsets.US_ASCII);
            if ("tEXt".equals(type) || "iTXt".equals(type)) {
                int dataStart = pos + 8;
                int nullIdx = findNull(pngBytes, dataStart, dataStart + length);
                if (nullIdx > dataStart) {
                    String key = new String(pngBytes, dataStart, nullIdx - dataStart, StandardCharsets.ISO_8859_1);
                    if (CERT_KEYWORD.equals(key)) {
                        int valStart = nullIdx + 1;
                        int valLen = (dataStart + length) - valStart;
                        if (valLen > 0) {
                            return new String(pngBytes, valStart, valLen, StandardCharsets.UTF_8);
                        }
                    }
                }
            }
            if ("IEND".equals(type)) break;
            pos += 12 + length;
        }
        return null;
    }

    /**
     * Returns all text chunk key=value snippets for offline AI metadata inspection.
     */
    public static List<String> extractAllTextChunks(byte[] pngBytes) {
        List<String> results = new ArrayList<>();
        if (!isPng(pngBytes)) return results;
        int pos = 8;
        while (pos + 12 <= pngBytes.length) {
            int length = readInt(pngBytes, pos);
            if (length < 0 || pos + 12 + length > pngBytes.length) break;
            String type = new String(pngBytes, pos + 4, 4, StandardCharsets.US_ASCII);
            if ("tEXt".equals(type) || "iTXt".equals(type) || "zTXt".equals(type)) {
                int dataStart = pos + 8;
                int cap = Math.min(length, 4096);
                String raw = new String(pngBytes, dataStart, cap, StandardCharsets.ISO_8859_1);
                results.add(raw.replace('\0', ' '));
            }
            if ("IEND".equals(type)) break;
            pos += 12 + length;
        }
        return results;
    }

    private static int findNull(byte[] data, int start, int end) {
        for (int i = start; i < end; i++) {
            if (data[i] == 0) return i;
        }
        return -1;
    }

    private static int readInt(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24)
                | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8)
                | (data[offset + 3] & 0xFF);
    }

    private static byte[] intToBytes(int v) {
        return new byte[]{
                (byte) ((v >>> 24) & 0xFF),
                (byte) ((v >>> 16) & 0xFF),
                (byte) ((v >>> 8) & 0xFF),
                (byte) (v & 0xFF)
        };
    }
}
