package org.krmdemo.badges.report;

import org.junit.jupiter.api.Test;
import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.report.ConsoleSummary.Style;
import org.krmdemo.badges.report.CoverageReport.Pkg;
import org.krmdemo.badges.report.CoverageReport.SourceFile;
import org.krmdemo.badges.report.TestRun.Item;
import org.krmdemo.badges.report.TestRun.Status;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The console summary: the exact lines, with colors and without.
 */
class ConsoleSummaryTest {

    private static final String ESC = "\u001b[";

    @Test
    void testsPlain() {
        List<TestRun> runs = List.of(
            run("test", item("CalcTest", null, List.of(
                test("org.sample.CalcTest", "adds()", Status.SUCCESSFUL),
                test("org.sample.CalcTest", "divides by zero()", Status.FAILED),
                test("org.sample.CalcTest", "later()", Status.SKIPPED)))),
            run("integrationTest", item("SlowTest", Status.FAILED, List.of())));
        assertThat(ConsoleSummary.tests(runs, Style.PLAIN)).containsExactly(
            "Tests: 1 passed, 2 failed, 1 skipped (4 in 2 runs)",
            "  failed: test  CalcTest > divides by zero()",
            "  failed: integrationTest  SlowTest (container)");
    }

    @Test
    void testsInColor() {
        List<TestRun> runs = List.of(run("test", item("CalcTest", null, List.of(
            test("org.sample.CalcTest", "adds()", Status.SUCCESSFUL),
            test("org.sample.CalcTest", "fails()", Status.FAILED)))));
        assertThat(ConsoleSummary.tests(runs, Style.COLOR)).containsExactly(
            "Tests: " + ESC + "32m1 passed" + ESC + "0m, " + ESC + "1;31m1 failed" + ESC + "0m, 0 skipped (2 in 1 run)",
            "  " + ESC + "1;31mfailed:" + ESC + "0m test  CalcTest > fails()");
    }

    @Test
    void aGreenRunIsOneLine() {
        List<TestRun> runs = List.of(run("test", item("CalcTest", null, List.of(
            test("org.sample.CalcTest", "adds()", Status.SUCCESSFUL)))));
        assertThat(ConsoleSummary.tests(runs, Style.PLAIN)).containsExactly("Tests: 1 passed, 0 failed, 0 skipped (1 in 1 run)");
        assertThat(ConsoleSummary.tests(List.of(), Style.PLAIN)).containsExactly("Tests: 0 passed, 0 failed, 0 skipped (0 in 0 runs)");
    }

    @Test
    void manyFailuresAreCounted() {
        List<Item> tests = IntStream.rangeClosed(1, 13)
            .mapToObj(i -> test("org.sample.ManyTest", "case " + i + "()", Status.FAILED)).toList();
        List<String> lines = ConsoleSummary.tests(List.of(run("test", item("ManyTest", null, tests))), Style.PLAIN);
        assertThat(lines).hasSize(1 + ConsoleSummary.MAX_FAILED + 1);
        assertThat(lines.get(ConsoleSummary.MAX_FAILED)).isEqualTo("  failed: test  ManyTest > case 10()");
        assertThat(lines.getLast()).isEqualTo("  ... and 3 more failed, see the page");
    }

    @Test
    void coveragePlain() {
        CoverageReport report = report(
            counters(Map.of(Counter.LINE, new Count(150, 1238), Counter.INSTRUCTION, new Count(400, 4600),
                Counter.BRANCH, new Count(80, 320))),
            file("org/krmdemo/thtool", "McpServer.java", 41, 101),
            file("org/krmdemo/thtool", "ShellWords.java", 12, 30),
            file("org/krmdemo/thtool", "Done.java", 0, 50));
        assertThat(ConsoleSummary.coverage(report, 5, Style.PLAIN)).containsExactly(
            "Coverage: 89.1 % of lines [#################---] medium, 1238 of 1388",
            "  instructions 92.0 %, branches 80.0 %",
            "  the most missed lines:",
            "    41 missed   71.1 %  org/krmdemo/thtool/McpServer.java",
            "    12 missed   71.4 %  org/krmdemo/thtool/ShellWords.java");
    }

    @Test
    void coverageInColor() {
        CoverageReport report = report(counters(Map.of(Counter.LINE, new Count(1, 99))),
            file("a", "B.java", 1, 99));
        assertThat(ConsoleSummary.coverage(report, 5, Style.COLOR)).containsExactly(
            "Coverage: " + ESC + "1;32m99.0 %" + ESC + "0m of lines " + ESC + "1;32m" + "█".repeat(19) + ESC + "0m"
                + ESC + "2m░" + ESC + "0m good, 99 of 100",
            "  the most missed lines:",
            "    1 missed  " + ESC + "1;32m 99.0 %" + ESC + "0m  a/B.java");
    }

    @Test
    void roundedDownAsOnThePage() {
        // 99.96 % is 99.9 on the page and here, never 100; the bar is full only when nothing is missed
        CoverageReport report = report(counters(Map.of(Counter.LINE, new Count(4, 9996))));
        assertThat(ConsoleSummary.coverage(report, 5, Style.PLAIN).getFirst())
            .isEqualTo("Coverage: 99.9 % of lines [###################-] good, 9996 of 10000");
        assertThat(ConsoleSummary.coverage(report(counters(Map.of(Counter.LINE, new Count(0, 7)))), 5, Style.PLAIN))
            .containsExactly("Coverage: 100.0 % of lines [####################] good, 7 of 7");
    }

    @Test
    void filesAreOptionalAndNothingToCoverIsSaid() {
        CoverageReport report = report(counters(Map.of(Counter.LINE, new Count(41, 101))),
            file("org/krmdemo/thtool", "McpServer.java", 41, 101));
        assertThat(ConsoleSummary.coverage(report, 0, Style.PLAIN))
            .containsExactly("Coverage: 71.1 % of lines [##############------] low, 101 of 142");
        assertThat(ConsoleSummary.coverage(report(counters(Map.of())), 5, Style.PLAIN))
            .containsExactly("Coverage: no lines to cover");
    }

    @Test
    void longPathsKeepTheirFileNameAndTheWidth() {
        String pkg = "org/krmdemo/" + "very/long/package/".repeat(8) + "inside";
        CoverageReport report = report(counters(Map.of(Counter.LINE, new Count(3, 7))), file(pkg, "TheFileName.java", 3, 7));
        String line = ConsoleSummary.coverage(report, 5, Style.PLAIN).getLast();
        assertThat(line).hasSize(ConsoleSummary.WIDTH).startsWith("    3 missed   70.0 %  ...").endsWith("/inside/TheFileName.java");
        String name = "x".repeat(200);
        String failed = ConsoleSummary.tests(List.of(run("test", item("T", null,
            List.of(test("T", name, Status.FAILED))))), Style.PLAIN).getLast();
        assertThat(failed).hasSize(ConsoleSummary.WIDTH).startsWith("  failed: ...");
    }

    @Test
    void theStyleOfAConsole() {
        assertThat(Style.detect(Map.of(), true)).isEqualTo(Style.COLOR);
        assertThat(Style.detect(Map.of(), false)).isEqualTo(Style.PLAIN);
        assertThat(Style.detect(Map.of("NO_COLOR", "1"), true)).isEqualTo(Style.PLAIN);
        assertThat(Style.detect(Map.of("NO_COLOR", ""), true)).isEqualTo(Style.COLOR);   // set but empty: no-color.org
        assertThat(Style.detect(Map.of("CI", "true"), true)).isEqualTo(Style.PLAIN);
        assertThat(Style.detect(Map.of("TERM", "dumb"), true)).isEqualTo(Style.PLAIN);
        assertThat(Style.detect(Map.of("TERM", "xterm-256color"), true)).isEqualTo(Style.COLOR);
    }

    @Test
    void plainTextIsAscii() {
        CoverageReport report = report(counters(Map.of(Counter.LINE, new Count(5, 5))), file("a", "B.java", 5, 5));
        List<String> lines = new ArrayList<>(ConsoleSummary.coverage(report, 5, Style.PLAIN));
        lines.addAll(ConsoleSummary.tests(List.of(run("test", item("T", null,
            List.of(test("T", "t()", Status.FAILED))))), Style.PLAIN));
        assertThat(lines).allSatisfy(l -> assertThat(l.chars().allMatch(c -> c >= 32 && c < 127)).as(l).isTrue());
    }

    // ------------------------------------------------------------------------------------------------ helpers

    static TestRun run(String name, Item root) {
        return new TestRun(name, Path.of("."), Map.of(), List.of(root));
    }

    static Item item(String name, Status status, List<Item> children) {
        return new Item(name, name, false, "org.sample." + name, null, List.of(),
            status == null ? Status.SUCCESSFUL : status,
            null, Duration.ZERO, List.of(), Map.of(), children);
    }

    static Item test(String className, String name, Status status) {
        return new Item(className + "#" + name, name, true, className, name, List.of(), status, null, Duration.ZERO,
            List.of(), Map.of(), List.of());
    }

    static Coverage counters(Map<Counter, Count> map) {
        return new Coverage(new EnumMap<>(map.isEmpty() ? Map.of(Counter.METHOD, new Count(0, 0)) : map));
    }

    static SourceFile file(String pkg, String name, long missed, long covered) {
        return new SourceFile(pkg, name, counters(Map.of(Counter.LINE, new Count(missed, covered))), List.of(), List.of(),
            new TreeMap<>());
    }

    static CoverageReport report(Coverage totals, SourceFile... files) {
        return new CoverageReport("module", totals, List.of(new Pkg("p", totals, List.of(files))));
    }
}
