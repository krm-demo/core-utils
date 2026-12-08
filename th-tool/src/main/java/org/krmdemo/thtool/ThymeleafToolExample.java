package org.krmdemo.thtool;

import lombok.extern.slf4j.Slf4j;
import org.krmdemo.core.sysinfo.CuClassInfo;
import org.krmdemo.core.sysinfo.JarFileInfo;
import org.krmdemo.core.sysinfo.CuSystemInfo;
import org.krmdemo.thtool.jacoco.CoverageTree;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Parameters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * Sub-command {@code example} of <b>{@code th-tool}</b>: renders one of the built-in example pages.
 * Each example reads something, gives it to its template (packed in the jar of {@code th-tool}) as variables
 * and writes a single self-contained HTML page: no JavaScript, no files next to it.
 * <ul>
 *     <li>{@code runtime-info} - this JVM and its host ({@link CuSystemInfo}, variable {@code info});</li>
 *     <li>{@code build-info} - the manifest and the Maven projects of a jar ({@link JarFileInfo},
 *     variable {@code jar}); without {@code --input} the jar of {@code th-tool} itself;</li>
 *     <li>{@code jacoco-coverage} - a JaCoCo XML report as one page with nested packages, sortable by CSS alone
 *     ({@link CoverageTree}, variable {@code report}); without {@code --input} the report of a Gradle
 *     or a Maven build in the current directory.</li>
 * </ul>
 * Every helper of {@code th-tool} ({@code cu}, {@code mh}...) is there too, and so are the variables
 * of {@code --vars-dir}, {@code --var-file} and {@code --var-res}.
 */
@Command(name = "example",
    header = "Render a built-in example page: runtime-info, build-info, jacoco-coverage",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Renders one of the built-in example pages: a single HTML file without JavaScript.",
        "The templates are in the jar of th-tool, and every variable and helper of th-tool is there too."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n"
)
@Slf4j
public class ThymeleafToolExample implements Callable<Integer> {

    /** The names of the examples */
    public static final List<String> NAMES = List.of("runtime-info", "build-info", "jacoco-coverage");

    /** Where the templates of the examples are on the class path */
    public static final String TEMPLATES = "org/krmdemo/thtool/examples/";

    /** The JaCoCo XML reports that {@code jacoco-coverage} looks for, when {@code --input} is not given */
    public static final List<Path> DEFAULT_JACOCO_XML = List.of(
        Path.of("build/reports/jacoco/test/jacocoTestReport.xml"),
        Path.of("target/site/jacoco/jacoco.xml"));

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(paramLabel = "NAME", completionCandidates = Names.class,
        description = {
            "@|yellow runtime-info|@: this JVM and its host;",
            "@|yellow build-info|@: the manifest and the Maven projects of a jar",
            "  (default: the jar of th-tool);",
            "@|yellow jacoco-coverage|@: a JaCoCo XML report with nested packages,",
            "  sortable without JavaScript (default: the report of a Gradle or",
            "  a Maven build in the current directory: build/reports/jacoco/test/",
            "  jacocoTestReport.xml or target/site/jacoco/jacoco.xml)"
        })
    String name;

    @Option(names = {"-i", "--input"}, paramLabel = "FILE",
        description = {"what to render: a jar for @|yellow build-info|@,", "a JaCoCo XML report for @|yellow jacoco-coverage|@"})
    Path input;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"the HTML file to write (directories are created)", "(default: the standard output)"})
    Path output;

    @Option(names = {"--title"}, paramLabel = "TEXT",
        description = {"the title of the page", "(default: the name of the report, the jar or the host)"})
    String title;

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
        if (input != null && !Files.isRegularFile(input)) {
            throw ThToolException.usage("--input " + input + ": no such file",
                "a relative path starts at the current directory '" + Path.of("").toAbsolutePath() + "'");
        }
        tt.initVars();
        String pageTitle;
        switch (name) {
            case "runtime-info" -> {
                CuSystemInfo info = CuSystemInfo.current();
                tt.varsCtx.setVariable("info", info);
                pageTitle = "Runtime of " + info.hostName();
            }
            case "build-info" -> {
                JarFileInfo jar = input != null ? JarFileInfo.read(input) : new CuClassInfo(ThymeleafTool.class).getJarFileInfo();
                if (jar == null) {
                    throw ThToolException.usage("th-tool does not run from a jar here",
                        "give the jar to show: th-tool example build-info --input some.jar");
                }
                tt.varsCtx.setVariable("jar", jar);
                pageTitle = "Build of " + jar.path().getFileName();
            }
            default -> {
                Path xml = input != null ? input : defaultJacocoXml(Path.of(""));
                if (xml == null) {
                    throw ThToolException.usage("no JaCoCo XML report in " + DEFAULT_JACOCO_XML.stream()
                            .map(String::valueOf).collect(Collectors.joining(" or ")),
                        "give one: th-tool example jacoco-coverage --input path/to/jacoco.xml");
                }
                CoverageTree.Node report = CoverageTree.fromXml(xml);
                tt.varsCtx.setVariable("report", report);
                pageTitle = "Coverage of " + report.getName();
            }
        }
        tt.varsCtx.setVariable("title", title != null ? title : pageTitle);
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
     * @param projectDir the directory of a Gradle or Maven project
     * @return the first JaCoCo XML report of {@link #DEFAULT_JACOCO_XML} that is there, or {@code null}
     */
    static Path defaultJacocoXml(Path projectDir) {
        return DEFAULT_JACOCO_XML.stream().map(projectDir::resolve).filter(Files::isRegularFile).findFirst().orElse(null);
    }
}
