package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SvgScope}: a picture pasted into a page keeps its styles to itself and is not touched by those of the page
 * or of another picture.
 */
class SvgScopeTest {

    static final String PICTURE = """
        <svg xmlns="http://www.w3.org/2000/svg" width="20" height="10">
        <style>.bg{fill:#fff}.ink,.x{fill:#262626}.f{animation:turn 2s step-end infinite}@keyframes turn{0%{opacity:1}50%{opacity:0}}@media (prefers-color-scheme: dark){.bg{fill:#0d1117}.ink{fill:#e6edf3}}@media (prefers-reduced-motion: reduce){.f{animation:none}}</style>
        <defs><clipPath id="area"><rect width="5" height="5"/></clipPath><path id="cu-mono-14-58" d="M0 0"/></defs>
        <rect class="bg" width="100%" height="100%"/><g class="ink" clip-path="url(#area)"><use href="#cu-mono-14-58"/></g>
        </svg>
        """;

    @Test
    void everyRuleIsUnderTheIdOfThePicture() {
        String svg = SvgScope.svgScope(PICTURE);
        String id = SvgScope.id(PICTURE);
        assertThat(id).matches("cu-[0-9a-f]{8}");
        assertThat(SvgScope.svgScope(PICTURE)).as("the same picture, the same output").isEqualTo(svg);
        assertThat(svg).startsWith("<svg id=\"" + id + "\" xmlns=");
        for (String selector : selectors(svg)) {
            assertThat(selector).as("no rule reaches outside the picture")
                .matches("(:root(\\[data-theme=(dark|light)]|\\.(dark|light)) )?#" + id + "( \\S.*)?");
        }
        assertThat(svg).as("the defaults of SVG first, against the rules of a page")
            .contains("<style>#" + id + "{fill:#000;fill-opacity:1;", "#" + id + " *{fill:inherit;");
        assertThat(svg).contains("#" + id + " .ink,#" + id + " .x{fill:#262626}")
            .contains("@media (prefers-reduced-motion: reduce){#" + id + " .f{animation:none}}");
    }

    @Test
    void keyframesAndInnerIdsAreRenamed() {
        String svg = SvgScope.svgScope(PICTURE);
        String id = SvgScope.id(PICTURE);
        assertThat(svg).contains("animation:" + id + "-turn 2s", "@keyframes " + id + "-turn{0%{opacity:1}")
            .doesNotContain("@keyframes turn", "animation:turn");
        assertThat(svg).contains("<clipPath id=\"" + id + "-area\">", "clip-path=\"url(#" + id + "-area)\"")
            .as("ids made from what they stand for are shared")
            .contains("<path id=\"cu-mono-14-58\"", "href=\"#cu-mono-14-58\"");
    }

    @Test
    void colorsOfAttributesMoveIntoStyle() {
        String svg = SvgScope.svgScope("<svg xmlns=\"http://www.w3.org/2000/svg\"><g fill=\"#1f77b4\" opacity=\"0.6\">"
            + "<path d=\"M0 0\" stroke=\"red\" style=\"stroke-width:2\"/></g></svg>");
        assertThat(svg).as("a style wins over the rules of a page, an attribute does not")
            .contains("<g style=\"fill:#1f77b4;opacity:0.6\">", "<path d=\"M0 0\" style=\"stroke:red;stroke-width:2\"/>")
            .doesNotContain(" fill=\"", " stroke=\"");
        SvgRaster.Image img = SvgRaster.rasterize("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"4\" height=\"4\">"
            + "<g fill=\"#ff0000\"><rect width=\"4\" height=\"4\"/></g></svg>", 1);
        assertThat(SvgRaster.rasterize(SvgScope.svgScope("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"4\" height=\"4\">"
            + "<g fill=\"#ff0000\"><rect width=\"4\" height=\"4\"/></g></svg>"), 1).pixel(2, 2)).isEqualTo(img.pixel(2, 2));
    }

    @Test
    void thePageMayChooseLightOrDark() {
        String svg = SvgScope.svgScope(PICTURE);
        String id = "#" + SvgScope.id(PICTURE);
        assertThat(svg).as("dark when the page asks for it")
            .contains(":root[data-theme=dark] " + id + " .bg,:root.dark " + id + " .bg{fill:#0d1117}");
        assertThat(svg).as("light when the page asks for it on a dark system").contains(
            "@media (prefers-color-scheme: dark){" + id + " .bg{fill:#0d1117}" + id + " .ink{fill:#e6edf3}"
                + ":root[data-theme=light] " + id + " .bg,:root.light " + id + " .bg{fill:#fff}");
    }

    @Test
    void picturesStayAsTheyAre() {
        String withId = PICTURE.replace("<svg ", "<svg id=\"mine\" ");
        assertThat(SvgScope.svgScope(withId)).isEqualTo(withId);
        assertThat(SvgScope.svgScope("<g/>")).as("not an SVG").isEqualTo("<g/>");
        String plain = "<svg xmlns=\"http://www.w3.org/2000/svg\"><path d=\"M0 0\"/></svg>";
        assertThat(SvgScope.svgScope(plain)).as("a picture without a style gets the defaults of SVG")
            .startsWith("<svg id=\"" + SvgScope.id(plain) + "\" xmlns=\"http://www.w3.org/2000/svg\"><style>#" + SvgScope.id(plain) + "{fill:#000;")
            .endsWith("</style><path d=\"M0 0\"/></svg>");
    }

    @Test
    void theRasterDrawsTheLightPicture() {
        SvgRaster.Image img = SvgRaster.rasterize(SvgScope.svgScope(PICTURE), 1);
        assertThat(img.pixel(15, 5) & 0xffffff).as("the light background, not the dark one of :root.dark").isEqualTo(0xffffff);
        String other = SvgScope.svgScope(PICTURE.replace("fill:#fff", "fill:#ff0000"))
            .replaceFirst("id=\"cu-[0-9a-f]{8}\"", "id=\"someone-else\"");
        assertThat(SvgRaster.rasterize(other, 1).pixel(15, 5) & 0xffffff)
            .as("rules under another id do not apply").isNotEqualTo(0xff0000);
    }

    @Test
    void thePicturesOfCoreUtilsAreScoped() {
        List<String> pictures = List.of(
            LaTeX.of("e^{i\\pi} + 1 = 0").svg(),
            CuPlot.plot().function("x^2").svg(),
            CuSurface.surface("e^(-(x^2+y^2)/2)").square(-3, 3).grid(12, 3).svg(),
            CuSurface.surface("e^(-(x^2+y^2)/2)").disc(3).spin(4, 2),
            CuAnsi.of("\u001B[32mok\u001B[0m\nnext").typed(0.5).svg());
        for (String svg : pictures) {
            Matcher root = Pattern.compile("^<svg id=\"(cu-[0-9a-f]{8})\"").matcher(svg);
            assertThat(root.find()).as(svg.substring(0, 80)).isTrue();
            for (String selector : selectors(svg)) {
                assertThat(selector).matches("(\\S+ )?#" + root.group(1) + "( .+)?");
            }
            assertThat(SvgRaster.png(svg, 1)).isNotEmpty();
        }
        String spin4 = CuSurface.surface("x*y").square(-1, 1).grid(4, 1).spin(4, 2);
        String spin6 = CuSurface.surface("x*y").square(-1, 1).grid(4, 1).spin(6, 2);
        assertThat(keyframes(spin4)).as("two turning pictures in one page keep their own timing")
            .doesNotContainAnyElementsOf(keyframes(spin6));
    }

    /** the selectors of every rule of the style sheets, not those of keyframes */
    private static List<String> selectors(String svg) {
        List<String> selectors = new ArrayList<>();
        Matcher style = Pattern.compile("(?s)<style>(.*?)</style>").matcher(svg);
        while (style.find()) {
            String css = style.group(1).replaceAll("@keyframes [\\w-]+\\{(?:[^{}]*\\{[^}]*})*}", "")
                .replaceAll("@media [^{]+\\{", "").replace("}}", "}");
            Matcher rule = Pattern.compile("([^{}]+)\\{[^}]*}").matcher(css);
            while (rule.find()) {
                for (String selector : rule.group(1).split(",")) {
                    selectors.add(selector.strip());
                }
            }
        }
        assertThat(selectors).isNotEmpty();
        return selectors;
    }

    private static List<String> keyframes(String svg) {
        Matcher m = Pattern.compile("@keyframes ([\\w-]+)").matcher(svg);
        List<String> names = new ArrayList<>();
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }
}
