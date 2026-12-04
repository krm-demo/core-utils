package org.krmdemo.javadoc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real {@code javadoc} tool (in this JVM) over a small sample package that uses every taglet,
 * and checks the HTML that the taglets put into the generated pages.
 * <p>
 * The sample, the test results and the images are written into a temporary "repository" by {@link #writeSample()}.
 */
class TagletsJavadocTest {

    private static final List<String> TAGLETS = List.of(
        SrcTaglet.class.getName(), TestedTaglet.class.getName(), ImgTaglet.class.getName(),
        LaTeXTaglet.class.getName(), LaTeXTaglet.Block.class.getName(), DotTaglet.class.getName());

    private static final List<String> PROPS = List.of(
        CuTaglet.PROP_REPO_URL, CuTaglet.PROP_REPO_REF, CuTaglet.PROP_REPO_ROOT,
        CuTaglet.PROP_TEST_RESULTS, CuTaglet.PROP_TEST_REPORT, CuTaglet.PROP_IMG_ROOT);

    @TempDir
    Path repo;

    @BeforeEach
    @AfterEach
    void clearSettings() {
        PROPS.forEach(System::clearProperty);
    }

    @Test
    void withRepositoryTestResultsAndReport() throws IOException {
        writeSample();
        String html = javadoc(Map.of(
            CuTaglet.PROP_REPO_URL, "https://github.com/owner/repo/",
            CuTaglet.PROP_REPO_REF, "v1",
            CuTaglet.PROP_REPO_ROOT, repo.toString(),
            CuTaglet.PROP_TEST_RESULTS, repo.resolve("results").toString(),
            CuTaglet.PROP_TEST_REPORT, "test-report/"), "Calculator.html");

        // {@cu.src}: a link to the line of the element on GitHub, or a label of one's own
        assertThat(html).contains("<a class=\"cu-src\" href=\"https://github.com/owner/repo/blob/v1/src/main/java/org/sample/Calculator.java#L");
        assertThat(html).contains("title=\"src/main/java/org/sample/Calculator.java on GitHub (v1)\">Calculator.java:");
        assertThat(html).contains(">the source</a>");

        // {@cu.tested}: the whole test class for a class, only the matching cases for a member
        assertThat(html).contains("cu-tested-failed").contains("❌ <a href=\"../../test-report/classes/org.sample.CalculatorTest.html\">CalculatorTest</a>: 2 of 5 failed");
        assertThat(html).contains("✅ <a href=\"../../test-report/classes/org.sample.CalculatorTest.html\">CalculatorTest (add)</a>: 1 passed, 1 skipped");
        assertThat(html).contains("CalculatorTest (Calculator)</a>: 1 passed");
        assertThat(html).contains("<a class=\"cu-src\" href=\"https://github.com/owner/repo/blob/v1/src/test/java/org/sample/CalculatorTest.java\">source</a>");
        assertThat(html).contains("OtherTest</a>: 1 passed");
        assertThat(html).contains("title=\"no results for org.other.ElsewhereTest\">⚪ not tested</span>");

        // {@cu.latex}, {@cu.latex.block}, {@cu.dot}
        // {@cu.latex}: drawn as SVG paths at build time (no KaTeX, no fonts), plain text for screen readers
        assertThat(html).contains("<span class=\"cu-latex\" style=\"vertical-align:-").contains("aria-label=\"x").contains("&lt; y\"");
        assertThat(html).contains("<span class=\"cu-latex cu-latex-block\" style=\"vertical-align:-").contains("<path");
        assertThat(html).doesNotContain("katex");
        assertThat(html).contains("<pre class=\"cu-dot\">digraph { a -&gt; b }</pre>");
        assertThat(html).contains("{@cu.dot: the graph is missing}");

        // {@cu.img}: SVG inline (without its XML declaration and DOCTYPE), other images as data URIs
        assertThat(html).contains("<figure class=\"cu-img\"><svg role=\"img\" aria-label=\"Cost $5\" width=\"1\"></svg><figcaption>Cost $5</figcaption></figure>");
        assertThat(html).contains("<figure class=\"cu-img\"><svg width=\"1\"></svg></figure>");
        assertThat(html).contains("<img src=\"data:image/png;base64," + Base64.getEncoder().encodeToString(PNG) + "\" alt=\"The dot\">");
        assertThat(html).contains("alt=\"images/dot.png\"");
        assertThat(html).contains("{@cu.img: unknown image type: images/pic.bmp}");
        assertThat(html).contains("{@cu.img: no such file: images/missing.png}");
        assertThat(html).contains("{@cu.img: the path of an image is missing}");

        String packageHtml = Files.readString(repo.resolve("out/org/sample/package-summary.html"));
        assertThat(packageHtml).as("a package has a file, but no line")
            .contains("title=\"src/main/java/org/sample/package-info.java on GitHub (v1)\">package-info.java</a>");
        assertThat(packageHtml).contains("{@cu.tested: name the test class, like {@cu.tested MyTest}}");
        assertThat(packageHtml).as("a qualified name from a package").contains("../../test-report/classes/org.sample.CalculatorTest.html");
        assertThat(packageHtml).as("a simple name from a package stays as it is").contains("no results for CalculatorTest");

        for (String type : List.of("Shape", "Color", "Point", "Marker")) {
            assertThat(Files.readString(repo.resolve("out/org/sample/" + type + ".html"))).as(type)
                .contains(type + "Test</a>: 1 passed");
        }
        assertThat(Files.readString(repo.resolve("out/Loose.html"))).as("the unnamed package: no package, docs root is here")
            .contains("<a href=\"test-report/classes/LooseTest.html\">LooseTest</a>: 1 passed")
            .contains("blob/v1/src/main/java/Loose.java#L");
    }

    @Test
    void withoutRepositoryUrlNorReport() throws IOException {
        writeSample();
        String html = javadoc(Map.of(
            CuTaglet.PROP_REPO_ROOT, repo.resolve("elsewhere").toString(),   // does not exist; the sources are not under it
            CuTaglet.PROP_IMG_ROOT, repo.toString(),
            CuTaglet.PROP_TEST_RESULTS, repo.resolve("results").toString()), "Calculator.html");
        assertThat(html).contains("<code class=\"cu-src\">Calculator.java:");
        assertThat(html).contains("✅ CalculatorTest (add): 1 passed, 1 skipped").doesNotContain("class=\"cu-src\" href");
        assertThat(html).contains("<figure class=\"cu-img\"><svg width=\"1\"></svg></figure>");
    }

    @Test
    void withoutTestResults() throws IOException {
        writeSample();
        String html = javadoc(Map.of(CuTaglet.PROP_REPO_ROOT, repo.toString()), "Calculator.html");
        assertThat(html).contains("{@cu.tested: system property &#39;cu.test.results&#39; is not set}");
    }

    @Test
    void unreadableImage() throws IOException {
        writeSample();
        Path locked = repo.resolve("images/dot.png");
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
        try {
            org.junit.jupiter.api.Assumptions.assumeFalse(Files.isReadable(locked), "running as root");
            String html = javadoc(Map.of(CuTaglet.PROP_REPO_ROOT, repo.toString()), "Calculator.html");
            assertThat(html).contains("{@cu.img: could not read ");
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rw-------"));
        }
    }

    // ------------------------------------------------------------------------------------------------------

    private String javadoc(Map<String, String> settings, String page) throws IOException {
        settings.forEach(System::setProperty);
        List<String> args = new ArrayList<>(List.of(
            "-d", repo.resolve("out").toString(),
            "-sourcepath", repo.resolve("src/main/java").toString(),
            "-tagletpath", System.getProperty("java.class.path"),
            "-package", "-quiet", "-Xdoclint:none", "-encoding", "UTF-8"));
        TAGLETS.forEach(taglet -> args.addAll(List.of("-taglet", taglet)));
        args.add("org.sample");
        args.add(repo.resolve("src/main/java/Loose.java").toString());   // a class of the unnamed package
        StringWriter log = new StringWriter();
        int exit = ToolProvider.findFirst("javadoc").orElseThrow()
            .run(new PrintWriter(log), new PrintWriter(log), args.toArray(String[]::new));
        assertThat(exit).as("javadoc:%n%s", log).isZero();
        return Files.readString(repo.resolve("out/org/sample/" + page));
    }

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    private void writeSample() throws IOException {
        write("src/main/java/org/sample/package-info.java", """
            /**
             * A sample package: {@cu.src} {@cu.tested} {@cu.tested org.sample.CalculatorTest} {@cu.tested CalculatorTest}
             */
            package org.sample;
            """);
        write("src/main/java/org/sample/Calculator.java", """
            package org.sample;

            /**
             * A calculator: {@cu.src} {@cu.src the source}
             * <p>{@cu.tested} {@cu.tested OtherTest} {@cu.tested org.other.ElsewhereTest}
             * <p>{@cu.latex x^2 < y} {@cu.latex.block \\sum_i a_i} {@cu.dot digraph { a -> b }} {@cu.dot}
             * <p>{@cu.img images/pic.svg Cost $5} {@cu.img images/pic.svg} {@cu.img images/dot.png The dot}
             *    {@cu.img images/dot.png} {@cu.img images/pic.bmp} {@cu.img images/missing.png} {@cu.img}
             */
            public class Calculator {

                /** A new one: {@cu.tested} */
                public Calculator() {
                }

                /**
                 * Adds: {@cu.tested}
                 * @param a one
                 * @param b another
                 * @return the sum
                 */
                public int add(int a, int b) {
                    return a + b;
                }

                /**
                 * Multiplies (no test of its own, so the whole test class): {@cu.tested}
                 * @param a one
                 * @param b another
                 * @return the product
                 */
                public int multiply(int a, int b) {
                    return a * b;
                }
            }
            """);
        write("src/main/java/org/sample/Shape.java", "package org.sample;\n/** {@cu.tested} */\npublic interface Shape {}\n");
        write("src/main/java/org/sample/Color.java", "package org.sample;\n/** {@cu.tested} */\npublic enum Color { RED }\n");
        write("src/main/java/org/sample/Point.java", "package org.sample;\n/** {@cu.tested} @param x the x */\npublic record Point(int x) {}\n");
        write("src/main/java/org/sample/Marker.java", "package org.sample;\n/** {@cu.tested} */\npublic @interface Marker {}\n");
        write("src/main/java/Loose.java", "/** In the unnamed package: {@cu.tested LooseTest} {@cu.src} */\npublic class Loose {}\n");

        write("results/TEST-org.sample.CalculatorTest.xml", """
            <testsuite name="org.sample.CalculatorTest">
              <testcase classname="org.sample.CalculatorTest" name="newCalculator()"/>
              <testcase classname="org.sample.CalculatorTest" name="testAdd()"/>
              <testcase classname="org.sample.CalculatorTest" name="testAddTwice()"><skipped/></testcase>
              <testcase classname="org.sample.CalculatorTest" name="testSubtract()"><failure message="x"/></testcase>
              <testcase classname="org.sample.CalculatorTest" name="testOther()"><error message="y"/></testcase>
            </testsuite>
            """);
        write("results/nested/TEST-org.sample.OtherTest.xml", """
            <testsuite><testcase classname="org.sample.OtherTest" name="works()"/></testsuite>
            """);
        for (String type : List.of("Shape", "Color", "Point", "Marker")) {
            write("results/TEST-org.sample." + type + "Test.xml",
                "<testsuite><testcase classname=\"org.sample." + type + "Test\" name=\"works()\"/></testsuite>");
        }
        write("results/TEST-LooseTest.xml", "<testsuite><testcase classname=\"LooseTest\" name=\"works()\"/></testsuite>");
        write("results/broken.xml", "<testsuite><testcase");
        write("results/notes.txt", "not a report");

        write("images/pic.svg", """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" "http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd">
            <svg width="1"></svg>
            """);
        Files.write(repo.resolve("images/dot.png"), PNG);
        write("images/pic.bmp", "BM");
    }

    private void write(String relative, String content) throws IOException {
        Path file = repo.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
