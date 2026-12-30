package org.krmdemo.badges.gradle;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The plugin in a real build (Gradle TestKit): a small Java project with a test that passes, one that fails and one
 * that is disabled, measured by JaCoCo. Its JUnit comes from Maven Central, like in a user's build.
 */
class CuReportsPluginTest {

    @TempDir
    Path projectDir;

    void write(String path, String text) throws IOException {
        Path file = projectDir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    /**
     * The JaCoCo agent of this test JVM, for the Gradle daemon of TestKit: the plugin runs there, and its coverage
     * goes into build/jacoco/testkit.exec (which jacocoTestReport of this module reads). Empty without the agent.
     */
    static String jacocoJvmArgs() {
        return java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .filter(arg -> arg.startsWith("-javaagent:") && arg.contains("jacoco"))
            .map(arg -> arg.replaceAll("destfile=[^,]*", "destfile=" + Path.of("build/jacoco/testkit.exec").toAbsolutePath()
                .toString().replace('\\', '/')) + (arg.contains("append=") ? "" : ",append=true"))
            .findFirst().orElse("");
    }

    /**
     * where the sample builds take JUnit and JaCoCo from: Maven Central, or the repository of -Pcu.repo.url (a corporate
     * mirror), which the build passes as the system property cu.repo.url; TestKit sees no init script of ~/.gradle
     */
    static String mavenRepository() {
        String url = System.getProperty("cu.repo.url", "");
        return url.isBlank() ? "mavenCentral()" : "maven { url = uri(\"" + url + "\") }";
    }

    void project(boolean jacoco, boolean failing) throws IOException {
        write("settings.gradle.kts", "rootProject.name = \"calc\"");
        String agent = jacocoJvmArgs().replace("\\", "/");
        // a daemon with the agent stops when idle for 10 s: then it writes its coverage (the test task waits)
        write("gradle.properties", agent.isEmpty() ? "" : "org.gradle.jvmargs=" + agent + "\norg.gradle.daemon.idletimeout=10000\n");
        write("build.gradle.kts", """
            plugins {
                java
                %s
                id("io.github.krm-demo.cu-reports")
            }
            repositories { mavenCentral() }
            dependencies {
                testImplementation(platform("org.junit:junit-bom:%s"))
                testImplementation("org.junit.jupiter:junit-jupiter")
                testRuntimeOnly("org.junit.platform:junit-platform-launcher")
            }
            tasks.test { useJUnitPlatform() }
            """.formatted(jacoco ? "jacoco" : "", System.getProperty("junit.version", "6.0.1")).replace("mavenCentral()", mavenRepository()));
        write("src/main/java/org/sample/Calc.java", """
            package org.sample;
            public class Calc {
                public static int add(int a, int b) { return a + b; }
                public static int div(int a, int b) { return b == 0 ? 0 : a / b; }
            }
            """);
        write("src/test/java/org/sample/CalcTest.java", """
            package org.sample;
            import org.junit.jupiter.api.*;
            class CalcTest {
                @Test void adds() { System.out.println("2 + 3 = " + Calc.add(2, 3)); Assertions.assertEquals(5, Calc.add(2, 3)); }
                @Test void divides() { Assertions.assertEquals(%d, Calc.div(6, 3)); }
                @Test @Disabled("not yet") void later() { }
            }
            """.formatted(failing ? 3 : 2));
    }

    GradleRunner gradle(String... args) {
        return GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withArguments(args).forwardOutput();
    }

    @Test
    void testsAndCoverage() throws IOException {
        project(true, false);
        BuildResult result = gradle("test", "jacocoTestReport", "--configuration-cache").build();
        assertThat(result.task(":cuTestReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.task(":cuCoverageReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.getOutput()).contains("The test report: file:").contains("The coverage report: file:");
        String tests = Files.readString(projectDir.resolve("build/reports/cu-tests/index.html"));
        assertThat(tests).startsWith("<!DOCTYPE html>").doesNotContain("<script").contains("<title>calc tests</title>")
            .contains("3 tests: 2 passed, 0 failed, 1 skipped").contains("adds", "divides", "later", "2 + 3 = 5");
        String coverage = Files.readString(projectDir.resolve("build/reports/cu-coverage/index.html"));
        assertThat(coverage).startsWith("<!DOCTYPE html>").doesNotContain("<script").contains("<title>calc coverage</title>")
            .contains("Calc.java").contains("a / b");

        BuildResult again = gradle("test", "jacocoTestReport", "--configuration-cache").build();
        assertThat(again.getOutput()).contains("Reusing configuration cache.");
        assertThat(again.task(":cuTestReport").getOutcome()).as("nothing changed").isEqualTo(TaskOutcome.UP_TO_DATE);
        assertThat(again.task(":cuCoverageReport").getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);
    }

    @Test
    void aFailedTestStillGetsItsReport() throws IOException {
        project(false, true);
        BuildResult result = gradle("test").buildAndFail();
        assertThat(result.task(":cuTestReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(result.task(":cuCoverageReport")).as("no jacoco, no coverage task").isNull();
        assertThat(Files.readString(projectDir.resolve("build/reports/cu-tests/index.html")))
            .contains("3 tests: 1 passed, 1 failed, 1 skipped").contains("expected: &lt;3&gt; but was: &lt;2&gt;");
    }

    @Test
    void theSummaryOnTheConsole() throws IOException {
        project(true, true);
        String plain = gradle("test", "jacocoTestReport", "--continue", "--console=plain").buildAndFail().getOutput();
        assertThat(plain).contains("""
            Tests: 1 passed, 1 failed, 1 skipped (3 in 1 run)
              failed: test  CalcTest > divides()
            The test report: file:""").doesNotContain("\u001b[");
        assertThat(plain).containsPattern("Coverage: \\d+\\.\\d % of lines \\[#*-*\\] \\w+, \\d+ of \\d+\n");

        String rich = gradle("cuTestReport", "--rerun", "--console=rich").build().getOutput();
        assertThat(rich).contains("\u001b[1;31m1 failed\u001b[0m");

        write("build.gradle.kts", Files.readString(projectDir.resolve("build.gradle.kts")) + """
            tasks.cuTestReport { summary = false }
            tasks.cuCoverageReport { summaryFiles = 0 }
            """);
        String off = gradle("cuTestReport", "cuCoverageReport", "--rerun-tasks", "--console=plain").build().getOutput();
        assertThat(off).doesNotContain("Tests: ").contains("Coverage: ").doesNotContain("the most missed lines");
    }

    @Test
    void theTitleCanBeChangedAndNoTestsGiveAnEmptyPage() throws IOException {
        project(true, false);
        write("build.gradle.kts", Files.readString(projectDir.resolve("build.gradle.kts")) + """
            tasks.cuTestReport { title = "Calc: the tests"; expand = true }
            """);
        BuildResult result = gradle("cuTestReport", "cuCoverageReport").build();
        assertThat(result.task(":cuCoverageReport").getOutcome()).as("no tests ran: no JaCoCo XML")
            .isIn(TaskOutcome.SKIPPED, TaskOutcome.SUCCESS);
        assertThat(Files.readString(projectDir.resolve("build/reports/cu-tests/index.html")))
            .contains("<title>Calc: the tests</title>");
    }

    @Test
    void theOpenTestReportingXmlWithWhatTheTestsPublished() throws IOException {
        project(false, false);
        write("build.gradle.kts", Files.readString(projectDir.resolve("build.gradle.kts")).replace(
            "tasks.test { useJUnitPlatform() }", """
            dependencies { testRuntimeOnly("org.junit.platform:junit-platform-reporting") }
            tasks.test {
                useJUnitPlatform()
                systemProperty("junit.platform.reporting.open.xml.enabled", "true")
                systemProperty("junit.platform.reporting.output.dir", layout.buildDirectory.dir("open-xml").get().asFile.path)
            }
            tasks.cuTestReport { demoBase = "../../site/" }
            """));
        write("src/test/java/org/sample/PlotTest.java", """
            package org.sample;
            import org.junit.jupiter.api.*;
            import java.nio.file.Files;
            @Tag("demo")
            class PlotTest {
                @Test void draws(TestReporter reporter) {
                    reporter.publishFile("1-picture--plot.svg", MediaType.create("image", "svg+xml"),
                        file -> Files.writeString(file, "<svg xmlns='http://www.w3.org/2000/svg'/>"));
                    reporter.publishEntry("demo page", "plots/index.html");
                }
            }
            """);
        BuildResult result = gradle("test").build();
        assertThat(result.task(":cuTestReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(projectDir.resolve("build/reports/cu-tests/index.html")))
            .contains("4 tests: 3 passed, 0 failed, 1 skipped").contains("<img src=\"../../open-xml/").contains("plot.svg")
            // the demo test is counted and marked, and its page is a link under demoBase
            .contains("<p class=\"cu-kinds\">1 demo test · 3 regular · 1 demo page</p>")
            .contains("<label for=\"cu-show-demo\">demo 1</label>")
            .contains("<a class=\"cu-page\" href=\"../../site/plots/index.html\">").contains(" demo page</a>");
        assertThat(projectDir.resolve("build/reports/cu-tests/cu-tests.css")).exists();
    }

    /** the snippets of the README (Tags, step by step): an annotation, tests that use it, the buttons */
    static final String DB_TEST = """
        package org.sample;
        import java.lang.annotation.*;
        import org.junit.jupiter.api.Tag;
        import org.junit.jupiter.api.Test;

        @Target(ElementType.METHOD)
        @Retention(RetentionPolicy.RUNTIME)
        @Tag("db")
        @Test
        public @interface DbTest {
        }
        """;
    static final String STORE_TEST = """
        package org.sample;
        import org.junit.jupiter.api.*;
        import java.nio.file.Files;
        class StoreTest {
            @DbTest void saves() { }
            @DbTest @Tag("slow") void migratesAll() { }
            @Test @Tag("demo") void drawsTheSchema(TestReporter reporter) {
                reporter.publishFile("1-picture--schema.svg", MediaType.create("image", "svg+xml"),
                    file -> Files.writeString(file, "<svg xmlns='http://www.w3.org/2000/svg' width='40' height='20'/>"));
            }
        }
        """;
    static final String TAG_BUTTONS = """
        tasks.cuTestReport {
            tagButtons = listOf("db=Database", "slow")   // without it: a button for each tag the tests have
        }
        """;

    @Test
    void tagsAndPicturesWithoutAnySetup() throws IOException {
        project(false, false);
        write("src/test/java/org/sample/DbTest.java", DB_TEST);
        write("src/test/java/org/sample/StoreTest.java", STORE_TEST);
        write("build.gradle.kts", Files.readString(projectDir.resolve("build.gradle.kts")) + TAG_BUTTONS);
        BuildResult result = gradle("test", "--configuration-cache").build();
        assertThat(result.task(":cuTestReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        // the plugin switched on the Open Test Reporting XML (and junit-platform-reporting, aligned by the BOM)
        assertThat(projectDir.resolve("build/test-results/open-xml/test")).isDirectory();
        assertThat(Files.readString(projectDir.resolve("build/reports/cu-tests/index.html")))
            .contains("6 tests: 5 passed, 0 failed, 1 skipped")
            .contains("<label for=\"cu-show-demo\">demo 1</label><label for=\"cu-show-regular\">regular 5</label>")
            .contains("title=\"the tests tagged db\">Database 2</label>").contains("title=\"the tests tagged slow\">slow 1</label>")
            .contains("<img src=\"../../test-results/open-xml/test/").contains("schema.svg");

        // the README shows these snippets as they are tested here
        String readme = Files.readString(Path.of("README.md")).replaceAll("(?m)^ +", "");
        assertThat(readme).contains(TAG_BUTTONS.replaceAll("(?m)^ +", ""))
            .contains(DB_TEST.substring(DB_TEST.indexOf("@Target")).replaceAll("(?m)^ +", ""))
            .contains("@DbTest @Tag(\"slow\") void migratesAll() { }");

        // -Pcu-reports.openTestReporting=false: as before, the JUnit XML only (no tags, no pictures)
        BuildResult off = gradle("test", "--rerun-tasks", "-Pcu-reports.openTestReporting=false").build();
        assertThat(off.task(":cuTestReport").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(Files.readString(projectDir.resolve("build/reports/cu-tests/index.html")))
            .contains("6 tests: 5 passed, 0 failed, 1 skipped").doesNotContain("cu-show-t1").doesNotContain("cu-show-demo");
    }
}
