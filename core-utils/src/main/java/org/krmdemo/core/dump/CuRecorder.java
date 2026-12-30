package org.krmdemo.core.dump;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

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
     * @param idleLimit pauses longer than this are shortened to it on playback, in seconds ({@code idle_time_limit};
     *                  0 - not given: players take their own, {@link CuAnsi#cast} 2 seconds)
     */
    public record Header(int width, int height, long timestamp, String title, String command, Map<String, String> env,
                         double idleLimit) {

        public Header(int width, int height, long timestamp, String title, String command, Map<String, String> env) {
            this(width, height, timestamp, title, command, env, 0);
        }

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
            return new Header(width, height, timestamp, title, command, env, idleLimit);
        }

        /** @return the same header with {@code idle_time_limit} in seconds (0: none) */
        public Header idleLimit(double seconds) {
            return new Header(width, height, timestamp, title, command, env, seconds);
        }

        /** @return the same header with the command ({@code null} for none) */
        public Header command(String command) {
            return new Header(width, height, timestamp, title, command, env, idleLimit);
        }

        /** @return the same header with one more variable of the environment ({@code null} value: none) */
        public Header env(String name, String value) {
            Map<String, String> more = new LinkedHashMap<>(env);
            if (value != null) {
                more.put(name, value);
            }
            return new Header(width, height, timestamp, title, command, more, idleLimit);
        }

        String json(ObjectMapper mapper) throws IOException {
            ObjectNode node = mapper.createObjectNode();
            node.put("version", 2);
            node.put("width", width);
            node.put("height", height);
            if (timestamp > 0) {
                node.put("timestamp", timestamp);
            }
            if (idleLimit > 0) {
                node.put("idle_time_limit", idleLimit);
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
     * @param truncated whether the recording stopped at its limit of bytes or of time (the tee went on)
     * @param marks     how many markers ({@code "m"} events) were written
     */
    public record Summary(Path cast, long bytes, long lines, double seconds, boolean truncated, int marks) {

        public Summary(Path cast, long bytes, long lines, double seconds, boolean truncated) {
            this(cast, bytes, lines, seconds, truncated, 0);
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%d line%s in %.1f s", lines, lines == 1 ? "" : "s", seconds);
        }
    }

    private static final ObjectMapper MAPPER = new JsonMapper();

    private final Path cast;
    private final Writer out;
    private final LongSupplier nanoTime;
    private final long start;
    private final long maxBytes;
    private final double maxSeconds;
    private final List<Pattern> marks;
    /** the text of the line being written, without escape sequences, for the markers */
    private final StringBuilder lineText = new StringBuilder();
    private int marked;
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
        this(cast, header, nanoTime, maxBytes, Double.MAX_VALUE, List.of());
    }

    /**
     * Starts a recording: writes the header.
     *
     * @param cast       the file to write (its directories are created)
     * @param header     the header
     * @param nanoTime   the clock, like {@code System::nanoTime} (a fake one in tests)
     * @param maxBytes   the most bytes recorded; past it the recording stops ({@link Summary#truncated()})
     * @param maxSeconds the longest time recorded; past it the recording stops as well
     * @param marks      a line that one of them finds (escape sequences removed) gets a marker: an {@code "m"}
     *                   event with the line as its label, which players show as a chapter
     */
    public CuRecorder(Path cast, Header header, LongSupplier nanoTime, long maxBytes, double maxSeconds,
                      List<Pattern> marks) {
        this.cast = Objects.requireNonNull(cast, "cast");
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.maxBytes = maxBytes;
        this.maxSeconds = maxSeconds;
        this.marks = List.copyOf(marks);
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
        if (truncated || bytes + len > maxBytes || t > maxSeconds) {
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
            String text = new String(all, 0, complete, StandardCharsets.UTF_8);
            event(t, text);
            mark(t, text);
        }
    }

    /** the escape sequences of a terminal: CSI, OSC, and the two-character ones */
    private static final Pattern ESCAPES = Pattern.compile(
        "\u001B\\[[0-?]*[ -/]*[@-~]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B[@-_]");

    /** writes a marker for each line that ends in this text and that a pattern finds */
    private void mark(double t, String text) {
        if (marks.isEmpty()) {
            return;
        }
        lineText.append(text);
        int nl;
        while ((nl = lineText.indexOf("\n")) >= 0) {
            String line = lineText.substring(0, nl);
            lineText.delete(0, nl + 1);
            // what the line shows: no escapes; a \r starts it again (a progress line)
            String shown = ESCAPES.matcher(line).replaceAll("");
            int cr = shown.lastIndexOf('\r', shown.length() - 2);
            String label = (cr >= 0 ? shown.substring(cr + 1) : shown).replace("\r", "").strip();
            if (!label.isEmpty() && marks.stream().anyMatch(p -> p.matcher(label).find())) {
                marked++;
                try {
                    out.write(String.format(Locale.ROOT, "[%.6f, \"m\", %s]\n", t, MAPPER.writeValueAsString(label)));
                    out.flush();
                } catch (IOException ex) {
                    throw new UncheckedIOException("cannot write the recording '" + cast + "'", ex);
                }
            }
        }
        if (lineText.length() > 65536) {
            lineText.setLength(0);   // a line without end: no marker for it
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
        return new Summary(cast, bytes, lines + (lineOpen ? 1 : 0), last, truncated, marked);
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
