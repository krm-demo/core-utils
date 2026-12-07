package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.StringBuilderOut;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders {@code examples/th-tool/gallery} (plots, Euler's identity in Markdown, HTML and SVG from one JSON file)
 * and checks the result; when the rendered pages are committed in {@code examples/th-tool/gallery/rendered}, they must
 * be exactly what the templates give today, so the example never goes stale.
 */
class GalleryExampleTest {

    static final Path GALLERY = Path.of("examples/th-tool/gallery");
    static final Path RENDERED = Path.of("build/examples/gallery");

    @Test
    void galleryRendersAndStaysInSync() throws Exception {
        int exitCode = ThymeleafTool.executeMain(
            "--vars-dir", GALLERY.resolve("vars").toString(),
            "process-dir", "--input-dir", GALLERY.resolve("src").toString(), "--output-dir", RENDERED.toString());
        assertThat(exitCode).as("stderr: %s", sbErr).isZero();

        List<String> names = List.of("README.md", "index.html", "euler.svg", "euler.ru.svg", "euler-formula.svg", "parabola.svg", "parabola.yaml.svg",
            "dampedSinc.svg", "logNormal.svg", "sigmoids.svg", "gauss.svg");
        for (String name : names) {
            assertThat(RENDERED.resolve(name)).exists();
            if (name.endsWith(".svg")) {
                // standalone SVG must be well-formed XML, or GitHub and browsers show nothing
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(RENDERED.resolve(name).toFile());
                // and every letter is a path: there is no font that a viewer could miss
                assertThat(Files.readString(RENDERED.resolve(name))).as(name).doesNotContain("<text").doesNotContain("@font-face");
            }
        }

        String readme = Files.readString(RENDERED.resolve("README.md"));
        assertThat(readme)
            .contains("![plot: The most beautiful parabola: y = x²")
            .contains("(parabola.svg)").contains("(sigmoids.svg)")
            .contains("$$\\color{#1f77b4}{e}^{\\color{#d62728}{i}")
            .contains("| $\\color{#2ca02c}{\\pi}$ | pi | $3.14159...$ |")
            .contains("[(${cu.plotOf(gallery.plots.parabola).svg()})]")   // shown, not evaluated
            .contains("cos(π) = -1.0").doesNotContain("[(${gallery");
        assertThat(Files.readString(RENDERED.resolve("euler.svg")))
            .contains("viewBox=\"0 0 860 420\"").contains("fill=\"#d62728\"").contains("<title>Euler’s identity: ")
            .contains("translate(31,212)").contains("translate(679,212)");   // five cards side by side
        assertThat(Files.readString(RENDERED.resolve("euler.ru.svg")))     // the same template, the language from the name
            .contains("<title>Тождество Эйлера: ").contains("translate(679,212)");
        assertThat(readme).contains("![карточка: Тождество Эйлера](euler.ru.svg)");
        assertThat(readme).contains("$$\\int_{-\\infty}^{\\infty} e^{-x^2/2}\\,dx = \\sqrt{2\\pi}$$")
            .contains("![formula card: The area under the bell curve](gauss.svg)");
        assertThat(Files.readString(RENDERED.resolve("gauss.svg")))        // Poisson's steps, the factor r in red
            .contains("<title>The area under the bell curve: ").contains("fill=\"#d62728\"").contains("fill=\"#2ca02c\"");
        assertThat(Files.readString(RENDERED.resolve("index.html"))).doesNotContain("katex").contains("<svg")
            .doesNotContain("@font-face");
        assertThat(Files.readString(RENDERED.resolve("parabola.svg"))).contains("(1, −4)");

        Path committed = GALLERY.resolve("rendered");
        if (Files.isDirectory(committed)) {
            for (String name : names) {
                assertThat(Files.readString(committed.resolve(name)))
                    .as("examples/th-tool/gallery/rendered/%s is out of date: render the gallery again "
                        + "(the command is in examples/th-tool/gallery/rendered/README.md)", name)
                    .isEqualTo(Files.readString(RENDERED.resolve(name)));
            }
            try (Stream<Path> files = Files.list(committed)) {
                assertThat(files.map(p -> p.getFileName().toString())).containsExactlyInAnyOrderElementsOf(names);
            }
        }
    }

    // --------------------------------------------------------------------------------------------

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void capture() {
        sbOut.clear();
        sbErr.clear();
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void restore() throws IOException {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
