package org.krmdemo.core.text;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * {@link CuBanner} and {@link FigFont}. The golden files in {@code banner/} were made by pyfiglet 1.0.4 (a port of
 * figlet 2.2.5) from the same fonts, with the spaces at the ends of the lines and the empty lines above and below
 * removed: so the layout of FIGlet is checked against another implementation, not against itself.
 */
public class CuBannerTest {

    static final Map<String, String> WORDS = Map.of(
        "hello", "Hello", "th-tool", "th-tool", "core-utils", "core-utils", "wordmark", "[( th-tool )]");

    static Stream<Arguments> goldens() {
        return FigFont.BUNDLED.stream().flatMap(font -> WORDS.keySet().stream().sorted().map(key -> Arguments.of(font, key)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("goldens")
    void sameAsFiglet(String font, String key) throws IOException {
        String expected;
        try (InputStream in = getClass().getResourceAsStream("banner/" + font + "-" + key + ".txt")) {
            assertThat(in).as("golden file %s-%s.txt", font, key).isNotNull();
            expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").stripTrailing();
        }
        assertThat(CuBanner.banner(WORDS.get(key), font).text()).isEqualTo(expected);
    }

    @Test
    void helloInStandard() {
        // the well-known output of `figlet Hello`
        assertThat(CuBanner.banner("Hello").lines()).containsExactly(
            " _   _      _ _",
            "| | | | ___| | | ___",
            "| |_| |/ _ \\ | |/ _ \\",
            "|  _  |  __/ | | (_) |",
            "|_| |_|\\___|_|_|\\___/");
    }

    @Test
    void styles() {
        assertThat(CuBanner.bannerStyles()).containsExactly("classic", "wordmark", "neon", "compact");
        CuBanner.STYLES.values().forEach(style -> assertThat(CuBanner.bannerFonts()).contains(style.font()));
        assertThat(CuBanner.banner("Hi").gradient("red").style("classic").ansi()).isEqualTo(CuBanner.banner("Hi").text());
        assertThat(CuBanner.banner("Hi").style("WORDMARK").ansi())
            .isEqualTo(CuBanner.banner("Hi", "slant").gradient("krm").ansi());
        assertThat(CuBanner.banner("Hi").style("neon").ansi()).isEqualTo(CuBanner.banner("Hi", "big").gradient("rainbow").ansi());
        assertThat(CuBanner.banner("Hi").style("compact").text()).isEqualTo(CuBanner.banner("Hi", "small").text());
        assertThat(CuBanner.banner("core utils").width(20).style("compact").lines())
            .allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(20));
        assertThatIllegalArgumentException().isThrownBy(() -> CuBanner.banner("x").style("noen"))
            .withMessageContaining("classic, wordmark, neon, compact");
    }

    @Test
    void fonts() {
        assertThat(CuBanner.bannerFonts()).containsExactly("standard", "small", "slant", "big");
        assertThat(FigFont.of("STANDARD").height()).isEqualTo(6);
        assertThat(FigFont.of("small").height()).isEqualTo(5);
        assertThat(FigFont.of("standard")).isSameAs(FigFont.of("standard"));
        assertThat(FigFont.of("standard").has('Ä')).isTrue();
        assertThat(FigFont.of("standard").has(0x100)).isTrue();   // a code-tagged character: Latin Extended-A
        assertThatIllegalArgumentException().isThrownBy(() -> FigFont.of("banner3"))
            .withMessage("no FIGlet font 'banner3'; the fonts are: standard, small, slant, big");
        assertThat(CuBanner.banner("x", "slant").fontName()).isEqualTo("slant");
    }

    /** a tiny font with one-line characters: two columns each, the hardblank '$' */
    static FigFont tiny(int oldLayout, String fullLayout) {
        StringBuilder sb = new StringBuilder("flf2a$ 1 1 4 " + oldLayout + " 1" + (fullLayout == null ? "" : " 0 " + fullLayout) + "\n");
        sb.append("a comment\n");
        for (int c = 32; c <= 126; c++) {
            String glyph = switch (c) {
                case ' ' -> "$$";
                case 'A' -> "/\\";
                case 'B' -> "||";
                case 'C' -> "|_";
                case 'D' -> "[]";
                case 'E' -> ">x";
                default -> "" + (char) c + (char) c;
            };
            sb.append(glyph).append("@@\n");
        }
        return FigFont.parse("tiny", sb.toString());
    }

    @Test
    void layouts() {
        assertThat(tiny(-1, null).render("BB")).containsExactly("||||");           // full width
        assertThat(tiny(0, null).render("BB")).containsExactly("||||");            // kerning: nothing to remove
        assertThat(tiny(1, null).render("BB")).containsExactly("|||");             // equal characters
        assertThat(tiny(1, null).render("AB")).containsExactly("/\\||");           // no rule for \ and |
        assertThat(tiny(4, null).render("AB")).containsExactly("/\\|");            // hierarchy: | is below \
        assertThat(tiny(4, null).render("BA")).containsExactly("|/\\");            // ... in either order
        assertThat(tiny(2, null).render("CB")).containsExactly("|||");             // low line: _ under |
        assertThat(tiny(8, null).render("DD")).containsExactly("[|]");             // ][ is a pair
        assertThat(tiny(16, null).render("AA")).containsExactly("/Y\\");           // \/ is a big Y
        assertThat(tiny(0, "128").render("AB")).containsExactly("/||");            // universal: the later one wins
        assertThat(tiny(1, null).render("A A")).containsExactly("/\\  /\\");       // the hardblank is a space
        assertThat(tiny(32 | 1, null).render("  ")).containsExactly("   ");        // hardblanks smushed
    }

    @Test
    void smushOfFigletC() {
        FigFont standard = FigFont.of("standard");   // rules 1-4 and smushing (24463)
        assertThat(standard.smush('|', '|', 5, 5)).isEqualTo('|');
        assertThat(standard.smush('_', '/', 5, 5)).isEqualTo('/');
        assertThat(standard.smush('|', ')', 5, 5)).isEqualTo(')');
        assertThat(standard.smush('[', ']', 5, 5)).isEqualTo('|');
        assertThat(standard.smush('/', '\\', 5, 5)).isEqualTo((char) 0);   // rule 5 is off in standard
        assertThat(standard.smush('|', '|', 1, 5)).isEqualTo((char) 0);    // a narrow character never overlaps
        assertThat(standard.smush(' ', 'x', 1, 1)).isEqualTo('x');
    }

    @Test
    void notAFont() {
        assertThatIllegalArgumentException().isThrownBy(() -> FigFont.parse("x.flf", "hello"))
            .withMessageContaining("not a FIGlet font");
        assertThatIllegalArgumentException().isThrownBy(() -> FigFont.parse("x.flf", "flf2a$ 6 5"))
            .withMessageContaining("fewer than 6 fields");
        assertThatIllegalArgumentException().isThrownBy(() -> FigFont.parse("x.flf", "flf2a$ six 5 16 15 1"))
            .withMessageContaining("not a number");
    }

    @Test
    void missingCharactersAreLeftOut() {
        assertThat(CuBanner.banner("H世i").text()).isEqualTo(CuBanner.banner("Hi").text());
        assertThat(CuBanner.banner("").lines()).isEmpty();
    }

    @Test
    void linesAndWrapping() {
        String two = CuBanner.banner("ab\ncd", "small").text();
        assertThat(two).startsWith(CuBanner.banner("ab", "small").text() + "\n")
            .endsWith("\n" + CuBanner.banner("cd", "small").text());
        assertThat(CuBanner.banner("ab\ncd", "small").lines()).hasSize(9);   // 5 + 5, the empty line below cd removed

        CuBanner wide = CuBanner.banner("core utils", "small");
        int full = wide.lines().stream().mapToInt(String::length).max().orElseThrow();
        CuBanner wrapped = wide.width(full - 1);
        assertThat(wrapped.lines()).allSatisfy(line -> assertThat(line.length()).isLessThan(full));
        assertThat(wrapped.text()).startsWith(CuBanner.banner("core", "small").text());
        assertThat(wide.width(12).lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(12));
        assertThat(wide.width(0).text()).isEqualTo(wide.text());
        assertThatIllegalArgumentException().isThrownBy(() -> wide.width(-1));
    }

    @Test
    void colors() {
        CuBanner plain = CuBanner.banner("Hi", "small");
        assertThat(plain.ansi()).isEqualTo(plain.text());
        assertThat(plain.toString()).isEqualTo(plain.text());

        CuBanner red = plain.color("red");
        assertThat(red.colors()).containsExactly("#e6261f");
        assertThat(red.ansi()).startsWith(" \u001B[38;2;230;38;31m_").contains("\u001B[0m");
        assertThat(red.ansi()).doesNotContain("\u001B[38;2;230;38;31m\u001B[38;2;230;38;31m");
        assertThat(org.krmdemo.core.dump.CuAnsi.strip(red.ansi())).isEqualTo(plain.text());
        assertThat(red.ansi(CuBanner.Depth.COLORS_256)).contains("\u001B[38;5;");

        CuBanner gradient = plain.gradient("#000000,#fff");
        assertThat(gradient.colors()).containsExactly("#000000", "#ffffff");
        assertThat(gradient.colorAt(0)).isEqualTo(0x000000);
        assertThat(gradient.colorAt(1)).isEqualTo(0xffffff);
        assertThat(gradient.colorAt(0.5)).isEqualTo(0x808080);
        assertThat(plain.gradient("rainbow").colors()).hasSize(8);
        assertThat(plain.gradient("Ocean").colors()).containsExactly("#2b6cb0", "#38b2ac");
        assertThatIllegalArgumentException().isThrownBy(() -> plain.gradient("bleu"))
            .withMessageStartingWith("'bleu' is not a color: #rrggbb, #rgb, one of black, blue,");

        assertThat(gradient.svg()).startsWith("<svg").contains("#ffffff");
    }

    @Test
    void depth() {
        assertThat(CuBanner.Depth.of(Map.of("COLORTERM", "truecolor"))).isEqualTo(CuBanner.Depth.TRUECOLOR);
        assertThat(CuBanner.Depth.of(Map.of("WT_SESSION", "1"))).isEqualTo(CuBanner.Depth.TRUECOLOR);
        assertThat(CuBanner.Depth.of(Map.of("TERM", "xterm-256color"))).isEqualTo(CuBanner.Depth.COLORS_256);
        assertThat(CuBanner.xterm256(0, 0, 0)).isEqualTo(16);
        assertThat(CuBanner.xterm256(255, 0, 0)).isEqualTo(196);
        assertThat(CuBanner.xterm256(128, 128, 128)).isEqualTo(244);
        assertThat(List.of(CuBanner.xterm256(255, 255, 255))).containsAnyOf(231, 255);
    }
}
