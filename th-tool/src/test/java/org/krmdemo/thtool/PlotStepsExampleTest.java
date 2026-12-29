package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.krmdemo.core.dump.StringBuilderOut;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.core.json.CuJson.jsonObjFromFile;

/**
 * The plot in five steps, a section of the gallery ({@code examples/th-tool/gallery}: {@code src/steps},
 * {@code vars/var-steps.json}): renders the gallery into {@code build/examples/gallery-steps} and checks that the code
 * the section shows is the code that made its pictures, and that the old addresses of the steps lead to their place.
 * {@link GalleryExampleTest} checks that the committed gallery is what the templates give today.
 * Its demo page: {@code gallery/index.html#five-steps}, linked from the test report.
 */
class PlotStepsExampleTest {

    static final Path GALLERY = Path.of("examples/th-tool/gallery");
    static final Path RENDERED = Path.of("build/examples/gallery-steps");
    static final Path REDIRECTS = Path.of("site/redirects/plot-steps");
    static final Map<String, String> OLD_PAGES = Map.of("index.html", "five-steps", "1-command-line.html", "command-line",
        "2-template.html", "template", "3-responsive.html", "responsive", "4-crosshair.html", "crosshair");
    static final List<String> FILES = List.of("steps/parabola.svg", "steps/parabola-responsive.svg",
        "steps/parabola-crosshair.svg", "steps/parabola.json");

    @Test
    void stepsRenderAndShowTheirOwnCode(TestReporter reporter) throws Exception {
        reporter.publishEntry("demo page", "gallery/index.html#five-steps");
        int exitCode = ThymeleafTool.executeMain("--vars-dir", GALLERY.resolve("vars").toString(),
            "process-dir", "--input-dir", GALLERY.resolve("src").toString(), "--output-dir", RENDERED.toString(), "--clean-output");
        assertThat(exitCode).as("stderr: %s", sbErr).isZero();

        String page = Files.readString(RENDERED.resolve("index.html"));
        assertThat(page)
            .doesNotContainPattern("<[a-z]+\\s[^>]*\\bth:[a-z]+=").doesNotContain("<th:block")
            .contains("<details class=\"sec\" id=\"five-steps\">");
        // one collapsible step per step of var-steps.json; the old pages lead to their step in the gallery
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) jsonObjFromFile(GALLERY.resolve("vars/var-steps.json").toFile()).get("steps");
        assertThat(steps).hasSize(5);
        for (Map<String, Object> step : steps) {
            assertThat(page).containsPattern("<details class=\"step\" id=\"" + step.get("id") + "\"( open)?>");
        }
        for (Map.Entry<String, String> old : OLD_PAGES.entrySet()) {
            assertThat(page).contains("id=\"" + old.getValue() + "\"");
            assertThat(Files.readString(REDIRECTS.resolve(old.getKey())))
                .contains("url=../gallery/index.html#" + old.getValue() + "\"");
        }
        for (String name : FILES) {
            assertThat(RENDERED.resolve(name)).exists();
        }
        for (String svg : FILES.subList(0, 3)) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(RENDERED.resolve(svg).toFile());
        }
        assertThat(Files.readString(RENDERED.resolve("steps/parabola.svg"))).doesNotContain("max-width").doesNotContain("cu-xh");
        assertThat(Files.readString(RENDERED.resolve("steps/parabola-responsive.svg"))).contains("max-width:119px").doesNotContain("cu-xh");
        String cross = Files.readString(RENDERED.resolve("steps/parabola-crosshair.svg"));
        assertThat(cross).contains("max-width:119px").contains("cu-xh").contains(" .cu-xh{display:none}}");
        // inline: two plots with the cross (step 4); step 5 shows the file in an <object>
        assertThat(count(page, "<g class=\"cu-xh\"")).isEqualTo(2);
        assertThat(page).contains("<object data=\"steps/parabola-crosshair.svg\" type=\"image/svg+xml\"");
        assertThat(page).contains("data-parts=\"axes edges curves crossings\"").contains("data-parts=\"edges crossings\"");

        // the code on the page is the code of the templates
        @SuppressWarnings("unchecked")
        Map<String, String> code = (Map<String, String>) jsonObjFromFile(GALLERY.resolve("vars/var-steps.json").toFile()).get("code");
        assertThat(src("steps/parabola.svg").strip()).isEqualTo(code.get("svgTemplate"));
        assertThat(src("index.html")).contains(code.get("htmlTemplate").replaceFirst("^<figure ", "").replace("></figure>", ""));
        assertThat(src("steps/parabola-responsive.svg")).contains(code.get("responsive").replace(".svg()", ""));
        assertThat(src("index.html")).contains(code.get("crosshair").replace(".svg()", ""));
        assertThat(code.get("cli")).contains(code.get("svgTemplate").replace("[(${", "").replace("})]", ""));

        // the command line of step 1 writes exactly the parabola.svg of the page
        String expr = code.get("cli").replaceFirst("^th-tool eval \"(.*)\" > parabola\\.svg$", "$1");
        sbOut.clear();
        assertThat(ThymeleafTool.executeMain("eval", expr)).as("stderr: %s", sbErr).isZero();
        assertThat(sbOut.toString().strip()).isEqualTo(Files.readString(RENDERED.resolve("steps/parabola.svg")).strip());
    }

    static String src(String name) throws Exception {
        return Files.readString(GALLERY.resolve("src").resolve(name));
    }

    static long count(String text, String what) {
        return Pattern.compile(Pattern.quote(what)).matcher(text).results().count();
    }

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
    void restore() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
