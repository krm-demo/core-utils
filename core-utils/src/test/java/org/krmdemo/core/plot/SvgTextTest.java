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
        assertThat(text).contains("<use href=\"#cu-mono-12_5-78\"", "font-family=\"monospace\">😀</text>");
        assertThat(glyphs.defs()).contains("id=\"cu-mono-12_5-78\"");
    }
}
