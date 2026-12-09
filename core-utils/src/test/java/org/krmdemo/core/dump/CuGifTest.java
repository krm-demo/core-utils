package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The GIF is decoded back with {@code javax.imageio} (tests only: the encoder itself needs no AWT), each frame
 * drawn over the previous one as a viewer does.
 */
class CuGifTest {

    /** a decoded frame: the whole picture after it, and its delay in hundredths of a second */
    record Decoded(int[] rgb, int delay) {
    }

    static List<Decoded> decode(byte[] gif, int width, int height) throws IOException {
        List<Decoded> result = new ArrayList<>();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
            reader.setInput(in);
            int n = reader.getNumImages(true);
            int[] canvas = new int[width * height];
            for (int i = 0; i < n; i++) {
                BufferedImage image = reader.read(i);
                IIOMetadata meta = reader.getImageMetadata(i);
                Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
                int left = 0;
                int top = 0;
                int delay = 0;
                for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
                    NamedNodeMap attrs = node.getAttributes();
                    if (node.getNodeName().equals("ImageDescriptor")) {
                        left = Integer.parseInt(attrs.getNamedItem("imageLeftPosition").getNodeValue());
                        top = Integer.parseInt(attrs.getNamedItem("imageTopPosition").getNodeValue());
                    } else if (node.getNodeName().equals("GraphicControlExtension")) {
                        delay = Integer.parseInt(attrs.getNamedItem("delayTime").getNodeValue());
                    }
                }
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        canvas[(top + y) * width + left + x] = image.getRGB(x, y) & 0xFFFFFF;
                    }
                }
                result.add(new Decoded(canvas.clone(), delay));
            }
        }
        return result;
    }

    static int[] noise(int width, int height, int colors, long seed) {
        Random random = new Random(seed);
        int[] palette = new int[colors];
        for (int i = 0; i < colors; i++) {
            palette[i] = 0xFF000000 | random.nextInt(0x1000000);
        }
        int[] argb = new int[width * height];
        for (int i = 0; i < argb.length; i++) {
            argb[i] = palette[random.nextInt(colors)];
        }
        return argb;
    }

    @Test
    void framesDecodeBackExactly() throws IOException {
        // 200 colors of noise: every code size of LZW and a full table (4096 codes) are reached
        int w = 120;
        int h = 90;
        int[] first = noise(w, h, 200, 1);
        int[] second = first.clone();
        for (int y = 30; y < 40; y++) {
            for (int x = 50; x < 70; x++) {
                second[y * w + x] = 0xFF00FF00;
            }
        }
        byte[] gif = CuGif.encode(w, h, List.of(new CuGif.Frame(first, 0.5), new CuGif.Frame(second, 1.25),
            new CuGif.Frame(second, 0.001)));
        assertThat(new String(gif, 0, 6, StandardCharsets.US_ASCII)).isEqualTo("GIF89a");
        assertThat(new String(gif, StandardCharsets.ISO_8859_1)).as("no loop: it plays once and stops on its last frame")
            .doesNotContain("NETSCAPE2.0");
        List<Decoded> frames = decode(gif, w, h);
        assertThat(frames).hasSize(3);
        assertThat(frames.get(0).rgb()).isEqualTo(rgb(first));
        assertThat(frames.get(1).rgb()).isEqualTo(rgb(second));
        assertThat(frames.get(2).rgb()).isEqualTo(rgb(second));
        assertThat(frames.stream().map(Decoded::delay)).containsExactly(50, 125, 2);
        // the second frame stores the changed rectangle only: much smaller than the first one
        assertThat(gif.length).isLessThan(w * h * 2);
    }

    @Test
    void moreThan256Colors_takeTheNearest() throws IOException {
        int w = 64;
        int h = 64;
        int[] argb = new int[w * h];
        for (int i = 0; i < argb.length; i++) {
            argb[i] = 0xFF000000 | (i % 64) * 4 << 16 | (i / 64) * 4 << 8 | 0x80;   // 4096 colors
        }
        List<Decoded> frames = decode(CuGif.encode(w, h, List.of(new CuGif.Frame(argb, 1))), w, h);
        assertThat(frames).hasSize(1);
        int[] back = frames.getFirst().rgb();
        for (int i = 0; i < argb.length; i++) {
            int dr = Math.abs((argb[i] >> 16 & 0xFF) - (back[i] >> 16 & 0xFF));
            int dg = Math.abs((argb[i] >> 8 & 0xFF) - (back[i] >> 8 & 0xFF));
            assertThat(dr + dg).as("pixel " + i).isLessThan(80);
        }
    }

    @Test
    void transparentPixelsOnWhite_andWrongInput() throws IOException {
        // fully transparent stays transparent; half transparent is drawn on the matte
        int[] argb = {0x00000000, 0x80000000, 0xFF000000, 0xFFFFFFFF};
        byte[] gif = CuGif.encode(2, 2, List.of(new CuGif.Frame(argb, 1)), 0x0000FF);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(gif));
        assertThat(image.getRGB(0, 0) >>> 24).isZero();
        assertThat(image.getRGB(1, 0)).isEqualTo(0xFF00007F);
        assertThat(image.getRGB(0, 1)).isEqualTo(0xFF000000);
        assertThat(image.getRGB(1, 1)).isEqualTo(0xFFFFFFFF);
        // without a matte: on white
        assertThat(ImageIO.read(new ByteArrayInputStream(CuGif.encode(2, 2, List.of(new CuGif.Frame(argb, 1)))))
            .getRGB(1, 0)).isEqualTo(0xFF7F7F7F);
        assertThatThrownBy(() -> CuGif.encode(0, 1, List.of(new CuGif.Frame(new int[0], 1))))
            .hasMessageContaining("1 to 65535 pixels");
        assertThatThrownBy(() -> CuGif.encode(1, 1, List.of())).hasMessageContaining("at least one frame");
        assertThatThrownBy(() -> CuGif.encode(2, 1, List.of(new CuGif.Frame(new int[1], 1))))
            .hasMessageContaining("1 pixels, not 2x1");
    }

    @Test
    void ansiGif_playsTheRecordingWithAPosterFirst() throws IOException {
        CuAnsi rec = CuAnsi.cast("""
            {"version": 2, "width": 20, "height": 3}
            [0.5, "o", "\\u001b[32mone\\u001b[0m\\r\\n"]
            [1.0, "o", "two\\r\\n"]
            """).terminal("$ demo");
        byte[] gif = rec.gif();
        org.krmdemo.core.plot.SvgRaster.Image still = org.krmdemo.core.plot.SvgRaster.rasterize(rec.still().svg(), 1);
        List<Decoded> frames = decode(gif, still.width(), still.height());
        // the poster (the last screen), then each step; no loop: the last one stays
        assertThat(frames).hasSize(1 + rec.stepTimes().size());
        assertThat(frames.getFirst().delay()).isEqualTo(150);
        assertThat(frames.getLast().delay()).isEqualTo(5);
        assertThat(frames.getFirst().rgb()).isEqualTo(frames.getLast().rgb());
        assertThat(frames.get(1).rgb()).isNotEqualTo(frames.getLast().rgb());
        // without the poster, and a still text: one frame
        assertThat(decode(rec.gif(1, false), still.width(), still.height())).hasSize(rec.stepTimes().size());
        org.krmdemo.core.plot.SvgRaster.Image x = org.krmdemo.core.plot.SvgRaster.rasterize(CuAnsi.of("x").svg(), 1);
        assertThat(decode(CuAnsi.of("x").gif(), x.width(), x.height())).hasSize(1);
        assertThatThrownBy(() -> rec.gif(0, true)).hasMessageContaining("scale");
    }

    private static int[] rgb(int[] argb) {
        int[] rgb = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            rgb[i] = argb[i] & 0xFFFFFF;
        }
        return rgb;
    }
}
