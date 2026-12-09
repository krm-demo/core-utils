package org.krmdemo.core.dump;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * An animated GIF (GIF89a) from frames of pixels, in pure Java: no AWT, no {@code javax.imageio}, so it works in a
 * native image and on a server without a display. Made for terminal pictures ({@link CuAnsi#gif()}): few colors,
 * small changes from one frame to the next.
 * <ul>
 *     <li>one color table for all frames: every color when there are at most 256 (as in most terminal pictures),
 *     else the 40 most frequent ones (39 with a transparent one) and an even 6x6x6 cube, each pixel taking the
 *     nearest;</li>
 *     <li>each frame after the first stores only the rectangle that changed, so a long recording stays small;</li>
 *     <li>the animation plays once and stops on its last frame (no loop extension).</li>
 * </ul>
 * Fully transparent pixels stay transparent (the rounded corners of a window); half-transparent ones are drawn on
 * a matte color (the border of the window), since a GIF knows no partial transparency.
 * GIF delays are counted in hundredths of a second; a frame shorter than 0.02 s is shown by most viewers for 0.1 s,
 * so shorter delays are raised to 0.02 s.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class CuGif {

    /**
     * One picture of the animation.
     *
     * @param argb    the pixels, row by row, {@code 0xAARRGGBB}
     * @param seconds how long it is shown
     */
    public record Frame(int[] argb, double seconds) {
        public Frame {
            Objects.requireNonNull(argb, "argb");
        }
    }

    private CuGif() {
    }

    /** a pixel that is transparent (no RGB color is negative) */
    private static final int CLEAR = -1;

    /**
     * @param width  the width of every frame, pixels
     * @param height the height of every frame, pixels
     * @param frames the frames, at least one, each of {@code width * height} pixels
     * @return the GIF file, half-transparent pixels drawn on white ({@link #encode(int, int, List, int)})
     */
    public static byte[] encode(int width, int height, List<Frame> frames) {
        return encode(width, height, frames, 0xFFFFFF);
    }

    /**
     * @param width  the width of every frame, pixels
     * @param height the height of every frame, pixels
     * @param frames the frames, at least one, each of {@code width * height} pixels
     * @param matte  the color ({@code 0xRRGGBB}) that half-transparent pixels are drawn on
     * @return the GIF file; with one frame a still picture, with more an animation that plays once and stops on its last frame
     */
    public static byte[] encode(int width, int height, List<Frame> frames, int matte) {
        return encode(width, height, frames, matte, false);
    }

    /**
     * @param width  the width of every frame, pixels
     * @param height the height of every frame, pixels
     * @param frames the frames, at least one, each of {@code width * height} pixels
     * @param matte  the color ({@code 0xRRGGBB}) that half-transparent pixels are drawn on
     * @param loop   whether an animation starts again after its last frame, forever (rarely wanted: a movie
     *               without an end); {@code false} - it plays once and stops on its last frame
     * @return the GIF file
     */
    public static byte[] encode(int width, int height, List<Frame> frames, int matte, boolean loop) {
        if (width < 1 || height < 1 || width > 0xFFFF || height > 0xFFFF) {
            throw new IllegalArgumentException("a GIF is 1 to 65535 pixels wide and high, not " + width + "x" + height);
        }
        if (frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("a GIF needs at least one frame");
        }
        List<int[]> rgbs = new ArrayList<>(frames.size());
        for (Frame frame : frames) {
            if (frame.argb().length != width * height) {
                throw new IllegalArgumentException("a frame has " + frame.argb().length + " pixels, not "
                    + width + "x" + height);
            }
            rgbs.add(opaque(frame.argb(), matte));
        }
        Palette palette = Palette.of(rgbs);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ascii(out, "GIF89a");
        short16(out, width);
        short16(out, height);
        out.write(0xF7);   // a global color table of 256 colors, 8 bits per color
        out.write(0);      // background color index
        out.write(0);      // no aspect ratio
        for (int i = 0; i < 256; i++) {
            int c = i < palette.colors.length ? palette.colors[i] : 0;
            out.write(c >> 16 & 0xFF);
            out.write(c >> 8 & 0xFF);
            out.write(c & 0xFF);
        }
        if (loop && frames.size() > 1) {
            // NETSCAPE2.0: loop forever
            out.write(0x21);
            out.write(0xFF);
            out.write(11);
            ascii(out, "NETSCAPE2.0");
            out.write(3);
            out.write(1);
            short16(out, 0);
            out.write(0);
        }
        byte[] previous = null;
        for (int f = 0; f < frames.size(); f++) {
            byte[] indexed = palette.index(rgbs.get(f));
            int x0 = 0;
            int y0 = 0;
            int x1 = width - 1;
            int y1 = height - 1;
            if (previous != null) {
                // only the rectangle that changed; the rest of the previous frame stays (disposal 1)
                int[] box = changed(previous, indexed, width, height);
                if (box == null) {
                    box = new int[]{0, 0, 0, 0};   // nothing changed: one pixel, to keep the delay
                }
                x0 = box[0];
                y0 = box[1];
                x1 = box[2];
                y1 = box[3];
            }
            int delay = (int) Math.max(2, Math.round(frames.get(f).seconds() * 100));
            out.write(0x21);
            out.write(0xF9);
            out.write(4);
            out.write(1 << 2 | (palette.clear >= 0 ? 1 : 0));   // disposal: do not dispose; transparency
            short16(out, Math.min(delay, 0xFFFF));
            out.write(Math.max(0, palette.clear));
            out.write(0);
            out.write(0x2C);
            short16(out, x0);
            short16(out, y0);
            short16(out, x1 - x0 + 1);
            short16(out, y1 - y0 + 1);
            out.write(0);   // no local color table, not interlaced
            byte[] sub = new byte[(x1 - x0 + 1) * (y1 - y0 + 1)];
            int k = 0;
            for (int y = y0; y <= y1; y++) {
                System.arraycopy(indexed, y * width + x0, sub, k, x1 - x0 + 1);
                k += x1 - x0 + 1;
            }
            lzw(out, sub);
            previous = indexed;
        }
        out.write(0x3B);
        return out.toByteArray();
    }

    /** the pixels without alpha: {@link #CLEAR} where transparent, else drawn on the matte */
    private static int[] opaque(int[] argb, int matte) {
        int[] rgb = new int[argb.length];
        int mr = matte >> 16 & 0xFF;
        int mg = matte >> 8 & 0xFF;
        int mb = matte & 0xFF;
        for (int i = 0; i < argb.length; i++) {
            int p = argb[i];
            int a = p >>> 24;
            if (a == 0xFF) {
                rgb[i] = p & 0xFFFFFF;
            } else if (a == 0) {
                rgb[i] = CLEAR;
            } else {
                int r = ((p >> 16 & 0xFF) * a + mr * (255 - a)) / 255;
                int g = ((p >> 8 & 0xFF) * a + mg * (255 - a)) / 255;
                int b = ((p & 0xFF) * a + mb * (255 - a)) / 255;
                rgb[i] = r << 16 | g << 8 | b;
            }
        }
        return rgb;
    }

    /** @return x0, y0, x1, y1 of the pixels that differ (inclusive), or {@code null} when none does */
    private static int[] changed(byte[] a, byte[] b, int width, int height) {
        int x0 = width;
        int y0 = height;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                if (a[row + x] != b[row + x]) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        return x1 < 0 ? null : new int[]{x0, y0, x1, y1};
    }

    /** the 256 colors of all frames, and the index of each color */
    private static final class Palette {
        final int[] colors;
        /** the index of the transparent color, or -1 */
        final int clear;
        final Map<Integer, Integer> index = new HashMap<>();

        private Palette(int[] colors, boolean transparent) {
            int n = Math.min(colors.length, transparent ? 255 : 256);
            this.colors = java.util.Arrays.copyOf(colors, n + (transparent ? 1 : 0));
            this.clear = transparent ? n : -1;
            for (int i = 0; i < n; i++) {
                index.put(colors[i], i);
            }
            if (transparent) {
                this.colors[n] = 0;
                index.put(CLEAR, n);
            }
        }

        static Palette of(List<int[]> frames) {
            Map<Integer, Integer> counts = new HashMap<>();
            boolean transparent = false;
            for (int[] frame : frames) {
                for (int p : frame) {
                    if (p == CLEAR) {
                        transparent = true;
                    } else {
                        counts.merge(p, 1, Integer::sum);
                    }
                }
            }
            int room = transparent ? 255 : 256;
            int[] byFrequency = counts.entrySet().stream()
                .sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed()
                    .thenComparing(Map.Entry.comparingByKey()))
                .mapToInt(Map.Entry::getKey).toArray();
            if (byFrequency.length <= room) {
                return new Palette(byFrequency, transparent);   // every color exactly: the usual terminal picture
            }
            // more colors: the 40 most frequent ones exactly, the rest from an even 6x6x6 cube (255 with a clear one)
            int frequent = room - 216;
            int[] colors = new int[room];
            System.arraycopy(byFrequency, 0, colors, 0, frequent);
            int k = frequent;
            for (int r = 0; r < 6; r++) {
                for (int g = 0; g < 6; g++) {
                    for (int b = 0; b < 6; b++) {
                        colors[k++] = r * 51 << 16 | g * 51 << 8 | b * 51;
                    }
                }
            }
            return new Palette(colors, transparent);
        }

        byte[] index(int[] rgb) {
            byte[] out = new byte[rgb.length];
            for (int i = 0; i < rgb.length; i++) {
                out[i] = (byte) (int) index.computeIfAbsent(rgb[i], this::nearest);
            }
            return out;
        }

        private int nearest(int c) {
            int best = 0;
            long bestD = Long.MAX_VALUE;
            for (int i = 0; i < colors.length; i++) {
                if (i == clear) {
                    continue;
                }
                int dr = (c >> 16 & 0xFF) - (colors[i] >> 16 & 0xFF);
                int dg = (c >> 8 & 0xFF) - (colors[i] >> 8 & 0xFF);
                int db = (c & 0xFF) - (colors[i] & 0xFF);
                long d = 3L * dr * dr + 4L * dg * dg + 2L * db * db;
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            return best;
        }
    }

    /** the LZW-compressed image data of 8-bit indexes, in sub-blocks */
    private static void lzw(ByteArrayOutputStream out, byte[] pixels) {
        final int minCodeSize = 8;
        final int clear = 1 << minCodeSize;
        final int end = clear + 1;
        out.write(minCodeSize);
        BlockWriter bits = new BlockWriter(out);
        Map<Long, Integer> table = new HashMap<>();
        int next = end + 1;
        int codeSize = minCodeSize + 1;
        bits.write(clear, codeSize);
        int prefix = pixels[0] & 0xFF;
        for (int i = 1; i < pixels.length; i++) {
            int k = pixels[i] & 0xFF;
            long key = (long) prefix << 8 | k;
            Integer code = table.get(key);
            if (code != null) {
                prefix = code;
                continue;
            }
            bits.write(prefix, codeSize);
            if (next < 4096) {
                table.put(key, next++);
                if (next > (1 << codeSize) && codeSize < 12) {
                    codeSize++;
                }
            } else {
                bits.write(clear, codeSize);
                table.clear();
                next = end + 1;
                codeSize = minCodeSize + 1;
            }
            prefix = k;
        }
        bits.write(prefix, codeSize);
        bits.write(end, codeSize);
        bits.flush();
        out.write(0);   // block terminator
    }

    /** bits, least significant first, in sub-blocks of at most 255 bytes */
    private static final class BlockWriter {
        private final ByteArrayOutputStream out;
        private final byte[] block = new byte[255];
        private int size;
        private int buffer;
        private int count;

        BlockWriter(ByteArrayOutputStream out) {
            this.out = out;
        }

        void write(int code, int bitCount) {
            buffer |= code << count;
            count += bitCount;
            while (count >= 8) {
                put(buffer & 0xFF);
                buffer >>>= 8;
                count -= 8;
            }
        }

        private void put(int b) {
            block[size++] = (byte) b;
            if (size == 255) {
                out.write(255);
                out.write(block, 0, 255);
                size = 0;
            }
        }

        void flush() {
            if (count > 0) {
                put(buffer & 0xFF);
                buffer = 0;
                count = 0;
            }
            if (size > 0) {
                out.write(size);
                out.write(block, 0, size);
                size = 0;
            }
        }
    }

    private static void short16(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write(v >> 8 & 0xFF);
    }

    private static void ascii(ByteArrayOutputStream out, String s) {
        for (int i = 0; i < s.length(); i++) {
            out.write(s.charAt(i));
        }
    }
}
