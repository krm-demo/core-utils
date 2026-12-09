package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.TerminalSkin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool record} at the end of a real pipe, in every shell of this machine (bash, zsh, and cmd.exe on
 * Windows), through the launchers that users have (JBang in the workflow {@code os-matrix}). The output comes from
 * {@code th-tool replay} of a recording written here, so the bytes are the same on every system and no other tool is
 * needed: colors, UTF-8 ({@code äöü ✓ 中文}), a progress line redrawn with {@code \r}, {@code \r\n} line ends.
 * <p>Checked: the recording holds exactly what came through the pipe; the last screen, as {@code replay --last}
 * prints it, is the expected text; {@code --skin auto} took the window of this system ({@code CU_EXPECTED_OS},
 * {@code CU_EXPECTED_DISTRO}); the GIF, the page with the player and the summary on the standard error.
 * The pictures of each shell go to {@code record.md} next to the report of {@link ThToolEnvironmentIT}, which the
 * page <a href="https://krm-demo.github.io/core-utils/os-matrix/">os-matrix</a> shows.
 */
@Tag("cli-examples")
class ThToolRecordIT {

    /** the chunks of the recording that is played into the pipe */
    static final List<String> CHUNKS = List.of(
        "\u001B[1m$ ./build.sh\u001B[0m\r\n",
        "\u001B[32m✓\u001B[0m äöü ✓ 中文\r\n",
        "progress  10%\r",
        "progress  60%\r",
        "progress 100%\r\n",
        "\u001B[1;32mBUILD SUCCESSFUL\u001B[0m\r\n");

    /** the last screen of it, as text */
    static final String LAST_SCREEN = "$ ./build.sh\n✓ äöü ✓ 中文\nprogress 100%\nBUILD SUCCESSFUL";

    static final String RECORD = "th-tool record --here --name rec --skin auto --title \"$ ./build.sh\""
        + " -o rec.svg -o rec.gif -o rec.html -o rec.txt";

    static final String COMMAND = "th-tool --color=always replay in.cast --speed 4 | " + RECORD;

    /**
     * In cmd.exe the pipe is fed by {@code type}: two JBang launchers started in the same second collide there
     * ({@code jbang.cmd} names its temporary file by {@code %RANDOM%}, which cmd.exe seeds by the clock).
     */
    static final String COMMAND_CMD = "th-tool --color=always replay in.cast > played.txt && type played.txt | " + RECORD;

    static final StringBuilder REPORT = new StringBuilder();

    @TempDir
    static Path root;

    static String recording() {
        StringBuilder sb = new StringBuilder("{\"version\": 2, \"width\": 60, \"height\": 10}\n");
        double t = 0.2;
        for (String chunk : CHUNKS) {
            sb.append(String.format(java.util.Locale.ROOT, "[%.2f, \"o\", %s]%n", t, json(chunk)));
            t += 0.2;
        }
        return sb.toString();
    }

    private static String json(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\r' -> sb.append("\\r");
                case '\n' -> sb.append("\\n");
                default -> sb.append(c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c));
            }
        }
        return sb.append('"').toString();
    }

    /** the skin that {@code auto} gives on the system the CI job is meant for, or on this one */
    static TerminalSkin expectedSkin() throws IOException {
        String os = System.getenv().getOrDefault("CU_EXPECTED_OS", "");
        String distro = System.getenv().getOrDefault("CU_EXPECTED_DISTRO", "");
        return switch (os) {
            case "macos" -> TerminalSkin.MACOS;
            case "windows" -> System.getenv().containsKey("WT_SESSION") ? TerminalSkin.WINDOWS_TERMINAL
                : TerminalSkin.WINDOWS_CMD;
            case "linux" -> distro.equalsIgnoreCase("rhel") ? TerminalSkin.RHEL_WEB
                : distro.isEmpty() ? TerminalSkin.auto() : TerminalSkin.UBUNTU_WEB;
            default -> TerminalSkin.auto();
        };
    }

    @TestFactory
    Stream<DynamicTest> recordAtTheEndOfAPipe() {
        List<Shells.Shell> shells = new ArrayList<>(Shells.posix());
        shells.addAll(Shells.cmd());
        return shells.stream().map(shell -> DynamicTest.dynamicTest(shell.name() + ": " + command(shell), () -> check(shell)));
    }

    static String command(Shells.Shell shell) {
        return shell.isCmd() ? COMMAND_CMD : COMMAND;
    }

    private void check(Shells.Shell shell) throws IOException, InterruptedException {
        Path dir = Files.createTempDirectory(root, "rec-");
        Files.writeString(dir.resolve("in.cast"), recording(), StandardCharsets.UTF_8);
        Shells.Result result = Shells.run(shell, command(shell), dir);
        String report = result.report();
        assertThat(result.exitCode()).as("exit code of%n%s", report).isZero();
        // the tee: what came, unchanged (Shells reads \r\n as \n)
        assertThat(result.out()).as("stdout of%n%s", report)
            .isEqualTo(String.join("", CHUNKS).replace("\r\n", "\n"));
        // the summary: one "wrote" line per file
        assertThat(result.errLines()).as("stderr of%n%s", report).hasSize(5)
            .allSatisfy(line -> assertThat(line).startsWith("wrote "));
        assertThat(result.errLines().getFirst()).as(report).startsWith("wrote rec.cast: recorded 4 lines in ");

        // the recording holds exactly what came through the pipe
        String cast = Files.readString(dir.resolve("rec.cast"), StandardCharsets.UTF_8);
        CuAnsi ansi = CuAnsi.cast(cast);
        assertThat(ansi.text()).as("the last screen of the recording").isEqualTo(LAST_SCREEN);
        assertThat(Files.readString(dir.resolve("rec.txt"), StandardCharsets.UTF_8).replace("\r\n", "\n"))
            .isEqualTo(LAST_SCREEN + "\n");
        Shells.Result last = Shells.run(shell, "th-tool replay rec.cast --last", dir);
        assertThat(last.exitCode()).as(last.report()).isZero();
        assertThat(last.out().strip()).as(last.report()).isEqualTo(LAST_SCREEN);

        // the window of this system
        TerminalSkin skin = expectedSkin();
        assertThat(cast.lines().findFirst().orElse("")).as("the header").contains("\"TH_TOOL_SKIN\":\"" + skin.id + "\"");
        String svg = Files.readString(dir.resolve("rec.svg"), StandardCharsets.UTF_8);
        assertThat(svg).contains("data-skin=\"" + skin.id + "\"").doesNotContain("<text");

        // the GIF and the page
        byte[] gif = Files.readAllBytes(dir.resolve("rec.gif"));
        assertThat(new String(gif, 0, 6, StandardCharsets.US_ASCII)).isEqualTo("GIF89a");
        String html = Files.readString(dir.resolve("rec.html"), StandardCharsets.UTF_8);
        assertThat(html.split("<svg ", -1)).as("one inline SVG").hasSize(2);
        assertThat(Pattern.compile("https?://(?!www\\.w3\\.org/)").matcher(html).find()).as("an external URL").isFalse();

        synchronized (REPORT) {
            REPORT.append("<details><summary>").append(shell.name()).append(": <code>")
                .append(command(shell).replace("&", "&amp;").replace("<", "&lt;")).append("</code> (skin <code>")
                .append(skin.id).append("</code>)</summary>\n\n")
                .append("![the last screen, recorded in ").append(shell.name()).append("](")
                .append(ansi.svgDataUri()).append(")\n\n")
                .append("![the playback as a GIF](data:image/gif;base64,")
                .append(java.util.Base64.getEncoder().encodeToString(gif)).append(")\n\n</details>\n\n");
        }
    }

    @AfterAll
    static void writeReport() throws IOException {
        Path dir = Path.of(System.getProperty("th-tool.env.report", "build/reports/th-tool-environment"));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("record.md"), REPORT.isEmpty() ? "" : "### th-tool record in each shell\n\n" + REPORT);
    }
}
