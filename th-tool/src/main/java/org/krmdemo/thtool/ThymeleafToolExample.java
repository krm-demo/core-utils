package org.krmdemo.thtool;

import lombok.extern.slf4j.Slf4j;
import org.krmdemo.core.sysinfo.CuClassInfo;
import org.krmdemo.core.sysinfo.JarFileInfo;
import org.krmdemo.core.sysinfo.CuSystemInfo;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Parameters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Sub-command {@code example} of <b>{@code th-tool}</b>: renders one of the built-in example pages.
 * Each example reads something, gives it to its template (packed in the jar of {@code th-tool}) as variables
 * and writes a single self-contained HTML page, with no files next to it.
 * <ul>
 *     <li>{@code runtime-info} - this JVM and its host ({@link CuSystemInfo}, variable {@code info});</li>
 *     <li>{@code build-info} - the manifest and the Maven projects of a jar ({@link JarFileInfo},
 *     variable {@code jar}); without {@code --input} the jar of {@code th-tool} itself;</li>
 *     <li>{@code svg-viewport} - SVG pictures from files, directories and URLs ({@link SvgSource}, variable
 *     {@code svgs}), each in a resizable box with what it sees, which of its CSS rules match and why, and in panes
 *     with splitters; the only example with a script in the page.</li>
 * </ul>
 * Every helper of {@code th-tool} ({@code cu}, {@code mh}...) is there too, and so are the variables
 * of {@code --vars-dir}, {@code --var-file} and {@code --var-res}.
 */
@Command(name = "example",
    header = "Render a built-in example page: runtime-info, build-info, svg-viewport",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Renders one of the built-in example pages: a single self-contained HTML file that also works",
        "opened from the disk (file://). runtime-info and build-info have no JavaScript; svg-viewport has",
        "a small script that resizes the pictures and measures them in the browser.",
        "The templates are in the jar of th-tool, and every variable and helper of th-tool is there too."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n"
)
@Slf4j
public class ThymeleafToolExample implements Callable<Integer> {

    /** The names of the examples */
    public static final List<String> NAMES = List.of("runtime-info", "build-info", "svg-viewport");

    /** Where the templates of the examples are on the class path */
    public static final String TEMPLATES = "org/krmdemo/thtool/examples/";

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(index = "0", paramLabel = "NAME", completionCandidates = Names.class,
        description = {
            "@|yellow runtime-info|@: this JVM and its host;",
            "@|yellow build-info|@: the manifest and the Maven projects of a jar",
            "  (default: the jar of th-tool);",
            "@|yellow svg-viewport|@: SVG pictures in resizable boxes and panes, with what",
            "  each one sees, which of its @media and @container rules match and why"
        })
    String name;

    @Parameters(index = "1..*", paramLabel = "SVG", arity = "0..*",
        description = {
            "for @|yellow svg-viewport|@: an SVG file, a directory (its *.svg files) or an",
            "  http:// or https:// URL; one or more"
        })
    List<String> svgs = new ArrayList<>();

    @Option(names = {"-i", "--input"}, paramLabel = "FILE",
        description = {"what to render: a jar for @|yellow build-info|@"})
    Path input;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"the HTML file to write (directories are created); a directory",
            "(an existing one, or ending with /) gets index.html", "(default: the standard output)"})
    String outputArg;

    /** the file that {@code --output} names, or {@code null} for the standard output */
    Path output;

    @Option(names = {"--title"}, paramLabel = "TEXT",
        description = {"the title of the page", "(default: the name of the report, the jar or the host)"})
    String title;

    /** what {@code example} writes */
    enum Format { text, html }

    @Option(names = {"-f", "--format"}, paramLabel = "FORMAT",
        description = {"@|yellow text|@: the same content as sections of names and values, in colors",
            "  on a terminal (see --color); @|yellow html|@: the page; for @|yellow svg-viewport|@",
            "  the text is a list of the pictures: size, viewBox, rules",
            "(default: text on a terminal, html in a pipe, a file and with --output)"})
    Format format;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** the names of the examples, for the help and the shell completion */
    static class Names implements Iterable<String> {
        @Override
        public java.util.Iterator<String> iterator() {
            return NAMES.iterator();
        }
    }

    @Override
    public Integer call() {
        if (!NAMES.contains(name)) {
            List<String> similar = CuRegistry.suggest(name, NAMES);
            throw ThToolException.usage("unknown example '" + name + "'"
                + (similar.isEmpty() ? "" : " - did you mean '" + String.join("' or '", similar) + "'?"),
                "the examples: " + String.join(", ", NAMES));
        }
        boolean svgViewport = name.equals("svg-viewport");
        if (svgViewport && svgs.isEmpty()) {
            throw ThToolException.usage("svg-viewport needs at least one SVG: a file, a directory or an http(s) URL",
                "th-tool example svg-viewport logo.svg https://example.org/icon.svg --output page.html");
        }
        if (!svgViewport && !svgs.isEmpty()) {
            throw ThToolException.usage("unexpected argument '" + svgs.get(0) + "' of th-tool example " + name,
                "only svg-viewport takes SVG files or URLs after its name");
        }
        if (svgViewport && input != null) {
            throw ThToolException.usage("svg-viewport takes no --input",
                "give the SVG files or URLs after its name: th-tool example svg-viewport a.svg b.svg");
        }
        output = outputFile(outputArg);
        if (input != null && !Files.isRegularFile(input)) {
            throw ThToolException.usage("--input " + input + ": no such file",
                "a relative path starts at the current directory '" + Path.of("").toAbsolutePath() + "'");
        }
        tt.initVars();
        String pageTitle;
        Object shown;
        switch (name) {
            case "runtime-info" -> {
                CuSystemInfo info = CuSystemInfo.current();
                tt.varsCtx.setVariable("info", info);
                shown = info;
                pageTitle = "Runtime of " + info.hostName();
            }
            case "svg-viewport" -> {
                List<SvgSource> loaded = SvgSource.load(svgs);
                tt.varsCtx.setVariable("svgs", loaded.stream().map(SvgSource::toMap).toList());
                shown = loaded;
                pageTitle = "SVG viewport: " + String.join(", ", loaded.stream().map(SvgSource::name).toList());
            }
            default -> {
                JarFileInfo jar = input != null ? JarFileInfo.read(input) : new CuClassInfo(ThymeleafTool.class).getJarFileInfo();
                if (jar == null) {
                    throw ThToolException.usage("th-tool does not run from a jar here",
                        "give the jar to show: th-tool example build-info --input some.jar");
                }
                tt.varsCtx.setVariable("jar", jar);
                shown = jar;
                pageTitle = "Build of " + jar.path().getFileName();
            }
        }
        String heading = title != null ? title : pageTitle;
        tt.varsCtx.setVariable("title", heading);
        Format chosen = format != null ? format : output == null && ThToolTerminal.isTerminal() ? Format.text : Format.html;
        if (chosen == Format.text) {
            String text = text(heading, shown, tt.ansi);
            if (output == null) {
                System.out.print(text);
                System.out.flush();
            } else {
                ThymeleafTool.writeFile(output, text, tt.pngBackground);
                System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
            }
            return 0;
        }
        String html;
        try {
            html = render(tt, name);
        } catch (RuntimeException ex) {
            throw tt.failure(ex, null);
        }
        if (output == null) {
            System.out.print(html);
            System.out.flush();
        } else {
            ThymeleafTool.writeFile(output, html, tt.pngBackground);
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
            log.info("... the example '{}' is written into '{}'", name, output.toAbsolutePath().normalize());
        }
        return 0;
    }

    /**
     * @param arg the value of {@code --output}, or {@code null}
     * @return the file to write: {@code index.html} in a directory (an existing one, or a path ending with a
     *         separator), else the path itself; {@code null} for the standard output
     */
    static Path outputFile(String arg) {
        if (arg == null) {
            return null;
        }
        Path path = Path.of(arg);
        boolean dir = arg.endsWith("/") || arg.endsWith(java.io.File.separator) || Files.isDirectory(path);
        return dir ? path.resolve("index.html") : path;
    }

    /**
     * @param tt   a {@code th-tool} with its variables set
     * @param name the name of an example
     * @return the page of that example
     */
    static String render(ThymeleafTool tt, String name) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver(ThymeleafToolExample.class.getClassLoader());
        resolver.setPrefix(TEMPLATES);
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCheckExistence(true);
        tt.templateEngine.addTemplateResolver(resolver);
        return tt.templateEngine.process(name, tt.varsCtx);
    }

    /**
     * @param heading the title
     * @param shown   a {@link CuSystemInfo}, a {@link JarFileInfo} or a list of {@link SvgSource}
     * @param ansi    the colors of the output
     * @return the same content as the page: a heading, a line under it, then sections of names and values
     */
    static String text(String heading, Object shown, picocli.CommandLine.Help.Ansi ansi) {
        String sub;
        Map<String, Map<String, ?>> sections = new LinkedHashMap<>();
        if (shown instanceof CuSystemInfo info) {
            sub = info.javaVendor() + " Java " + info.javaVersion() + " on " + info.osName();
            Map<String, Object> java = new LinkedHashMap<>();
            java.put("version", info.javaVersion());
            java.put("vendor", info.javaVendor());
            java.put("virtual machine", info.vmName());
            java.put("home", info.javaHome());
            java.put("default charset", info.defaultCharset());
            java.put("time zone", info.timeZone());
            java.put("locale", info.locale());
            sections.put("Java", java);
            Map<String, Object> process = new LinkedHashMap<>();
            process.put("process id", info.pid());
            process.put("started", info.startTime());
            process.put("uptime", info.uptime());
            process.put("user", info.userName());
            process.put("working directory", info.currentDir());
            process.put("temporary directory", info.tempDir());
            sections.put("Process", process);
            Map<String, Object> host = new LinkedHashMap<>();
            host.put("host name", info.hostName());
            host.put("operating system", info.osName() + " " + info.osVersion());
            host.put("processors", info.processors());
            host.put("heap (used / taken / max)", (info.totalMemoryMb() - info.freeMemoryMb()) + " / "
                + info.totalMemoryMb() + " / " + info.maxMemoryMb() + " MB");
            sections.put("Host", host);
        } else if (shown instanceof List<?> list) {
            sub = list.size() + (list.size() == 1 ? " picture" : " pictures")
                + " \u00B7 the page: th-tool example svg-viewport ... --output page.html";
            for (Object item : list) {
                SvgSource svg = (SvgSource) item;
                Map<String, Object> props = new LinkedHashMap<>();
                props.put("from", svg.source());
                props.put("size", svg.text().getBytes(java.nio.charset.StandardCharsets.UTF_8).length + " bytes");
                String w = svg.rootAttribute("width"), h = svg.rootAttribute("height");
                props.put("width x height", w == null && h == null ? "(none: as large as the box)"
                    : (w == null ? "auto" : w) + " x " + (h == null ? "auto" : h));
                String viewBox = svg.rootAttribute("viewBox");
                props.put("viewBox", viewBox == null ? "(none: nothing is scaled)" : viewBox);
                props.put("rules", svg.count("@media") + " @media, " + svg.count("@container") + " @container");
                sections.put(svg.name(), props);
            }
        } else {
            JarFileInfo jar = (JarFileInfo) shown;
            sub = jar.path() + " \u00B7 " + jar.sizeBytes() / 1024 + " KB \u00B7 " + jar.entriesCount()
                + " entries \u00B7 modified " + jar.lastModified();
            jar.mavenProjects().forEach((project, props) -> sections.put("Maven project " + project, props));
            sections.put("Manifest", jar.manifestMain().isEmpty() ? Map.of("(none)", "this jar has no manifest")
                : jar.manifestMain());
            jar.manifestSections().forEach((entry, attrs) -> sections.put("Manifest section " + entry, attrs));
        }
        StringBuilder sb = new StringBuilder();
        sb.append(ThToolHelp.style(ansi, heading, 1)).append('\n');
        sb.append(ThToolHelp.style(ansi, sub, 2)).append('\n');
        for (Map.Entry<String, Map<String, ?>> section : sections.entrySet()) {
            sb.append('\n').append(ThToolHelp.style(ansi, section.getKey(), 1, 4)).append('\n');
            int width = section.getValue().keySet().stream().mapToInt(String::length).max().orElse(0);
            List<String> rows = new ArrayList<>();
            section.getValue().forEach((key, value) -> rows.add("  " + ThToolHelp.style(ansi, key, 36)
                + " ".repeat(width - key.length() + 2) + value));
            rows.forEach(row -> sb.append(row).append('\n'));
        }
        return sb.toString();
    }
}
