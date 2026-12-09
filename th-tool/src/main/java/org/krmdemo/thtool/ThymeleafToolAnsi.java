package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.dump.TerminalSkin;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * Sub-command {@code ansi} of <b>{@code th-tool}</b>: the colored output of a command (text with ANSI escape
 * sequences) as plain text, an HTML page or an SVG picture, for documentation. See {@link CuAnsi}.
 */
@Command(name = "ansi",
    header = "Turn colored output of a command into a picture (SVG), HTML or plain text",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Reads text with ANSI escape sequences, like the output of @|bold ls --color=always|@ or",
        "@|bold git -c color.ui=always status|@, the way a terminal shows it: colors (16, 256 and 24-bit),",
        "bold, dim, italic, underline, inverse; other sequences (cursor moves, titles) are skipped.",
        "Writes it as plain text, an HTML page or an SVG picture of a terminal window,",
        "the same in every browser and on GitHub. Many tools print colors only to a terminal:",
        "ask them for colors (@|bold --color=always|@, @|bold FORCE_COLOR=1|@) when piping.",
        "An animated SVG (CSS only, it plays in an <img> and on GitHub): from a recording of",
        "@|bold asciinema rec demo.cast|@ (recognized by its content), or with @|bold --typed|@ for lines that",
        "appear one by one. Where animations do not run, the last screen is shown."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:done",
        "1:an error while reading or writing a file",
        "2:a wrong command line"
    }
)
public class ThymeleafToolAnsi implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(index = "0", paramLabel = "FILE", arity = "0..1", defaultValue = "-",
        description = {"a file with the colored text; @|yellow -|@ (the default) is the standard input"})
    String input;

    @Option(names = {"-f", "--format"}, paramLabel = "FORMAT",
        converter = Format.Converter.class, completionCandidates = Format.Names.class,
        description = {
            "@|yellow svg|@: a picture; @|yellow html|@: an HTML page; @|yellow text|@: without the escape sequences",
            "(default: by the extension of --output, else @|yellow text|@)"
        })
    Format format;

    @Option(names = {"-t", "--title"}, paramLabel = "TITLE",
        description = {"draw the SVG as a terminal window with this title, like @|yellow \"$ ls -l\"|@"})
    String title;

    @Option(names = "--theme", paramLabel = "THEME",
        converter = Theme.Converter.class, completionCandidates = Theme.Names.class,
        description = {"@|yellow light|@ (default) or @|yellow dark|@: the background and the 16 colors",
            "(a recording of th-tool record keeps its own unless this is given)"})
    Theme theme;

    @Option(names = "--skin", paramLabel = "SKIN",
        converter = SkinConverter.class, completionCandidates = SkinNames.class,
        description = {"draw the SVG in the window of a terminal, with its colors: @|yellow macos|@,",
            "@|yellow windows-cmd|@, @|yellow windows-terminal|@, @|yellow ubuntu-web|@, @|yellow rhel-web|@ (a web console",
            "in a browser); @|yellow plain|@ (a simple frame), @|yellow none|@ (no frame),",
            "@|yellow auto|@ (the system th-tool runs on)"})
    TerminalSkin skin;

    @Option(names = "--typed", paramLabel = "SECONDS",
        description = {"an animated SVG: the lines appear one after another, SECONDS apart",
            "(like @|yellow 0.4|@); it stops on the whole text"})
    Double typed;

    @Option(names = "--loop",
        description = {"start the animation again after its last screen, forever (rarely wanted: by default it",
            "plays once and stops on the last screen, where the command ended)"})
    boolean loop;

    @Option(names = "--font-size", paramLabel = "PX", defaultValue = "14",
        description = {"the font size of HTML and SVG in pixels (default: ${DEFAULT-VALUE})"})
    int fontSize;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"write the result into this file (directories are created)",
            "instead of the standard output; its extension picks the format:",
            "@|yellow .svg|@, @|yellow .png|@ (the SVG drawn as a picture), @|yellow .gif|@ (animated: a recording,",
            "@|bold --typed|@), @|yellow .html|@, else text"})
    Path output;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** what the result is written as */
    public enum Format {
        TEXT("text"), HTML("html"), SVG("svg");

        /** the name on the command line */
        public final String id;

        Format(String id) {
            this.id = id;
        }

        @Override
        public String toString() {
            return id;
        }

        /** the names, for the help and the completion */
        static class Names implements Iterable<String> {
            @Override
            public Iterator<String> iterator() {
                return Arrays.stream(values()).map(f -> f.id).iterator();
            }
        }

        /** reads a format by its name */
        static class Converter implements CommandLine.ITypeConverter<Format> {
            @Override
            public Format convert(String value) {
                return byName(value, values(), f -> f.id, "a format of ansi");
            }
        }

        /**
         * @param file the output file, or {@code null}
         * @return the format that its extension asks for: {@code .svg} and {@code .png} (SVG drawn as a picture),
         *         {@code .html}/{@code .htm}, else text
         */
        static Format ofOutput(Path file) {
            String name = file == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.endsWith(".svg") || name.endsWith(".png") ? SVG : name.endsWith(".html") || name.endsWith(".htm") ? HTML : TEXT;
        }
    }

    /** the colors */
    public enum Theme {
        LIGHT("light", DumpTheme.LIGHT), DARK("dark", DumpTheme.DARK);

        /** the name on the command line */
        public final String id;
        final DumpTheme dumpTheme;

        Theme(String id, DumpTheme dumpTheme) {
            this.id = id;
            this.dumpTheme = dumpTheme;
        }

        @Override
        public String toString() {
            return id;
        }

        /** the names, for the help and the completion */
        static class Names implements Iterable<String> {
            @Override
            public Iterator<String> iterator() {
                return Arrays.stream(values()).map(t -> t.id).iterator();
            }
        }

        /** reads a theme by its name */
        static class Converter implements CommandLine.ITypeConverter<Theme> {
            @Override
            public Theme convert(String value) {
                return byName(value, values(), t -> t.id, "a theme of ansi");
            }
        }
    }

    /** the names of the skins, for the help and the completion */
    static class SkinNames implements Iterable<String> {
        @Override
        public Iterator<String> iterator() {
            return java.util.stream.Stream.concat(java.util.stream.Stream.of("auto"),
                Arrays.stream(TerminalSkin.values()).map(s -> s.id)).iterator();
        }
    }

    /** reads a skin by its name; {@code auto} is the skin of the system th-tool runs on */
    static class SkinConverter implements CommandLine.ITypeConverter<TerminalSkin> {
        @Override
        public TerminalSkin convert(String value) {
            if ("auto".equalsIgnoreCase(value)) {
                return TerminalSkin.auto();
            }
            String[] ids = java.util.stream.StreamSupport.stream(new SkinNames().spliterator(), false).toArray(String[]::new);
            return TerminalSkin.byId(byName(value, ids, id -> id, "a skin")).orElseThrow();
        }
    }

    private static <T> T byName(String value, T[] values, java.util.function.Function<T, String> id, String what) {
        List<String> ids = Arrays.stream(values).map(id).toList();
        return Arrays.stream(values).filter(v -> id.apply(v).equalsIgnoreCase(value)).findFirst()
            .orElseThrow(() -> {
                List<String> similar = CuRegistry.suggest(value, ids);
                return new CommandLine.TypeConversionException("'" + value + "' is not " + what
                    + (similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)")
                    + "; they are: " + String.join(", ", ids));
            });
    }

    @Override
    public Integer call() {
        if (fontSize <= 0) {
            throw ThToolException.usage("ansi --font-size " + fontSize + ": the size must be positive",
                "for example: --font-size 14");
        }
        if (typed != null && !(typed > 0 && typed <= 60)) {
            throw ThToolException.usage("ansi --typed " + typed + ": the time per line must be more than 0 and at most 60 seconds",
                "for example: --typed 0.4");
        }
        String text = read(input);
        CuAnsi ansi;
        try {
            ansi = CuAnsi.isCast(text) ? CuAnsi.cast(text) : CuAnsi.of(text);
        } catch (IllegalArgumentException ex) {
            throw new ThToolException("ansi: " + ("-".equals(input) ? "the standard input" : input) + ": "
                + ex.getMessage(), "a recording of asciinema (asciicast version 2 or 3), or any colored text");
        }
        if (theme != null) {
            ansi = ansi.theme(theme.dumpTheme);
        }
        ansi = ansi.fontSize(fontSize);
        if (typed != null) {
            ansi = ansi.typed(typed);
        }
        ansi = ansi.loop(loop);
        if (title != null) {
            ansi = ansi.terminal(title);
        }
        if (skin != null) {
            ansi = ansi.skin(skin);
        }
        if (output != null && output.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".gif")) {
            ThymeleafTool.writeBytes(output, ansi.gif());
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
            return 0;
        }
        if (output != null && output.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
            ansi = ansi.still();   // a picture shows the last screen
        }
        Format fmt = format != null ? format : Format.ofOutput(output);
        String result = render(ansi, fmt, output == null ? "th-tool ansi" : output.getFileName().toString());
        if (output != null) {
            ThymeleafTool.writeFile(output, result, tt.pngBackground);
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
        } else {
            System.out.print(result);
            System.out.flush();
        }
        return 0;
    }

    /**
     * @param ansi   the colored text
     * @param format what to write it as
     * @param title  the title of an HTML page
     * @return the text, the HTML page or the SVG, ending with a line break
     */
    public static String render(CuAnsi ansi, Format format, String title) {
        return switch (format) {
            case TEXT -> ansi.text() + "\n";
            case HTML -> ansi.htmlPlayer(title);   // a recording gets a player, a still text a page
            case SVG -> ansi.svg();
        };
    }

    /**
     * @param path a file, or {@code -} for the standard input
     * @return its content as UTF-8
     */
    private static String read(String path) {
        try {
            if ("-".equals(path)) {
                return new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
            }
            Path file = Path.of(path);
            if (!Files.isRegularFile(file)) {
                throw ThToolException.usage(String.format("ansi: no file '%s'", path),
                    "check the path (relative to " + Path.of("").toAbsolutePath() + "), or pipe the text: "
                        + "ls --color=always | th-tool ansi --output ls.svg");
            }
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ThToolException("ansi: cannot read " + ("-".equals(path) ? "the standard input" : path)
                + ": " + ex.getMessage(), null);
        }
    }
}
