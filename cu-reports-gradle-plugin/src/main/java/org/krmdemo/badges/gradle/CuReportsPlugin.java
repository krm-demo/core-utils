package org.krmdemo.badges.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.testing.Test;
import org.gradle.testing.jacoco.tasks.JacocoReport;
import org.krmdemo.badges.report.ConsoleSummary;

/**
 * The plugin {@code io.github.krm-demo.cu-reports}: the test and coverage reports of a project as single HTML pages
 * without JavaScript.
 * <ul>
 *   <li>{@code cuTestReport} reads the JUnit XML of every {@link Test} task and writes
 *       {@code build/reports/cu-tests/index.html}; each test task is finalized by it, so the page is there after
 *       {@code ./gradlew test}, also when tests fail. A test task with the system property
 *       {@code junit.platform.reporting.output.dir} that left JUnit's Open Test Reporting XML there gives that instead,
 *       with the files its tests published (pictures, text);</li>
 *   <li>{@code cuCoverageReport}, with the plugin {@code jacoco}: reads the XML report of {@code jacocoTestReport}
 *       (switched on by this plugin) and the sources of {@code main}, and writes
 *       {@code build/reports/cu-coverage/index.html}; it finalizes {@code jacocoTestReport}.</li>
 * </ul>
 * Neither runs the tests: they show what the last run left (run alone, they show what is there, or nothing). The
 * stylesheet of a page is a file next to it.
 */
public class CuReportsPlugin implements Plugin<Project> {

    /** the name of the task of the test report */
    public static final String TEST_REPORT = "cuTestReport";

    /** the name of the task of the coverage report */
    public static final String COVERAGE_REPORT = "cuCoverageReport";

    @Override
    public void apply(Project project) {
        org.gradle.api.provider.Provider<Boolean> colors = summaryColors(project);
        TaskProvider<CuTestReport> tests = project.getTasks().register(TEST_REPORT, CuTestReport.class, task -> {
            task.setGroup("verification");
            task.setDescription("The tests of all Test tasks as one HTML page without JavaScript: build/reports/cu-tests/index.html");
            task.getTitle().convention(project.getName() + " tests");
            task.getExpand().convention(false);
            task.getDemoBase().convention("");
            task.getRunPages().convention(java.util.Map.of());
            task.getSummary().convention(true);
            task.getSummaryColors().convention(colors);
            task.getOutputFile().convention(project.getLayout().getBuildDirectory().file("reports/cu-tests/index.html"));
            // the runs: every test task of the project, "test" first, then the others by name
            project.getTasks().withType(Test.class).stream()
                .sorted(java.util.Comparator.comparing((Test t) -> !t.getName().equals("test")).thenComparing(Test::getName))
                .forEach(test -> {
                    // the directory itself, not the output of the task: the report goes after the tests, never runs them
                    java.io.File dir = test.getReports().getJunitXml().getOutputLocation().get().getAsFile();
                    task.mustRunAfter(test);
                    task.getRuns().put(test.getName(), dir);
                    task.getRunFiles().from(dir);
                    // JUnit's Open Test Reporting XML, when the task writes it: read when the task runs
                    org.gradle.api.provider.Provider<java.io.File> openXml = project.provider(() -> openXmlDir(test, dir));
                    task.getOpenXmlDirs().put(test.getName(), openXml);
                    task.getRunFiles().from(openXml);
                });
        });
        project.getTasks().withType(Test.class).configureEach(test -> {
            test.getReports().getJunitXml().getRequired().set(true);
            test.finalizedBy(tests);
        });
        project.getPluginManager().withPlugin("jacoco", jacoco -> {
            TaskProvider<CuCoverageReport> coverage = project.getTasks().register(COVERAGE_REPORT, CuCoverageReport.class, task -> {
                task.setGroup("verification");
                task.setDescription("The JaCoCo coverage with every source as one HTML page without JavaScript: build/reports/cu-coverage/index.html");
                task.getTitle().convention(project.getName() + " coverage");
                task.getSummary().convention(true);
                task.getSummaryColors().convention(colors);
                task.getSummaryFiles().convention(org.krmdemo.badges.report.ConsoleSummary.DEFAULT_FILES);
                task.getOutputFile().convention(project.getLayout().getBuildDirectory().file("reports/cu-coverage/index.html"));
                JacocoReport report = project.getTasks().withType(JacocoReport.class).findByName(JACOCO_REPORT);
                if (report != null) {
                    // the file itself, not the output of the task: the report goes after jacocoTestReport, never runs it
                    task.mustRunAfter(report);
                    task.getJacocoXml().convention(report.getReports().getXml().getOutputLocation().get());
                }
                JavaPluginExtension java = project.getExtensions().findByType(JavaPluginExtension.class);
                if (java != null) {
                    task.getSourceDirs().from(java.getSourceSets().getByName("main").getAllJava().getSourceDirectories());
                }
            });
            project.getTasks().withType(JacocoReport.class).matching(r -> r.getName().equals(JACOCO_REPORT)).configureEach(report -> {
                report.getReports().getXml().getRequired().set(true);
                report.finalizedBy(coverage);
            });
        });
    }

    /**
     * @param test     a test task
     * @param fallback its JUnit XML directory
     * @return where it writes JUnit's Open Test Reporting XML (its system property
     *         {@code junit.platform.reporting.output.dir}), or the fallback
     */
    static java.io.File openXmlDir(Test test, java.io.File fallback) {
        Object dir = test.getSystemProperties().get("junit.platform.reporting.output.dir");
        return dir == null || dir.toString().isBlank() ? fallback : test.getProject().file(dir.toString());
    }

    /**
     * @param project the project
     * @return whether the console summaries have colors: never with {@code --console=plain}, always with
     *         {@code rich} or {@code verbose} unless {@code NO_COLOR} is set, and with {@code auto} (the default) unless
     *         {@code NO_COLOR}, {@code CI} or {@code TERM=dumb} says otherwise ({@link ConsoleSummary.Style#detect})
     */
    static org.gradle.api.provider.Provider<Boolean> summaryColors(Project project) {
        // by name: Colored is newer than the oldest Gradle the plugin supports
        String console = project.getGradle().getStartParameter().getConsoleOutput().name();
        org.gradle.api.provider.ProviderFactory providers = project.getProviders();
        java.util.function.Function<String, String> env = name -> providers.environmentVariable(name).getOrElse("");
        return providers.provider(() -> switch (console) {
            case "Plain" -> false;
            case "Rich", "Verbose", "Colored" -> env.apply("NO_COLOR").isEmpty();
            default -> ConsoleSummary.Style.detect(java.util.Map.of("NO_COLOR", env.apply("NO_COLOR"),
                "CI", env.apply("CI"), "TERM", env.apply("TERM")), true) == ConsoleSummary.Style.COLOR;
        });
    }

    /** the report task of the plugin {@code jacoco} for the task {@code test} */
    static final String JACOCO_REPORT = "jacocoTestReport";
}
