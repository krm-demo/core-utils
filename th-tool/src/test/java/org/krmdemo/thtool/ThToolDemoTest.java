package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestClassOrder;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.CuReconcile;
import org.krmdemo.core.dump.StringBuilderOut;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.math.CuSteiner;
import org.krmdemo.core.plot.CuChain;
import org.krmdemo.core.plot.CuGlobe;
import org.krmdemo.core.plot.CuPlot;
import org.krmdemo.core.plot.CuSpace;
import org.krmdemo.core.plot.CuSurface;
import org.krmdemo.core.plot.LaTeX;
import org.krmdemo.core.plot.LaTeXSvg;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.core.json.CuJson.jsonObjFromFile;

/**
 * The demo tests: what th-tool and core-utils draw, each picture next to the source that made it (a template, a
 * JSON description, a Java snippet, LaTeX), attached to the test report with {@link TestReporter#publishFile}.
 * The report is a page to scroll: the test page of th-tool with the button demo, GitHub Pages
 * {@code /main/th-tool/tests/#demo}. Change a color, a font or a label, push, scroll: every case shows the change.
 * Run them alone with {@code ./gradlew :th-tool:demoTest testReport} (build/reports/cu-tests/index.html#demo).
 */
@Tag("demo")
@DisplayName("th-tool and core-utils: what they draw, and from what")
@TestClassOrder(ClassOrderer.OrderAnnotation.class)
class ThToolDemoTest {

    static final MediaType SVG = MediaType.parse("image/svg+xml");
    static final MediaType TEXT = MediaType.parse("text/plain; charset=UTF-8");
    static final Path GALLERY = Path.of("examples/th-tool/gallery");

    static void publishText(TestReporter reporter, String name, String text) {
        reporter.publishFile(name, TEXT, file -> Files.writeString(file, text, StandardCharsets.UTF_8));
    }

    static void publishSvg(TestReporter reporter, String name, String svg) throws Exception {
        DocumentBuilderFactory.newInstance().newDocumentBuilder()       // well-formed, or browsers show nothing
            .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        reporter.publishFile(name, SVG, file -> Files.writeString(file, svg, StandardCharsets.UTF_8));
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(1)
    @DisplayName("1 · The gallery: one JSON file and one-line templates (examples/th-tool/gallery)")
    class Gallery {

        static Stream<String> plots() {
            return gallery().get("plots") instanceof Map<?, ?> plots ? plots.keySet().stream().map(String::valueOf) : Stream.empty();
        }

        @SuppressWarnings("unchecked")
        static Map<String, Object> gallery() {
            return jsonObjFromFile(GALLERY.resolve("vars/var-gallery.json").toFile());
        }

        static String render(String template) {
            return render(template, null);
        }

        static String render(String template, String lang) {
            ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -> {
                ctx.setVariable("gallery", gallery());
                ctx.setVariable("lang", lang);
            });
            return tt.processTemplateContent(template);
        }

        @ParameterizedTest(name = "plots.{0}: the template, its part of var-gallery.json, the picture")
        @MethodSource("plots")
        void plot(String name, TestReporter reporter) throws Exception {
            String template = Files.readString(GALLERY.resolve("src/" + name + ".svg"));
            Object spec = ((Map<?, ?>) gallery().get("plots")).get(name);
            String svg = render(template);
            publishText(reporter, "1-template--src-" + name + ".svg.txt", template);
            publishSvg(reporter, "2-data--plots." + name + ".yaml.svg",
                CuDump.yaml(spec).svg());
            publishSvg(reporter, "3-picture--" + name + ".svg", svg);
            assertThat(svg).isEqualTo(Files.readString(GALLERY.resolve("rendered/" + name + ".svg")));
        }

        @ParameterizedTest(name = "Euler''s identity in {0}: one SVG template, the words of euler.lang.{1} (every letter a path)")
        @CsvSource({"English, en", "Russian, ru", "Spanish, es", "German, de", "French, fr"})
        void euler(String language, String lang, TestReporter reporter) throws Exception {
            String template = Files.readString(GALLERY.resolve("src/euler.svg"));
            String svg = render(template, lang);
            Map<?, ?> words = (Map<?, ?>) ((Map<?, ?>) ((Map<?, ?>) gallery().get("euler")).get("lang")).get(lang);
            publishText(reporter, "1-template--src-euler.svg.txt", template);
            publishSvg(reporter, "2-data--euler.lang." + lang + ".yaml.svg",
                CuDump.yaml(words).svg());
            publishSvg(reporter, "3-picture--euler." + lang + ".svg", svg);
            assertThat(svg).contains("<title>" + words.get("title") + ": e^(iπ) + 1 = 0</title>")
                .contains("aria-label=\"" + words.get("title") + "\"").doesNotContain("<text").doesNotContain("font");
            if (lang.equals("en")) {
                assertThat(svg).isEqualTo(Files.readString(GALLERY.resolve("rendered/euler.svg")));
            }
            if (lang.equals("ru")) {
                assertThat(svg).isEqualTo(Files.readString(GALLERY.resolve("rendered/euler.ru.svg")));
            }
        }
    }

    // --------------------------------------------------------------------------------------------

    /** One plot made with the Java API; {@link #java()} is the code that {@link #plot()} runs. */
    record Fn(String id, String title, double[] x, double[] y, List<String[]> functions, boolean intercepts,
              boolean extrema) {

        CuPlot plot() {
            CuPlot p = CuPlot.plot().title(title);
            if (x != null) {
                p.x(x[0], x[1]);
            }
            if (y != null) {
                p.y(y[0], y[1]);
            }
            functions.forEach(f -> p.function(f[0], f[1]));
            if (intercepts) {
                p.markIntercepts();
            }
            if (extrema) {
                p.markExtrema();
            }
            return p;
        }

        String java() {
            StringBuilder sb = new StringBuilder("String svg = CuPlot.plot()\n    .title(" + q(title) + ")\n");
            if (x != null) {
                sb.append("    .x(").append(num(x[0])).append(", ").append(num(x[1])).append(")\n");
            }
            if (y != null) {
                sb.append("    .y(").append(num(y[0])).append(", ").append(num(y[1])).append(")\n");
            }
            functions.forEach(f -> sb.append("    .function(").append(q(f[0])).append(", ").append(q(f[1])).append(")\n"));
            if (intercepts) {
                sb.append("    .markIntercepts()\n");
            }
            if (extrema) {
                sb.append("    .markExtrema()\n");
            }
            return sb.append("    .svg();\n").toString();
        }

        @Override
        public String toString() {
            return title;
        }

        private static String q(String s) {
            return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
        }

        private static String num(double v) {
            return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%s", v);
        }
    }

    static List<Fn> functions() {
        return List.of(
            new Fn("cubic", "A cubic with three roots: y = x^3 - 3x", new double[]{-3, 3}, new double[]{-4, 4},
                List.<String[]>of(new String[]{"x^3 - 3x", "y = x^3 - 3x"}), true, true),
            new Fn("abs", "A corner: y = |x| - 2", null, null,
                List.<String[]>of(new String[]{"abs(x) - 2", "y = |x| - 2"}), true, true),
            new Fn("hyperbola", "A pole: y = \\frac{1}{x}", new double[]{-5, 5}, new double[]{-5, 5},
                List.<String[]>of(new String[]{"1/x", "y = \\frac{1}{x}"}), false, false),
            new Fn("sqrt-ln", "Square root and logarithm", new double[]{0, 8}, new double[]{-3, 3},
                List.<String[]>of(new String[]{"sqrt(x)", "y = \\sqrt{x}"}, new String[]{"ln(x)", "y = \\ln x"}), true, false),
            new Fn("gauss", "The bell: \\varphi(x) = \\frac{1}{\\sqrt{2\\pi}} e^{-x^2/2}", new double[]{-4, 4}, new double[]{0, 0.5},
                List.<String[]>of(new String[]{"e^(-x^2/2)/sqrt(2pi)", "\\varphi(x)"}), false, true),
            new Fn("sin-cos", "\\sin x and \\cos x", new double[]{-6.5, 6.5}, new double[]{-1.5, 1.5},
                List.<String[]>of(new String[]{"sin(x)", "\\sin x"}, new String[]{"cos(x)", "\\cos x"}), false, false),
            new Fn("tan", "\\tan x: no line across its poles", new double[]{-4.7, 4.7}, new double[]{-5, 5},
                List.<String[]>of(new String[]{"tan(x)", "y = \\tan x"}), false, false),
            new Fn("wiggle", "Faster and faster near zero: y = x \\sin\\frac{1}{x}", new double[]{-0.6, 0.6}, new double[]{-0.6, 0.6},
                List.<String[]>of(new String[]{"x sin(1/x)", "y = x \\sin\\frac{1}{x}"}, new String[]{"abs(x)", "\\pm|x|"},
                    new String[]{"-abs(x)", ""}), false, false));
    }

    @Nested
    @Order(2)
    @DisplayName("2 · Functions written the way people write them: Java API of core-utils (CuPlot)")
    class Functions {

        static List<Fn> cases() {
            return functions();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("cases")
        void plot(Fn fn, TestReporter reporter) throws Exception {
            publishText(reporter, "1-java--" + fn.id() + ".java.txt", fn.java());
            publishSvg(reporter, "2-picture--" + fn.id() + ".svg", fn.plot().svg());
            publishSvg(reporter, "3-picture-dark--" + fn.id() + ".svg", fn.plot().theme("dark").svg());
        }

        @Test
        @DisplayName("The same with th-tool: the function and its title come from the template context")
        void throughTheTemplate(TestReporter reporter) throws Exception {
            String template = "[(${cu.plot().title(title).function(f).markIntercepts().markExtrema().svg()})]";
            ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -> {
                ctx.setVariable("f", "x^3 - 3x");
                ctx.setVariable("title", "y = x^3 - 3x, from the context");
            });
            publishText(reporter, "1-java-and-template.txt", """
                ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -> {
                    ctx.setVariable("f", "x^3 - 3x");
                    ctx.setVariable("title", "y = x^3 - 3x, from the context");
                });
                String svg = tt.processTemplateContent(
                    "%s");
                """.formatted(template));
            String svg = tt.processTemplateContent(template);
            publishSvg(reporter, "2-picture.svg", svg);
            assertThat(svg).contains("(1, \u22122)").contains("(\u22121, 2)");
        }
    }

    // --------------------------------------------------------------------------------------------

    static Map<String, String> formulas() {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("Euler's identity, every constant in its color",
            "\\color{C0}{e}^{\\color{C3}{i}\\color{C2}{\\pi}} + \\color{C1}{1} = \\color{C4}{0}");
        f.put("Pythagoras", "a^2 + b^2 = c^2");
        f.put("The roots of a quadratic", "x_{1,2} = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}");
        f.put("The golden ratio", "\\varphi = \\frac{1 + \\sqrt{5}}{2} \\approx 1.618");
        f.put("Basel problem", "\\sum_{n=1}^{\\infty} \\frac{1}{n^2} = \\frac{\\pi^2}{6}");
        f.put("Stirling's formula", "n! \\approx \\sqrt{2\\pi n} \\left(\\frac{n}{e}\\right)^n");
        f.put("The normal density", "f(x) = \\frac{1}{\\sigma\\sqrt{2\\pi}} e^{-(x - \\mu)^2/2\\sigma^2}");
        f.put("Euler's formula", "e^{i\\theta} = \\cos\\theta + i\\sin\\theta");
        return f;
    }

    static Stream<String> formulaNames() {
        return formulas().keySet().stream();
    }

    @Nested
    @Order(3)
    @DisplayName("3 · LaTeX without fonts or JavaScript (LaTeXSvg): every letter a path, laid out like LaTeX")
    class Formulas {

        @ParameterizedTest(name = "{0}")
        @MethodSource("org.krmdemo.thtool.ThToolDemoTest#formulaNames")
        void formula(String name, TestReporter reporter) throws Exception {
            String latex = formulas().get(name);
            publishText(reporter, "1-latex.txt", latex + "\n\nGitHub Markdown / KaTeX:  $" + LaTeXSvg.mathJax(latex) + "$\n"
                + "plain text (alt texts):   " + LaTeXSvg.toPlain(latex) + "\n");
            publishSvg(reporter, "2-svg.svg", LaTeX.of(latex).svg());
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(4)
    @DisplayName("4 · Multi-color JSON and YAML, for Markdown too (CuDump): light, dark, a terminal frame")
    class Dumps {

        static final Map<String, Object> SAMPLE = sample();

        static Map<String, Object> sample() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", "the most beautiful parabola");
            m.put("f", "x^2 - 2x - 3");
            m.put("roots", List.of(-1, 3));
            m.put("vertex", Map.of("x", 1, "y", -4));
            m.put("beautiful", true);
            m.put("comment", null);
            return m;
        }

        @Test
        @DisplayName("JSON and YAML of the same object, light and dark, bare and with a caption")
        void jsonAndYaml(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                CuDump.json(sample).svg();
                CuDump.yaml(sample).theme(DumpTheme.DARK).terminal("sample as YAML").svg();   // a caption, no window
                """);
            publishSvg(reporter, "2-json-light.svg", CuDump.json(SAMPLE).svg());
            publishSvg(reporter, "3-yaml-light.svg", CuDump.yaml(SAMPLE).svg());
            publishSvg(reporter, "4-json-dark-caption.svg", CuDump.json(SAMPLE).theme(DumpTheme.DARK).terminal("sample as JSON").svg());
            publishSvg(reporter, "5-yaml-dark-caption.svg",
                CuDump.yaml(SAMPLE).theme(DumpTheme.DARK).terminal("sample as YAML").svg());
        }
    }

    // --------------------------------------------------------------------------------------------

    record Typo(String id, String title, String line) {
        @Override
        public String toString() {
            return title;
        }
    }

    static List<Typo> typos() {
        return List.of(
            new Typo("function", "A misspelled cu function", "<p>[(${cu.splitWordList(page.title)})]</p>"),
            new Typo("variable", "A misspelled variable", "<h1>[(${pgae.title})]</h1>"),
            new Typo("null", "A null in the middle of a path", "<i>[(${page.author.name})]</i>"),
            new Typo("property", "A misspelled property of an object", "<b>[(${cu.rt.javVersion})]</b>"),
            new Typo("method", "A misspelled method of a String", "<b>[(${page.title.toUperCase()})]</b>"),
            new Typo("arguments", "Arguments that match no method", "<b>[(${cu.splitWordsList('ab', 2)})]</b>"),
            new Typo("utility", "An exception inside a utility", "<b>[(${cu.requiredNonBlank('   ')})]</b>"),
            new Typo("function-expr", "A mistake inside a plotted function", "[(${cu.plot().function('x^2 - 2y').svg()})]"),
            new Typo("syntax", "An unclosed bracket", "<b>[(${cu.splitWordsList('ab'})]</b>"),
            new Typo("latex-backslash", "LaTeX with a single backslash in an expression string",
                "<p>[(${cu.latex('e^{i\\pi} + 1 = 0').svg()})]</p>"),
            new Typo("forbidden", "A static call that Thymeleaf forbids", "<b>[(${@java.util.Arrays@asList('ab')})]</b>"));
    }

    @Nested
    @Order(5)
    @DisplayName("5 · A typo is easy to find: the template line and th-tool's report (compact; --debug for details)")
    class Typos {

        final StringBuilderOut err = StringBuilderOut.create();
        final StringBuilderOut out = StringBuilderOut.create();
        final PrintStream stdErr = System.err;
        final PrintStream stdOut = System.out;

        @BeforeEach
        void capture() {
            System.setErr(err);
            System.setOut(out);
        }

        @AfterEach
        void restore() {
            System.setErr(stdErr);
            System.setOut(stdOut);
        }

        static List<Typo> cases() {
            return typos();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("cases")
        void typo(Typo typo, TestReporter reporter) throws Exception {
            Path dir = Files.createDirectories(Path.of("build/demo-typos/" + typo.id()));
            Path template = dir.resolve("page.html");
            String content = "<p>the first line is fine: [(${cu.splitWordsList('ab cd')})]</p>\n" + typo.line() + "\n";
            Files.writeString(template, content);
            Path page = dir.resolve("page.json");
            Files.writeString(page, "{\"title\": \"Torricelli\", \"author\": null}");
            int exitCode = ThymeleafTool.executeMain("--var-file", "page=" + page, "process", template.toString());
            String report = err.toString();
            publishText(reporter, "1-template--page.html.txt", content);
            publishText(reporter, "2-data--page.json.txt", Files.readString(page));
            publishText(reporter, "3-th-tool-report.txt", "$ th-tool --var-file page=" + page + " process " + template + "\n"
                + report);
            assertThat(exitCode).isEqualTo(1);
            assertThat(report).startsWith("error: " + template);
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(6)
    @DisplayName("6 · One formula, every output: SVG, HTML, Markdown, plain text, a real radical in text, the command line (cu.latex)")
    class EveryOutput {

        final StringBuilderOut out = StringBuilderOut.create();
        final PrintStream stdOut = System.out;

        @ParameterizedTest(name = "{0}")
        @MethodSource("org.krmdemo.thtool.ThToolDemoTest#formulaNames")
        void formula(String name, TestReporter reporter) throws Exception {
            LaTeX latex = LaTeX.of(formulas().get(name));
            publishText(reporter, "1-latex--written-once.txt", latex.source() + "\n");
            publishSvg(reporter, "2-svg--cu.latex(f).svg().svg", latex.svg());
            publishText(reporter, "3-html--cu.latex(f).html().txt", latex.html() + "\n");
            publishText(reporter, "4-markdown--cu.latex(f).md().txt", latex.md() + "\n\n" + latex.mdBlock() + "\n");
            publishText(reporter, "5-plain--cu.latex(f).txt", latex + "\n");
            publishText(reporter, "5a-overline--cu.latex(f).overline().txt", latex.overline() + "\n");
            publishSvg(reporter, "5b-ansi--cu.latex(f).ansi().svg",
                org.krmdemo.core.dump.CuAnsi.of(latex.ansi()).terminal("cu.latex(f).ansi()").svg());
            publishText(reporter, "5c-two-line--cu.latex(f).twoLine().txt", latex.twoLine() + "\n");

            // the text forms show the same symbols as plain(), once the bars are taken away (U+0305, SGR, the _ line)
            // and the parentheses that plain() puts around a radicand
            for (String form : List.of(latex.overline(), latex.ansi(), latex.twoLine())) {
                String symbols = form.replace("\u0305", "").replaceAll("\u001B\\[[0-9;]*m", "")
                    .replaceAll("(?m)^[_ ]*\n", "");
                assertThat(symbols.replaceAll("[()]", "")).isEqualTo(latex.plain().replaceAll("[()]", ""));
            }
            // a root has its bar in every new form, and the terminal picture of ansi() draws it
            if (latex.source().contains("\\sqrt")) {
                assertThat(latex.overline()).contains("\u0305");
                assertThat(latex.ansi()).contains("\u001B[53m", "\u001B[55m");
                assertThat(latex.twoLine()).contains("_\n");
                assertThat(org.krmdemo.core.dump.CuAnsi.of(latex.ansi()).html()).contains("text-decoration:overline");
            }

            // the same colors everywhere
            for (String color : latex.colors()) {
                assertThat(latex.svg()).contains("style=\"fill:" + color + "\"");
                assertThat(latex.html()).contains("style=\"fill:" + color + "\"");
                assertThat(latex.md()).contains(color);
                int rgb = Integer.parseInt(color.substring(1), 16);      // and in the terminal, as 24-bit SGR
                assertThat(latex.ansi()).contains("38;2;" + (rgb >> 16) + ";" + (rgb >> 8 & 0xFF) + ";" + (rgb & 0xFF) + "m");
            }
            // HTML is the same SVG; both are paths only: no text, no font to get lost
            assertThat(latex.html()).isEqualTo(latex.svg().strip());
            assertThat(latex.svg()).doesNotContain("<text").doesNotContain("font").contains("aria-label=\"" + LaTeXSvg.escape(latex.plain()) + "\"");

            // and the command line prints the plain text (backslashes of LaTeX are doubled in an expression)
            System.setOut(out);
            try {
                out.clear();
                int exitCode = ThymeleafTool.executeMain("eval", "cu.latex('" + latex.source().replace("\\", "\\\\") + "')");
                assertThat(exitCode).isZero();
            } finally {
                System.setOut(stdOut);
            }
            publishText(reporter, "6-command-line.txt", "$ th-tool eval \"cu.latex('" + latex.source().replace("\\", "\\\\")
                + "')\"\n" + out);
            assertThat(out.toString().strip()).isEqualTo(latex.plain());
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(7)
    @DisplayName("7 · A pipe recorded (th-tool record): the last screen, the playback, a player page (examples/th-tool/record)")
    class Record {

        static final MediaType HTML = MediaType.parse("text/html; charset=UTF-8");

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "git-log,      'git -c color.ui=always log --oneline --graph -14 | th-tool record --skin macos -o git-log.html'",
            "gradle-build, './gradlew --console=rich compileJava compileTestJava 2>&1 | th-tool record --skin macos --theme dark'",
            "ls-color,     'ls --color=always -C | th-tool record --skin macos -o ls-color.png'",
            "summary-gradle, './gradlew --console=colored test jacocoTestReport 2>&1 | th-tool record --skin macos --theme light'",
            "summary-maven,  'mvn -Dstyle.color=always verify | th-tool record --skin macos --theme light'",
            "summary-failed, 'SAMPLE_FAIL=true ./gradlew --console=colored test jacocoTestReport --continue 2>&1 | th-tool record --skin macos --theme light'"
        })
        void recording(String name, String commandLine, TestReporter reporter) throws Exception {
            List<Path> files = RecordExampleTest.render(name);
            publishText(reporter, "1-command-line.txt", "$ " + commandLine + "\n");
            publishSvg(reporter, "2-last-screen--" + name + ".svg", Files.readString(files.get(0)));
            publishSvg(reporter, "3-played-back--" + name + "-play.svg", Files.readString(files.get(2)));
            reporter.publishFile("4-gif--" + name + ".gif", GIF,
                file -> Files.copy(files.get(3), file, java.nio.file.StandardCopyOption.REPLACE_EXISTING));
            reporter.publishFile("5-player-page--" + name + ".html", HTML,
                file -> Files.copy(files.get(4), file, java.nio.file.StandardCopyOption.REPLACE_EXISTING));
            publishText(reporter, "6-recording--" + name + ".cast.txt",
                Files.readString(RecordExampleTest.RECORD.resolve(name + ".cast")));
        }

        static final MediaType GIF = MediaType.parse("image/gif");

        @ParameterizedTest(name = "{0}")
        @org.junit.jupiter.params.provider.EnumSource(org.krmdemo.core.dump.TerminalSkin.class)
        @DisplayName("Every skin, light and dark: th-tool record --skin SKIN [--theme dark]")
        void skin(org.krmdemo.core.dump.TerminalSkin skin, TestReporter reporter) throws Exception {
            org.krmdemo.core.dump.CuAnsi ansi = org.krmdemo.core.dump.CuAnsi.of(SkinPictures.SAMPLE).terminal(SkinPictures.TITLE).skin(skin);
            publishText(reporter, "1-command-line.txt", "$ ... | th-tool record --skin " + skin.id + " [--theme dark]\n");
            publishSvg(reporter, "2-light--" + skin.id + ".svg", ansi.svg());
            publishSvg(reporter, "3-dark--" + skin.id + "-dark.svg", ansi.theme(org.krmdemo.core.dump.DumpTheme.DARK).svg());
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(8)
    @DisplayName("8 · One more call each: a plain plot, a responsive one, one with a coordinate cross (CuPlot, examples/th-tool/gallery, a plot in five steps)")
    class PlotSteps {

        static CuPlot parabola() {
            return CuPlot.plot().title("y = x^2 - 2x - 3").function("x^2 - 2x - 3").markIntercepts().markExtrema();
        }

        static final String JAVA = """
            CuPlot.plot().title("y = x^2 - 2x - 3").function("x^2 - 2x - 3").markIntercepts().markExtrema()""";

        /** the style rules that one picture has and the other has not, one per line, the id of the root as #cu */
        static String addedRules(String before, String after) {
            List<String> was = rules(before);
            return rules(after).stream().filter(r -> !was.contains(r)).reduce("", (a, r) -> a + r + "\n");
        }

        static List<String> rules(String svg) {
            String id = svg.replaceFirst("(?s).*?\\bid=\"(cu-[0-9a-f]+)\".*", "$1");
            String style = svg.replaceFirst("(?s).*?<style>(.*?)</style>.*", "$1").replace(id, "cu");
            return List.of(style.replace("}@media", "}\n@media").replace("}}", "}}\n").split("\n"));
        }

        @Test
        @DisplayName("1 · The plot: svg()")
        void plain(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", JAVA + "\n    .svg();\n");
            publishSvg(reporter, "2-picture--parabola.svg", parabola().svg());
        }

        @Test
        @DisplayName("2 · responsive(): five levels of detail by the width of the picture, from a finer grid down to an icon")
        void responsive(TestReporter reporter) throws Exception {
            String svg = parabola().responsive().svg();
            publishText(reporter, "1-java.txt", JAVA + "\n    .responsive().svg();\n");
            publishSvg(reporter, "2-picture--parabola-responsive.svg", svg);
            String added = addedRules(parabola().svg(), svg);
            publishText(reporter, "3-what-responsive-adds--style.txt", added);
            assertThat(added).contains("@media (max-width:479px)").contains("@media (max-width:119px)");
        }

        @Test
        @DisplayName("3 · crosshair(): a coordinate cross under the mouse pointer (open the picture: an <img> runs no scripts)")
        void crosshair(TestReporter reporter) throws Exception {
            String svg = parabola().responsive().crosshair().svg();
            publishText(reporter, "1-java.txt", JAVA + "\n    .responsive().crosshair().svg();\n");
            publishSvg(reporter, "2-picture--parabola-crosshair.svg", svg);
            String overlay = svg.replaceFirst("(?s).*(<g class=\"cu-xh\".*?</g>).*", "$1")
                .replaceAll("(data-fs=\"[^|\"]*\\|[^,]*,[^,]*,[^,]*,)[^\"]*\"", "$1 … 401 values\"");
            publishText(reporter, "3-the-cross--overlay.txt", overlay + "\n<script> … " + svg.replaceFirst("(?s).*<!\\[CDATA\\[(.*?)]]>.*", "$1").length()
                + " characters, once per page …</script>\n");
            assertThat(overlay).contains("data-parts=\"axes edges curves crossings\"");
        }
    }

    // --------------------------------------------------------------------------------------------

    static Stream<Arguments> banners() {
        return Stream.of(
            Arguments.of("[( th-tool )]", "standard", "rainbow"),
            Arguments.of("[( core-utils )]", "small", "krm"),
            Arguments.of("core-utils", "slant", "#2b6cb0,#38b2ac"),
            Arguments.of("th-tool", "big", "sunset"));
    }

    @Nested
    @Order(9)
    @DisplayName("9 · Big letters for a wordmark (th-tool banner, cu.banner): a FIGlet font and a gradient")
    class Banners {

        @ParameterizedTest(name = "th-tool banner --font {1} --gradient ''{2}'' ''{0}''")
        @MethodSource("org.krmdemo.thtool.ThToolDemoTest#banners")
        void banner(String text, String font, String gradient, TestReporter reporter) throws Exception {
            org.krmdemo.core.text.CuBanner banner = org.krmdemo.core.text.CuBanner.banner(text, font).gradient(gradient);
            publishText(reporter, "1-text.txt", "$ th-tool banner --font " + font + " --gradient '" + gradient + "' '"
                + text + "'\n\n" + banner.text() + "\n");
            String command = "th-tool banner --font " + font + " '" + text + "'";
            publishSvg(reporter, "2-light.svg", banner.cuAnsi().terminal("$ " + command).svg());
            publishSvg(reporter, "3-dark.svg",
                banner.cuAnsi().theme(org.krmdemo.core.dump.DumpTheme.DARK).terminal("$ " + command).svg());
            assertThat(org.krmdemo.core.dump.CuAnsi.strip(banner.ansi())).isEqualTo(banner.text());
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(10)
    @DisplayName("10 · The Earth as a globe (cu.globe, CuGlobe): sizes, styles, transparency (examples/th-tool/gallery, the section Globe)")
    class Globes {

        @ParameterizedTest(name = "size({0}): {1}")
        @CsvSource({
            "720, 'the finest coasts, faint lines between those of the grid'",
            "480, 'coasts, the grid and the far side'",
            "240, 'the same level, half as wide'",
            "120, 'no grid, simpler coasts'",
            "64, 'an icon: the continents in a few strokes'",
            "24, 'the same icon, as small as a favicon'"})
        void size(int size, String shows, TestReporter reporter) throws Exception {
            CuGlobe globe = CuGlobe.globe().transparent(0.4).size(size);
            publishText(reporter, "1-java.txt", "CuGlobe.globe().transparent(0.4).size(" + size + ").svg();\n");
            publishSvg(reporter, "2-picture--globe-" + size + ".svg", globe.svg());
            assertThat(globe.svg()).contains("width=\"" + size + "\"");
        }

        @Test
        @DisplayName("responsive(): one file, shown here 600, 240, 120, 48 and 24 pixels wide")
        void responsive(TestReporter reporter) throws Exception {
            String svg = CuGlobe.globe().transparent(0.4).responsive().svg();
            String uri = "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.getBytes(StandardCharsets.UTF_8));
            StringBuilder sheet = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1080\" height=\"600\">\n");
            int x = 0;
            for (int width : new int[]{600, 240, 120, 48, 24}) {   // an <image> is a document of its own: it measures itself
                sheet.append("<image x=\"").append(x).append("\" y=\"").append(600 - width).append("\" width=\"").append(width)
                    .append("\" height=\"").append(width).append("\" href=\"").append(uri).append("\"/>\n");
                x += width + 12;
            }
            publishText(reporter, "1-java.txt", "CuGlobe.globe().transparent(0.4).responsive().svg();\n");
            publishSvg(reporter, "2-the-same-file-at-five-widths.svg", sheet.append("</svg>\n").toString());
            publishSvg(reporter, "3-the-file--globe-responsive.svg", svg);
            assertThat(svg).contains("@media (min-width:600px)").contains("@media (min-width:96px)");
        }

        @Test
        @DisplayName("spin(): a full turn by CSS alone, and tunnels between cities inside")
        void spin(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                CuGlobe.globe().transparent(0.4).spin();
                """);
            publishSvg(reporter, "2-picture--globe-spin.svg", CuGlobe.globe().transparent(0.4).spin());
            publishText(reporter, "3-java.txt", """
                CuGlobe.globe().center(20, 40).transparent(0.75)
                    .place("London", 51.5, -0.1).place("Delhi", 28.6, 77.2).place("Sydney", -33.9, 151.2)
                    .tunnel(new double[]{51.5, -0.1, 0}, new double[]{28.6, 77.2, 0})     // latitude, longitude, depth in km
                    .tunnel(new double[]{28.6, 77.2, 0}, new double[]{-33.9, 151.2, 0})
                    .shadows()                          // a light in the center: how deep the tunnels are
                    .spin();
                """);
            String svg = CuGlobe.globe().center(20, 40).transparent(0.75)
                .place("London", 51.5, -0.1).place("Delhi", 28.6, 77.2).place("Sydney", -33.9, 151.2)
                .tunnel(new double[]{51.5, -0.1, 0}, new double[]{28.6, 77.2, 0})
                .tunnel(new double[]{28.6, 77.2, 0}, new double[]{-33.9, 151.2, 0})
                .shadows()
                .spin();
            publishSvg(reporter, "4-picture--globe-tunnels.svg", svg);
            assertThat(svg).contains("@keyframes").doesNotContain("<script");
        }

        @ParameterizedTest(name = "rollingTube().zeroMeridian(\"{0}\", \"{1}\", {2}): {3}")
        @CsvSource({
            "half, dashed, 0.08, 'the default, the same as zeroMeridian()'",
            "half, solid, 0, 'a line and the cables, nothing painted'",
            "circle, dashed, 0.08, 'with the meridian of 180 degrees'",
            "circle, solid, 0.2, 'easy to see'"})
        void rollingTubeAndZeroMeridian(String shape, String line, double fill, String about, TestReporter reporter) throws Exception {
            CuGlobe globe = CuGlobe.globe().center(10, -40).tilt(23.4).transparent(0.75).tropics()
                .rollingTube().zeroMeridian(shape, line, fill);
            publishText(reporter, "1-java.txt", "CuGlobe.globe().center(10, -40).tilt(23.4).transparent(0.75).tropics()\n"
                + "    .rollingTube().zeroMeridian(\"" + shape + "\", \"" + line + "\", " + fill + ").spin(72, 12);     // " + about + "\n");
            String svg = globe.spin(72, 12);
            publishSvg(reporter, "2-picture--globe-" + shape + "-" + line + ".svg", svg);
            assertThat(svg).contains("class=\"axis point\"").contains("class=\"zero cable\"").doesNotContain("<script");
        }

        @Test
        @DisplayName("rollingTube() alone: five points on the axis show that it rolls")
        void rollingTube(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                CuGlobe.globe().center(10, -40).tilt(23.4).transparent(0.75).rollingTube().spin(72, 12);
                """);
            String svg = CuGlobe.globe().center(10, -40).tilt(23.4).transparent(0.75).rollingTube().spin(72, 12);
            publishSvg(reporter, "2-picture--globe-rolling-tube.svg", svg);
            assertThat(svg).contains("class=\"axis point\"").doesNotContain("class=\"zero");
        }

        @ParameterizedTest(name = "style(\"{0}\").transparent({1}).center({2}, {3})")
        @CsvSource({"atlas, 0, 35, 100", "atlas, 0.4, 0, 180", "paper, 0, 20, -80", "paper, 0.5, 50, 10", "ink, 0.7, 10, 20",
            "ink, 1, -90, 0"})
        void style(String style, double transparent, double latitude, double longitude, TestReporter reporter) throws Exception {
            CuGlobe globe = CuGlobe.globe().style(style).transparent(transparent).center(latitude, longitude);
            publishText(reporter, "1-java.txt", "CuGlobe.globe().style(\"" + style + "\").transparent(" + transparent
                + ").center(" + latitude + ", " + longitude + ").svg();\n");
            publishSvg(reporter, "2-picture--globe-" + style + ".svg", globe.svg());
            assertThat(globe.svg()).contains("class=\"sea\"");
        }
    }
    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(11)
    @DisplayName("11 · Surfaces z = f(x, y) in 3D (cu.surface, CuSurface): over a square or a disc, from several sides, turning")
    class Surfaces {

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', value = {
            "e^(-(x^2 + y^2)/2) | the bell over the square [-3, 3]², the defaults | square | 0 | 0",
            "e^(-(x^2 + y^2)/2) | the same bell over a disc of the same area: rings and radii | disc | 0 | 0",
            "sin(x)*cos(y) | waves over the square [-3, 3]², seen from higher | square | 40 | 45",
            "x^2 - y^2 | a saddle, seen from the side | square | 60 | 15"})
        void surface(String f, String about, String over, double azimuth, double elevation, TestReporter reporter) throws Exception {
            CuSurface surface = CuSurface.surface(f);
            String java = "CuSurface.surface(\"" + f + "\")";
            if (over.equals("disc")) {
                surface = surface.disc(3.39);
                java += ".disc(3.39)";
            }
            if (azimuth != 0 || elevation != 0) {
                surface = surface.view(azimuth, elevation);
                java += ".view(" + azimuth + ", " + elevation + ")";
            }
            publishText(reporter, "1-java.txt", java + ".svg();     // " + about + "\n");
            String svg = surface.svg();
            publishSvg(reporter, "2-picture--surface.svg", svg);
            assertThat(svg).contains("class=\"cu-s").doesNotContain("<script");
        }

        @ParameterizedTest(name = "size({0}, {1})")
        @CsvSource({"480, 360", "240, 180", "120, 90"})
        void size(int width, int height, TestReporter reporter) throws Exception {
            CuSurface surface = CuSurface.surface("e^(-(x^2 + y^2)/2)").size(width, height);
            publishText(reporter, "1-java.txt", "CuSurface.surface(\"e^(-(x^2 + y^2)/2)\").size(" + width + ", " + height + ").svg();\n");
            publishSvg(reporter, "2-picture--surface-" + width + ".svg", surface.svg());
            assertThat(surface.width()).isEqualTo(width);
        }

        @Test
        @DisplayName("spin(): a full turn by CSS alone; the same in every direction over a disc, only the radii turn")
        void spin(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                CuSurface.surface("sin(x)*cos(y)").grid(24, 4).size(320, 240).spin();
                CuSurface.surface("e^(-(x^2 + y^2)/2)").disc(3.39).size(320, 240).spin();
                """);
            String waves = CuSurface.surface("sin(x)*cos(y)").grid(24, 4).size(320, 240).spin();
            publishSvg(reporter, "2-picture--waves-spin.svg", waves);
            String bell = CuSurface.surface("e^(-(x^2 + y^2)/2)").disc(3.39).size(320, 240).spin();
            publishSvg(reporter, "3-picture--bell-spin.svg", bell);
            assertThat(waves).contains("@keyframes").doesNotContain("<script");
            assertThat(bell).contains("@keyframes");
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(12)
    @DisplayName("12 · A body of glass with lines inside (cu.space, CuSpace): a cube, a tetrahedron, sizes, turning")
    class Spaces {

        static final double[][] TETRAHEDRON = {{0, 0, 0}, {1, 0, 0}, {0.5, 0.866, 0}, {0.5, 0.289, 0.816}};

        static CuSpace tetrahedron() {
            double[][] c = TETRAHEDRON;
            return CuSpace.space().face(c[0], c[1], c[2]).face(c[0], c[1], c[3]).face(c[1], c[2], c[3]).face(c[2], c[0], c[3]);
        }

        @ParameterizedTest(name = "size({0})")
        @CsvSource({"480", "240", "120"})
        void cube(int size, TestReporter reporter) throws Exception {
            CuSpace cube = CuSpace.space().cube().line(new double[]{0, 0, 0}, new double[]{1, 1, 1}).size(size);
            publishText(reporter, "1-java.txt",
                "CuSpace.space().cube().line(new double[]{0, 0, 0}, new double[]{1, 1, 1}).size(" + size + ").svg();\n");
            publishSvg(reporter, "2-picture--cube-" + size + ".svg", cube.svg());
            assertThat(cube.svg()).contains("width=\"" + size + "\"").doesNotContain("<script");
        }

        @ParameterizedTest(name = "view({0}, {1})")
        @CsvSource({"25, 22", "60, 10", "0, 80"})
        void tetrahedronFromSeveralSides(double azimuth, double elevation, TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                double[][] c = {{0, 0, 0}, {1, 0, 0}, {0.5, 0.866, 0}, {0.5, 0.289, 0.816}};
                CuSpace.space().face(c[0], c[1], c[2]).face(c[0], c[1], c[3]).face(c[1], c[2], c[3]).face(c[2], c[0], c[3])
                    .hatch(c[0], c[3], c[1], c[3], 8)      // a hatched face inside: a plane through three corners
                    .view(%s, %s).size(320).svg();
                """.formatted(azimuth, elevation));
            double[][] c = TETRAHEDRON;
            String svg = tetrahedron().hatch(c[0], c[3], c[1], c[3], 8).view(azimuth, elevation).size(320).svg();
            publishSvg(reporter, "2-picture--tetrahedron.svg", svg);
            assertThat(svg).doesNotContain("<script");
        }

        @Test
        @DisplayName("spin(): the cube with its diagonal, a full turn by CSS alone")
        void spin(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", """
                CuSpace.space().cube().line(new double[]{0, 0, 0}, new double[]{1, 1, 1}).size(320).spin();
                """);
            String svg = CuSpace.space().cube().line(new double[]{0, 0, 0}, new double[]{1, 1, 1}).size(320).spin();
            publishSvg(reporter, "2-picture--cube-spin.svg", svg);
            assertThat(svg).contains("@keyframes").doesNotContain("<script");
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(13)
    @DisplayName("13 · The shortest network that joins points: a Steiner tree (cu.steiner, CuSteiner) in a body and on the Earth")
    class Networks {

        @Test
        @DisplayName("The corners of a square: two junctions at 120 degrees, 1 + √3 instead of 3")
        void square(TestReporter reporter) throws Exception {
            CuSteiner square = CuSteiner.steiner(List.of(List.of(0, 0), List.of(1, 0), List.of(1, 1), List.of(0, 1)));
            publishText(reporter, "1-java.txt", """
                CuSteiner square = CuSteiner.steiner(List.of(List.of(0, 0), List.of(1, 0), List.of(1, 1), List.of(0, 1)));
                square.length();       // 1 + sqrt(3)
                square.junctions();    // two points
                """);
            publishText(reporter, "2-result.txt", "length:    " + String.format(Locale.ROOT, "%.6f", square.length())
                + "\njunctions: " + square.junctions().stream().map(p -> String.format(Locale.ROOT, "(%.4f, %.4f)", p[0], p[1])).toList()
                + "\n" + square + "\n");
            assertThat(square.length()).isCloseTo(1 + Math.sqrt(3), org.assertj.core.data.Offset.offset(1e-6));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"a cube: its 8 corners", "a tetrahedron: its 4 corners", "a cube: 4 corners of its bottom and 1 at the top"})
        void inABody(String body, TestReporter reporter) throws Exception {
            CuSpace space;
            String java;
            if (body.startsWith("a tetrahedron")) {
                space = Spaces.tetrahedron().network();
                java = "tetrahedron.network().svg();     // the tetrahedron of group 12";
            } else if (body.contains("bottom")) {
                space = CuSpace.space().cube().dot(0, 0, 0).dot(1, 0, 0).dot(1, 1, 0).dot(0, 1, 0).dot(0.5, 0.5, 1)
                    .network().view(25, 30);
                java = "CuSpace.space().cube().dot(0, 0, 0).dot(1, 0, 0).dot(1, 1, 0).dot(0, 1, 0).dot(0.5, 0.5, 1)\n"
                    + "    .network().view(25, 30).svg();";
            } else {
                space = CuSpace.space().cube().network();
                java = "CuSpace.space().cube().network().svg();";
            }
            publishText(reporter, "1-java.txt", java + "\n");
            String svg = space.size(320).svg();
            publishSvg(reporter, "2-picture--network.svg", svg);
            assertThat(svg).doesNotContain("<script");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
            "London, New York, Rio de Janeiro | 51.51, -0.13, 40.71, -74.01, -22.91, -43.17",
            "five capitals of continents | 51.51, -0.13, 38.90, -77.04, -15.79, -47.88, 30.04, 31.24, 35.68, 139.69"})
        void onTheEarth(String about, String coordinates, TestReporter reporter) throws Exception {
            double[] c = java.util.Arrays.stream(coordinates.split(",")).mapToDouble(t -> Double.parseDouble(t.strip())).toArray();
            CuGlobe globe = CuGlobe.globe().center(25, -30).transparent(0.75).size(360);
            List<List<Double>> places = new java.util.ArrayList<>();
            StringBuilder java = new StringBuilder("CuGlobe.globe().center(25, -30).transparent(0.75).size(360)");
            for (int i = 0; i < c.length; i += 2) {
                globe = globe.place("", c[i], c[i + 1]);
                places.add(List.of(c[i], c[i + 1]));
                java.append("\n    .place(\"\", ").append(c[i]).append(", ").append(c[i + 1]).append(')');
            }
            String svg = globe.network().svg();
            CuSteiner tunnels = CuSteiner.tunnels(places);
            publishText(reporter, "1-java.txt", java.append("\n    .network().svg();     // ").append(about).append('\n').toString());
            publishSvg(reporter, "2-picture--tunnels.svg", svg);
            publishText(reporter, "3-result.txt", String.format(Locale.ROOT,
                "CuSteiner.tunnels(places): %.0f km of tunnels, %.0f km from place to place only%n", tunnels.length(), tunnels.direct()));
            assertThat(tunnels.length()).isLessThanOrEqualTo(tunnels.direct());
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(14)
    @DisplayName("14 · What changed between two objects (CuReconcile): the diff in colors, light and dark, and as HTML")
    class Reconciles {

        static Map<String, Object> before() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", "the most beautiful parabola");
            m.put("f", "x^2 - 2x - 3");
            m.put("roots", List.of(-1, 3));
            m.put("tags", List.of("plot", "math"));
            m.put("users", List.of(Map.of("id", 7, "name", "Ann"), Map.of("id", 8, "name", "Bob")));
            m.put("updatedAt", "2026-12-01");
            return m;
        }

        static Map<String, Object> after() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", "the most beautiful parabola");
            m.put("f", "x^2 - 4x + 3");
            m.put("roots", List.of(1, 3));
            m.put("tags", List.of("math", "plot", "new"));
            m.put("users", List.of(Map.of("id", 8, "name", "Bob"), Map.of("id", 7, "name", "Anna")));
            m.put("updatedAt", "2026-12-28");
            return m;
        }

        static CuReconcile reconcile() {
            return CuReconcile.of(before(), after()).ignore("$..updatedAt").matchBy("$.users", "id").unordered("$.tags");
        }

        @ParameterizedTest(name = "{0}, {1}")
        @CsvSource({"yaml, light", "yaml, dark", "json, light"})
        void colors(String syntax, String theme, TestReporter reporter) throws Exception {
            DumpTheme dumpTheme = theme.equals("dark") ? DumpTheme.DARK : DumpTheme.LIGHT;
            CuReconcile rec = reconcile();
            CuReconcile.Diff diff = (syntax.equals("json") ? rec.json() : rec.yaml()).theme(dumpTheme);
            publishText(reporter, "1-java.txt", """
                CuReconcile rec = CuReconcile.of(before, after)
                    .ignore("$..updatedAt")              // not compared, not shown
                    .matchBy("$.users", "id")            // list items matched by a key, not by the position
                    .unordered("$.tags");                // the order does not matter
                rec.changes();
                rec.%s()%s.ansi();                      // the colors of a terminal, drawn here by CuAnsi
                """.formatted(syntax, dumpTheme == DumpTheme.DARK ? ".theme(DumpTheme.DARK)" : ""));
            publishText(reporter, "2-changes.txt", rec.summary() + "\n" + rec.changes().stream().map(Object::toString)
                .collect(java.util.stream.Collectors.joining("\n")) + "\n");
            publishSvg(reporter, "3-picture--diff-" + syntax + "-" + theme + ".svg",
                CuAnsi.of(diff.ansi()).theme(dumpTheme).terminal("CuReconcile: " + syntax).svg());
            assertThat(rec.isEqual()).isFalse();
            assertThat(diff.text()).contains("Anna").doesNotContain("updatedAt");
        }

        @ParameterizedTest(name = "htmlPage(), {0}")
        @CsvSource({"light", "dark"})
        void html(String theme, TestReporter reporter) {
            DumpTheme dumpTheme = theme.equals("dark") ? DumpTheme.DARK : DumpTheme.LIGHT;
            String page = reconcile().yaml().theme(dumpTheme).htmlPage("before and after");
            publishText(reporter, "1-java.txt",
                "reconcile.yaml()" + (dumpTheme == DumpTheme.DARK ? ".theme(DumpTheme.DARK)" : "") + ".htmlPage(\"before and after\");\n");
            reporter.publishFile("2-page--diff-" + theme + ".html", MediaType.parse("text/html; charset=UTF-8"),
                file -> Files.writeString(file, page, StandardCharsets.UTF_8));
            assertThat(page).startsWith("<!DOCTYPE html>").contains("cu-reconcile-added").doesNotContain("<script");
        }
    }

    // --------------------------------------------------------------------------------------------

    @Nested
    @Order(15)
    @DisplayName("15 · A hanging chain and bridges (cu.chain, CuChain): every scenery, both bridges, several sizes (examples/th-tool/gallery, the section Chains)")
    class Chains {

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource(delimiter = '|', textBlock = """
            rope       | gorge  | a rope over a gorge, the default
            chain      | gorge  | a chain of links
            footbridge | river  | planks and a handrail over a river
            rope       | valley | a cable car over a valley, two cabins that weigh nothing
            chain      | none   | only the ends, for a figure
            footbridge | valley | a footbridge over a valley
            """)
        void scenery(String look, String scene, String about, TestReporter reporter) throws Exception {
            String java = "CuChain.chain().span(100).rise(20).length(135).look(\"" + look + "\").scene(\"" + scene + "\").svg();";
            publishText(reporter, "1-java.txt", java + "     // " + about + "\n");
            String svg = CuChain.chain().span(100).rise(20).length(135).look(look).scene(scene).svg();
            publishSvg(reporter, "2-picture--chain-" + look + "-" + scene + ".svg", svg);
            assertThat(svg).containsAnyOf("class=\"cable", "class=\"link").doesNotContain("<script");
        }

        @ParameterizedTest(name = "size({0}, {1})")
        @CsvSource({"360, 200", "640, 360", "960, 400", "480, 480", "360, 640"})
        void sizes(int width, int height, TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", "CuChain.chain().rise(-30).length(150).look(\"chain\").size(" + width + ", " + height
                + ").svg();\nCuChain.suspension().sag(12).size(" + width + ", " + height + ").svg();\n");
            publishSvg(reporter, "2-picture--chain-" + width + "x" + height + ".svg",
                CuChain.chain().rise(-30).length(150).look("chain").size(width, height).svg());
            String bridge = CuChain.suspension().sag(12).size(width, height).svg();
            publishSvg(reporter, "3-picture--suspension-" + width + "x" + height + ".svg", bridge);
            assertThat(bridge).contains("width=\"" + width + "\" height=\"" + height + "\"");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', textBlock = """
            suspension().sag(11)                                   | the weight along the deck: a parabola, H = w·d²/(8·sag)
            suspension().rise(15).sag(14).scene("gorge")           | towers on different levels, over a gorge
            cableStayed()                                          | a fan of 6 stays on every side of a tower
            cableStayed().stays("harp", 8).scene("valley")         | a harp over a valley
            cableStayed().rise(-12).stays("fan", 10).scene("gorge") | a sloping deck over a gorge
            """)
        void bridges(String call, String about, TestReporter reporter) throws Exception {
            CuChain bridge = switch (call) {
                case "suspension().sag(11)" -> CuChain.suspension().sag(11);
                case "suspension().rise(15).sag(14).scene(\"gorge\")" -> CuChain.suspension().rise(15).sag(14).scene("gorge");
                case "cableStayed()" -> CuChain.cableStayed();
                case "cableStayed().stays(\"harp\", 8).scene(\"valley\")" -> CuChain.cableStayed().stays("harp", 8).scene("valley");
                default -> CuChain.cableStayed().rise(-12).stays("fan", 10).scene("gorge");
            };
            publishText(reporter, "1-java.txt", "CuChain." + call + ".svg();     // " + about + "\n");
            publishSvg(reporter, "2-picture--bridge.svg", bridge.svg());
            assertThat(bridge.svg()).contains("class=\"tower\"");
        }

        @Test
        @DisplayName("the figure: the marks a, s, h, 45°, the parabola beside the chain, the readings")
        void figure(TestReporter reporter) throws Exception {
            CuChain chain = CuChain.chain().span(100).length(140).scene("none").marks().parabola();
            publishText(reporter, "1-java.txt", """
                CuChain chain = CuChain.chain().span(100).length(140).scene("none").marks().parabola();
                chain.svg();
                chain.a(); chain.sag(); chain.lowest(); chain.angles(); chain.tension(0);
                """);
            publishSvg(reporter, "2-picture--chain-figure.svg", chain.svg());
            publishText(reporter, "3-readings.txt", String.format(Locale.ROOT,
                "a = %.3f, sag = %.3f, lowest = (%.3f, %.3f), angles = %.2f° and %.2f°, tension at the ends = %.3f, H = %.3f%n",
                chain.a(), chain.sag(), chain.lowest()[0], chain.lowest()[1], chain.angles()[0], chain.angles()[1],
                chain.tension(0), chain.horizontalTension()));
            CuChain bridge = CuChain.suspension().scene("none").rise(20).marks().parabola();
            publishText(reporter, "4-java.txt", "CuChain.suspension().scene(\"none\").rise(20).marks().parabola().svg();"
                + "     // the catenary of the same sag beside the parabola\n");
            publishSvg(reporter, "5-picture--suspension-figure.svg", bridge.svg());
            assertThat(chain.svg()).contains("aria-label=\"a\"").contains("aria-label=\"45°\"");
        }

        @ParameterizedTest(name = "links({0}): the slopes grow by w·l/H, it tends to the catenary")
        @CsvSource({"3", "6", "12", "40"})
        void links(int n, TestReporter reporter) throws Exception {
            CuChain chain = CuChain.chain().span(100).length(150).links(n).look(n <= 12 ? "chain" : "rope").scene("none").parabola();
            publishText(reporter, "1-java.txt", "CuChain.chain().span(100).length(150).links(" + n + ")"
                + (n <= 12 ? ".look(\"chain\")" : "") + ".scene(\"none\").parabola().svg();\n");
            publishSvg(reporter, "2-picture--chain-links-" + n + ".svg", chain.svg());
            assertThat(chain.joints()).hasSize(n + 1);
        }

        @Test
        @DisplayName("sway(): a gentle sway by CSS alone; it stands still with prefers-reduced-motion")
        void sway(TestReporter reporter) throws Exception {
            publishText(reporter, "1-java.txt", "CuChain.chain().look(\"footbridge\").scene(\"river\").sag(12).sway().svg();\n");
            String svg = CuChain.chain().look("footbridge").scene("river").sag(12).sway().svg();
            publishSvg(reporter, "2-picture--footbridge-sway.svg", svg);
            assertThat(svg).contains("prefers-reduced-motion");
        }

        @Test
        @DisplayName("the gallery: one JSON entry per picture (vars/var-chain.json)")
        @SuppressWarnings("unchecked")
        void gallery(TestReporter reporter) throws Exception {
            Map<String, Object> pictures = (Map<String, Object>) jsonObjFromFile(GALLERY.resolve("vars/var-chain.json").toFile())
                .get("pictures");
            for (Map.Entry<String, Object> e : pictures.entrySet()) {
                Map<String, Object> spec = (Map<String, Object>) e.getValue();
                publishText(reporter, "1-" + e.getKey() + ".json.txt", "cu.chainOf(" + CuChain.chainOf(spec) + ")\n" + spec + "\n");
                String svg = CuChain.chainOf(spec).svg();
                publishSvg(reporter, "2-picture--" + e.getKey() + ".svg", svg);
                assertThat(svg).isEqualTo(Files.readString(GALLERY.resolve("rendered/chain/" + e.getKey() + ".svg")).strip() + "\n");
            }
        }
    }
}
