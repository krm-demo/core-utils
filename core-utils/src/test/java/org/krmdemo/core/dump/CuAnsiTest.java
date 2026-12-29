package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.krmdemo.core.dump.CuAnsi.Color;
import org.krmdemo.core.dump.CuAnsi.Span;
import org.krmdemo.core.dump.CuAnsi.Style;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CuAnsiTest {

    static final String RED_FRAGMENT = "This is a \u001B[31mred fragment\u001B[39m of text";

    static Style fg(int index) {
        return Style.PLAIN.fg(Color.indexed(index));
    }

    @Test
    void redFragment_spans() {
        assertThat(CuAnsi.of(RED_FRAGMENT).lines()).containsExactly(List.of(
            new Span("This is a ", Style.PLAIN),
            new Span("red fragment", fg(1)),
            new Span(" of text", Style.PLAIN)));
    }

    @Test
    void redFragment_text() {
        assertThat(CuAnsi.strip(RED_FRAGMENT)).isEqualTo("This is a red fragment of text");
        assertThat(CuAnsi.of(RED_FRAGMENT)).hasToString("This is a red fragment of text");
    }

    @Test
    void redFragment_html() {
        assertThat(CuAnsi.of(RED_FRAGMENT).html())
            .startsWith("<pre class=\"cu-ansi cu-dump-theme-light\" style=\"background:#ffffff;color:#1f2328;")
            .endsWith(">This is a <span style=\"color:#cd3131\">red fragment</span> of text</pre>");
    }

    @Test
    void redFragment_htmlModes() {
        CuAnsi ansi = CuAnsi.of(RED_FRAGMENT);
        assertThat(ansi.theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_VARS)).html())
            .contains("<span style=\"color:var(--cu-ansi-1,#cd3131)\">red fragment</span>")
            .contains("background:var(--cu-dump-bg,#ffffff)");
        assertThat(ansi.theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).html())
            .isEqualTo("<pre class=\"cu-ansi cu-dump-theme-light\">This is a "
                + "<span class=\"cu-ansi-fg-1\">red fragment</span> of text</pre>");
    }

    @Test
    void darkTheme_choosesDarkPalette() {
        assertThat(CuAnsi.of(RED_FRAGMENT).palette()).isEqualTo(CuAnsi.Palette.LIGHT);
        CuAnsi dark = CuAnsi.of(RED_FRAGMENT).theme(DumpTheme.DARK);
        assertThat(dark.palette()).isEqualTo(CuAnsi.Palette.DARK);
        assertThat(dark.palette(CuAnsi.Palette.LIGHT).palette()).isEqualTo(CuAnsi.Palette.LIGHT);
        assertThat(dark.html()).contains("<span style=\"color:#cd3131\">red fragment</span>");
    }

    @Test
    void attributes_nestedAndReset() {
        String text = "\u001B[1mbold \u001B[3mand italic\u001B[22m only italic\u001B[0m plain";
        assertThat(CuAnsi.of(text).lines().getFirst()).containsExactly(
            new Span("bold ", Style.PLAIN.intensity(true, false)),
            new Span("and italic", Style.PLAIN.intensity(true, false).italic(true)),
            new Span(" only italic", Style.PLAIN.italic(true)),
            new Span(" plain", Style.PLAIN));
    }

    @Test
    void attributes_combinedInOneSequence() {
        Style style = CuAnsi.sgr(Style.PLAIN, "1;2;3;4;7;9;32;44");
        assertThat(style).isEqualTo(new Style(Color.indexed(2), Color.indexed(4),
            true, true, true, true, true, true));
        assertThat(CuAnsi.sgr(style, "22;23;24;27;29;39;49")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(style, "")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(Style.PLAIN, "4:0")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(Style.PLAIN, "4:3").underline()).isTrue();
        assertThat(CuAnsi.sgr(Style.PLAIN, "21").underline()).isTrue();
        assertThat(CuAnsi.sgr(Style.PLAIN, "5;8;10")).isEqualTo(Style.PLAIN);
    }

    /** the bar of a root right after its √ is one sign with it (a path from the tip of the √); other overlines are rects */
    @Test
    void overline_afterARootJoinsIt() {
        String root = CuAnsi.of("x = √\u001B[53m2gh\u001B[55m").svg();
        assertThat(root).containsPattern("<path d=\"M[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ "
            + "L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ Z\"");
        String plain = CuAnsi.of("x = \u001B[53m2gh\u001B[55m").svg();
        assertThat(plain).doesNotContainPattern("<path d=\"M[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ "
            + "L[0-9.]+ [0-9.]+ L[0-9.]+ [0-9.]+ Z\"");
        // the bar of the root lies higher than the tip of the √ and lower than an overline at the top of the cell
        java.util.regex.Matcher bar = java.util.regex.Pattern.compile(
            "<path d=\"M([0-9.]+) ([0-9.]+) L([0-9.]+) ([0-9.]+) L([0-9.]+) ([0-9.]+)").matcher(root);
        assertThat(bar.find()).isTrue();
        double tip = Double.parseDouble(bar.group(2));
        double top = Double.parseDouble(bar.group(4));
        assertThat(top).isLessThan(tip);
        java.util.regex.Matcher rect = java.util.regex.Pattern.compile("<rect x=\"[0-9.]+\" y=\"([0-9.]+)\" width=\"[0-9.]+\" "
            + "height=\"[0-9.]+\"/>").matcher(plain);
        assertThat(rect.find()).as("the overline of plain text").isTrue();
        assertThat(top).isGreaterThan(Double.parseDouble(rect.group(1)));
    }

    @Test
    void overline_onAndOff() {
        Style over = CuAnsi.sgr(Style.PLAIN, "53");
        assertThat(over.overline()).isTrue();
        assertThat(over).isEqualTo(new Style(null, null, false, false, false, false, false, false, true));
        assertThat(CuAnsi.sgr(over, "55")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(over, "0")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(over, "4;24").overline()).as("underline off keeps the overline").isTrue();
        // the constructor of the versions before overline
        assertThat(new Style(null, null, false, false, false, true, false, false).overline()).isFalse();
        assertThat(CuAnsi.of("√\u001B[53m1 + x²\u001B[55m").text()).isEqualTo("√1 + x²");
        assertThat(CuAnsi.of("√\u001B[53m1 + x²\u001B[55m").lines().getFirst()).containsExactly(
            new Span("√", Style.PLAIN), new Span("1 + x²", over));
    }

    @Test
    void brightColors() {
        assertThat(CuAnsi.sgr(Style.PLAIN, "91;102"))
            .isEqualTo(Style.PLAIN.fg(Color.indexed(9)).bg(Color.indexed(10)));
        assertThat(CuAnsi.sgr(Style.PLAIN, "47").background()).isEqualTo(Color.indexed(7));
    }

    @ParameterizedTest
    @CsvSource({
        "0, #000000", "1, #cd3131", "15, #a5a5a5",
        "16, #000000", "21, #0000ff", "196, #ff0000", "208, #ff8700", "231, #ffffff",
        "232, #080808", "244, #808080", "255, #eeeeee",
    })
    void colors256_hex(int index, String hex) {
        assertThat(Color.indexed(index).hex(CuAnsi.Palette.LIGHT)).isEqualTo(hex);
    }

    @Test
    void colors256_parsed() {
        assertThat(CuAnsi.sgr(Style.PLAIN, "38;5;208;48;5;236"))
            .isEqualTo(Style.PLAIN.fg(Color.indexed(208)).bg(Color.indexed(236)));
        assertThat(CuAnsi.sgr(Style.PLAIN, "38:5:208")).isEqualTo(Style.PLAIN.fg(Color.indexed(208)));
        assertThat(CuAnsi.of("\u001B[38;5;208morange").html())
            .contains("<span style=\"color:#ff8700\">orange</span>");
    }

    @Test
    void trueColor_parsed() {
        assertThat(CuAnsi.sgr(Style.PLAIN, "38;2;255;128;0;1"))
            .isEqualTo(Style.PLAIN.fg(Color.rgb(255, 128, 0)).intensity(true, false));
        assertThat(CuAnsi.sgr(Style.PLAIN, "48;2;1;2;3").background()).isEqualTo(Color.rgb(1, 2, 3));
        assertThat(CuAnsi.sgr(Style.PLAIN, "38:2:10:20:30").foreground()).isEqualTo(Color.rgb(10, 20, 30));
        assertThat(CuAnsi.sgr(Style.PLAIN, "38:2::10:20:30").foreground()).isEqualTo(Color.rgb(10, 20, 30));
        assertThat(CuAnsi.sgr(Style.PLAIN, "58;2;1;2;3;31")).isEqualTo(fg(1));
        assertThat(Color.rgb(300, -5, 16).hex(CuAnsi.Palette.DARK)).isEqualTo("#ff0010");
        // in CSS_VARS mode only the 16 colors become variables
        assertThat(CuAnsi.of("\u001B[38;2;255;128;0mx").theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_VARS)).html())
            .contains("<span style=\"color:#ff8000\">x</span>");
    }

    @Test
    void brokenSequences_areSafe() {
        assertThat(CuAnsi.sgr(Style.PLAIN, "38;5")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(Style.PLAIN, "38;2;1")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(Style.PLAIN, "38;7;31")).isEqualTo(fg(1));
        assertThat(CuAnsi.sgr(Style.PLAIN, "38")).isEqualTo(Style.PLAIN);
        assertThat(CuAnsi.sgr(Style.PLAIN, "x;31")).isEqualTo(fg(1));
        assertThat(CuAnsi.strip("cut \u001B[3")).isEqualTo("cut ");
        assertThat(CuAnsi.strip("cut \u001B")).isEqualTo("cut ");
        assertThat(CuAnsi.strip("osc \u001B]0;title")).isEqualTo("osc ");
    }

    @Test
    void otherSequences_areSkipped() {
        String text = "\u001B[2J\u001B[H\u001B[?25lAB\u001B[?2004hC"
            + "\u001B]0;window title\u0007D"
            + "\u001B]8;;https://example.org\u001B\\link\u001B]8;;\u001B\\"
            + "\u001B(BE\u001B7F\u001BPdcs\u001B\\G\u009B1mH\u0007";
        CuAnsi ansi = CuAnsi.of(text);
        assertThat(ansi.text()).isEqualTo("ABCDlinkEFGH");
        assertThat(ansi.lines().getFirst().getLast()).isEqualTo(new Span("H", Style.PLAIN.intensity(true, false)));
        // a private SGR-like sequence (ESC[>4;1m of xterm) does not change the style
        assertThat(CuAnsi.of("\u001B[>4;1mplain").lines().getFirst())
            .containsExactly(new Span("plain", Style.PLAIN));
    }

    @Test
    void lineEnds() {
        assertThat(CuAnsi.of("one\r\ntwo\nthree\r\n").text()).isEqualTo("one\ntwo\nthree");
        assertThat(CuAnsi.of("\u001B[32mone\r\ntwo\u001B[0m\r\n").lines()).containsExactly(
            List.of(new Span("one", fg(2))),
            List.of(new Span("two", fg(2))));
        assertThat(CuAnsi.of("").lines()).containsExactly(List.of());
        assertThat(CuAnsi.of("\n\n").text()).isEqualTo("\n");
    }

    @Test
    void carriageReturn_overwrites() {
        assertThat(CuAnsi.strip("progress 10%\rprogress 100%\n")).isEqualTo("progress 100%");
        assertThat(CuAnsi.strip("abcdef\rXY")).isEqualTo("XYcdef");
        assertThat(CuAnsi.of("abc\r\u001B[31mX").lines().getFirst())
            .containsExactly(new Span("X", fg(1)), new Span("bc", Style.PLAIN));
    }

    @Test
    void tabsAndBackspaces() {
        assertThat(CuAnsi.strip("a\tb")).isEqualTo("a       b");
        assertThat(CuAnsi.strip("12345678\tb")).isEqualTo("12345678        b");
        assertThat(CuAnsi.strip("abc\b\bX")).isEqualTo("aXc");
        assertThat(CuAnsi.strip("\b\bX")).isEqualTo("X");
        assertThat(CuAnsi.strip("bell\u0007\u007f")).isEqualTo("bell");
    }

    @Test
    void inverse_swapsColors() {
        assertThat(CuAnsi.of("\u001B[7mx").html()).contains("<span style=\"color:#ffffff;background:#1f2328\">x</span>");
        assertThat(CuAnsi.of("\u001B[7;31;42mx").html())
            .contains("<span style=\"color:#00bc00;background:#cd3131\">x</span>");
        assertThat(CuAnsi.of("\u001B[7mx").theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).html())
            .contains("<span class=\"cu-ansi-fg-bg cu-ansi-bg-fg\">x</span>");
    }

    @Test
    void html_attributesAndEscaping() {
        String html = CuAnsi.of("\u001B[1;2;3;4;9m<a & b>").html();
        assertThat(html).contains("<span style=\"font-weight:bold;opacity:0.6;font-style:italic;"
            + "text-decoration:underline line-through\">&lt;a &amp; b&gt;</span>");
        assertThat(CuAnsi.of("\u001B[4mu\u001B[24;9ms").html())
            .contains("<span style=\"text-decoration:underline\">u</span>")
            .contains("<span style=\"text-decoration:line-through\">s</span>");
        assertThat(CuAnsi.of("\u001B[53mo\u001B[55m \u001B[4;9;53mall").html())
            .contains("<span style=\"text-decoration:overline\">o</span>")
            .contains("<span style=\"text-decoration:overline underline line-through\">all</span>");
        CuAnsi classes = CuAnsi.of("\u001B[53;4mx").theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES));
        assertThat(classes.html()).contains("<span class=\"cu-ansi-underline cu-ansi-overline\">x</span>");
        assertThat(classes.styleSheet())
            .contains(".cu-ansi span.cu-ansi-overline{text-decoration:overline}")
            .contains(".cu-ansi span.cu-ansi-overline.cu-ansi-underline{text-decoration:overline underline}");
        assertThat(CuAnsi.of("\u001B[1;2;3;4;9;41mx").theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).html())
            .contains("<span class=\"cu-ansi-bg-1 cu-ansi-bold cu-ansi-dim cu-ansi-italic cu-ansi-underline "
                + "cu-ansi-strike\">x</span>");
    }

    @Test
    void htmlPage_withStyleSheetForClasses() {
        assertThat(CuAnsi.of(RED_FRAGMENT).htmlPage("a <page>"))
            .contains("<title>a &lt;page&gt;</title>").doesNotContain("<style>");
        CuAnsi classes = CuAnsi.of(RED_FRAGMENT).theme(DumpTheme.DARK.withMode(DumpTheme.Mode.CSS_CLASSES));
        assertThat(classes.htmlPage("page")).contains("<style>", ".cu-ansi .cu-ansi-fg-1{color:#cd3131;fill:#cd3131}");
        assertThat(classes.styleSheet())
            .startsWith(".cu-ansi{background:#0d1117;color:#e6edf3;fill:#e6edf3}")
            .contains(".cu-ansi span.cu-ansi-bg-9{background:#f14c4c}", ".cu-ansi rect.cu-ansi-bg-9{fill:#f14c4c}");
    }

    @Test
    void svg_isWellFormed() throws Exception {
        String text = "\u001B[1;31mbold red\u001B[0m \u001B[3;4;9;2;44mall\u001B[0m \u001B[7mrev\u001B[0m <&>";
        for (DumpTheme.Mode mode : DumpTheme.Mode.values()) {
            String svg = CuAnsi.of(text + "\n" + RED_FRAGMENT).theme(DumpTheme.DARK.withMode(mode))
                .terminal("$ ./demo.sh").svg();
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
            assertThat(svg).contains("aria-label=\"$ ./demo.sh\"",
                "<desc>bold red all rev &lt;&amp;&gt;\nThis is a red fragment of text</desc>");
            // without a skin, a caption: no window of any system (no three dots), but an outline
            assertThat(svg).doesNotContain("<circle").contains("stroke-opacity:0.3");
        }
    }

    @Test
    void svg_colorsAndAttributes() {
        String svg = CuAnsi.of("\u001B[1;31mB\u001B[0m\u001B[3mI\u001B[0m\u001B[4mU\u001B[0m\u001B[2mD\u001B[0m\u001B[44m ")
            .fontSize(10).svg();
        assertThat(svg)
            .contains("aria-label=\"terminal output\"", "rx=\"6\"")
            .contains("style=\"fill:#cd3131;stroke:#cd3131;stroke-width:0.40\"")
            .contains("transform=\"matrix(1 0 -0.2 1 ")
            .contains("style=\"opacity:0.6\"")
            .contains("style=\"fill:#0451a5\"/>")
            .doesNotContain("<circle");
        String classes = CuAnsi.of("\u001B[1;4;31;42mX").theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).svg();
        assertThat(classes)
            .contains("class=\"cu-ansi-bg-2\"/>")
            .contains("<g class=\"cu-ansi-fg-1 cu-ansi-bold cu-ansi-underline\"><use href=\"#cu-mono-14-58\"")
            .contains("<defs><path id=\"cu-mono-14-58\" d=\"M")
            .doesNotContainPattern("style=\"[^\"]*stroke:");
    }

    @Test
    void svg_overlineAtTheTopOfTheCell() {
        // SGR 53 without a √ before it: a rect over the text, like the underline under it (after a √, see
        // overline_afterARootJoinsIt)
        String over = CuAnsi.of("x\u001B[53m2gh\u001B[55m").fontSize(10).svg();
        String under = CuAnsi.of("x\u001B[4m2gh\u001B[24m").fontSize(10).svg();
        String plain = CuAnsi.of("√2gh").fontSize(10).svg();
        java.util.regex.Pattern bar = java.util.regex.Pattern.compile(
            "<rect x=\"([0-9.]+)\" y=\"([0-9.]+)\" width=\"([0-9.]+)\" height=\"0\\.70\"/>");
        assertThat(bar.matcher(plain).find()).isFalse();
        java.util.regex.Matcher o = bar.matcher(over);
        java.util.regex.Matcher u = bar.matcher(under);
        assertThat(o.find()).isTrue();
        assertThat(u.find()).isTrue();
        assertThat(o.group(1)).as("the same x").isEqualTo(u.group(1));
        assertThat(o.group(3)).as("the same width: three cells").isEqualTo(u.group(3));
        assertThat(Double.parseDouble(u.group(2)) - Double.parseDouble(o.group(2))).isCloseTo(10.5,
            org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    void svgDataUri_decodes() {
        CuAnsi ansi = CuAnsi.of(RED_FRAGMENT);
        String uri = ansi.svgDataUri();
        assertThat(uri).startsWith("data:image/svg+xml;base64,");
        assertThat(new String(Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1)), StandardCharsets.UTF_8))
            .isEqualTo(ansi.svg());
    }

    @Test
    void save_byExtension(@TempDir Path dir) throws Exception {
        CuAnsi ansi = CuAnsi.of(RED_FRAGMENT);
        assertThat(Files.readString(ansi.save(dir.resolve("a/out.svg")))).isEqualTo(ansi.svg());
        assertThat(Files.readString(ansi.save(dir.resolve("out.html")))).isEqualTo(ansi.htmlPage("out.html"));
        assertThat(Files.readString(ansi.save(dir.resolve("out.txt")))).isEqualTo(ansi.text() + "\n");
    }

    @Test
    void wrongArguments() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.of("x").fontSize(0));
        assertThatIllegalArgumentException().isThrownBy(() -> Color.indexed(256));
        assertThatIllegalArgumentException().isThrownBy(() -> new CuAnsi.Palette("p", List.of("#000000")));
        assertThat(CuAnsi.of("x").terminal(null).svg()).contains("aria-label=\"terminal output\"").doesNotContain("<circle");
    }

    @Test
    void dumpUtils_shortcuts() {
        assertThat(DumpUtils.ansi(RED_FRAGMENT).text()).isEqualTo("This is a red fragment of text");
        assertThat(DumpUtils.ansiStrip(RED_FRAGMENT)).isEqualTo("This is a red fragment of text");
        assertThat(DumpUtils.ansiToHtml(RED_FRAGMENT)).isEqualTo(CuAnsi.of(RED_FRAGMENT).html());
        assertThat(DumpUtils.ansiToSvg(RED_FRAGMENT)).isEqualTo(CuAnsi.of(RED_FRAGMENT).svg());
    }

    // ------------------------------------------- cursor moves -------------------------------------------

    @Test
    void wideAndCombiningCharacters_takeTheirCells() {
        // a wide character takes two cells: going back two columns lands on it
        assertThat(CuAnsi.of("中文!\u001B[3DX").text()).isEqualTo("中X!");
        assertThat(CuAnsi.of("中文").lines().getFirst().getFirst().length()).isEqualTo(4);
        // a combining mark stays with its letter and takes no cell
        assertThat(CuAnsi.of("e\u0301x\u001B[1DY").text()).isEqualTo("e\u0301Y");
        // the SVG is as wide as the cells: four columns of 中文, not two
        CuAnsi wide = CuAnsi.of("中文");
        CuAnsi narrow = CuAnsi.of("ab");
        assertThat(svgWidth(wide.svg())).isGreaterThan(svgWidth(narrow.svg()));
    }

    private static double svgWidth(String svg) {
        return Double.parseDouble(svg.replaceFirst("(?s).*?<svg[^>]* width=\"([0-9.]+)\".*", "$1"));
    }

    @Test
    void cast_ofAsciinemaWrapsAtItsWidthAndPositionsInItsWindow() {
        String header = "{\"version\": 2, \"width\": 10, \"height\": 3}\n";
        // a line longer than the terminal wraps, as the terminal showed it
        assertThat(CuAnsi.cast(header + "[0.1, \"o\", \"0123456789abc\\r\\n\"]\n").text())
            .isEqualTo("0123456789\nabc");
        // after 5 lines the window of 3 lines starts at line 3: ESC[1;1H goes there, not to line 1
        assertThat(CuAnsi.cast(header + "[0.1, \"o\", \"1\\r\\n2\\r\\n3\\r\\n4\\r\\n5\"]\n"
            + "[0.2, \"o\", \"\\u001b[1;1HX\"]\n").text()).isEqualTo("1\n2\nX\n4\n5");
        // a recording of th-tool record read a pipe: its lines stay as long as they were
        String piped = "{\"version\": 2, \"width\": 10, \"height\": 3, \"env\": {\"TH_TOOL_SKIN\": \"plain\"}}\n";
        assertThat(CuAnsi.cast(piped + "[0.1, \"o\", \"0123456789abc\\n\"]\n").text()).isEqualTo("0123456789abc");
    }

    @Test
    void cursorMoves_redrawLinesLikeProgressBars() {
        // \r and erase in line: a percentage that counts up
        assertThat(CuAnsi.of("50%\r\u001B[K100%\n").text()).isEqualTo("100%");
        // npm/pip style: one line up, erase it, write it again
        assertThat(CuAnsi.of("a\nprogress 1\n\u001B[1A\u001B[2Kprogress 2\ndone").text()).isEqualTo("a\nprogress 2\ndone");
        // back, forward, to a column
        assertThat(CuAnsi.of("abcdef\u001B[3Dxy\u001B[1Gz\u001B[2Cq").text()).isEqualTo("zbcqyf");
        // a position (row;column), and erase below
        assertThat(CuAnsi.of("one\ntwo\nthree\u001B[2;1HTWO\u001B[J").text()).isEqualTo("one\nTWO");
        // Gradle --console=rich: a progress area under the output, redrawn, erased at the end
        String gradle = "\n\u001B[1A\u001B[1m<===> 50% EXECUTING\u001B[m\u001B[19D\u001B[1B"
            + "\u001B[1A\u001B[1m<=====> 100% EXECUTING\u001B[m\u001B[0K\u001B[22D\u001B[1B"
            + "\u001B[1A\u001B[0K\nBUILD SUCCESSFUL\n\u001B[0K\n";
        assertThat(CuAnsi.of(gradle).text()).isEqualTo("\nBUILD SUCCESSFUL");
        // the screen of each step of a recording: the progress line changed in place
        CuAnsi played = CuAnsi.cast("""
            {"version": 2, "width": 80, "height": 24}
            [0.1, "o", "\\u001b[1m10%\\u001b[m"]
            [0.5, "o", "\\r\\u001b[K\\u001b[1m90%\\u001b[m"]
            [0.9, "o", "\\r\\u001b[Kdone\\n"]
            """);
        assertThat(played.stepTimes()).hasSize(3);
        assertThat(played.text()).isEqualTo("done");
        assertThat(played.svg()).as("the movie starts with the first output and ends with the last one")
            .contains("data-steps=\"0.00 0.40 0.80\" data-duration=\"0.80\"");
    }

    // ----------------------------------------------- skins -----------------------------------------------

    @Test
    void skins_everyOneDrawsItsWindowLightAndDark() {
        CuAnsi ansi = CuAnsi.of("\u001B[31mred\u001B[0m ✓ 中").terminal("~/project");
        for (TerminalSkin skin : TerminalSkin.values()) {
            for (DumpTheme theme : List.of(DumpTheme.LIGHT, DumpTheme.DARK)) {
                String svg = ansi.skin(skin).theme(theme).svg();
                assertThat(svg).as(skin + " " + theme.name()).contains("data-skin=\"" + skin.id + "\"")
                    .doesNotContain("<text");
                // every window rasterizes: no arcs, no fonts
                assertThat(org.krmdemo.core.plot.SvgRaster.png(svg, 1)).as(skin + " png").isNotEmpty();
            }
        }
        // the consoles of Windows are black in both themes; the title bar follows the theme
        assertThat(ansi.skin(TerminalSkin.WINDOWS_CMD).svg()).contains("fill:#0c0c0c", "style=\"fill:#ffffff\"",
            "#c50f1f");
        assertThat(ansi.skin(TerminalSkin.WINDOWS_CMD).theme(DumpTheme.DARK).svg()).contains("style=\"fill:#202020\"");
        assertThat(ansi.skin(TerminalSkin.WINDOWS_TERMINAL).palette().name()).isEqualTo("campbell");
        // the web consoles: an address bar; the Red Hat one has a navigation strip, so its text starts further right
        assertThat(ansi.skin(TerminalSkin.UBUNTU_WEB).theme(DumpTheme.DARK).svg()).contains("fill:#300a24");
        assertThat(ansi.skin(TerminalSkin.UBUNTU_WEB).palette().name()).isEqualTo("tango");
        String ubuntu = ansi.skin(TerminalSkin.UBUNTU_WEB).svg();
        String rhel = ansi.skin(TerminalSkin.RHEL_WEB).svg();
        assertThat(firstUseX(rhel)).isGreaterThan(firstUseX(ubuntu));
        // none: no window, no bar even with a title, square corners
        String none = ansi.skin(TerminalSkin.NONE).svg();
        assertThat(none).doesNotContain("rx=", "#ff5f57");
    }

    /** the x of the first letter of the text (after the window, whose title is drawn as one path) */
    private static double firstUseX(String svg) {
        String g = svg.substring(svg.indexOf("<g class=\"cu-ansi\""));
        return Double.parseDouble(g.replaceFirst("(?s).*?<use [^>]*x=\"([0-9.]+)\".*", "$1"));
    }

    @Test
    void skin_auto_bySystem() {
        java.util.Map<String, String> none = java.util.Map.of();
        assertThat(TerminalSkin.auto("Mac OS X", none, "")).isEqualTo(TerminalSkin.MACOS);
        assertThat(TerminalSkin.auto("Windows 11", none, "")).isEqualTo(TerminalSkin.WINDOWS_CMD);
        assertThat(TerminalSkin.auto("Windows 11", java.util.Map.of("WT_SESSION", "x"), ""))
            .isEqualTo(TerminalSkin.WINDOWS_TERMINAL);
        assertThat(TerminalSkin.auto("Linux", none, "NAME=\"Ubuntu\"\nID=ubuntu\nID_LIKE=debian\n"))
            .isEqualTo(TerminalSkin.UBUNTU_WEB);
        assertThat(TerminalSkin.auto("Linux", none, "ID=\"rocky\"\nID_LIKE=\"rhel centos fedora\"\n"))
            .isEqualTo(TerminalSkin.RHEL_WEB);
        assertThat(TerminalSkin.auto("Linux", none, "ID=\"rhel\"\n")).isEqualTo(TerminalSkin.RHEL_WEB);
        assertThat(TerminalSkin.auto("Linux", none, "")).isEqualTo(TerminalSkin.UBUNTU_WEB);
        assertThat(TerminalSkin.auto("FreeBSD", none, "")).isEqualTo(TerminalSkin.PLAIN);
        assertThat(TerminalSkin.auto()).isNotNull();
    }

    @Test
    void cast_marksSpeedIdleLimitAndTheLastScreenInColors() {
        String rec = String.join("\n",
            "{\"version\": 2, \"width\": 40, \"height\": 5, \"idle_time_limit\": 3}",
            "[0.5, \"o\", \"\\u001b[1;32mone\\u001b[0m\\r\\n\"]",
            "[0.5, \"m\", \"one\"]",
            "[8.5, \"o\", \"\\u001b[38;5;208mtwo\\u001b[0m \\u001b[48;2;1;2;3mthree\\u001b[0m\\r\\n\"]",
            "[8.5, \"m\", \"two\"]", "");
        CuAnsi ansi = CuAnsi.cast(rec);
        // from the first output; the long pause is shortened to the idle limit of the header; the markers keep their moments
        assertThat(ansi.stepTimes()).containsExactly(0.0, 3.0);
        assertThat(ansi.marks()).containsExactly(new CuAnsi.Mark(0.0, "one"), new CuAnsi.Mark(3.0, "two"));
        // another idle limit, and twice as fast
        assertThat(CuAnsi.cast(rec, 1).stepTimes()).containsExactly(0.0, 1.0);
        CuAnsi fast = ansi.speed(2);
        assertThat(fast.stepTimes()).containsExactly(0.0, 1.5);
        assertThat(fast.marks()).extracting(CuAnsi.Mark::time).containsExactly(0.0, 1.5);
        assertThat(ansi.speed(1)).isSameAs(ansi);
        assertThatThrownBy(() -> ansi.speed(0)).hasMessageContaining("from 0.1 to 100");
        assertThatThrownBy(() -> CuAnsi.cast(rec, -1)).hasMessageContaining("idle limit");
        // line by line has no markers: they belong to the real timing
        assertThat(ansi.typed(0.4).marks()).isEmpty();
        // the player lists the markers as chapters that jump to their moments
        assertThat(ansi.htmlPlayer("x")).contains("<ol class=\"cu-chapters\">",
            "<a href=\"#t=0.00\" data-t=\"0.00\">0.0 s</a>one</li>", "<a href=\"#t=3.00\" data-t=\"3.00\">3.0 s</a>two");
        assertThat(CuAnsi.of("x").marks()).isEmpty();
        // the last screen with SGR sequences: bold green, 256 colors, a 24-bit background
        assertThat(ansi.ansiText()).isEqualTo("\u001B[0;1;32mone\u001B[0m\n\u001B[0;38;5;208mtwo\u001B[0m "
            + "\u001B[0;48;2;1;2;3mthree\u001B[0m");
        assertThat(CuAnsi.of("\u001B[2;3;4;7;9;91;104mx").ansiText()).isEqualTo("\u001B[0;2;3;4;7;9;91;104mx\u001B[0m");
        assertThat(CuAnsi.of("plain\n").ansiText()).isEqualTo("plain");
    }

    @Test
    void skin_macos() {
        CuAnsi ansi = CuAnsi.of("\u001B[31mred\u001B[0m and \u001B[34mblue\u001B[0m").skin(TerminalSkin.MACOS);
        assertThat(ansi.palette().name()).isEqualTo("macos");
        String svg = ansi.svg();
        // the window is drawn without a title too: three circles, the bar, black on white, its own red
        assertThat(svg).contains("data-skin=\"macos\"", "style=\"fill:#ff5f57\"", "style=\"fill:#ececec\"",
            "style=\"fill:#ffffff;stroke:#c9c9c9", "#990000").doesNotContain("<text");
        assertThat(ansi.theme(DumpTheme.DARK).svg()).contains("style=\"fill:#1e1e1e;stroke:#000000", "style=\"fill:#383838\"");
        // with a title, drawn as paths; the picture rasterizes
        assertThat(org.krmdemo.core.plot.SvgRaster.png(ansi.terminal("$ ls").svg(), 1)).isNotEmpty();
        // the plain skin is today's frame, and no skin keeps the picture without data-skin
        assertThat(CuAnsi.of("x").skin(TerminalSkin.PLAIN).svg()).contains("data-skin=\"plain\"").doesNotContain("#ff5f57");
        assertThat(CuAnsi.of("x").svg()).doesNotContain("data-skin");
        assertThat(TerminalSkin.byId("MacOS")).contains(TerminalSkin.MACOS);
        assertThat(TerminalSkin.byId("nope")).isEmpty();
    }

    @Test
    void cast_keepsTheSkinTheThemeAndTheTitleOfThToolRecord() {
        CuAnsi ansi = CuAnsi.cast("""
            {"version": 2, "width": 80, "height": 24, "title": "$ make", "env": {"TH_TOOL_SKIN": "macos", "TH_TOOL_THEME": "dark"}}
            [0.1, "o", "ok\\n"]
            """);
        assertThat(ansi.skin()).isEqualTo(TerminalSkin.MACOS);
        assertThat(ansi.svg()).contains("aria-label=\"$ make\"", "fill:#1e1e1e");
        // a recording of asciinema keeps the picture it had
        assertThat(CuAnsi.cast("{\"version\": 2, \"width\": 80, \"height\": 24, \"title\": \"t\"}\n[0.1, \"o\", \"ok\"]\n").skin())
            .isNull();
    }

    // ------------------------------------------------ player ------------------------------------------------

    @Test
    void htmlPlayer_onePageWithTheAnimatedSvgAndControls() {
        CuAnsi rec = CuAnsi.cast("""
            {"version": 2, "width": 80, "height": 24}
            [0.1, "o", "one\\n"]
            [0.6, "o", "two\\n"]
            """);
        String page = rec.htmlPlayer("demo <rec>");
        assertThat(page).startsWith("<!DOCTYPE html>").contains("<title>demo &lt;rec&gt;</title>");
        assertThat(page.split("<svg ", -1)).hasSize(2);
        assertThat(page).contains("data-steps=\"0.00 0.50\"", "onfinish", "class=\"cu-play\"", "type=\"range\"", "class=\"cu-mode\"",
            "getAnimations({subtree: true})", "prefers-reduced-motion");
        assertThat(java.util.regex.Pattern.compile("https?://(?!www\\.w3\\.org/)").matcher(page).find()).isFalse();
        // a still text has no player: its page
        assertThat(CuAnsi.of("x").htmlPlayer("t")).isEqualTo(CuAnsi.of("x").htmlPage("t"));
    }
}
