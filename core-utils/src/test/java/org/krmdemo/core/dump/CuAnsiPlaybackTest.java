package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.plot.SvgRaster;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * {@link CuAnsi} played back: asciinema recordings and {@link CuAnsi#typed(double)}, as SVG animated by CSS.
 */
class CuAnsiPlaybackTest {

    /** "$ make" typed, a progress bar rewritten twice with \r, then a result */
    static final String CAST = """
        {"version": 2, "width": 40, "height": 4, "title": "demo"}
        [0.3, "o", "$ "]
        [0.6, "o", "m"]
        [0.7, "o", "a"]
        [0.8, "o", "k"]
        [0.9, "o", "e"]
        [1.2, "o", "\\r\\n"]
        [1.5, "o", "building \\u001b[33m 10%\\u001b[0m"]
        [2.0, "o", "\\rbuilding \\u001b[33m 60%\\u001b[0m"]
        [2.5, "o", "\\rbuilding \\u001b[32m100%\\u001b[0m\\r\\n"]
        [2.6, "i", "q"]
        [3.0, "o", "\\u001b[1;32mPASS\\u001b[0m 12 tests\\r\\n"]
        """;

    @Test
    void castIsPlayedBack() {
        assertThat(CuAnsi.isCast(CAST)).isTrue();
        assertThat(CuAnsi.isCast("plain text")).isFalse();
        assertThat(CuAnsi.isCast("{\"version\": 1}")).isFalse();
        CuAnsi cast = CuAnsi.cast(CAST);
        assertThat(cast.animated()).isTrue();
        assertThat(cast.text()).as("text and HTML show the last screen").isEqualTo("$ make\nbuilding 100%\nPASS 12 tests");
        assertThat(cast.duration()).as("from the first output (0.3 s) to the last one (3 s): nothing before or after")
            .isEqualTo(2.7);

        String svg = cast.svg();
        wellFormed(svg);
        assertThat(svg).doesNotContain("<text", "<script", "<animate");
        assertThat(svg).contains("step-end 1 forwards").doesNotContain("infinite").containsPattern("@media \\(prefers-reduced-motion: reduce\\)\\{#cu-\\w+ \\.cu-ansi g\\{animation:none\\}\\}");
        // the first line: "$ ", "$ m", "$ ma", "$ mak", "$ make"; the second: 10%, 60%, 100%; the third: PASS
        assertThat(count(svg, "<g class=\"cu-k")).isEqualTo(5 + 3 + 1);
        assertThat(count(svg, " cu-z\">")).as("hidden where nothing plays: all but the last versions").isEqualTo(4 + 2);
        assertThat(svg).contains("-cu-k0{0.00%{opacity:1}11.11%{opacity:0}100%{opacity:0}}")
            .as("'$ make' from 0.6 s of 2.7 s to the end").contains("{0%{opacity:0}22.22%{opacity:1}100%{opacity:1}}");
        assertThat(svg).containsPattern("animation:cu-\\w+-cu-k0 2.70s step-end 1 forwards");
    }

    @Test
    void loopIsAnOption() {
        CuAnsi once = CuAnsi.cast(CAST);
        assertThat(once.loops()).as("by default it plays once and stops on the last screen").isFalse();
        assertThat(once.loop(false)).isSameAs(once);
        CuAnsi loop = once.loop(true);
        assertThat(loop.loops()).isTrue();
        assertThat(loop.duration()).as("the last screen held, then again").isEqualTo(2.7 + CuAnsi.HOLD);
        assertThat(loop.speed(2).typed(0.5).loops()).as("kept by speed and typed").isTrue();
        assertThat(loop.svg()).contains("step-end infinite", "data-loop=\"true\"").doesNotContain("forwards");
        assertThat(once.svg()).doesNotContain("data-loop");
        assertThat(new String(loop.gif(1, false), java.nio.charset.StandardCharsets.ISO_8859_1)).contains("NETSCAPE2.0");
        assertThat(new String(once.gif(1, false), java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain("NETSCAPE2.0");
        assertThat(loop.htmlPlayer("x")).contains("svg.dataset.loop");
    }

    @Test
    void stillAndPicture() {
        CuAnsi cast = CuAnsi.cast(CAST);
        CuAnsi still = cast.still();
        assertThat(still.animated()).isFalse();
        assertThat(still.duration()).isZero();
        assertThat(still.svg()).doesNotContain("@keyframes").isEqualTo(CuAnsi.of(
            "$ make\nbuilding \u001b[32m100%\u001b[0m\n\u001b[1;32mPASS\u001b[0m 12 tests").svg());
        assertThat(SvgRaster.png(cast.svg(), 1)).as("the animated SVG draws as a picture too").isNotEmpty();
    }

    @Test
    void version3AndIdleTime() {
        String v3 = """
            {"version": 3, "term": {"cols": 20, "rows": 2}, "idle_time_limit": 1}
            [0.5, "o", "one\\r\\n"]
            [10, "o", "two\\r\\n"]
            [0.5, "m", "marker"]
            [0.25, "o", "three"]
            """;
        CuAnsi cast = CuAnsi.cast(v3);
        assertThat(cast.text()).isEqualTo("one\ntwo\nthree");
        assertThat(cast.duration()).as("times since the previous event, from the first output; the pause of 10 s cut to 1 s, the marker counts")
            .isEqualTo(1 + 0.75);
        String v2 = """
            {"version": 2, "width": 20, "height": 2}
            [0.5, "o", "one\\r\\n"]
            [9.5, "o", "two"]
            """;
        assertThat(CuAnsi.cast(v2).duration()).as("2 s at most without idle_time_limit").isEqualTo(2.0);
    }

    @Test
    void keysCloseTogetherAreOneStep() {
        String fast = """
            {"version": 2, "width": 20, "height": 1}
            [1.00, "o", "a"]
            [1.01, "o", "b"]
            [1.02, "o", "c"]
            """;
        String svg = CuAnsi.cast(fast).svg();
        assertThat(count(svg, "<g class=\"cu-k")).isOne();
    }

    @Test
    void typed() {
        CuAnsi typed = CuAnsi.of("\u001B[32mPASS\u001B[0m 12\n\u001B[31mFAIL\u001B[0m 1\nSKIP 2").typed(0.5);
        assertThat(typed.animated()).isTrue();
        assertThat(typed.duration()).as("the last line is the end").isEqualTo(1.0);
        String svg = typed.svg();
        wellFormed(svg);
        assertThat(count(svg, "<g class=\"cu-k")).isEqualTo(3);
        assertThat(svg).doesNotContain(" cu-z\"").as("every line stays once it is there")
            .contains("-cu-k0{0.00%{opacity:1}100%{opacity:1}}", "{0%{opacity:0}50.00%{opacity:1}100%{opacity:1}}");
        assertThat(typed.text()).isEqualTo("PASS 12\nFAIL 1\nSKIP 2");
        assertThat(CuAnsi.of("").typed(1).animated()).as("nothing to play").isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.of("x").typed(0)).withMessageContaining("more than 0 and at most 60");
        assertThat(typed.theme(DumpTheme.DARK).terminal("$ test").animated()).as("kept by the other options").isTrue();
    }

    @Test
    void errors() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.cast("just text"))
            .withMessageContaining("not an asciicast");
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.cast("{\"version\": 2}\n[1, \"o\"]"))
            .withMessageContaining("line 2").withMessageContaining("[time, code, data]");
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.cast("{\"version\": 2}\nnot json"))
            .withMessageContaining("line 2: not JSON");
        StringBuilder huge = new StringBuilder("{\"version\": 2}\n");
        for (int i = 0; i <= CuAnsi.MAX_STEPS; i++) {
            huge.append('[').append(i * 0.1).append(", \"o\", \"\\r").append(i).append("\"]\n");
        }
        assertThatIllegalArgumentException().isThrownBy(() -> CuAnsi.cast(huge.toString()))
            .withMessageContaining("at most are drawn");
    }

    @Test
    void dumpUtilsKnowsARecording() {
        assertThat(DumpUtils.ansi(CAST).animated()).isTrue();
        assertThat(DumpUtils.ansi("\u001B[31mred\u001B[0m").animated()).isFalse();
    }

    private static int count(String text, String part) {
        Matcher m = Pattern.compile(Pattern.quote(part)).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    private static void wellFormed(String svg) {
        try {
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new AssertionError("not well-formed XML", ex);
        }
    }
}
