package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * Renders {@code examples/th-tool/plot-steps} (a plot in five steps on one page: a command line, a template,
 * responsive, the coordinate cross, both at once) into {@code build/examples/plot-steps} and checks that the code the pages show is the code that
 * made their pictures, and that the committed pages are what the templates give today.
 */
class PlotStepsExampleTest {

    static final Path STEPS = Path.of("examples/th-tool/plot-steps");
    static final Path RENDERED = Path.of("build/examples/plot-steps");
    static final Map<String, String> OLD_PAGES = Map.of("1-command-line.html", "command-line", "2-template.html", "template",
        "3-responsive.html", "responsive", "4-crosshair.html", "crosshair");
    static final List<String> FILES = List.of("parabola.svg", "parabola-responsive.svg", "parabola-crosshair.svg",
        "parabola.json");

    @Test
    void stepsRenderAndShowTheirOwnCode() throws Exception {
        int exitCode = ThymeleafTool.executeMain("--vars-dir", STEPS.resolve("vars").toString(),
            "process-dir", "--input-dir", STEPS.resolve("src").toString(), "--output-dir", RENDERED.toString(), "--clean-output");
        assertThat(exitCode).as("stderr: %s", sbErr).isZero();

        String page = Files.readString(RENDERED.resolve("index.html"));
        assertThat(page)
            .doesNotContainPattern("<[a-z]+\\s[^>]*\\bth:[a-z]+=").doesNotContain("<th:block")
            .contains("<meta name=\"description\" content=\"").contains("nav.steps a.here");
        // one section per step, each in the navigation; the pages of the earlier version lead to their section
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) jsonObjFromFile(STEPS.resolve("vars/var-steps.json").toFile()).get("steps");
        assertThat(steps).hasSize(5);
        for (Map<String, Object> step : steps) {
            assertThat(page).contains("<section id=\"" + step.get("id") + "\">").contains("href=\"#" + step.get("id") + "\"");
        }
        for (Map.Entry<String, String> old : OLD_PAGES.entrySet()) {
            assertThat(steps).anyMatch(step -> old.getKey().equals(step.get("old")) && old.getValue().equals(step.get("id")));
            assertThat(Files.readString(RENDERED.resolve(old.getKey()))).contains("url=index.html#" + old.getValue() + "\"");
        }
        for (String name : FILES) {
            assertThat(RENDERED.resolve(name)).exists();
        }
        for (String svg : List.of("parabola.svg", "parabola-responsive.svg", "parabola-crosshair.svg")) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(RENDERED.resolve(svg).toFile());
        }
        assertThat(Files.readString(RENDERED.resolve("parabola.svg"))).doesNotContain("max-width").doesNotContain("cu-xh");
        assertThat(Files.readString(RENDERED.resolve("parabola-responsive.svg"))).contains("max-width:119px").doesNotContain("cu-xh");
        assertThat(Files.readString(RENDERED.resolve("parabola-crosshair.svg"))).contains("max-width:119px").contains("cu-xh");
        // inline: two plain plots (step 2) and two with the cross (step 4); step 5 shows the file in an <object>
        assertThat(count(page, "<svg id=\"cu-")).isEqualTo(4);
        assertThat(count(page, "<g class=\"cu-xh\"")).isEqualTo(2);
        assertThat(page).contains("<object data=\"parabola-crosshair.svg\" type=\"image/svg+xml\"");
        assertThat(Files.readString(RENDERED.resolve("parabola-crosshair.svg"))).contains(" .cu-xh{display:none}}");
        assertThat(page).contains("data-parts=\"axes edges curves crossings\"").contains("data-parts=\"edges crossings\"");

        // the code on the pages is the code of the templates
        @SuppressWarnings("unchecked")
        Map<String, String> code = (Map<String, String>) jsonObjFromFile(STEPS.resolve("vars/var-steps.json").toFile()).get("code");
        assertThat(src("parabola.svg").strip()).isEqualTo(code.get("svgTemplate"));
        assertThat(src("index.html")).contains(code.get("htmlTemplate").replaceFirst("^<figure ", "").replace("></figure>", ""));
        assertThat(src("parabola-responsive.svg")).contains(code.get("responsive").replace(".svg()", ""));
        assertThat(src("index.html")).contains(code.get("crosshair").replace(".svg()", ""));
        assertThat(code.get("cli")).contains(code.get("svgTemplate").replace("[(${", "").replace("})]", ""));

        // the command line of step 1 writes exactly the parabola.svg of the page
        String expr = code.get("cli").replaceFirst("^th-tool eval \"(.*)\" > parabola\\.svg$", "$1");
        sbOut.clear();
        assertThat(ThymeleafTool.executeMain("eval", expr)).as("stderr: %s", sbErr).isZero();
        assertThat(sbOut.toString().strip()).isEqualTo(Files.readString(RENDERED.resolve("parabola.svg")).strip());

        ProcessDirGolden.Demo demo = ProcessDirGolden.DEMOS.stream().filter(d -> d.name().equals("plot-steps")).findFirst().orElseThrow();
        ProcessDirGolden.assertSameFiles(demo.expected(), RENDERED, demo.command());
    }

    static String src(String name) throws Exception {
        return Files.readString(STEPS.resolve("src").resolve(name));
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
