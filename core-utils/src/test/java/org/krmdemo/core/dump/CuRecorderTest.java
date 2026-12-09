package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class CuRecorderTest {

    @TempDir
    Path tmp;

    /** a clock that moves 0.25 seconds every time it is asked */
    static java.util.function.LongSupplier clock() {
        AtomicLong now = new AtomicLong();
        return () -> now.getAndAdd(250_000_000L);
    }

    /** a stream that gives its chunks one read at a time, like a pipe */
    static InputStream chunks(byte[]... chunks) {
        return new InputStream() {
            int i;

            @Override
            public int read() {
                throw new UnsupportedOperationException();
            }

            @Override
            public int read(byte[] b, int off, int len) {
                if (i >= chunks.length) {
                    return -1;
                }
                byte[] c = chunks[i++];
                System.arraycopy(c, 0, b, off, c.length);
                return c.length;
            }
        };
    }

    @Test
    void recordsChunksWithTheirTimes_andTees() throws Exception {
        Path cast = tmp.resolve("sub/rec.cast");
        ByteArrayOutputStream tee = new ByteArrayOutputStream();
        CuRecorder.Header header = CuRecorder.Header.of(100, 30).title("$ make").command("make").env("TH_TOOL_SKIN", "macos");
        CuRecorder.Summary summary = CuRecorder.record(chunks("\u001B[32mok\u001B[0m\n".getBytes(StandardCharsets.UTF_8),
            "50%\r".getBytes(StandardCharsets.UTF_8), "done".getBytes(StandardCharsets.UTF_8)),
            tee, new CuRecorder(cast, header, clock(), 1 << 20));

        assertThat(tee.toString(StandardCharsets.UTF_8)).isEqualTo("\u001B[32mok\u001B[0m\n50%\rdone");
        List<String> lines = Files.readAllLines(cast);
        assertThat(lines.getFirst()).startsWith("{\"version\":2,\"width\":100,\"height\":30,\"timestamp\":")
            .endsWith(",\"title\":\"$ make\",\"command\":\"make\",\"env\":{\"TH_TOOL_SKIN\":\"macos\"}}");
        assertThat(lines.subList(1, lines.size())).containsExactly(
            "[0.250000, \"o\", \"\\u001B[32mok\\u001B[0m\\n\"]",
            "[0.500000, \"o\", \"50%\\r\"]",
            "[0.750000, \"o\", \"done\"]");
        assertThat(summary).isEqualTo(new CuRecorder.Summary(cast, 20, 2, 0.75, false));
        assertThat(summary.toString()).isEqualTo("2 lines in 0.8 s");
        // and it plays back
        assertThat(CuAnsi.cast(Files.readString(cast)).text()).isEqualTo("ok\ndone");
    }

    @Test
    void aCharacterCutBetweenChunks_isJoined() throws Exception {
        byte[] check = "✓ ä".getBytes(StandardCharsets.UTF_8);   // e2 9c 93 20 c3 a4
        Path cast = tmp.resolve("utf8.cast");
        CuRecorder.record(chunks(new byte[]{check[0]}, new byte[]{check[1], check[2], check[3], check[4]},
            new byte[]{check[5]}), null, new CuRecorder(cast, CuRecorder.Header.of(80, 24), clock(), 1 << 20));
        assertThat(Files.readAllLines(cast).subList(1, 3)).containsExactly(
            "[0.500000, \"o\", \"✓ \"]", "[0.750000, \"o\", \"ä\"]");
        assertThat(CuRecorder.completeUtf8(new byte[]{'a', (byte) 0xE2, (byte) 0x9C})).isEqualTo(1);
        assertThat(CuRecorder.completeUtf8(new byte[]{(byte) 0xF0, (byte) 0x9F, (byte) 0x98, (byte) 0x80})).isEqualTo(4);
    }

    @Test
    void pastTheLimit_theRecordingStops_theTeeGoesOn() throws Exception {
        Path cast = tmp.resolve("big.cast");
        ByteArrayOutputStream tee = new ByteArrayOutputStream();
        CuRecorder.Summary summary = CuRecorder.record(chunks("12345\n".getBytes(), "67890\n".getBytes()), tee,
            new CuRecorder(cast, CuRecorder.Header.of(80, 24), clock(), 8));
        assertThat(tee.toString()).isEqualTo("12345\n67890\n");
        assertThat(summary.truncated()).isTrue();
        assertThat(summary.bytes()).isEqualTo(6);
        assertThat(Files.readAllLines(cast)).hasSize(2);
    }

    @Test
    void anInterruptedRecording_isComplete_upToItsLastChunk() throws Exception {
        Path cast = tmp.resolve("ctrl-c.cast");
        CuRecorder recorder = new CuRecorder(cast, CuRecorder.Header.of(80, 24), clock(), 1 << 20);
        recorder.write("first\n".getBytes(), 0, 6);
        // nothing closed: what is on the disk already plays back
        assertThat(CuAnsi.cast(Files.readString(cast)).text()).isEqualTo("first");
        recorder.close();
        assertThat(CuRecorder.record(new ByteArrayInputStream(new byte[0]), null,
            new CuRecorder(tmp.resolve("empty.cast"), CuRecorder.Header.of(80, 24), clock(), 1)).lines()).isZero();
    }

    @Test
    void marksLimitsAndTheIdleLimit() throws Exception {
        Path cast = tmp.resolve("m.cast");
        CuRecorder.Header header = CuRecorder.Header.of(80, 24).idleLimit(1.5);
        // a marker for each whole line that a pattern finds, without its escapes and before its last \r
        CuRecorder recorder = new CuRecorder(cast, header, clock(), 1 << 20, 100,
            List.of(java.util.regex.Pattern.compile("^> Task :"), java.util.regex.Pattern.compile("FAILED$")));
        CuRecorder.Summary summary = CuRecorder.record(chunks(
            "> Task :a\nskip\n\u001B[1m> Task :b\u001B[0m".getBytes(StandardCharsets.UTF_8),
            " (cached)\nx 10%\rtest FAILED\n".getBytes(StandardCharsets.UTF_8)), null, recorder);
        List<String> lines = Files.readAllLines(cast);
        assertThat(lines.getFirst()).contains("\"idle_time_limit\":1.5");
        assertThat(lines.stream().filter(l -> l.contains("\"m\"")))
            .containsExactly("[0.250000, \"m\", \"> Task :a\"]", "[0.500000, \"m\", \"> Task :b (cached)\"]",
                "[0.500000, \"m\", \"test FAILED\"]");
        assertThat(summary.marks()).isEqualTo(3);
        assertThat(summary.truncated()).isFalse();

        // past the time limit the recording stops; what came stays
        CuRecorder limited = new CuRecorder(tmp.resolve("t.cast"), CuRecorder.Header.of(80, 24), clock(), 1 << 20, 0.6,
            List.of());
        CuRecorder.Summary cut = CuRecorder.record(chunks("a\n".getBytes(StandardCharsets.UTF_8),
            "b\n".getBytes(StandardCharsets.UTF_8), "c\n".getBytes(StandardCharsets.UTF_8)), null, limited);
        assertThat(cut.truncated()).isTrue();
        assertThat(cut.lines()).isEqualTo(2);
        assertThat(Files.readString(tmp.resolve("t.cast"))).contains("\"a\\n\"", "\"b\\n\"").doesNotContain("\"c\\n\"");
    }
}
