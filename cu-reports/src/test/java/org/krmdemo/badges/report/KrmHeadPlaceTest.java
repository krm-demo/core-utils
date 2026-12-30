package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.badges.report.ReportsTest.CALC_JAVA;
import static org.krmdemo.badges.report.ReportsTest.JACOCO_XML;
import static org.krmdemo.badges.report.ReportsTest.OPEN_XML;

/**
 * The header of krm-demo.org (site/kit/v1/head.css) stands at the same place on every kind of page (#287): the left
 * edge of the wordmark and of the first link of the row of pages, and the height of the header, are the same on the
 * test report, the coverage report, JavaDoc and a page with a narrow centred column, with and without a current page
 * and with a one-line aside or the two-line stamp, at 360, 412, 900, 1280, 1920 and 2560 pixels. Without Chrome it is
 * skipped and says so.
 */
class KrmHeadPlaceTest {

    private static final List<Integer> WIDTHS = List.of(360, 412, 900, 1280, 1920, 2560);

    /** the header of the reports: versions, a one-line aside, the current page in the row */
    private static final String REPORT_HEADER = """
        <header class="krm-head"><div class="krm-head-row"><span class="krm-brand">
        <a class="krm-br" href="https://krm-demo.org/">[(</a><a class="krm-name" href="https://example.org/">core-utils</a>
        <span class="krm-sep">/</span><a class="krm-page krm-up" href="../index.html">main</a>
        <span class="krm-sep">/</span><a class="krm-page" href="index.html">th-tool tests</a>
        <a class="krm-br" href="https://krm-demo.org/">)]</a></span>
        <nav class="krm-versions"><a href="https://example.org/latest/">public</a><a href="https://example.org/latest-internal/">internal</a>
        <a href="https://example.org/main/" aria-current="page">main</a><a href="https://example.org/releases/">all releases</a></nav>
        <a class="krm-aside" href="https://example.org/tree/main">21.100-SNAPSHOT</a></div>
        <nav class="krm-head-row krm-pages"><a href="g.html">Gallery</a><a href="d.html">Demo tests</a><span aria-current="page">Tests</span>
        <a href="c.html">Coverage</a><a href="j.html">JavaDoc</a><a href="r.html">Releases</a></nav></header>
        """;

    /** the header of the landing page: the two-line stamp, no current page in the row */
    private static final String LANDING_HEADER = """
        <header class="krm-head"><div class="krm-head-row"><span class="krm-brand">
        <a class="krm-br" href="https://krm-demo.org/">[(</a><a class="krm-name" href="https://example.org/">core-utils</a>
        <span class="krm-sep">/</span><a class="krm-page" href="index.html">main</a>
        <a class="krm-br" href="https://krm-demo.org/">)]</a></span>
        <span class="krm-aside krm-stamp" title="generated"><a href="https://example.org/runs/1">2026-12-30 Wed</a>
        <span>04:20 UTC<span class="krm-opt"> · abcdef12</span></span></span></div>
        <nav class="krm-head-row krm-pages"><a href="g.html">Gallery</a><a href="d.html">Demo tests</a><a href="t.html">Tests</a>
        <a href="c.html">Coverage</a><a href="j.html">JavaDoc</a><a href="r.html">Releases</a></nav></header>
        """;

    /** a page with a narrow centred column of its own (the gallery, the landing page, the release catalog) */
    private static final String COLUMN_PAGE = """
        <!DOCTYPE html><html><head><meta charset="utf-8"><title>column</title><style>
        body { margin: 0; font: 16px/1.55 system-ui, sans-serif; } main { margin: 0 auto; max-width: 1040px; padding: 0 24px; }
        </style></head><body><main><h1>A page with a column</h1><p>Text.</p></main></body></html>
        """;

    private static final String MEASURE = """
        (() => {
          const h = document.querySelector('.krm-head');
          const x = e => Math.round(e.getBoundingClientRect().left);
          return [x(h.querySelector('.krm-br')), x(h.querySelector('.krm-pages > *')),
                  Math.round(h.getBoundingClientRect().height)].join(' ');
        })()""";

    @TempDir
    Path dir;

    @Test
    void theHeaderStandsAtTheSamePlaceOnEveryPage() throws Exception {
        Optional<Path> chromePath = Chrome.find();
        Assumptions.assumeTrue(chromePath.isPresent(), "no Chrome on this machine (or CU_CHROME): the check is skipped");
        Path kit = Path.of("..", "site", "kit", "v1", "head.css").toAbsolutePath().normalize();
        Path javadocCss = Path.of("..", "core-utils-javadoc", "src", "main", "resources", "org", "krmdemo", "javadoc",
            "cu-javadoc.css").toAbsolutePath().normalize();
        Assumptions.assumeTrue(Files.isRegularFile(kit), "no site/kit/v1/head.css next to this module");

        Map<String, Path> pages = new LinkedHashMap<>();
        Path openXml = Files.writeString(dir.resolve("open-test-report.xml"), OPEN_XML);
        Path tests = dir.resolve("tests/index.html");
        Reports.main("tests", tests.toString(), "calc tests", "test=" + openXml);
        Path jacoco = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        Path src = Files.createDirectories(dir.resolve("src/org/sample"));
        Files.writeString(src.resolve("Calc.java"), CALC_JAVA);
        Path coverage = dir.resolve("coverage/index.html");
        Reports.main("coverage", coverage.toString(), "calc coverage", jacoco.toString(), dir.resolve("src").toString());
        pages.put("tests", withHeader(tests, kit, REPORT_HEADER));
        pages.put("coverage", withHeader(coverage, kit, REPORT_HEADER));
        Path javadoc = Files.writeString(dir.resolve("javadoc.html"), "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
            + "<title>javadoc</title><style>body { margin: 0; }</style>" + (   // as in JavaDoc's stylesheet
            Files.isRegularFile(javadocCss) ? "<link rel=\"stylesheet\" href=\""
            + javadocCss.toUri() + "\">" : "") + "</head><body class=\"package-index-page\"><main>JavaDoc</main></body></html>");
        pages.put("javadoc", withHeader(javadoc, kit, REPORT_HEADER));
        pages.put("column, stamp", withHeader(Files.writeString(dir.resolve("column.html"), COLUMN_PAGE), kit, LANDING_HEADER));

        try (Chrome chrome = Chrome.start(chromePath.get())) {
            for (int width : WIDTHS) {
                Map<String, String> places = new LinkedHashMap<>();
                for (Map.Entry<String, Path> page : pages.entrySet()) {
                    chrome.size(width, 900);
                    chrome.open(page.getValue().toUri().toString());
                    chrome.settle();
                    places.put(page.getKey(), chrome.eval(MEASURE));
                }
                // the logo left, the first link left, the height: one value for all pages
                assertThat(places.values().stream().distinct()).as("at %d px: %s", width, places).hasSize(1);
                int left = Integer.parseInt(places.values().iterator().next().split(" ")[0]);
                assertThat(left).as("at %d px the logo is at the left edge", width).isBetween(14, 22);
            }
        }
    }

    /** the page with the header right after its body and the kit linked, as AddKrmHead and javadoc -top give it */
    private static Path withHeader(Path page, Path kit, String header) throws IOException {
        String html = Files.readString(page, StandardCharsets.UTF_8)
            .replaceFirst("</head>", Matcher.quoteReplacement("<link rel=\"stylesheet\" href=\"" + kit.toUri() + "\"></head>"))
            .replaceFirst("(<body[^>]*>)", "$1" + Matcher.quoteReplacement(header));
        return Files.writeString(page, html, StandardCharsets.UTF_8);
    }
}
