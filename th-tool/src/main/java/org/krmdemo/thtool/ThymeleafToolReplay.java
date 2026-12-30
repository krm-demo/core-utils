package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.krmdemo.core.dump.CuAnsi;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;

/**
 * Sub-command {@code replay} of <b>{@code th-tool}</b>: plays a recording ({@code .cast} of {@code th-tool record} or
 * of asciinema) back in the terminal, with its timing, like {@code asciinema play}: faster or slower, pauses
 * shortened, line by line, or just the last screen. Colors follow the rule of th-tool: a terminal gets them, a pipe
 * or a file does not ({@code --color} overrides it). No keys: Ctrl+C stops.
 */
@Command(name = "replay",
    header = "Play a recording back in the terminal, with its timing",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Writes the output of a recording (a @|bold .cast|@ file of @|bold th-tool record|@ or of asciinema) to the standard",
        "output again, with the pauses it had: colors, progress bars and redrawn lines as the terminal",
        "showed them. Pauses longer than the idle limit of the recording (2 seconds when it has none)",
        "are shortened. A terminal gets the colors; a pipe or a file gets the text without escape",
        "sequences (@|bold --color=always|@ keeps them). Ctrl+C stops."
    },
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:done",
        "1:the file cannot be read, or it is not a recording",
        "2:a wrong command line"
    }
)
public class ThymeleafToolReplay implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(index = "0", paramLabel = "REC.cast", description = {"the recording"})
    Path recording;

    @Option(names = "--speed", paramLabel = "X", defaultValue = "1",
        description = {"play X times faster (@|yellow 2|@) or slower (@|yellow 0.5|@) (default: ${DEFAULT-VALUE})"})
    double speed;

    @Option(names = "--idle-limit", paramLabel = "SEC",
        description = {"shorten pauses longer than SEC seconds to it (default: the limit of the recording, else 2)"})
    Double idleLimit;

    @Option(names = "--typed", paramLabel = "SEC",
        description = {"line by line, SEC seconds apart (like @|yellow 0.2|@), whatever the real timing"})
    Double typed;

    @Option(names = "--last", description = {"only the last screen, at once (as @|bold th-tool ansi REC.cast|@ shows it)"})
    boolean last;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** waits between two chunks; tests replace it to run without waiting */
    interface Sleeper {
        void sleep(double seconds) throws InterruptedException;
    }

    static Sleeper sleeper = seconds -> Thread.sleep((long) (seconds * 1000));

    /** escape sequences of a terminal, removed when the output gets no colors */
    private static final Pattern ESCAPES = Pattern.compile(
        "\u001B\\[[0-?]*[ -/]*[@-~]|\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)|\u001B[@-_]");

    @Override
    public Integer call() throws InterruptedException {
        if (!(speed >= 0.1 && speed <= 100)) {
            throw ThToolException.usage("replay --speed " + speed + ": from 0.1 to 100", "for example: --speed 2");
        }
        if (idleLimit != null && !(idleLimit > 0 && idleLimit <= 3600)) {
            throw ThToolException.usage("replay --idle-limit " + idleLimit + ": more than 0 and at most 3600 seconds",
                "for example: --idle-limit 1");
        }
        if (typed != null && !(typed > 0 && typed <= 60)) {
            throw ThToolException.usage("replay --typed " + typed + ": more than 0 and at most 60 seconds",
                "for example: --typed 0.2");
        }
        if (last && typed != null) {
            throw ThToolException.usage("replay: --last and --typed both say how to play; give one of them",
                "--last for the last screen, --typed SEC for line by line");
        }
        String text = read();
        boolean colors = tt.ansi.enabled();
        if (last) {
            CuAnsi ansi = cast(text);
            System.out.println(colors ? ansi.ansiText() : ansi.text());
            System.out.flush();
            return 0;
        }
        List<double[]> times = new ArrayList<>();
        List<String> chunks = new ArrayList<>();
        events(text, times, chunks);
        if (typed != null) {
            String all = String.join("", chunks);
            String[] lines = (colors ? all : plain(all)).split("(?<=\n)");
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) {
                    sleeper.sleep(typed);
                }
                System.out.print(lines[i]);
                System.out.flush();
            }
        } else {
            double previous = 0;
            for (int i = 0; i < chunks.size(); i++) {
                double wait = (times.get(i)[0] - previous) / speed;
                previous = times.get(i)[0];
                if (wait > 0) {
                    sleeper.sleep(wait);
                }
                System.out.print(colors ? chunks.get(i) : plain(chunks.get(i)));
                System.out.flush();
            }
        }
        if (!String.join("", chunks).endsWith("\n")) {
            System.out.println();
        }
        System.out.flush();
        return 0;
    }

    /** the output without escape sequences: a pipe gets the text (carriage returns stay) */
    static String plain(String text) {
        return ESCAPES.matcher(text).replaceAll("");
    }

    private String read() {
        if (!Files.isRegularFile(recording)) {
            throw ThToolException.usage("replay: no file '" + recording + "'",
                "check the path (relative to " + Path.of("").toAbsolutePath() + "); th-tool record saves its "
                    + "recordings in ~/.th-tool/records");
        }
        try {
            String text = Files.readString(recording, StandardCharsets.UTF_8);
            if (!CuAnsi.isCast(text)) {
                throw new ThToolException("replay: " + recording + " is not a recording",
                    "a .cast file of th-tool record or of asciinema (asciicast version 2 or 3)");
            }
            return text;
        } catch (IOException ex) {
            throw new ThToolException("replay: cannot read " + recording + ": " + ex.getMessage(), null);
        }
    }

    private CuAnsi cast(String text) {
        try {
            return CuAnsi.cast(text, idleLimit != null ? idleLimit : 0);
        } catch (IllegalArgumentException ex) {
            throw new ThToolException("replay: " + recording + ": " + ex.getMessage(),
                "a .cast file of th-tool record or of asciinema (asciicast version 2 or 3)");
        }
    }

    /** the output events: their times (pauses shortened to the idle limit) and their data */
    private void events(String text, List<double[]> times, List<String> chunks) {
        ObjectMapper mapper = new JsonMapper();
        List<String> rows = text.lines().filter(line -> !line.isBlank()).toList();
        try {
            JsonNode header = mapper.readTree(rows.getFirst());
            int version = header.path("version").asInt();
            double idle = idleLimit != null ? idleLimit
                : header.path("idle_time_limit").isNumber() ? header.path("idle_time_limit").asDouble() : 2;
            double time = 0;
            double before = 0;
            for (int i = 1; i < rows.size(); i++) {
                JsonNode event = mapper.readTree(rows.get(i));
                if (!event.isArray() || event.size() < 3 || !event.get(0).isNumber()) {
                    throw new ThToolException("replay: " + recording + ", line " + (i + 1)
                        + ": an event is [time, code, data], not " + rows.get(i), null);
                }
                double gap = version == 3 ? event.get(0).asDouble() : event.get(0).asDouble() - before;
                before = event.get(0).asDouble();
                time += Math.max(0, Math.min(gap, idle));
                if ("o".equals(event.get(1).asString())) {
                    times.add(new double[]{time});
                    chunks.add(event.get(2).asString());
                }
            }
        } catch (JacksonException ex) {
            throw new ThToolException("replay: " + recording + ": not JSON: " + ex.getMessage(),
                "a .cast file of th-tool record or of asciinema (asciicast version 2 or 3)");
        }
    }
}
