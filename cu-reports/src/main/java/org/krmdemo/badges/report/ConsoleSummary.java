package org.krmdemo.badges.report;

import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.Coverage.Range;
import org.krmdemo.badges.report.CoverageReport.SourceFile;
import org.krmdemo.badges.report.TestRun.Counts;
import org.krmdemo.badges.report.TestRun.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A short summary of the tests and of the coverage for the console, printed by the Gradle and Maven plugins of
 * cu-reports above the link to each page, and by {@link Reports} with {@code --summary}:
 * <pre>
 * Tests: 582 passed, 2 failed, 3 skipped (587 in 2 runs)
 *   failed: test  CuJsonTest &gt; malformed strings
 * Coverage: 88.9 % of lines [#################---] medium, 1234 of 1388
 *   instructions 91.2 %, branches 80.1 %
 *   the most missed lines:
 *     41 missed  71.2 %  org/krmdemo/thtool/McpServer.java
 * </pre>
 * The numbers are those of the pages, rounded down the same way ({@link CoverageReportPage#pct1}: 99.96 % reads 99.9).
 * With {@link Style#COLOR} the counts, the percent and the bar get the colors of the coverage badges; {@link Style#PLAIN}
 * is the same text without escape codes and with ASCII only, and it says everything the colors say (the word
 * {@code failed} and the range of the coverage are written out in both). No line is longer than {@link #WIDTH}: a long
 * path loses its start, never its file name.
 * <p>Source: cu-reports, tests: {@code ConsoleSummaryTest}</p>
 */
public final class ConsoleSummary {

    /** the longest line, in characters */
    public static final int WIDTH = 100;

    /** the files listed by default under the coverage */
    public static final int DEFAULT_FILES = 5;

    /** the failed tests listed at most; the rest are counted */
    public static final int MAX_FAILED = 10;

    /** how the summary looks */
    public enum Style {
        /** ANSI colors and the block characters of a bar */
        COLOR,
        /** plain ASCII text, for CI logs, files and consoles without colors */
        PLAIN;

        /**
         * The style for a console: plain text when {@code NO_COLOR} is set (https://no-color.org), when {@code TERM} is
         * {@code dumb}, in CI ({@code CI} set) or without a terminal.
         *
         * @param env      the environment variables
         * @param terminal whether the output goes to a terminal
         * @return the style
         */
        public static Style detect(Map<String, String> env, boolean terminal) {
            if (!env.getOrDefault("NO_COLOR", "").isEmpty() || "dumb".equals(env.get("TERM"))
                || !env.getOrDefault("CI", "").isEmpty() || !terminal) {
                return PLAIN;
            }
            return COLOR;
        }
    }

    /**
     * @return whether this JVM writes to a terminal: a {@link System#console()} that is one ({@code isTerminal()} of
     *         Java 22 and newer, which returns a console also when the output goes to a file or a pipe)
     */
    public static boolean terminal() {
        java.io.Console console = System.console();
        if (console == null) {
            return false;
        }
        try {
            return (Boolean) java.io.Console.class.getMethod("isTerminal").invoke(console);
        } catch (ReflectiveOperationException beforeJava22) {
            return true;
        }
    }

    /**
     * @param runs  the test runs of the page
     * @param style colors or plain text
     * @return one line of totals, then a line for each failed test (at most {@link #MAX_FAILED})
     */
    public static List<String> tests(List<TestRun> runs, Style style) {
        Counts all = runs.stream().map(TestRun::counts).reduce(Counts.ZERO, Counts::plus);
        Ansi a = new Ansi(style);
        List<String> lines = new ArrayList<>();
        lines.add("Tests: " + a.paint(all.passed() + " passed", all.passed() > 0 ? GREEN : null)
            + ", " + a.paint(all.failed() + " failed", all.failed() > 0 ? RED_BOLD : null)
            + ", " + a.paint(all.skipped() + " skipped", all.skipped() > 0 ? YELLOW : null)
            + " (" + all.total() + (runs.size() == 1 ? " in 1 run)" : " in " + runs.size() + " runs)"));
        List<String> failed = new ArrayList<>();
        for (TestRun run : runs) {
            for (Item root : run.roots()) {
                collectFailed(run.name(), root, failed);
            }
        }
        for (String name : failed.subList(0, Math.min(failed.size(), MAX_FAILED))) {
            lines.add("  " + a.paint("failed:", RED_BOLD) + " " + fit(name, WIDTH - "  failed: ".length()));
        }
        if (failed.size() > MAX_FAILED) {
            lines.add("  ... and " + (failed.size() - MAX_FAILED) + " more failed, see the page");
        }
        return lines;
    }

    /**
     * @param report the coverage report of the page
     * @param files  how many files to list, those with the most missed lines first; 0 for none
     * @param style  colors or plain text
     * @return one line of totals, then the files that miss the most lines
     */
    public static List<String> coverage(CoverageReport report, int files, Style style) {
        Ansi a = new Ansi(style);
        Coverage counters = report.counters();
        List<String> lines = new ArrayList<>();
        Optional<Count> line = counters.count(Counter.LINE).filter(c -> c.total() > 0);
        if (line.isEmpty()) {
            lines.add("Coverage: no lines to cover");
            return lines;
        }
        Count c = line.get();
        Range range = Range.of(CoverageReportPage.tenths(c) / 10.0);
        lines.add("Coverage: " + a.paint(CoverageReportPage.pct1(c) + " %", color(range)) + " of lines "
            + bar(c, a, range) + " " + range.name().toLowerCase(Locale.ROOT) + ", " + c.covered() + " of " + c.total());
        String more = String.join(", ", List.of(Counter.INSTRUCTION, Counter.BRANCH).stream()
            .flatMap(counter -> counters.count(counter).filter(n -> n.total() > 0).stream()
                .map(n -> (counter == Counter.BRANCH ? "branches " : "instructions ") + CoverageReportPage.pct1(n) + " %"))
            .toList());
        if (!more.isEmpty()) {
            lines.add("  " + more);
        }
        List<SourceFile> worst = report.packages().stream().flatMap(p -> p.files().stream())
            .filter(f -> missed(f) > 0)
            .sorted(Comparator.comparingLong(ConsoleSummary::missed).reversed().thenComparing(SourceFile::path))
            .limit(Math.max(0, files)).toList();
        if (!worst.isEmpty()) {
            lines.add("  the most missed lines:");
            int digits = String.valueOf(missed(worst.getFirst())).length();
            for (SourceFile f : worst) {
                Count fc = f.counters().count(Counter.LINE).orElseThrow();
                String pct = String.format(Locale.ROOT, "%5s %%", CoverageReportPage.pct1(fc));
                String head = String.format(Locale.ROOT, "    %" + digits + "d missed  ", missed(f));
                lines.add(head + a.paint(pct, color(Range.of(CoverageReportPage.tenths(fc) / 10.0))) + "  "
                    + fit(f.path(), WIDTH - head.length() - pct.length() - 2));
            }
        }
        return lines;
    }

    // ------------------------------------------------------------------------------------------------ inside

    private static final String GREEN = "32";
    private static final String GREEN_BOLD = "1;32";
    private static final String YELLOW = "33";
    private static final String RED_BOLD = "1;31";
    private static final String RED = "31";
    private static final String DIM = "2";

    /** the bar has this many cells */
    static final int BAR = 20;

    private static String color(Range range) {
        return switch (range) {
            case GOOD -> GREEN_BOLD;
            case ACCEPTABLE -> GREEN;
            case MEDIUM -> YELLOW;
            case LOW -> RED;
            case UNKNOWN -> DIM;
        };
    }

    /** @return the bar: full cells rounded down, like the percent, so it is full only at 100 % */
    private static String bar(Count c, Ansi a, Range range) {
        int full = (int) (c.covered() * BAR / c.total());
        if (a.style == Style.PLAIN) {
            return "[" + "#".repeat(full) + "-".repeat(BAR - full) + "]";
        }
        return a.paint("█".repeat(full), color(range)) + a.paint("░".repeat(BAR - full), DIM);
    }

    private static long missed(SourceFile f) {
        return f.counters().count(Counter.LINE).map(Count::missed).orElse(0L);
    }

    /** the failed tests, and the containers that failed with no failed test inside (they failed before their tests) */
    private static void collectFailed(String run, Item item, List<String> out) {
        if (item.test()) {
            if (item.status().bad()) {
                out.add(run + "  " + testName(item));
            }
            return;
        }
        int before = out.size();
        for (Item child : item.children()) {
            collectFailed(run, child, out);
        }
        if (item.status().bad() && out.size() == before) {
            out.add(run + "  " + item.name() + " (container)");
        }
    }

    private static String testName(Item test) {
        String cls = test.className() == null || test.className().isEmpty() ? ""
            : test.className().substring(test.className().lastIndexOf('.') + 1) + " > ";
        return cls + test.name();
    }

    /** @return the text, or its end after "..." when it is longer than the room: a path keeps its file name */
    static String fit(String text, int room) {
        if (text.length() <= room) {
            return text;
        }
        return room <= 3 ? text.substring(text.length() - Math.max(room, 0)) : "..." + text.substring(text.length() - room + 3);
    }

    /** escape codes, or nothing */
    private record Ansi(Style style) {
        String paint(String text, String code) {
            return style == Style.PLAIN || code == null ? text : "\u001b[" + code + "m" + text + "\u001b[0m";
        }
    }

    private ConsoleSummary() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
