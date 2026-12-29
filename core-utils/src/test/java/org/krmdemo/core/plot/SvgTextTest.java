package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class SvgTextTest {

    static int count(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    @Test
    void monoGlyphs_eachGlyphOnce() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        String first = glyphs.text("aba", 0, 10, "style=\"fill:#c00\"");
        String second = glyphs.text("a a", 0, 23, "");
        assertThat(first).startsWith("<g style=\"fill:#c00\"><use href=\"#cu-mono-10-61\" x=\"0\" y=\"10\"/>")
            .endsWith("</g>");
        assertThat(count(first + second, "<use ")).isEqualTo(5);
        assertThat(second).startsWith("<g><use").contains("y=\"23\"");
        String defs = glyphs.defs();
        assertThat(count(defs, "<path ")).isEqualTo(2);
        assertThat(defs).startsWith("<defs><path id=\"cu-mono-10-61\" d=\"M").contains("id=\"cu-mono-10-62\"")
            .endsWith("</defs>");
        // the same outline as the one-path text of mono(...), moved to the origin
        assertThat(SvgText.mono("a", 0, 0, 10, "")).isEqualTo("<path d=\"" + defs.split(" d=\"")[1].split("\"")[0] + "\"/>");
    }

    @Test
    void monoGlyphs_blanksAndUnknownCharacters() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(12.5);
        assertThat(glyphs.text("  \t", 0, 0, "class=\"x\"")).isEmpty();
        assertThat(glyphs.defs()).isEmpty();
        String text = glyphs.text("x😀<", 0, 0, null);
        // a character without a glyph is an empty box, never <text>: SvgRaster can draw every picture
        assertThat(text).contains("<use href=\"#cu-mono-12_5-78\"", "<use href=\"#cu-mono-12_5-1f600\"")
            .doesNotContain("<text");
        assertThat(glyphs.defs()).contains("id=\"cu-mono-12_5-78\"", "id=\"cu-mono-12_5-1f600\" d=\"M");
    }

    @Test
    void monoGlyphs_boxDrawingAndBlocks() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        // the progress bar of Gradle: lines and blocks that fill the cell, so they join up
        String text = glyphs.text("│█▋·│ ┌─┐ ░▒▓ ▚", 0, 0, null);
        assertThat(text).doesNotContain("<text");
        String defs = glyphs.defs();
        double w = SvgText.MONO_ADVANCE * 10;
        // a full block reaches the edges of the cell: from 0 to the advance, from -9.5 to 3.5
        assertThat(defs).contains("id=\"cu-mono-10-2588\" d=\"M0 -9.5H" + LaTeXLayout.n(w) + "V3.5H0Z\"");
        assertThat(defs).contains("id=\"cu-mono-10-2502\"", "id=\"cu-mono-10-250c\"", "id=\"cu-mono-10-2591\"",
            "id=\"cu-mono-10-259a\"");
        // and the picture of it can be drawn as PNG
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"200\" height=\"20\">" + defs
            + text.replace("<g>", "<g transform=\"translate(0,12)\">") + "</svg>";
        assertThat(SvgRaster.png(svg, 1)).isNotEmpty();
    }

    @Test
    void cellWidth_likeTerminals() {
        assertThat(SvgText.cellWidth('a')).isEqualTo(1);
        assertThat(SvgText.cellWidth('Ж')).isEqualTo(1);
        assertThat(SvgText.cellWidth('✓')).isEqualTo(1);
        assertThat(SvgText.cellWidth('中')).isEqualTo(2);
        assertThat(SvgText.cellWidth('한')).isEqualTo(2);
        assertThat(SvgText.cellWidth('Ａ')).isEqualTo(2);          // full-width A
        assertThat(SvgText.cellWidth(0x1F600)).isEqualTo(2);      // 😀
        assertThat(SvgText.cellWidth(0x0301)).isZero();          // a combining acute accent
        assertThat(SvgText.cellWidth(0x200B)).isZero();          // zero width space
        assertThat(SvgText.cellWidth("äöü ✓ 中文")).isEqualTo(10);
    }

    @Test
    void monoGlyphs_symbolsGreekCyrillicFromTheSecondFont() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        String missing = MonoCells.missing(SvgText.MONO_ADVANCE * 10, 10);
        glyphs.text("✓✗★→⇒≠∞αΩЖя●◆☺", 0, 0, null);
        String defs = glyphs.defs();
        // each of them has its outline: none of them is the empty box of a character without a glyph
        assertThat(count(defs, "<path ")).isEqualTo(14);
        assertThat(defs).doesNotContain("d=\"" + missing + "\"");
        // the glyphs keep the cell: every point inside the advance, more or less
        Matcher paths = Pattern.compile(" d=\"([^\"]*)\"").matcher(defs);
        while (paths.find()) {
            Matcher numbers = Pattern.compile("-?[0-9.]+").matcher(paths.group(1));
            while (numbers.find()) {
                assertThat(Math.abs(Double.parseDouble(numbers.group()))).isLessThan(15);
            }
        }
    }

    @Test
    void monoGlyphs_wideCharactersTakeTwoCells() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        double w = SvgText.MONO_ADVANCE * 10;
        String text = glyphs.text("中x😀y", 0, 0, null);
        // x is after the two cells of 中, y after the two cells of the emoji
        assertThat(text).contains("<use href=\"#cu-mono-10-78\" x=\"" + LaTeXLayout.n(2 * w) + "\"",
            "<use href=\"#cu-mono-10-79\" x=\"" + LaTeXLayout.n(5 * w) + "\"");
        // without a glyph, a wide character is a box of two cells
        assertThat(glyphs.defs()).contains("id=\"cu-mono-10-4e2d\" d=\"" + MonoCells.missing(2 * w, 10) + "\"");
    }

    @Test
    void monoGlyphs_brailleAsDots() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        assertThat(glyphs.text("\u2800", 0, 0, null)).isEmpty();       // the blank pattern
        glyphs.text("\u2801\u28FF\u2847", 0, 0, null);
        String defs = glyphs.defs();
        assertThat(count(defs.split("cu-mono-10-2801")[1].split("/>")[0], "Z")).isEqualTo(1);
        assertThat(count(defs.split("cu-mono-10-28ff")[1].split("/>")[0], "Z")).isEqualTo(8);
        assertThat(count(defs.split("cu-mono-10-2847")[1].split("/>")[0], "Z")).isEqualTo(4);   // dots 1, 2, 3 and 7: the left column
    }

    @Test
    void cellWidth_theEdgesOfEveryWideBlock() {
        // the first and the last character of each wide block take two cells, the neighbours outside one
        int[][] wide = {
            {0x1100, 0x115F}, {0x2E80, 0x303E}, {0x3041, 0x33FF}, {0x3400, 0x4DBF}, {0x4E00, 0x9FFF},
            {0xA000, 0xA4CF}, {0xAC00, 0xD7A3}, {0xF900, 0xFAFF}, {0xFE30, 0xFE4F}, {0xFF00, 0xFF60},
            {0xFFE0, 0xFFE6}, {0x1F300, 0x1F64F}, {0x1F680, 0x1F6FF}, {0x1F900, 0x1F9FF}, {0x1FA70, 0x1FAFF},
            {0x20000, 0x3FFFD}};
        for (int[] block : wide) {
            assertThat(SvgText.cellWidth(block[0])).as("U+%X", block[0]).isEqualTo(2);
            assertThat(SvgText.cellWidth(block[1])).as("U+%X", block[1]).isEqualTo(2);
        }
        int[] narrow = {
            0x10FF,     // Georgian, before Hangul Jamo
            0x1160,     // a Hangul vowel (Jungseong): joins the syllable, one cell
            0x2E7F, 0x303F, 0xA4D0, 0xD7A4, 0xFE50, 0xFF61, 0xFFE7,
            0x1F2FF, 0x1F650, 0x1F700, 0x1F8FF, 0x1FA6F, 0x1FB00, 0x3FFFE};
        for (int cp : narrow) {
            assertThat(SvgText.cellWidth(cp)).as("U+%X", cp).isEqualTo(1);
        }
        // nothing for the marks and the invisible characters
        assertThat(SvgText.cellWidth(0x20DD)).isZero();       // a combining enclosing circle
        assertThat(SvgText.cellWidth(0x200D)).isZero();       // zero width joiner
        assertThat(SvgText.cellWidth(0x00AD)).isZero();       // soft hyphen
        // words of a terminal: Korean (two cells a syllable), e with a combining accent (one)
        assertThat(SvgText.cellWidth("한국어")).isEqualTo(6);
        assertThat(SvgText.cellWidth("e\u0301")).isEqualTo(1);
    }

    @Test
    void monoGlyphs_marksTakeNoCell() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        double w = SvgText.MONO_ADVANCE * 10;
        // é as e and a combining accent, then x: x is in the second cell, a zero-width space draws nothing
        String text = glyphs.text("e\u0301\u200Bx", 0, 0, null);
        assertThat(text).contains("<use href=\"#cu-mono-10-78\" x=\"" + LaTeXLayout.n(w) + "\"")
            .doesNotContain("cu-mono-10-200b");
        // nothing without a glyph and without a cell is drawn: no empty box of no width
        assertThat(glyphs.defs()).doesNotContain("d=\"" + MonoCells.missing(0, 10) + "\"").doesNotContain("cu-mono-10-200b");
        // a glyph used again is taken from the cache: the defs keep one path per character
        glyphs.text("xxe", 0, 12, "");
        assertThat(count(glyphs.defs(), "id=\"cu-mono-10-78\"")).isEqualTo(1);
        assertThat(count(glyphs.defs(), "id=\"cu-mono-10-65\"")).isEqualTo(1);
    }

    @Test
    void monoGlyphs_onlyBlanksAndMarksGiveNoDefs() {
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(10);
        assertThat(glyphs.text("\u200B\u200D", 0, 0, "class=\"k\"")).isEmpty();
        assertThat(glyphs.defs()).isEmpty();
        // the size goes into the ids, so two sizes in one page never clash
        assertThat(new SvgText.MonoGlyphs(10.25).text("a", 0, 0, "  ")).isEqualTo(
            "<g><use href=\"#cu-mono-10_25-61\" x=\"0\" y=\"0\"/></g>");
    }
}
