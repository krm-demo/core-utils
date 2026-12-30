package org.krmdemo.thtool;

import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.TerminalSkin;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The recordings of {@code examples/th-tool/record} (made by {@code th-tool record} from real pipes, see its README):
 * each {@code .cast} is rendered the way {@code th-tool record} does it, into {@code build/examples/record}, and the
 * committed pictures and pages next to the {@code .cast} must be exactly that, so the example never goes stale.
 * After a change of the renderer: {@code cp build/examples/record/* examples/th-tool/record/}.
 * Its demo page: {@code gallery/index.html#recordings}, linked from the test report.
 */
class RecordExampleTest {

    static final Path RECORD = Path.of("examples/th-tool/record");
    static final Path RENDERED = Path.of("build/examples/record");

    /**
     * @param name the base name of a recording
     * @return the files rendered from it: the last screen (SVG and PNG), the animated SVG, the GIF, the player page;
     *         for {@link #LOOPED} also the animated SVG with {@code --loop}
     */
    static List<Path> render(String name) throws Exception {
        CuAnsi ansi = CuAnsi.cast(Files.readString(RECORD.resolve(name + ".cast"), StandardCharsets.UTF_8));
        List<Path> files = new java.util.ArrayList<>(List.of(RENDERED.resolve(name + ".svg"), RENDERED.resolve(name + ".png"),
            RENDERED.resolve(name + "-play.svg"), RENDERED.resolve(name + ".gif"), RENDERED.resolve(name + ".html")));
        for (Path file : files) {
            ThymeleafToolRecord.writeRendered(ansi, file, file.toString().endsWith("-play.svg"), true,
                ThymeleafTool.PngBackground.white);
        }
        if (name.equals(LOOPED)) {   // the same playback with --loop, to show the difference in the docs
            Path loop = RENDERED.resolve(name + "-loop.svg");
            ThymeleafToolRecord.writeRendered(ansi.loop(true), loop, true, true, ThymeleafTool.PngBackground.white);
            files.add(loop);
        }
        return files;
    }

    /** the recording that is also rendered with {@code --loop} */
    static final String LOOPED = "git-log";

    @ParameterizedTest
    @ValueSource(strings = {"git-log", "gradle-build", "ls-color", "summary-gradle", "summary-maven", "summary-failed"})
    void recordingRendersAndStaysInSync(String name, TestReporter reporter) throws Exception {
        reporter.publishEntry("demo page", "gallery/index.html#recordings");
        CuAnsi ansi = CuAnsi.cast(Files.readString(RECORD.resolve(name + ".cast"), StandardCharsets.UTF_8));
        assertThat(ansi.skin()).isEqualTo(TerminalSkin.MACOS);     // the window was kept in the recording
        for (Path file : render(name)) {
            if (file.toString().endsWith(".svg")) {
                String svg = Files.readString(file);
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile());
                assertThat(svg).as(file.toString()).contains("data-skin=\"macos\"").doesNotContain("<text")
                    .doesNotContain("<script");
                if (file.toString().endsWith("-loop.svg")) {
                    assertThat(svg).contains("step-end infinite", "data-loop=\"true\"");
                } else if (file.toString().endsWith("-play.svg")) {
                    assertThat(svg).contains("step-end 1 forwards").doesNotContain("infinite");
                }
            }
            if (file.toString().endsWith(".gif")) {
                byte[] gif = Files.readAllBytes(file);
                assertThat(new String(gif, 0, 6, StandardCharsets.US_ASCII)).isEqualTo("GIF89a");
                assertThat(gif.length).as("a GIF small enough for a mail").isLessThan(1_500_000);
            }
            if (file.toString().endsWith(".html")) {
                String html = Files.readString(file);
                assertThat(html.split("<svg ", -1)).as("one inline SVG").hasSize(2);
                assertThat(html).contains("data-steps=\"", "class=\"cu-play\"", "type=\"range\"", "<script>");
                // nothing from the network: the only URLs are the XML namespaces
                assertThat(Pattern.compile("https?://(?!www\\.w3\\.org/)").matcher(html).find()).as("an external URL").isFalse();
            }
            Path committed = RECORD.resolve(file.getFileName());
            assertThat(committed).as("committed next to the .cast (cp %s/* %s/)", RENDERED, RECORD).exists();
            assertThat(Arrays.equals(Files.readAllBytes(committed), Files.readAllBytes(file)))
                .as("%s is what the renderer gives today (cp %s/* %s/)", committed, RENDERED, RECORD).isTrue();
        }
    }
}
