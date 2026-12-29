package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.io.TempDir;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders {@code examples/th-tool/viewport} (SVG and the viewport: the pictures in resizable boxes) and checks that
 * every SVG file is in the page, as it is, once, so the page is one self-contained file. That the committed pages are
 * exactly what the templates give today is {@code ProcessDirGoldenTest}'s job.
 * Its demo page: {@code viewport/index.html} (main/viewport/ on GitHub Pages), linked from the test report.
 */
class ViewportExampleTest {

    static final Path VIEWPORT = Path.of("examples/th-tool/viewport");
    static final List<String> PICTURES = List.of("tiers.svg", "orient.svg", "cq.svg", "scale.svg");
    /** one family, three variants: the panes choose one by container queries */
    static final List<String> FAMILY = List.of("flow-h.svg", "flow-v.svg", "flow-detail.svg");

    @TempDir
    Path tmp;

    @Test
    void everyPictureIsInThePageAsItIs(TestReporter reporter) throws Exception {
        reporter.publishEntry("demo page", "viewport/index.html");
        ProcessDirGolden.Demo demo = ProcessDirGolden.DEMOS.stream().filter(d -> d.name().equals("viewport")).findFirst().orElseThrow();
        ProcessDirGolden.render(demo, tmp, null);
        String page = Files.readString(tmp.resolve("index.html"));
        // no Thymeleaf attribute left (the page shows th:replace only as text, in a <code>)
        assertThat(page).doesNotContainPattern("<[a-z]+\\s[^>]*\\bth:[a-z]+=").doesNotContain("<th:block");
        assertThat(Pattern.compile("<template class=\"src\"><svg ").matcher(page).results().count()).isEqualTo(PICTURES.size());
        assertThat(Pattern.compile("<template class=\"fam\" data-variant=\"[hvd]\"><svg ").matcher(page).results().count()).isEqualTo(FAMILY.size());
        for (String name : java.util.stream.Stream.concat(PICTURES.stream(), FAMILY.stream()).toList()) {
            Path svg = VIEWPORT.resolve("src/svg").resolve(name);
            // well-formed XML, or the <img> of it shows nothing
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.toFile());
            String markup = Files.readString(svg).strip();
            assertThat(page).as("%s inside the page", name).contains(markup);
            assertThat(tmp.resolve("svg").resolve(name)).as("%s next to the page", name).hasSameTextualContentAs(svg);
            // every rule under the id of the root: inline, its styles must not reach the page or another picture
            String id = markup.replaceFirst("(?s).*?\\bid=\"([^\"]+)\".*", "$1");
            String style = markup.replaceFirst("(?s).*?<style>(.*?)</style>.*", "$1").replace("&lt;", "<");
            // the text before every "{" is a selector or an at-rule; every selector starts with the id
            java.util.regex.Matcher m = Pattern.compile("([^{};]+)\\{").matcher(style);
            int selectors = 0;
            while (m.find()) {
                String sel = m.group(1).strip();
                if (sel.startsWith("@")) continue;
                selectors++;
                assertThat(sel).as("%s: a rule outside #%s", name, id).startsWith("#" + id);
            }
            assertThat(selectors).as(name).isPositive();
        }
        assertThat(page).contains("@container vpbox (width &lt; 240px)").contains("container: vpbox / size")
            .contains("@container (aspect-ratio < 1) { .fit img.v { display: block; } }").contains("id=\"ws3\"").contains("id=\"ws4\"")
            .contains("el.requestFullscreen || el.webkitRequestFullscreen", ".frame:fullscreen .box", ".fs-cover");
    }
}
