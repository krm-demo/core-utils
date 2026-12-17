package org.krmdemo.thtool;

import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.text.CuBanner;
import org.krmdemo.core.text.FigFont;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * Sub-command {@code banner} of <b>{@code th-tool}</b>: a word in big letters of a FIGlet font, in one color or a
 * gradient, for a terminal, a script or a README. See {@link CuBanner}.
 */
@Command(name = "banner",
    header = "Write a word in big letters (FIGlet fonts), in one color or a gradient",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Sets a short text in big letters made of characters, the way @|bold figlet|@ does, with one of the",
        "FIGlet fonts that come with th-tool: @|yellow standard|@ (the default), @|yellow small|@, @|yellow slant|@, @|yellow big|@.",
        "The quickest way: pick a ready style, @|bold --style|@ @|yellow wordmark|@ (or classic, neon, compact).",
        "Colors (on a terminal, see @|bold --color|@): one color for all letters, or a gradient from",
        "left to right. For a wordmark, the title of a script or the banner of a tool: short words",
        "look best. With @|bold --output|@ it is a picture (SVG, PNG), an HTML page or plain text."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:done",
        "1:an error while writing a file",
        "2:a wrong command line"
    }
)
public class ThymeleafToolBanner implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(index = "0..*", paramLabel = "TEXT", arity = "1..*",
        description = {"the text; several words are joined with spaces, @|yellow \\n|@ starts a new line"})
    List<String> words;

    @Option(names = {"-s", "--style"}, paramLabel = "STYLE", completionCandidates = StyleNames.class,
        description = {"a ready look, a font with its colors: @|yellow classic|@ (standard, no colors),",
            "@|yellow wordmark|@ (slant, navy to purple), @|yellow neon|@ (big, rainbow), @|yellow compact|@ (small, ocean);",
            "@|bold --font|@ and @|bold --gradient|@ change one part of it"})
    String style;

    @Option(names = {"-f", "--font"}, paramLabel = "FONT",
        completionCandidates = FontNames.class,
        description = {"@|yellow standard|@ (default), @|yellow small|@, @|yellow slant|@ or @|yellow big|@"})
    String font;

    @Option(names = {"-g", "--gradient"}, paramLabel = "COLORS",
        description = {"one color, or several from left to right, separated by commas:",
            "@|yellow '#2b6cb0,#38b2ac'|@, @|yellow red,yellow|@, @|yellow orange|@; or a gradient by name:",
            "@|yellow rainbow|@, @|yellow sunset|@, @|yellow ocean|@, @|yellow forest|@, @|yellow fire|@, @|yellow krm|@"})
    String gradient;

    @Option(names = {"-w", "--width"}, paramLabel = "COLUMNS", defaultValue = "80",
        description = {"the widest line: words that do not fit go on the next line",
            "(default: ${DEFAULT-VALUE}; @|yellow 0|@: no limit)"})
    int width;

    @Option(names = "--theme", paramLabel = "THEME",
        converter = ThymeleafToolAnsi.Theme.Converter.class, completionCandidates = ThymeleafToolAnsi.Theme.Names.class,
        description = {"the background of a picture or a page: @|yellow light|@ (default) or @|yellow dark|@"})
    ThymeleafToolAnsi.Theme theme;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"write it into this file instead of the standard output;",
            "its extension picks the format: @|yellow .svg|@, @|yellow .png|@, @|yellow .html|@, else text"})
    Path output;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** the names of the styles, for the completion */
    static class StyleNames implements Iterable<String> {
        @Override
        public java.util.Iterator<String> iterator() {
            return CuBanner.bannerStyles().iterator();
        }
    }

    /** the names of the fonts, for the help and the completion */
    static class FontNames implements Iterable<String> {
        @Override
        public java.util.Iterator<String> iterator() {
            return FigFont.BUNDLED.iterator();
        }
    }

    @Override
    public Integer call() {
        CuBanner banner = banner(String.join(" ", words).replace("\\n", "\n"));
        if (output == null) {
            String result = tt.ansi.enabled()
                ? banner.ansi(CuBanner.Depth.of(System.getenv()))
                : banner.text();
            System.out.println(result);
            System.out.flush();
            return 0;
        }
        ThymeleafToolAnsi.Format format = ThymeleafToolAnsi.Format.ofOutput(output);   // .png: an SVG drawn
        String result;
        if (format == ThymeleafToolAnsi.Format.TEXT) {
            result = banner.text() + "\n";
        } else {
            var ansi = banner.cuAnsi();
            if (theme != null) {
                ansi = ansi.theme(theme.dumpTheme);
            } else if (format == ThymeleafToolAnsi.Format.SVG) {
                ansi = ansi.theme(DumpTheme.LIGHT);
            }
            result = ThymeleafToolAnsi.render(ansi, format, "th-tool banner");
        }
        ThymeleafTool.writeFile(output, result, tt.pngBackground);
        System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
        return 0;
    }

    /**
     * @param text the text of the banner
     * @return the banner as the options say
     */
    CuBanner banner(String text) {
        if (style != null && !CuBanner.STYLES.containsKey(style.toLowerCase(Locale.ROOT))) {
            List<String> similar = CuRegistry.suggest(style, CuBanner.bannerStyles());
            throw ThToolException.usage("banner --style '" + style + "': no such style"
                    + (similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)"),
                "the styles are: " + String.join(", ", CuBanner.bannerStyles()));
        }
        if (font != null && !FigFont.BUNDLED.contains(font.toLowerCase(Locale.ROOT))) {
            List<String> similar = CuRegistry.suggest(font, FigFont.BUNDLED);
            throw ThToolException.usage("banner --font '" + font + "': no such font"
                    + (similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)"),
                "the fonts are: " + String.join(", ", FigFont.BUNDLED));
        }
        if (width < 0) {
            throw ThToolException.usage("banner --width " + width + ": the width must be 0 (no limit) or positive",
                "for example: --width 80");
        }
        CuBanner banner = CuBanner.banner(text).width(width);
        if (style != null) {
            banner = banner.style(style);
        }
        if (font != null) {
            banner = banner.font(font);
        }
        if (gradient != null) {
            try {
                banner = banner.gradient(gradient);
            } catch (IllegalArgumentException ex) {
                throw ThToolException.usage("banner --gradient '" + gradient + "': " + ex.getMessage(),
                    "for example: --gradient '#2b6cb0,#38b2ac' or --gradient rainbow");
            }
        }
        return banner;
    }
}
