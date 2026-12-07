package org.krmdemo.thtool.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.attributes.Bundling;
import org.gradle.api.attributes.Category;
import org.gradle.api.attributes.LibraryElements;
import org.gradle.api.attributes.Usage;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.testing.jacoco.tasks.JacocoReport;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * The Gradle plugin of <b>{@code th-tool}</b> ({@value #ID}). Applied to a project it adds:
 * <ul>
 *     <li>the task type {@link ThTool}: any command line of th-tool, exactly as typed after {@code th-tool};</li>
 *     <li>the configuration {@value #CONFIGURATION}: {@code th-tool} with its dependencies, by default
 *     {@code io.github.krm-demo:th-tool} of the version of this plugin ({@code thTool.version} changes it);</li>
 *     <li>the task {@value #RUNTIME_INFO}: the page of {@code th-tool example runtime-info};</li>
 *     <li>with the {@code java} plugin, the task {@value #BUILD_INFO}: the page of the jar of the project;</li>
 *     <li>with the {@code jacoco} plugin too, the task {@value #JACOCO_COVERAGE}: the coverage of
 *     {@code jacocoTestReport} (its XML report is switched on) as one page.</li>
 * </ul>
 * The pages go to {@code build/reports/th-tool/}. More pages or templates: register tasks of the types
 * {@link ThTool}, {@link ThToolExample} and {@link ThToolProcessDir}.
 */
public abstract class ThToolPlugin implements Plugin<Project> {

    /** the id of this plugin */
    public static final String ID = "io.github.krm-demo.th-tool";

    /** the name of the configuration (and of the extension) */
    public static final String CONFIGURATION = "thTool";

    /** the group of the tasks of this plugin */
    public static final String GROUP = "th-tool";

    /** the task that runs th-tool with the command line of its option {@code --args} */
    public static final String TH_TOOL_TASK = "thTool";

    /** the task that renders {@code runtime-info} */
    public static final String RUNTIME_INFO = "thToolRuntimeInfo";

    /** the task that renders {@code build-info} of the jar of the project */
    public static final String BUILD_INFO = "thToolBuildInfo";

    /** the task that renders {@code jacoco-coverage} of {@code jacocoTestReport} */
    public static final String JACOCO_COVERAGE = "thToolJacocoCoverage";

    /** the Maven coordinates of th-tool, without the version */
    public static final String TH_TOOL = "io.github.krm-demo:th-tool";

    @Override
    public void apply(Project project) {
        // the rules of the JVM ecosystem: without them a project with no "java" plugin loses the versions that
        // th-tool takes from a BOM published as a POM only (jackson-bom), and cannot resolve th-tool
        project.getPluginManager().apply(JavaBasePlugin.class);
        ThToolExtension extension = project.getExtensions().create(CONFIGURATION, ThToolExtension.class);
        extension.getVersion().convention(project.provider(ThToolPlugin::pluginVersion));
        ObjectFactory objects = project.getObjects();
        Configuration thTool = project.getConfigurations().create(CONFIGURATION, configuration -> {
            configuration.setCanBeConsumed(false);
            configuration.attributes(attributes -> {    // the runtime jars of a Java library, as "java" asks for
                attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.class, Usage.JAVA_RUNTIME));
                attributes.attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.class, Category.LIBRARY));
                attributes.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.class, LibraryElements.JAR));
                attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.class, Bundling.EXTERNAL));
            });
            configuration.setDescription("th-tool with its dependencies, to run it in the build");
            configuration.defaultDependencies(dependencies -> dependencies.add(
                project.getDependencies().create(TH_TOOL + ":" + extension.getVersion().get())));
        });
        TaskContainer tasks = project.getTasks();
        tasks.withType(ThToolTask.class).configureEach(task -> {
            task.setGroup(GROUP);
            task.getThToolClasspath().from(thTool);
            task.getWorkingDir().convention(project.getLayout().getProjectDirectory());
        });

        tasks.register(TH_TOOL_TASK, ThTool.class, task -> {
            task.setDescription("Runs th-tool with the command line of --args: gradle thTool --args=\"eval '1 + 2'\"");
            task.getOutputs().upToDateWhen(itself -> false);   // a command line from the shell runs every time
        });

        tasks.register(RUNTIME_INFO, ThToolExample.class, task -> {
            task.setDescription("Renders the page of this JVM and its host (th-tool example runtime-info)");
            task.getExample().set("runtime-info");
            task.getOutput().set(project.getLayout().getBuildDirectory().file("reports/th-tool/runtime-info.html"));
            task.getOutputs().upToDateWhen(itself -> false);   // the runtime is new on every build
        });
        project.getPluginManager().withPlugin("java", java -> {
            tasks.register(BUILD_INFO, ThToolExample.class, task -> {
                task.setDescription("Renders the page of the jar of this project (th-tool example build-info)");
                task.getExample().set("build-info");
                task.getInput().set(tasks.named("jar", Jar.class).flatMap(Jar::getArchiveFile));
                task.getOutput().set(project.getLayout().getBuildDirectory().file("reports/th-tool/build-info.html"));
            });
            project.getPluginManager().withPlugin("jacoco", jacoco -> {
                TaskProvider<JacocoReport> report = tasks.named("jacocoTestReport", JacocoReport.class);
                report.configure(jacocoReport -> jacocoReport.getReports().getXml().getRequired().set(true));
                tasks.register(JACOCO_COVERAGE, ThToolExample.class, task -> {
                    task.setDescription("Renders the coverage of jacocoTestReport as one page (th-tool example jacoco-coverage)");
                    task.getExample().set("jacoco-coverage");
                    task.getTitle().set("Coverage of " + project.getName());
                    task.getInput().set(report.flatMap(jacocoReport -> jacocoReport.getReports().getXml().getOutputLocation()));
                    task.getOutput().set(project.getLayout().getBuildDirectory().file("reports/th-tool/jacoco-coverage.html"));
                });
            });
        });
    }

    /** @return the version of this plugin, from the build information in its jar */
    static String pluginVersion() {
        return pluginVersion(ThToolPlugin.class.getResourceAsStream(
            "/META-INF/maven/io.github.krm-demo/th-tool-gradle-plugin/maven-project.properties"));
    }

    static String pluginVersion(InputStream buildInfo) {
        try (InputStream in = buildInfo) {
            Properties props = new Properties();
            props.load(in);
            return props.getProperty("maven-project.version");
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read the version of the plugin " + ID, ioEx);
        }
    }
}
