package org.krmdemo.thtool;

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
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

import java.io.File;
import java.util.Arrays;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import org.krmdemo.core.io.CuProperties;

import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;
import static org.krmdemo.core.collect.CuStreams.sortedSet;
import static org.krmdemo.thtool.ThymeleafToolCtx.DEFAULT_VARS_DIR;

/**
 * This class represents <b>{@code th-tool}</b> that could be used to process {@code *.md.th}, {@code *.html.th}
 * and other <a href="https://www.thymeleaf.org/">Thymeleaf</a>-templates
 * in the current project during the build and preparing the documentation for releases.
 * <hr/>
 * This is an internal version that is available in the current project only (mostly via maven-exec plugin)
 *
 * @see <a href="https://picocli.info/">
 *     <b>picocli</b> - a mighty tiny command line interface
 * </a>
 * @see <a href="https://aragost.com/blog/java/picocli-subcommands/">
 *     <b>picocli</b> subcommands
 * </a>
 * @see <a href="https://www.mojohaus.org/exec-maven-plugin/">
 *     Exec <b>Maven Plugin</b>
 * </a>
 *
 * @see <a href="https://belief-driven-design.com/thymeleaf-part-1-basics-3a1d9/">
 *     Templating with <b>Thymeleaf</b>: The Basics (Part 1)
 * </a>
 * @see <a href="https://belief-driven-design.com/thymeleaf-part-2-fragments-reusability-b2e61/">
 *     Templating with <b>Thymeleaf</b>: Fragments and Reusability (Part 2)
 * </a>
 * @see <a href="https://belief-driven-design.com/thymeleaf-part-3-custom-dialects-0beee/">
 *     Templating with <b>Thymeleaf</b>: Custom Dialects and More (Part 3)
 * </a>
 */
@Command(name = "th-tool",
    versionProvider = ThymeleafTool.Version.class,
    subcommands = { ThymeleafToolEval.class, ThymeleafToolProc.class, ThymeleafToolProcDir.class, ThymeleafToolExample.class },
    mixinStandardHelpOptions = true, usageHelpWidth = 140,
    description = """
        A tool to process the input-templates and evaluate the expressions using Thymeleaf.
        Following helper-objects and props-containers are available out of the box:
          @|blue mh|@ - to work with maven-project versions;
          @|blue cu|@ - every registered utility method (@|cyan cu.splitWordsList('a b')|@, @|cyan cu.StringUtils.capitalize('x')|@),
               the environment (@|cyan cu.env.HOME|@), system properties (@|cyan cu.sys['java.version']|@), the runtime (@|cyan cu.rt|@);
               the list of everything: @|cyan th-tool eval cu.help|@
        Other custom variables could be introduced using folllowing command-line options:"""
)
@Slf4j
public class ThymeleafTool {

    @Option(
        names = {"--vars-dir"},
        paramLabel = "<path>",
        defaultValue = DEFAULT_VARS_DIR,
        description = """
            directory with files like '@|bold,yellow var-|@@|blue XXX|@@|bold,yellow .json|@' and '@|bold,yellow var-|@@|blue YYY|@@|bold,yellow .properties|@',
            where @|blue XXX|@ and @|blue YYY|@ are going to be the names of corresponding 'th-tool' variables
            (default: '@|white,bold ${DEFAULT-VALUE}|@').""",
        required = true)
    File varsDir;

    @Option(
        names = {"--var-file"},
        paramLabel = "name=path",
        description = """
            a pair of variable name and a path to the file with either '@|bold,yellow .json|@' or '@|bold,yellow .properties|@' extension,
            which should be provided in format '@|blue varName|@@|yellow,bold =|@<@|white,bold path-to-file/without/extension|@>@|bold,yellow .json|@'
            or '@|blue varName|@@|yellow,bold =|@<@|white,bold path-to-file/without/extension|@>@|bold,yellow .json|@'.""")
    String[] varFilePairs;

    @Option(
        names = {"--var-res"},
        paramLabel = "name=path",
        description = """
            a pair of variable name and a classpath-resource with either '@|yellow,bold .json|@' or '@|yellow,bold .properties|@' extension,
            which should be provided in format '@|blue varName|@@|yellow,bold =|@<@|white,bold path-to-resource/without/extension|@>@|yellow,bold .json|@'
            or '@|blue varName|@@|yellow,bold =|@<@|white,bold path-to-resource/without/extension|@>@|yellow,bold .json|@'.""")
    String[] varResPairs;

    @Option(
        names = {"--cu"},
        paramLabel = "[name=]class",
        description = """
            a utility class whose public static methods become available through '@|blue cu|@':
            '@|white,bold com.acme.TextUtils|@' puts them right on '@|blue cu|@' (and in '@|blue cu.TextUtils|@'),
            '@|blue text|@@|yellow,bold =|@@|white,bold com.acme.TextUtils|@' only in the namespace '@|blue cu.text|@';
            classes annotated with @|bold CU|@ are found without this option.""")
    String[] cuClasses;

    @Option(
        names = {"--debug"},
        description = """
            on errors, print the whole chain of causes and the stack trace
            (by default an error is a short report: file, line, column, what is wrong and how to fix it;
            the environment variable '@|bold TH_TOOL_DEBUG=1|@' does the same).""")
    boolean debug;

    @Option(names = {"-V", "--version"}, versionHelp = true, description = "Print the version of th-tool and exit.")
    boolean versionRequested; // <-- required to print the version

    @Option(names = {"--help"}, usageHelp = true, description = "Display this help message.")
    boolean usageHelpRequested; // <-- required to display help option

    @Spec
    CommandSpec spec; // <-- injected by picocli

    /**
     * An instance of {@link TemplateEngine Thymeleaf's Template Engine}
     */
    final TemplateEngine templateEngine = new TemplateEngine();

    /**
     * An instance of {@link TemplateEngine Thymeleaf's Context} that holds the variables for templates
     */
    final ThymeleafToolCtx varsCtx = new ThymeleafToolCtx();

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
        return dir != null && (dir.isDirectory() || !DEFAULT_VARS_DIR.equals(dir.getPath()));
    }

    /**
     * Initialize <b>{@code th-tool}</b> variables to be used in subcommands.
     *
     * @throws Exception in case of any un-handled error
     */
    public void initVars() throws Exception {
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
                cuRegistry.add(cuClass, Thread.currentThread().getContextClassLoader());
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
     * @return {@code true} if the template was processed successfully (and {@code false} otherwise)
     */
    public String processTemplateContent(String templateContent) {
        if (StringUtils.isBlank(templateContent)) {
            return null;
        } else {
            varsCtx.getThToolHelper().setInputFile(null); // <-- no input-file is available in this thread
            return templateEngine.process(templateContent, varsCtx);
        }
    }

    /**
     * @param failure what was thrown while processing a template
     * @return a short report (or a detailed one with {@code --debug}): where the error is and how to fix it
     */
    public String errorReport(Throwable failure) {
        log.error("template processing failed", failure);
        return ThToolErrors.report(failure, varsCtx.getVariableNames(), debug || ThToolErrors.debugFromEnv());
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
     *
     * @see <a href="https://github.com/atteo/classindex">
     *     (GitHub) classindex
     * </a>
     */
    public static int executeMain(String... args) {
        // TODO: the way to register th-tool-helper must be re-engineered with usage of ClassIndex-annotations and SPI
        ThymeleafTool tt = new ThymeleafTool(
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
        return new CommandLine(tt)
            .setExecutionExceptionHandler((ex, cmd, parseResult) -> {
                cmd.getErr().print(tt.errorReport(ex));
                cmd.getErr().flush();
                return 1;
            })
            .execute(args);
    }

    /**
     * The version of {@code th-tool} for {@code --version}: from the build information in its jar
     * (see {@link org.krmdemo.core.buildinfo.MavenBuildInfo})
     */
    static class Version implements CommandLine.IVersionProvider {

        /** where the build of {@code th-tool} writes its build information */
        static final String BUILD_INFO = "/META-INF/maven/io.github.krm-demo/th-tool/maven-project.properties";

        @Override
        public String[] getVersion() {
            Map<String, String> props = CuProperties.propsMapResource(BUILD_INFO);
            return new String[] {
                "th-tool " + props.getOrDefault("maven-project.version", "(unknown version)"),
                "built at " + props.getOrDefault("maven-project.build-date-time", "(unknown time)"),
                "Java " + Runtime.version() + " (" + System.getProperty("java.vendor") + ")"
            };
        }
    }

    // --------------------------------------------------------------------------------------------

    private static void logInfo(String formatString, IOSupplier<?>... formatArgs) {
        log.atInfo().log(() -> String.format(formatString, Arrays.stream(formatArgs).map(Uncheck::get).toArray()));
    }

}
