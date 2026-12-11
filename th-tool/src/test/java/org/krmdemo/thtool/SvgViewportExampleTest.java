package org.krmdemo.thtool;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool example svg-viewport SVG...}: any SVG pictures, from files, directories and http(s) URLs, in one
 * self-contained page with resizable boxes, the rules that match and panes with splitters.
 */
class SvgViewportExampleTest {

    static final String TIERS = """
        <svg xmlns="http://www.w3.org/2000/svg" id="t" viewBox="0 0 200 100">
          <style>
            #t .s { display: none; }
            @media (min-width: 120px) { #t .s { display: inline; } }
            @container box (width < 240px) { #t .s { fill: red; } }
          </style>
          <text x="10" y="50" class="s">A &amp; B &lt; C</text>
        </svg>
        """;
    static final String DOT = "﻿<?xml version=\"1.0\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"40\" height=\"20\">"
        + "<circle cx=\"10\" cy=\"10\" r=\"8\"/></svg>\n";

    @TempDir
    Path tmp;

    HttpServer server;

    @Test
    @DisplayName("th-tool example svg-viewport a.svg DIR URL --output out/  -->  out/index.html with every picture as it is")
    void filesDirectoriesAndUrls() throws IOException {
        Path a = write(tmp.resolve("a.svg"), TIERS);
        write(tmp.resolve("dir/z.svg"), DOT);
        write(tmp.resolve("dir/b.SVG"), DOT.replace("40", "60"));
        write(tmp.resolve("dir/notes.txt"), "not a picture");
        String url = serve("/pics/remote.svg", 200, DOT.replace("circle", "rect"));
        Path out = tmp.resolve("out");

        assertThat(run("example", "svg-viewport", a.toString(), tmp.resolve("dir").toString(), url,
            "--output", out + "/")).isZero();
        String page = Files.readString(out.resolve("index.html"));

        assertThat(page).startsWith("<!DOCTYPE html>")
            .contains("<title>SVG viewport: a.svg, b.SVG, z.svg, remote.svg</title>")
            .contains("<h2>1. a.svg</h2>", "<h2>2. b.SVG</h2>", "<h2>3. z.svg</h2>", "<h2>4. remote.svg</h2>")
            .contains("<section class=\"demo\" id=\"svg-4\">", "<a href=\"" + url + "\">" + url + "</a>")
            .contains("id=\"ws3\"", "id=\"ws4\"", "new DOMParser()")
            // full screen: the page, every box, every workspace and every pane, by the Fullscreen API (also from file://)
            .contains("el.requestFullscreen || el.webkitRequestFullscreen", ".frame:fullscreen .box", ".fs-cover")
            .doesNotContainPattern("<[a-z]+\\s[^>]*\\bth:[a-z]+=").doesNotContain("<th:block");
        List<String> sources = sources(page);
        assertThat(sources).as("every picture in the page, as it is (a byte order mark dropped)")
            .containsExactly(TIERS, DOT.substring(1).replace("40", "60"), DOT.substring(1), DOT.substring(1).replace("circle", "rect"));
    }

    @Test
    @DisplayName("--format text lists the pictures: where from, the size, the viewBox and the rules")
    void asText() throws IOException {
        Path a = write(tmp.resolve("a.svg"), TIERS);
        Path dot = write(tmp.resolve("dot.svg"), DOT);
        assertThat(run("example", "svg-viewport", a.toString(), dot.toString(), "--format", "text")).isZero();
        assertThat(out()).startsWith("SVG viewport: a.svg, dot.svg\n2 pictures")
            .contains("\na.svg\n", "  viewBox         0 0 200 100", "  rules           1 @media, 1 @container",
                "  width x height  (none: as large as the box)", "\ndot.svg\n", "  width x height  40 x 20",
                "  viewBox         (none: nothing is scaled)");
    }

    @Test
    @DisplayName("an existing directory as --output gets index.html; a file name is used as it is")
    void outputFileOrDirectory() throws IOException {
        Path a = write(tmp.resolve("a.svg"), TIERS);
        Files.createDirectories(tmp.resolve("site"));
        assertThat(run("example", "svg-viewport", a.toString(), "-o", tmp.resolve("site").toString())).isZero();
        assertThat(tmp.resolve("site/index.html")).exists();
        assertThat(run("example", "svg-viewport", a.toString(), "-o", tmp.resolve("p/a.html").toString(), "--title", "Mine")).isZero();
        assertThat(Files.readString(tmp.resolve("p/a.html"))).contains("<title>Mine</title>", "<h1>Mine</h1>");
    }

    @Test
    @DisplayName("wrong arguments: exit code 2 for the command line, 1 for what cannot be read")
    void errors() throws IOException {
        assertThat(run("example", "svg-viewport")).as("no SVG").isEqualTo(2);
        assertThat(run("example", "svg-viewport", tmp.resolve("missing.svg").toString())).as("no such file").isEqualTo(2);
        Files.createDirectories(tmp.resolve("empty"));
        assertThat(run("example", "svg-viewport", tmp.resolve("empty").toString())).as("no *.svg in it").isEqualTo(2);
        Path a = write(tmp.resolve("a.svg"), TIERS);
        assertThat(run("example", "svg-viewport", "--input", a.toString(), a.toString())).as("--input").isEqualTo(2);
        assertThat(run("example", "build-info", a.toString())).as("an SVG for another example").isEqualTo(2);
        Path html = write(tmp.resolve("page.svg"), "<html><body>hello</body></html>");
        assertThat(run("example", "svg-viewport", html.toString())).as("not an SVG").isEqualTo(1);
        String missing = serve("/gone.svg", 404, "not found");
        assertThat(run("example", "svg-viewport", missing)).as("HTTP 404").isEqualTo(1);
    }

    @Test
    void namesOfUrls() {
        assertThat(SvgSource.nameOfUrl("https://example.org/a/logo.svg?v=2")).isEqualTo("logo.svg");
        assertThat(SvgSource.nameOfUrl("https://example.org/")).isEqualTo("picture.svg");
        assertThat(SvgSource.nameOfUrl("https://example.org")).isEqualTo("picture.svg");
        assertThat(SvgSource.isUrl("HTTPS://x")).isTrue();
        assertThat(SvgSource.isUrl("x.svg")).isFalse();
    }

    // ------------------------------------------------------------------------------------------------

    /** the text of every {@code <textarea class="src">}, unescaped as a browser does */
    static List<String> sources(String page) {
        Matcher m = Pattern.compile("<textarea class=\"src\" hidden>(.*?)</textarea>", Pattern.DOTALL).matcher(page);
        return m.results().map(r -> r.group(1).replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
            .replace("&#39;", "'").replace("&amp;", "&")).toList();
    }

    private String serve(String path, int status, String body) throws IOException {
        if (server == null) {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.start();
        }
        server.createContext(path, exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "image/svg+xml");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private int run(String... args) {
        sbOut.clear();
        return ThymeleafTool.executeMain(args);
    }

    private String out() {
        return sbOut.toString();
    }

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;

    @BeforeEach
    void captureOutput() {
        System.setOut(sbOut);
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(stdOut);
        if (server != null) {
            server.stop(0);
        }
    }
}
