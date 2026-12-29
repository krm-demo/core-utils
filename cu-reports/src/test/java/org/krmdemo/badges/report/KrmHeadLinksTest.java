package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The links of the krm-demo.org header (site/kit/v1/head.css) keep the colour of the header on any host page (#270):
 * JavaDoc's stylesheet colours {@code a:link} and {@code a:visited} dark blue, and the version links of the header were
 * dark blue on its dark blue band ({@code nav a:link} of JavaDoc is stronger than {@code .krm-head a}). JavaDoc's rules
 * must not change the colour of the wordmark, the version links, the aside or the row of pages.
 */
class KrmHeadLinksTest {

    /** the rules of the host page, as JavaDoc's stylesheet (JDK 25) has them; it is loaded before the kit there */
    private static final String HOST_CSS = """
        a:link, a:visited { color: rgb(74, 103, 130); }
        nav a:link, nav a:visited { color: rgb(71, 104, 138); }
        a[href]:hover, a[href]:active { color: rgb(187, 122, 42); }
        """;

    private static final String HEADER = """
        <header class="krm-head"><div class="krm-head-row"><span class="krm-brand">
        <a class="krm-br" href="https://krm-demo.org/">[(</a><a class="krm-name" href="https://example.org/">core-utils</a>
        <span class="krm-sep">/</span><a class="krm-page krm-up" href="https://example.org/main/">main</a>
        <span class="krm-sep">/</span><a class="krm-page" href="index.html">core-utils JavaDoc</a>
        <a class="krm-br" href="https://krm-demo.org/">)]</a></span>
        <nav class="krm-versions"><a href="https://example.org/latest/">public</a><a href="https://example.org/latest-internal/">internal</a>
        <a href="https://example.org/main/" aria-current="page">main</a><a href="https://example.org/releases/">all releases</a></nav>
        <a class="krm-aside" href="https://example.org/tree/main">21.64-SNAPSHOT</a></div>
        <nav class="krm-head-row krm-pages"><a href="g.html">Gallery</a><a href="d.html">Demo tests</a><a href="t.html">Tests</a>
        <a href="c.html">Coverage</a><span aria-current="page">JavaDoc</span><a href="r.html">Releases</a></nav></header>
        """;

    /** every link of the header whose colour is the host's, not the header's: empty when all is well */
    private static final String MEASURE = """
        (() => {
          const host = ['rgb(74, 103, 130)', 'rgb(71, 104, 138)', 'rgb(187, 122, 42)'];
          const links = [...document.querySelectorAll('.krm-head a')];
          const wrong = links.filter(a => host.includes(getComputedStyle(a).color))
            .map(a => a.textContent.trim() + ' ' + getComputedStyle(a).color);
          return links.length + ' links; ' + wrong.join(', ');
        })()""";

    @TempDir
    Path dir;

    @Test
    void theLinksOfTheHeaderKeepItsColourOnAHostPage() throws Exception {
        Optional<Path> chromePath = Chrome.find();
        Assumptions.assumeTrue(chromePath.isPresent(), "no Chrome on this machine (or CU_CHROME): the check is skipped");
        Path kit = Path.of("..", "site", "kit", "v1", "head.css").toAbsolutePath().normalize();
        Assumptions.assumeTrue(Files.isRegularFile(kit), "no site/kit/v1/head.css next to this module");
        Files.writeString(dir.resolve("host.css"), HOST_CSS);
        Path page = dir.resolve("index.html");
        Files.writeString(page, "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>host</title>"
            + "<link rel=\"stylesheet\" href=\"host.css\"><link rel=\"stylesheet\" href=\"" + kit.toUri() + "\"></head><body>"
            + HEADER + "<main><p><a href=\"x.html\">a link of the page</a></p></main></body></html>");
        try (Chrome chrome = Chrome.start(chromePath.get())) {
            chrome.size(1920, 900);
            chrome.open(page.toUri().toString());
            chrome.settle();
            assertThat(chrome.eval(MEASURE)).as("links of the header in the host's colour").isEqualTo("15 links; ");
            assertThat(chrome.eval("getComputedStyle(document.querySelector('main a')).color"))
                .as("the page's own links keep the host's colour").isEqualTo("rgb(74, 103, 130)");
        }
    }
}
