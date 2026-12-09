package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.CuRecorder;
import org.krmdemo.core.dump.TerminalSkin;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Sub-command {@code record} of <b>{@code th-tool}</b>: the last link of a pipe. It records the standard input with its
 * timing into a {@code .cast} file (asciicast v2, written as it comes), passes it on to the standard output, and at the
 * end renders it the way the terminal showed it: the last screen as SVG or PNG, an animated SVG, an HTML page with a
 * player, or plain text. See {@link CuRecorder} and {@link CuAnsi#cast(String)}.
 */
@Command(name = "record",
    header = "Record the output of a pipe and render it as the terminal showed it",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "The last link of a pipe: records what comes on the standard input, with its timing,",
        "and passes it on to the standard output at once, so the command is still watched.",
        "The recording (a @|bold .cast|@ file of asciinema, written as it comes: Ctrl+C keeps it) is saved in",
        "@|bold ~/.th-tool/records|@ (@|bold TH_TOOL_HOME|@ moves @|bold ~/.th-tool|@), and at the end it is rendered",
        "the way the terminal showed it, colors, progress bars and all: by default the last",
        "screen as an SVG picture next to it; with @|bold -o|@ any of these, by their extension:",
        "  @|yellow .svg|@   the last screen (with @|bold --play|@: animated, it plays in an <img> and on GitHub)",
        "  @|yellow .png|@   the last screen as a picture",
        "  @|yellow .gif|@   the playback as an animated GIF, for mail and chats (the last screen first, 1.5 s)",
        "  @|yellow .html|@  one page with a player: pause, seek, speed, real time or line by line",
        "  @|yellow .txt|@   the last screen as plain text",
        "  @|yellow .cast|@  the recording itself (any player of asciinema plays it)",
        "Many tools print colors only to a terminal: ask them for colors when piping",
        "(@|bold --color=always|@, @|bold -c color.ui=always|@ for git, @|bold --console=rich|@ for Gradle).",
        "The input passes on unchanged, colors too (@|bold --no-tee|@: not at all); what was written",
        "goes to the standard error, one @|bold wrote FILE|@ per file."
    },
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:done",
        "1:an error while reading, writing or rendering (the path of the .cast is printed)",
        "2:a wrong command line"
    }
)
public class ThymeleafToolRecord implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"render the recording into this file too (repeat for several);",
            "its extension picks what: @|yellow .svg|@, @|yellow .png|@, @|yellow .gif|@, @|yellow .html|@, @|yellow .txt|@,",
            "@|yellow .cast|@"})
    List<Path> outputs = new ArrayList<>();

    @Option(names = "--here", description = {"save the recording in the current directory, not in ~/.th-tool/records"})
    boolean here;

    @Option(names = "--dir", paramLabel = "DIR", description = {"save the recording in this directory"})
    Path dir;

    @Option(names = "--name", paramLabel = "NAME",
        description = {"the name of the recording (default: the time, like @|yellow 2026-12-08_13-58-04|@)"})
    String name;

    @Option(names = "--play", description = {"an animated SVG instead of the last screen (.html always plays)"})
    boolean play;

    @Option(names = "--gif-poster", paramLabel = "last|none", defaultValue = "last",
        description = {"the first frame of a GIF: @|yellow last|@ (default: the last screen for 1.5 s, so a mail program",
            "that shows one frame shows the result) or @|yellow none|@ (the playback from the start)"})
    GifPoster gifPoster = GifPoster.last;

    /** the first frame of a GIF */
    public enum GifPoster { last, none }

    @Option(names = "--skin", paramLabel = "SKIN", defaultValue = "auto",
        converter = ThymeleafToolAnsi.SkinConverter.class, completionCandidates = ThymeleafToolAnsi.SkinNames.class,
        description = {"the window of a terminal, with its colors: @|yellow macos|@, @|yellow windows-cmd|@,",
            "@|yellow windows-terminal|@, @|yellow ubuntu-web|@, @|yellow rhel-web|@ (a web console in a browser);",
            "@|yellow plain|@ (a simple frame), @|yellow none|@ (no frame),",
            "@|yellow auto|@ (default: the system th-tool runs on)"})
    TerminalSkin skin;

    @Option(names = "--theme", paramLabel = "THEME", defaultValue = "light",
        converter = ThymeleafToolAnsi.Theme.Converter.class, completionCandidates = ThymeleafToolAnsi.Theme.Names.class,
        description = {"@|yellow light|@ (default) or @|yellow dark|@"})
    ThymeleafToolAnsi.Theme theme;

    @Option(names = {"-t", "--title"}, paramLabel = "TITLE",
        description = {"the title of the window, like @|yellow \"$ ./gradlew build\"|@ (default: --command)"})
    String title;

    @Option(names = "--command", paramLabel = "CMD", description = {"the command that printed the output, kept in the recording"})
    String command;

    @Option(names = "--cols", paramLabel = "N",
        description = {"the width of the terminal, kept in the recording (default: COLUMNS, else 80)"})
    Integer cols;

    @Option(names = "--font-size", paramLabel = "PX", defaultValue = "14",
        description = {"the font size of the pictures in pixels (default: ${DEFAULT-VALUE})"})
    int fontSize;

    @Option(names = "--no-tee", negatable = false, description = {"do not pass the input on to the standard output"})
    boolean noTee;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** the extensions that -o understands */
    static final Set<String> FORMATS = Set.of("svg", "png", "gif", "html", "htm", "txt", "cast");

    @Override
    public Integer call() {
        if (fontSize <= 0) {
            throw ThToolException.usage("record --font-size " + fontSize + ": the size must be positive",
                "for example: --font-size 14");
        }
        if (cols != null && (cols < 10 || cols > 1000)) {
            throw ThToolException.usage("record --cols " + cols + ": the width must be from 10 to 1000 columns",
                "for example: --cols 100");
        }
        if (here && dir != null) {
            throw ThToolException.usage("record: --here and --dir both say where to save; give one of them",
                "--here for the current directory, --dir DIR for another one");
        }
        if (name != null && (name.isBlank() || name.contains("/") || name.contains("\\"))) {
            throw ThToolException.usage("record --name '" + name + "': a name, not a path",
                "for example: --name build, or --dir DIR for another directory");
        }
        for (Path out : outputs) {
            String ext = extension(out);
            if (!FORMATS.contains(ext)) {
                throw ThToolException.usage("record --output " + out + ": '" + (ext.isEmpty() ? "no extension" : "." + ext)
                        + "' is not a format of record",
                    "the formats are .svg, .png, .gif, .html, .txt and .cast");
            }
        }
        Path folder = here ? Path.of("") : dir != null ? dir : home().resolve("records");
        String base = name != null ? name : LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path cast = outputs.stream().filter(o -> extension(o).equals("cast")).findFirst()
            .orElse(folder.resolve(base + ".cast"));
        List<Path> files = new ArrayList<>(outputs.stream().filter(o -> !extension(o).equals("cast")).toList());
        if (outputs.isEmpty()) {
            files.add(folder.resolve(base + ".svg"));
        }
        int width = cols != null ? cols : columns();
        CuRecorder.Header header = CuRecorder.Header.of(width, 40)
            .title(title != null ? title : command)
            .command(command)
            .env("SHELL", System.getenv("SHELL"))
            .env("TERM", System.getenv("TERM"))
            .env("TH_TOOL_SKIN", skin.id)
            .env("TH_TOOL_THEME", theme.id)
            .env("TH_TOOL_OS", System.getProperty("os.name"));

        CuRecorder recorder;
        try {
            recorder = new CuRecorder(cast, header, System::nanoTime, 64L << 20);
        } catch (UncheckedIOException ex) {
            throw new ThToolException("record: " + ex.getMessage() + ": " + ex.getCause().getMessage(),
                "check that the directory is writable, or save elsewhere: --here, --dir DIR");
        }
        AtomicBoolean finished = new AtomicBoolean();
        Thread onCtrlC = new Thread(() -> {
            if (finished.compareAndSet(false, true)) {   // Ctrl+C: render what was recorded
                try {
                    recorder.close();
                    finish(recorder.summary(), files, true);
                } catch (RuntimeException ex) {
                    System.err.println("error: " + ex.getMessage());
                }
            }
        }, "th-tool record: Ctrl+C");
        Runtime.getRuntime().addShutdownHook(onCtrlC);
        CuRecorder.Summary summary;
        try {
            summary = CuRecorder.record(System.in, noTee ? null : System.out, recorder);
        } catch (UncheckedIOException ex) {
            throw new ThToolException("record: " + ex.getMessage() + ": " + ex.getCause().getMessage()
                + " (recorded so far: " + cast + ")", null);
        } finally {
            if (finished.compareAndSet(false, true)) {
                try {
                    Runtime.getRuntime().removeShutdownHook(onCtrlC);
                } catch (IllegalStateException ignored) {
                    // already shutting down
                }
            }
        }
        finish(summary, files, false);
        return 0;
    }

    /** renders the files and prints the summary to the standard error */
    private void finish(CuRecorder.Summary summary, List<Path> files, boolean interrupted) {
        List<Path> written = render(summary.cast(), files);
        System.err.println(ThToolHelp.note(tt.ansi, "wrote " + summary.cast() + ": recorded " + summary
            + (interrupted ? " (interrupted)" : "")
            + (summary.truncated() ? " (stopped at 64 MB; the rest was passed on only)" : "")));
        for (Path file : written) {
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + file));
        }
        System.err.flush();
    }

    private List<Path> render(Path cast, List<Path> files) {
        CuAnsi ansi;
        try {
            ansi = CuAnsi.cast(Files.readString(cast, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException ex) {
            throw new ThToolException("record: cannot read the recording back: " + ex.getMessage()
                + " (the recording: " + cast + ")", null);
        }
        ansi = ansi.theme(theme.dumpTheme).fontSize(fontSize).skin(skin);
        if (title != null || command != null) {
            ansi = ansi.terminal(title != null ? title : command);
        }
        List<Path> written = new ArrayList<>();
        for (Path file : new LinkedHashSet<>(files)) {
            try {
                writeRendered(ansi, file, play, gifPoster == GifPoster.last, tt.pngBackground);
            } catch (ThToolException ex) {
                throw new ThToolException(ex.getMessage() + " (the recording: " + cast + ")", ex.hint());
            } catch (IllegalArgumentException | UnsupportedOperationException ex) {
                throw new ThToolException("record: cannot render " + file + ": " + ex.getMessage()
                    + " (the recording: " + cast + ")", "render it again later: th-tool ansi " + cast + " -o FILE");
            }
            written.add(file);
        }
        return written;
    }

    /**
     * @param ansi       the recording
     * @param file       the file to write: {@code .svg} (the last screen, or animated with {@code play}), {@code .png}
     *                   (the last screen), {@code .gif} (the playback), {@code .html} (a player), {@code .txt} (the
     *                   last screen as text)
     * @param play       whether an SVG is animated
     * @param poster     whether a GIF starts with the last screen
     * @param background what a PNG is drawn on
     */
    static void writeRendered(CuAnsi ansi, Path file, boolean play, boolean poster,
                              ThymeleafTool.PngBackground background) {
        if (extension(file).equals("gif")) {
            ThymeleafTool.writeBytes(file, ansi.gif(1, poster));
            return;
        }
        String content = switch (extension(file)) {
            case "svg" -> play ? ansi.svg() : ansi.still().svg();
            case "png" -> ansi.still().svg();
            case "html", "htm" -> ansi.htmlPlayer(file.getFileName().toString());
            default -> ansi.text() + "\n";
        };
        ThymeleafTool.writeFile(file, content, background);
    }

    static String extension(Path file) {
        String n = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = n.lastIndexOf('.');
        return dot < 0 ? "" : n.substring(dot + 1);
    }

    /** {@code TH_TOOL_HOME}, else {@code ~/.th-tool} */
    static Path home() {
        String env = System.getenv("TH_TOOL_HOME");
        return env != null && !env.isBlank() ? Path.of(env) : Path.of(System.getProperty("user.home"), ".th-tool");
    }

    private static int columns() {
        try {
            int c = Integer.parseInt(System.getenv().getOrDefault("COLUMNS", "").strip());
            return c >= 10 && c <= 1000 ? c : 80;
        } catch (NumberFormatException ex) {
            return 80;
        }
    }
}
