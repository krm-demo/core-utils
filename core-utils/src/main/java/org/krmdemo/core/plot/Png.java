package org.krmdemo.core.plot;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/**
 * A PNG encoder without AWT and {@code javax.imageio}: 8-bit RGBA, rows filtered by the best of the five PNG filters,
 * compressed by {@link Deflater}, chunks checked by {@link CRC32}. So it works the same in a GraalVM native binary.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class Png {

    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private Png() {
    }

    /**
     * @param width  the width in pixels
     * @param height the height in pixels
     * @param argb   the pixels row by row, each {@code 0xAARRGGBB} (as {@code BufferedImage.TYPE_INT_ARGB})
     * @return the PNG file
     */
    public static byte[] encode(int width, int height, int[] argb) {
        Objects.requireNonNull(argb, "argb");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("a PNG needs a positive size, not " + width + "x" + height);
        }
        if (argb.length != (long) width * height) {
            throw new IllegalArgumentException(
                "expected " + (long) width * height + " pixels for " + width + "x" + height + ", got " + argb.length);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(SIGNATURE);
        byte[] header = new byte[13];
        putInt(header, 0, width);
        putInt(header, 4, height);
        header[8] = 8;  // bits per channel
        header[9] = 6;  // RGBA
        chunk(out, "IHDR", header);
        chunk(out, "IDAT", deflate(filtered(width, height, argb)));
        chunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    /**
     * @param pngs PNG files of one icon in several sizes (16, 32, 48 pixels, ...), each at most 256 pixels wide and high
     * @return an {@code .ico} file (a favicon) with these PNGs as its entries, as browsers and Windows read it
     */
    public static byte[] ico(java.util.List<byte[]> pngs) {
        Objects.requireNonNull(pngs, "pngs");
        if (pngs.isEmpty() || pngs.size() > 0xFFFF) {
            throw new IllegalArgumentException("an icon needs 1 to 65535 pictures, not " + pngs.size());
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[]{0, 0, 1, 0, (byte) pngs.size(), (byte) (pngs.size() >> 8)});
        int offset = 6 + 16 * pngs.size();
        for (byte[] png : pngs) {
            if (png.length < 24 || !java.util.Arrays.equals(png, 0, 8, SIGNATURE, 0, 8)) {
                throw new IllegalArgumentException("an entry of an icon is not a PNG file");
            }
            int width = getInt(png, 16);
            int height = getInt(png, 20);
            if (width > 256 || height > 256) {
                throw new IllegalArgumentException("an entry of an icon is at most 256x256, not " + width + "x" + height);
            }
            byte[] entry = new byte[16];
            entry[0] = (byte) (width == 256 ? 0 : width);
            entry[1] = (byte) (height == 256 ? 0 : height);
            entry[4] = 1;   // color planes
            entry[6] = 32;  // bits per pixel
            putIntLe(entry, 8, png.length);
            putIntLe(entry, 12, offset);
            out.writeBytes(entry);
            offset += png.length;
        }
        pngs.forEach(out::writeBytes);
        return out.toByteArray();
    }

    private static int getInt(byte[] b, int at) {
        return (b[at] & 0xFF) << 24 | (b[at + 1] & 0xFF) << 16 | (b[at + 2] & 0xFF) << 8 | b[at + 3] & 0xFF;
    }

    private static void putIntLe(byte[] b, int at, int v) {
        b[at] = (byte) v;
        b[at + 1] = (byte) (v >> 8);
        b[at + 2] = (byte) (v >> 16);
        b[at + 3] = (byte) (v >> 24);
    }

    /** the rows as bytes, each with the filter that gives the smallest sum of absolute values (a usual heuristic) */
    private static byte[] filtered(int width, int height, int[] argb) {
        int stride = width * 4;
        byte[] result = new byte[height * (stride + 1)];
        byte[] prev = new byte[stride];
        byte[] row = new byte[stride];
        byte[][] candidates = new byte[5][stride];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int p = argb[y * width + x];
                row[x * 4] = (byte) (p >> 16);
                row[x * 4 + 1] = (byte) (p >> 8);
                row[x * 4 + 2] = (byte) p;
                row[x * 4 + 3] = (byte) (p >>> 24);
            }
            int best = 0;
            long bestSum = Long.MAX_VALUE;
            for (int f = 0; f < 5; f++) {
                long sum = 0;
                for (int i = 0; i < stride; i++) {
                    int a = i >= 4 ? row[i - 4] & 0xFF : 0;
                    int b = prev[i] & 0xFF;
                    int c = i >= 4 ? prev[i - 4] & 0xFF : 0;
                    int predictor = switch (f) {
                        case 0 -> 0;
                        case 1 -> a;
                        case 2 -> b;
                        case 3 -> (a + b) / 2;
                        default -> paeth(a, b, c);
                    };
                    byte v = (byte) ((row[i] & 0xFF) - predictor);
                    candidates[f][i] = v;
                    sum += Math.abs((int) v);
                }
                if (sum < bestSum) {
                    bestSum = sum;
                    best = f;
                }
            }
            int at = y * (stride + 1);
            result[at] = (byte) best;
            System.arraycopy(candidates[best], 0, result, at + 1, stride);
            byte[] swap = prev;
            prev = row;
            row = swap;
        }
        return result;
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c;
        int pa = Math.abs(p - a);
        int pb = Math.abs(p - b);
        int pc = Math.abs(p - c);
        return pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
    }

    private static byte[] deflate(byte[] data) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length / 4 + 64);
            byte[] buffer = new byte[64 * 1024];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] length = new byte[4];
        putInt(length, 0, data.length);
        out.writeBytes(length);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        out.writeBytes(typeBytes);
        out.writeBytes(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        byte[] check = new byte[4];
        putInt(check, 0, (int) crc.getValue());
        out.writeBytes(check);
    }

    private static void putInt(byte[] bytes, int at, int value) {
        bytes[at] = (byte) (value >>> 24);
        bytes[at + 1] = (byte) (value >>> 16);
        bytes[at + 2] = (byte) (value >>> 8);
        bytes[at + 3] = (byte) value;
    }
}
