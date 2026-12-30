package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.krmdemo.core.dump.StringBuilderOut;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders {@code examples/th-tool/gallery} (plots, Euler's identity in Markdown, HTML and SVG from one JSON file)
 * and checks the result; when the rendered pages are committed in {@code examples/th-tool/gallery/rendered}, they must
 * be exactly what the templates give today, so the example never goes stale.
 * Its demo page: {@code gallery/index.html} (main/gallery/ on GitHub Pages), linked from the test report.
 */
class GalleryExampleTest {

    static final Path GALLERY = Path.of("examples/th-tool/gallery");
    static final Path RENDERED = Path.of("build/examples/gallery");

    @Test
    void galleryRendersAndStaysInSync(TestReporter reporter) throws Exception {
        reporter.publishEntry("demo page", "gallery/index.html");
        int exitCode = ThymeleafTool.executeMain(
            "--vars-dir", GALLERY.resolve("vars").toString(),
            "process-dir", "--input-dir", GALLERY.resolve("src").toString(), "--output-dir", RENDERED.toString());
        assertThat(exitCode).as("stderr: %s", sbErr).isZero();

        List<String> names = List.of("README.md", "index.html", "euler.svg", "euler.ru.svg", "euler-formula.svg", "parabola.svg", "parabola.yaml.svg",
            "dampedSinc.svg", "logNormal.svg", "sigmoids.svg", "gauss.svg", "gauss-bells.svg", "gauss-bells-spin.svg",
            "radicals.svg", "radicals.txt", "radicals-test-card.txt", "radicals-test-card.ansi.txt",
            "globe/responsive.svg", "globe/atlas.svg", "globe/paper.svg", "globe/ink.svg",
            "tunnels/april.svg", "tunnels/march.svg", "tunnels/june.svg", "tunnels/september.svg", "tunnels/december.svg",
            "tunnels/cube.svg", "tunnels/tetrahedron.svg", "tunnels/octahedron.svg",
            "chain/rope.svg", "chain/chain.svg", "chain/links.svg", "chain/footbridge.svg", "chain/cable-car.svg",
            "chain/figure.svg", "chain/suspension.svg", "chain/fan.svg", "chain/harp.svg",
            "steps/parabola.svg", "steps/parabola-responsive.svg", "steps/parabola-crosshair.svg", "steps/parabola.json");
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
        assertThat(readme).contains("![3D: The bell over a square and over a disc of the same area](gauss-bells.svg)")
            .contains("(gauss-bells-spin.svg)");
        String bells = Files.readString(RENDERED.resolve("gauss-bells.svg"));       // 3D, shaded by classes
        assertThat(bells).contains("<path class=\"cu-s0\"").contains("<path class=\"cu-ln\"")
            .contains("@media (prefers-color-scheme: dark)").hasSizeLessThan(250 * 1024);
        String spin = Files.readString(RENDERED.resolve("gauss-bells-spin.svg"));   // 24 frames, by CSS only
        assertThat(spin).contains("<g class=\"cu-f cu-f23\">").doesNotContain("<g class=\"cu-f cu-f24\">")
            .contains("prefers-reduced-motion").doesNotContain("<script").doesNotContain("<animate");
        // one page, a collapsible section per kind of picture
        assertThat(Files.readString(RENDERED.resolve("index.html")))
            .contains("<details class=\"sec\" id=\"plots\" open>").contains("<details class=\"sec\" id=\"formulas\">")
            .contains("<details class=\"sec\" id=\"globe\">")
            .contains("<details class=\"sec\" id=\"five-steps\">").contains("<details class=\"sec\" id=\"viewport\">")
            .contains("<details class=\"sec\" id=\"recordings\">");
        assertThat(Files.readString(RENDERED.resolve("index.html"))).doesNotContain("katex").contains("<svg")
            .doesNotContain("@font-face");
        assertThat(Files.readString(RENDERED.resolve("parabola.svg"))).contains("(1, −4)");
        // radicals in the terminal: the bar of a root in every text form, the time and the speed of one fall
        assertThat(readme).contains("## Radicals in the terminal").contains("     ____\nt = √2h/g\n")
            .contains("t = 2.02 s, v = 19.81 m/s").contains("(radicals.svg)");
        assertThat(Files.readString(RENDERED.resolve("radicals.txt"))).contains("  t = √2̅h̅/̅g̅\n")
            .contains("  φ = (1 + √5̅)/2\n");
        assertThat(Files.readString(RENDERED.resolve("radicals-test-card.txt")))
            .contains("Cyrillic\n  √а̅б̅в̅г̅д̅Ж̅Я̅\n   _______\n  √абвгдЖЯ\n");
        assertThat(Files.readString(RENDERED.resolve("radicals-test-card.ansi.txt")))
            .contains("the mix               √\u001B[53mb² − 4ac\u001B[55m\n");
        assertThat(Files.readString(RENDERED.resolve("radicals.svg"))).contains("aria-label=\"$ th-tool eval")
            .containsPattern("<rect x=\"[0-9.]+\" y=\"[0-9.]+\" width=\"[0-9.]+\" height=\"[0-9.]+\"");

        // the committed pages are exactly what the templates give today (ProcessDirGoldenTest renders them in parallel too)
        ProcessDirGolden.Demo gallery = ProcessDirGolden.DEMOS.getFirst();
        ProcessDirGolden.assertSameFiles(gallery.expected(), RENDERED, gallery.command());
        assertThat(ProcessDirGolden.files(RENDERED).keySet()).containsExactlyInAnyOrderElementsOf(names);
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
