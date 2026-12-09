package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Records the output of a command, as it comes, into an
 * <a href="https://docs.asciinema.org/manual/asciicast/v2/">asciicast v2</a> file ({@code .cast}): a JSON header, then
 * one {@code [seconds, "o", "text"]} event per chunk, written and flushed at once, so an interrupted recording keeps
 * everything up to the interruption. {@link CuAnsi#cast(String)} plays it back as pictures and pages.
 * <p>
 * The recorder is a stage that chunks of bytes pass through ({@link #write(byte[], int, int)}): UTF-8 characters cut
 * between two chunks are joined before they are written. {@link #record} pumps a stream through it and copies every
 * chunk to another stream right away (the "tee", so the command is still watched while it is recorded).
 *
 * {@snippet :
 * CuRecorder.Summary summary = CuRecorder.record(System.in, System.out, Path.of("build.cast"),
 *     CuRecorder.Header.of(80, 40).title("./gradlew build"));
 * CuAnsi.cast(Files.readString(summary.cast())).svg();   // the last screen of the build
 * }
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class CuRecorder implements Closeable {

    /**
     * The header of the recording: only keys of asciicast v2, so asciinema and other players read it.
     *
     * @param width     the width of the terminal, in columns
     * @param height    the height of the terminal, in rows
     * @param timestamp when the recording started, seconds since 1970 (0 - none)
     * @param title     a title, like the command, or {@code null}
     * @param command   the command that printed the output, or {@code null}
     * @param env       environment of the recording, like {@code SHELL}, {@code TERM}, {@code TH_TOOL_SKIN}
     */
    public record Header(int width, int height, long timestamp, String title, String command, Map<String, String> env) {

        /**
         * @param width  columns
         * @param height rows
         * @return a header with the time of now and nothing else
         */
        public static Header of(int width, int height) {
            return new Header(width, height, System.currentTimeMillis() / 1000, null, null, Map.of());
        }

        /** @return the same header with a title ({@code null} for none) */
        public Header title(String title) {
            return new Header(width, height, timestamp, title, command, env);
        }

        /** @return the same header with the command ({@code null} for none) */
        public Header command(String command) {
            return new Header(width, height, timestamp, title, command, env);
        }

        /** @return the same header with one more variable of the environment ({@code null} value: none) */
        public Header env(String name, String value) {
            Map<String, String> more = new LinkedHashMap<>(env);
            if (value != null) {
                more.put(name, value);
            }
            return new Header(width, height, timestamp, title, command, more);
        }

        String json(ObjectMapper mapper) throws IOException {
            ObjectNode node = mapper.createObjectNode();
            node.put("version", 2);
            node.put("width", width);
            node.put("height", height);
            if (timestamp > 0) {
                node.put("timestamp", timestamp);
            }
            if (title != null) {
                node.put("title", title);
            }
            if (command != null) {
                node.put("command", command);
            }
            if (!env.isEmpty()) {
                ObjectNode e = node.putObject("env");
                env.forEach(e::put);
            }
            return mapper.writeValueAsString(node);
        }
    }

    /**
     * What was recorded.
     *
     * @param cast      the recording
     * @param bytes     how many bytes came
     * @param lines     how many lines (a last line without a line break counts too)
     * @param seconds   from the start to the last chunk
     * @param truncated whether the recording stopped at its limit of bytes (the tee went on)
     */
    public record Summary(Path cast, long bytes, long lines, double seconds, boolean truncated) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%d line%s in %.1f s", lines, lines == 1 ? "" : "s", seconds);
        }
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Path cast;
    private final Writer out;
    private final LongSupplier nanoTime;
    private final long start;
    private final long maxBytes;
    private byte[] carry = new byte[0];
    private long bytes;
    private long lines;
    private boolean lineOpen;
    private double last;
    private boolean truncated;

    /**
     * Starts a recording: writes the header.
     *
     * @param cast     the file to write (its directories are created)
     * @param header   the header
     * @param nanoTime the clock, like {@code System::nanoTime} (a fake one in tests)
     * @param maxBytes the most bytes recorded; past it the recording stops ({@link Summary#truncated()})
     */
    public CuRecorder(Path cast, Header header, LongSupplier nanoTime, long maxBytes) {
        this.cast = Objects.requireNonNull(cast, "cast");
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.maxBytes = maxBytes;
        try {
            Path parent = cast.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            this.out = Files.newBufferedWriter(cast, StandardCharsets.UTF_8);
            this.start = nanoTime.getAsLong();
            out.write(header.json(MAPPER));
            out.write('\n');
            out.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException("cannot write the recording '" + cast + "'", ex);
        }
    }

    /**
     * Records a chunk, at the time of now.
     *
     * @param b   the bytes (UTF-8)
     * @param off where the chunk starts
     * @param len how long it is
     */
    public void write(byte[] b, int off, int len) {
        if (len <= 0) {
            return;
        }
        double t = (nanoTime.getAsLong() - start) / 1e9;
        if (truncated || bytes + len > maxBytes) {
            truncated = true;
            return;
        }
        bytes += len;
        for (int i = off; i < off + len; i++) {
            if (b[i] == '\n') {
                lines++;
            }
        }
        lineOpen = b[off + len - 1] != '\n';
        byte[] all = new byte[carry.length + len];
        System.arraycopy(carry, 0, all, 0, carry.length);
        System.arraycopy(b, off, all, carry.length, len);
        int complete = completeUtf8(all);
        carry = Arrays.copyOfRange(all, complete, all.length);
        if (complete > 0) {
            event(t, new String(all, 0, complete, StandardCharsets.UTF_8));
        }
    }

    private void event(double t, String text) {
        try {
            last = t;
            out.write(String.format(Locale.ROOT, "[%.6f, \"o\", %s]\n", t, MAPPER.writeValueAsString(text)));
            out.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException("cannot write the recording '" + cast + "'", ex);
        }
    }

    /** the length of the part that ends with a whole UTF-8 character (a cut one waits for the next chunk) */
    static int completeUtf8(byte[] b) {
        int n = b.length;
        for (int back = 1; back <= Math.min(3, n); back++) {
            int c = b[n - back] & 0xFF;
            if (c < 0x80) {
                return n;               // ASCII: complete
            }
            if (c >= 0xC0) {            // the lead byte of the last character
                int need = c >= 0xF0 ? 4 : c >= 0xE0 ? 3 : 2;
                return back >= need ? n : n - back;
            }
        }
        return n;                       // not UTF-8 there: written as it is (replaced when decoded)
    }

    /**
     * @return what was recorded so far
     */
    public Summary summary() {
        return new Summary(cast, bytes, lines + (lineOpen ? 1 : 0), last, truncated);
    }

    /**
     * Writes what is left of a cut character and closes the file.
     */
    @Override
    public void close() {
        try {
            if (carry.length > 0) {
                event((nanoTime.getAsLong() - start) / 1e9, new String(carry, StandardCharsets.UTF_8));
                carry = new byte[0];
            }
            out.close();
        } catch (IOException ex) {
            throw new UncheckedIOException("cannot write the recording '" + cast + "'", ex);
        }
    }

    /**
     * Records a stream to its end: every chunk is copied to {@code tee} and flushed at once, and recorded.
     *
     * @param in     the output of the command, like {@code System.in} at the end of a pipe
     * @param tee    where each chunk goes on at once, like {@code System.out}, or {@code null}
     * @param cast   the recording to write
     * @param header its header
     * @return what was recorded
     */
    public static Summary record(InputStream in, OutputStream tee, Path cast, Header header) {
        return record(in, tee, new CuRecorder(cast, header, System::nanoTime, 64L << 20));
    }

    /**
     * @param in       the stream to record
     * @param tee      where each chunk goes on at once, or {@code null}
     * @param recorder the recorder (closed at the end)
     * @return what was recorded
     */
    public static Summary record(InputStream in, OutputStream tee, CuRecorder recorder) {
        byte[] buf = new byte[8192];
        try (recorder) {
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (tee != null && n > 0) {
                    tee.write(buf, 0, n);
                    tee.flush();
                }
                recorder.write(buf, 0, n);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("cannot read the output to record", ex);
        }
        return recorder.summary();
    }
}
