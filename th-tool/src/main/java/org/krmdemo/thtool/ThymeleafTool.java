package org.krmdemo.thtool;

import org.krmdemo.core.plot.SvgRaster;
import org.apache.commons.io.function.Uncheck;
import org.apache.commons.io.function.IOSupplier;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.krmdemo.thtool.jacoco.JacocoHelper;
import org.krmdemo.thtool.opentest4j.OpenTest4jHelper;
import org.krmdemo.thtool.helpers.ArtifactoryHelper;
import org.krmdemo.thtool.helpers.BadgesHelper;
import org.krmdemo.thtool.helpers.CatalogHelper;
import org.krmdemo.thtool.cu.CuRegistry;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;
import org.krmdemo.thtool.helpers.FilesHelper;
import org.krmdemo.thtool.helpers.GitHelper;
import org.krmdemo.thtool.helpers.GithubBadgeHelper;
import org.krmdemo.thtool.helpers.GithubHelper;
import org.krmdemo.thtool.helpers.GithubInputsHelper;
import org.krmdemo.thtool.helpers.MarkdownHelper;
import org.krmdemo.thtool.helpers.MavenHelper;
import org.krmdemo.thtool.helpers.ZeroSpaceHelper;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.templatemode.TemplateMode;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.HelpCommand;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ScopeType;
import picocli.CommandLine.Spec;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import org.krmdemo.core.io.CuProperties;

import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;
import static org.krmdemo.core.collect.CuStreams.sortedSet;
import static org.krmdemo.thtool.ThymeleafToolCtx.DEFAULT_VARS_DIR;

/**
 * This class represents <b>{@code th-tool}</b> that could be used to process {@code *.md.th}, {@code *.html.th}
 * and other <a href="https://www.thymeleaf.org/">Thymeleaf</a>-templates, and to evaluate expressions.
 * <hr/>
 * The command line is described in {@code th-tool/CLAUDE.md}: complete help in colors ({@link ThToolHelp}),
 * working examples ({@link ThToolExamples}) and clear errors. The Java API throws the same errors as the command
 * line prints: {@link ThToolException}.
 * <pre>
 * ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -&gt; ctx.setVariable("name", "Ann"));
 * tt.evaluate("'Hello, ' + name");                            // "Hello, Ann"
 * tt.processTemplateContent("&lt;p&gt;[(${name})]&lt;/p&gt;");          // "&lt;p&gt;Ann&lt;/p&gt;"
 * </pre>
 *
 * @see <a href="https://picocli.info/"><b>picocli</b> - a mighty tiny command line interface</a>
 * @see <a href="https://belief-driven-design.com/thymeleaf-part-1-basics-3a1d9/">
 *     Templating with <b>Thymeleaf</b>: The Basics (Part 1)
 * </a>
 */
@Command(name = "th-tool",
    versionProvider = ThymeleafTool.Version.class,
    subcommands = {
        ThymeleafToolEval.class, ThymeleafToolProc.class, ThymeleafToolProcDir.class, ThymeleafToolDiff.class,
        ThymeleafToolAnsi.class, ThymeleafToolRecord.class, ThymeleafToolReplay.class,
        ThymeleafToolExample.class,
        HelpCommand.class
    },
    mixinStandardHelpOptions = true,
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    usageHelpAutoWidth = true,
    synopsisHeading = "%n",
    customSynopsis = {
        "Usage: @|bold th-tool|@ [@|yellow OPTIONS|@] @|bold COMMAND|@ [@|yellow ARGS|@]...",
        "   or: @|bold jbang th-tool@krm-demo/core-utils|@ [@|yellow OPTIONS|@] @|bold COMMAND|@ [@|yellow ARGS|@]...",
    },
    descriptionHeading = "%n",
    description = {
        "Renders Thymeleaf templates (Markdown, HTML, SVG, any text) and evaluates expressions,",
        "with variables from JSON and .properties files and helpers for text, files, git and LaTeX."
    },
    commandListHeading = "%n@|bold Commands:|@%n",
    optionListHeading = "%n@|bold Options|@ (before or after the command):%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:success",
        "1:an error while running: a template, a file, data",
        "2:a wrong command line: an unknown command or option, a wrong value",
        "3:diff --exit-code: the files differ"
    }
)
@Slf4j
public class ThymeleafTool implements Runnable {

    @Option(
        names = {"--var-file"},
        paramLabel = "NAME=FILE",
        scope = ScopeType.INHERIT,
        description = {
            "a variable from a JSON, YAML or XML file (an object or an array) or a .properties file:",
            "@|yellow person=data/person.json|@, @|yellow conf=app.yaml|@, @|yellow pom=pom.xml|@,",
            "@|yellow conf=app.properties|@; @|yellow data=-|@ reads the standard input (XML when it",
            "starts with <, else YAML or JSON); can be repeated"
        })
    String[] varFilePairs;

    @Option(
        names = {"--var-res"},
        paramLabel = "NAME=RES",
        scope = ScopeType.INHERIT,
        description = {
            "a variable from a resource on the class path, like",
            "@|yellow build=META-INF/build.properties|@ (can be repeated)"
        })
    String[] varResPairs;

    @Option(
        names = {"--vars-dir"},
        paramLabel = "DIR",
        scope = ScopeType.INHERIT,
        defaultValue = DEFAULT_VARS_DIR,
        description = {
            "a directory of variables: @|yellow var-person.json|@ (or .yaml, .yml, .xml) is the",
            "variable @|blue person|@, @|yellow var-conf.properties|@ is @|blue conf|@ (default: @|yellow ${DEFAULT-VALUE}|@,",
            "read only when it exists)"
        })
    File varsDir;

    @Option(
        names = {"--cu"},
        paramLabel = "[NAME=]CLASS",
        scope = ScopeType.INHERIT,
        description = {
            "a class whose public static methods join @|blue cu|@: @|yellow com.acme.TextUtils|@",
            "gives @|blue cu.slug(...)|@ and @|blue cu.TextUtils.slug(...)|@, @|yellow text=com.acme.TextUtils|@",
            "gives only @|blue cu.text.slug(...)|@ (classes with @|bold @CU|@ need no option)"
        })
    String[] cuClasses;

    @Option(
        names = {"--color"},
        paramLabel = "WHEN",
        scope = ScopeType.INHERIT,
        defaultValue = "auto",
        description = {
            "colors: @|yellow auto|@ (on a terminal, unless @|bold NO_COLOR|@ is set),",
            "@|yellow always|@ or @|yellow never|@"
        })
    ColorWhen color;

    @Option(
        names = {"--png-background"},
        paramLabel = "BG",
        scope = ScopeType.INHERIT,
        defaultValue = "white",
        description = {
            "what a @|yellow .png|@ or @|yellow .ico|@ output is drawn on: @|yellow white|@ (default) or",
            "@|yellow transparent|@ (an icon: the edges of the shapes become alpha)"
        })
    PngBackground pngBackground;

    @Option(
        names = {"--help-ex", "--help-examples"},
        scope = ScopeType.INHERIT,
        description = {
            "the help with its examples and their whole output: @|bold th-tool --help-ex|@,",
            "@|bold th-tool eval --help-ex|@"
        })
    boolean helpEx;

    @Option(
        names = {"--debug"},
        scope = ScopeType.INHERIT,
        description = {
            "errors with the chain of causes and the stack trace",
            "(the same: @|bold TH_TOOL_DEBUG=1|@)"
        })
    boolean debug;

    @Spec
    CommandSpec spec; // <-- injected by picocli

    /** when to use colors */
    public enum ColorWhen { auto, always, never }

    /** what a picture is drawn on */
    public enum PngBackground {
        white, transparent;

        SvgRaster.Background raster() {
            return this == transparent ? SvgRaster.Background.TRANSPARENT : SvgRaster.Background.WHITE;
        }
    }

    /**
     * An instance of {@link TemplateEngine Thymeleaf's Template Engine}
     */
    final TemplateEngine templateEngine = new TemplateEngine();

    /**
     * An instance of {@link TemplateEngine Thymeleaf's Context} that holds the variables for templates
     */
    final ThymeleafToolCtx varsCtx = new ThymeleafToolCtx();

    /** the colors of the output: off for the Java API, chosen by {@code --color} on the command line */
    Ansi ansi = Ansi.OFF;

    @SafeVarargs
    @SuppressWarnings("varargs")
    public ThymeleafTool(Consumer<ThymeleafToolCtx>... ctxInitArr) {
        Arrays.stream(ctxInitArr).forEach(init -> init.accept(varsCtx));
    }

    /**
     * The default {@value ThymeleafToolCtx#DEFAULT_VARS_DIR} is read only when it exists, so th-tool runs in any
     * directory; a {@code --vars-dir} given explicitly must exist.
     *
     * @param dir the value of {@code --vars-dir}
     * @return {@code true} if the directory should be read (a missing explicit one is then reported)
     */
    static boolean shouldReadVarsDir(File dir) {
        // compared as File: the default is site\th-vars on Windows
        return dir != null && (dir.isDirectory() || !new File(DEFAULT_VARS_DIR).equals(dir));
    }

    /**
     * Initialize <b>{@code th-tool}</b> variables to be used in subcommands.
     *
     * @throws ThToolException when a variable cannot be read (with the same message as the command line prints)
     */
    public void initVars() {
        if (shouldReadVarsDir(varsDir)) {
            logInfo("- varsDir = '%s';", () -> varsDir.getCanonicalPath());
            varsCtx.processDirectory(varsDir);
        }
        if (varFilePairs != null) {
            logInfo("- varFilePairs --> %s", () -> Arrays.toString(varFilePairs));
            for (String varPair : varFilePairs) {
                varsCtx.processVarFilePair(varPair);
            }
        }
        if (varResPairs != null) {
            logInfo("- varResPairs --> %s", () -> Arrays.toString(varResPairs));
            for (String varPair : varResPairs) {
                varsCtx.processVarResourcePair(varPair);
            }
        }
        if (cuClasses != null) {
            logInfo("- cuClasses --> %s", () -> Arrays.toString(cuClasses));
            CuRegistry cuRegistry = CoreUtilsHelper.fromCtx(varsCtx).registry();
            for (String cuClass : cuClasses) {
                try {
                    cuRegistry.add(cuClass, Thread.currentThread().getContextClassLoader());
                } catch (RuntimeException ex) {
                    throw new ThToolException("--cu " + cuClass + ": " + ex.getMessage(),
                        "the class must be on the class path, like: jbang --deps com.acme:text:1.0 th-tool@krm-demo/core-utils"
                            + " --cu com.acme.TextUtils ...",
                        ThToolException.EXIT_USAGE, ex, null);
                }
            }
        }
        // Here the predefined helper-objects are registered in Thymeleaf-Context
        varsCtx.setVariable("mh", new MavenHelper());
        varsCtx.setVariable("zh", new ZeroSpaceHelper());
        logInfo("... variables and helpers with following names are available in templates --> %s",
            () -> dumpAsJsonTxt(sortedSet(varsCtx.getVariableNames().stream())));
    }

    /**
     * @param templateContent the content of 'th-tool' template to process
     *                        by {@link ThymeleafTool#templateEngine Thymeleaf-Engine}
     *                        with {@link ThymeleafTool#varsCtx th-tool variables}
     * @return the rendered template, or {@code null} for a blank one
     * @throws ThToolException when the template is wrong (the report of the command line, with the line and a caret)
     */
    public String processTemplateContent(String templateContent) {
        if (StringUtils.isBlank(templateContent)) {
            return null;
        }
        varsCtx.getThToolHelper().setInputFile(null); // <-- no input-file is available in this thread
        try {
            return templateEngine.process(templateContent, varsCtx);
        } catch (RuntimeException ex) {
            throw failure(ex, null);
        }
    }

    /**
     * Evaluates an expression, the inside of {@code ${...}} in a template, with the variables of this th-tool.
     *
     * @param expression a Thymeleaf (OGNL) expression, like {@code cu.env.HOME} or {@code 1 + 2}
     * @return its value as it is: a string, a number, a list, a map, any object (or {@code null})
     * @throws ThToolException when the expression is wrong (the report of the command line, with a caret)
     */
    public Object evaluate(String expression) {
        if (StringUtils.isBlank(expression)) {
            throw ThToolException.usage("the expression is empty", "for example: th-tool eval '1 + 2'");
        }
        varsCtx.getThToolHelper().setInputFile(null);
        Capture capture = new Capture();
        varsCtx.setVariable(Capture.NAME, capture);
        try {
            // a template of one expression, whose value is kept as it is (not turned into text)
            String template = "[(${" + Capture.NAME + ".set(" + expression + ")})]";
            templateEngine.process(new TemplateSpec(template, TemplateMode.TEXT), varsCtx);
            return capture.value;
        } catch (RuntimeException ex) {
            throw failure(ex, expression);
        } finally {
            varsCtx.removeVariable(Capture.NAME);
        }
    }

    /**
     * Keeps the value of an expression in {@link #evaluate}: a template can only give text.
     */
    public static final class Capture {

        /** the name of the variable while an expression is evaluated */
        static final String NAME = "__thToolCapture";

        private Object value;

        /**
         * @param value the value of the expression
         * @return nothing to render
         */
        public String set(Object value) {
            this.value = value;
            return "";
        }
    }

    /**
     * {@code th-tool} with options but no command, like {@code th-tool --color never}: the help, as without arguments
     */
    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }

    /**
     * @return whether errors are reported with all details ({@code --debug} or {@code TH_TOOL_DEBUG=1})
     */
    public boolean isDebug() {
        return debug || ThToolErrors.debugFromEnv();
    }

    /**
     * @param failure what was thrown while processing a template
     * @return a short report (or a detailed one with {@code --debug}): where the error is and how to fix it
     */
    public String errorReport(Throwable failure) {
        return failure(failure, null).report();
    }

    /**
     * @param failure    what was thrown
     * @param expression the expression that was evaluated, or {@code null}
     * @return the error as the command line reports it
     */
    ThToolException failure(Throwable failure, String expression) {
        log.error("th-tool failed", failure);
        return ThToolErrors.exception(failure, varsCtx.getVariableNames(), isDebug(), expression);
    }

    /**
     * @return the names of the variables (to suggest the right one for a typo)
     */
    List<String> variableNames() {
        return List.copyOf(varsCtx.getVariableNames());
    }

    // --------------------------------------------------------------------------------------------

    /**
     * JVM entry-point of <b>{@code th-tool}</b>
     *
     * @param args command-line arguments that will be processed by PicoCli-framework
     *
     * @see <a href="https://foojay.io/today/creating-a-command-line-tool-with-jbang-and-picocli-to-generate-release-notes/">
     *     Creating a Command Line Tool with JBang and PicoCLI to Generate Release Notes
     * </a>
     */
    public static void main(String... args) {
        ThToolTerminal.setUp();  // UTF-8 in pipes and files, on every system
        exit.accept(executeMain(args));
    }

    /** how {@link #main} ends the JVM with the exit code; a test replaces it to check the code */
    static IntConsumer exit = System::exit;

    /**
     * Used in functional-tests - the same as {@link #main(String...)},
     * but without invocation of {@link System#exit(int)} to be able to verify things.
     *
     * @param args command-line arguments that will be processed by PicoCli-framework
     * @return system exit-code ({@code 0} means that everything is OK)
     */
    public static int executeMain(String... args) {
        ThymeleafTool tt = newWithHelpers();
        List<String> helpEx = helpExPath(args);
        if (helpEx != null) {
            // --help-ex before anything else: "eval --help-ex" needs no EXPRESSION, like "eval --help"
            CommandLine cmd = commandLine(tt, ThToolHelp.ansi(args), true);
            for (String name : helpEx) {
                cmd = cmd.getSubcommands().get(name);
            }
            cmd.usage(cmd.getOut());
            return 0;
        }
        CommandLine cmd = commandLine(tt, ThToolHelp.ansi(args));
        if (args.length == 0) {
            cmd.usage(cmd.getOut());  // no arguments: the help, like --help
            return 0;
        }
        return cmd.execute(args);
    }

    /** the names of the option that asks for the help with its examples */
    static final List<String> HELP_EX = List.of("--help-ex", "--help-examples");

    /**
     * @param args the command line
     * @return {@code null} without {@code --help-ex}; else the command whose help it asks for: empty for th-tool,
     *         {@code [eval]} for {@code eval --help-ex}, {@code help eval --help-ex} or {@code --help-ex help eval}
     */
    static List<String> helpExPath(String... args) {
        boolean asked = false;
        String command = null;
        boolean afterHelp = false;
        for (String arg : args) {
            if (arg.equals("--")) {
                break;
            }
            if (HELP_EX.contains(arg)) {
                asked = true;
            } else if (!arg.startsWith("-") && command == null && SUBCOMMANDS.contains(arg)) {
                if (arg.equals("help") && !afterHelp) {
                    afterHelp = true;
                } else {
                    command = arg;
                }
            }
        }
        return !asked ? null : command == null ? List.of() : List.of(command);
    }

    /** the names of the commands, from the annotation of this class */
    static final List<String> SUBCOMMANDS = Arrays.stream(ThymeleafTool.class.getAnnotation(Command.class).subcommands())
        .map(c -> c.getAnnotation(Command.class).name()).toList();

    /**
     * @return a th-tool with every helper of the command line
     */
    static ThymeleafTool newWithHelpers() {
        // TODO: the way to register th-tool-helper must be re-engineered with usage of ClassIndex-annotations and SPI
        return new ThymeleafTool(
            ArtifactoryHelper::register,
            BadgesHelper::register,
            CatalogHelper::register,
            CoreUtilsHelper::register,
            FilesHelper::register,
            GitHelper::register,
            GithubHelper::register,
            GithubInputsHelper::register,
            GithubBadgeHelper::register,
            OpenTest4jHelper::register,
            JacocoHelper::register,
            MarkdownHelper::register
        );
    }

    /**
     * @param tt   the th-tool to run
     * @param ansi the colors of the help, the errors and the output
     * @return the command line of th-tool, with its help sections and its handlers of errors
     */
    static CommandLine commandLine(ThymeleafTool tt, Ansi ansi) {
        return commandLine(tt, ansi, false);
    }

    /**
     * @param tt       the th-tool to run
     * @param ansi     the colors of the help, the errors and the output
     * @param examples the help with every example and its output ({@code --help-ex})
     * @return the command line of th-tool
     */
    static CommandLine commandLine(ThymeleafTool tt, Ansi ansi, boolean examples) {
        tt.ansi = ansi;
        CommandLine cmd = new CommandLine(tt);
        ThToolHelp.configure(cmd, ansi, examples);
        cmd.setParameterExceptionHandler(ThToolHelp::onWrongCommandLine);
        cmd.setExecutionExceptionHandler((ex, sub, parseResult) -> ThToolHelp.onError(tt, sub, ex));
        return cmd;
    }

    /**
     * The version of {@code th-tool} for {@code --version}: from the build information in its jar
     * (see {@link org.krmdemo.core.buildinfo.MavenBuildInfo})
     */
    static class Version implements CommandLine.IVersionProvider {

        /** where the build of {@code th-tool} writes its build information */
        static final String BUILD_INFO = "/META-INF/maven/io.github.krm-demo/th-tool/maven-project.properties";

        /** where the native binary of a release keeps the jars and the workflow run it was made from */
        static final String NATIVE_BUILD_INFO = "/META-INF/th-tool/native-build.properties";

        @Override
        public String[] getVersion() {
            Map<String, String> props = CuProperties.propsMapResource(BUILD_INFO);
            String built = "built at " + props.getOrDefault("maven-project.build-date-time", "(unknown time)");
            String commit = props.get("build.commit");
            String url = props.get("build.url");
            if (url != null) {
                built += " by " + url + (commit == null ? "" : " (commit " + commit.substring(0, Math.min(7, commit.length())) + ")");
            }
            List<String> lines = new ArrayList<>(List.of(
                "th-tool " + version() + (isNative() ? " (native binary, " + System.getProperty("os.name")
                    + " " + System.getProperty("os.arch") + ")" : ""),
                built,
                "Java " + Runtime.version() + " (" + System.getProperty("java.vendor") + ")"));
            // the native binary of a release: from which jars and by which workflow run (written by krm-demo/th-tool-native)
            Map<String, String> nativeBuild = CuProperties.propsMapResource(NATIVE_BUILD_INFO);
            if (nativeBuild.containsKey("native.source")) {
                lines.add("native binary of " + nativeBuild.get("native.source") + " by " + nativeBuild.get("native.url"));
            }
            return lines.toArray(String[]::new);
        }

        /**
         * @return {@code true} in a native binary (krm-demo/th-tool-native), {@code false} on the JVM
         */
        static boolean isNative() {
            return System.getProperty("org.graalvm.nativeimage.imagecode") != null;
        }

        /**
         * @return the version of th-tool, like {@code 21.31.0}
         */
        static String version() {
            return CuProperties.propsMapResource(BUILD_INFO).getOrDefault("maven-project.version", "(unknown version)");
        }
    }

    /**
     * @param file    the file to write (its directories are created); a {@code .png} file gets the SVG content drawn
     *                as a picture (2 pixels per unit, on white), a {@code .ico} file an icon of 16, 32 and 48 pixels
     * @param content what to write
     * @throws ThToolException when it cannot be written, or when a picture is asked for a content that is not
     *                         SVG or cannot be drawn
     */
    static void writeFile(Path file, String content) {
        writeFile(file, content, PngBackground.white);
    }

    /**
     * @param file  the file to write (directories are created)
     * @param bytes what to write, like a GIF
     */
    static void writeBytes(Path file, byte[] bytes) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(file, bytes);
        } catch (IOException ex) {
            throw new ThToolException("cannot write '" + file + "': " + ex.getMessage(),
                "check that the directory is writable", ThToolException.EXIT_ERROR, new UncheckedIOException(ex), null);
        }
    }

    /**
     * @param file       the file to write, as {@link #writeFile(Path, String)}
     * @param content    what to write
     * @param background what a {@code .png} or {@code .ico} is drawn on ({@code --png-background})
     */
    static void writeFile(Path file, String content, PngBackground background) {
        String name = file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
        SvgRaster.Background bg = background == null ? SvgRaster.Background.WHITE : background.raster();
        byte[] png = name.endsWith(".png") ? ThToolClipboard.png(content, "--output " + file, bg)
            : name.endsWith(".ico") ? ThToolClipboard.ico(content, "--output " + file, bg) : null;
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (png != null) {
                Files.write(file, png);
            } else {
                Files.writeString(file, content);
            }
        } catch (IOException ex) {
            throw new ThToolException("cannot write '" + file + "': " + ex.getMessage(),
                "check that the directory is writable", ThToolException.EXIT_ERROR, new UncheckedIOException(ex), null);
        }
    }

    // --------------------------------------------------------------------------------------------

    private static void logInfo(String formatString, IOSupplier<?>... formatArgs) {
        log.atInfo().log(() -> String.format(formatString, Arrays.stream(formatArgs).map(Uncheck::get).toArray()));
    }

}
