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
}
