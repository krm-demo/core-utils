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
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.StringBuilderOut;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.plot.CuGlobe;
import org.krmdemo.core.plot.CuPlot;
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
 * The report is a page to scroll: GitHub Pages {@code /main/th-tool/demo/}. Change a color, a font or a label,
 * push, scroll: every case shows the change. Run them alone with {@code ./gradlew :th-tool:demoTest demoHtml}.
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

            // the text forms show the same symbols as plain(), once the bars are taken away (U+0305, SGR, the ‾ line)
            // and the parentheses that plain() puts around a radicand
            for (String form : List.of(latex.overline(), latex.ansi(), latex.twoLine())) {
                String symbols = form.replace("\u0305", "").replaceAll("\u001B\\[[0-9;]*m", "")
                    .replaceAll("(?m)^[‾ ]*\n", "");
                assertThat(symbols.replaceAll("[()]", "")).isEqualTo(latex.plain().replaceAll("[()]", ""));
            }
            // a root has its bar in every new form, and the terminal picture of ansi() draws it
            if (latex.source().contains("\\sqrt")) {
                assertThat(latex.overline()).contains("\u0305");
                assertThat(latex.ansi()).contains("\u001B[53m", "\u001B[55m");
                assertThat(latex.twoLine()).contains("‾\n");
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
            "ls-color,     'ls --color=always -C | th-tool record --skin macos -o ls-color.png'"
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
}
