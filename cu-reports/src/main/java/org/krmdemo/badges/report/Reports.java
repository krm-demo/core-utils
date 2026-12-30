package org.krmdemo.badges.report;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The command line of the reports, for a build tool:
 * <pre>
 * java org.krmdemo.badges.report.Reports tests OUT.html TITLE [--expand] [--demo-base HREF] [--run-page NAME=HREF] [--tag-buttons TAG[=WORDS],...] NAME=open-test-report.xml ...
 * java org.krmdemo.badges.report.Reports tests OUT.html TITLE NAME=target/surefire-reports ...   (JUnit XML)
 * java org.krmdemo.badges.report.Reports coverage OUT.html TITLE jacoco.xml SOURCE_DIR ...
 * </pre>
 * With {@code --summary} anywhere after TITLE, the numbers of the page are printed too ({@link ConsoleSummary}), in
 * colors on a terminal, as plain text otherwise (and with {@code NO_COLOR} or in CI).
 * A run is an Open Test Reporting XML file, or JUnit XML: a {@code TEST-*.xml} file or a directory of them. A missing
 * file or directory of a run is left out (the task did not run).
 * <ul>
 *   <li>{@code --expand}: every class and test open, not only the failed ones;</li>
 *   <li>{@code --demo-base HREF}: where the demo pages are, seen from the report ({@code http(s)} or relative): the
 *       entry {@code demo page} of a test becomes a link (see {@link TestReportPage.Options#demoBase()});</li>
 *   <li>{@code --run-page NAME=HREF}: the run NAME has a page of its own; it is listed with its numbers, counted in
 *       the totals and linked to HREF, but its tests are not shown here (it may be repeated);</li>
 *   <li>{@code --tag-buttons TAG[=WORDS],...}: which JUnit tags get a button, in this order and with these words
 *       (see {@link TestReportPage.Options#tagButtons()}); without it, a button for each tag the tests have.</li>
 * </ul>
 */
public final class Reports {

    /**
     * @param args see the class
     */
    public static void main(String... args) {
        if (args.length < 3) {
            throw new IllegalArgumentException(
                "usage: Reports tests OUT.html TITLE [--expand] [--demo-base HREF] [--run-page NAME=HREF] [--tag-buttons TAG[=WORDS],...] NAME=XML ..."
                    + " | coverage OUT.html TITLE JACOCO_XML SOURCE_DIR ... (either with --summary: print the numbers)");
        }
        Path out = Path.of(args[1]);
        String title = args[2];
        List<String> rest = new ArrayList<>(List.of(args).subList(3, args.length));
        boolean summary = rest.remove("--summary");
        args = java.util.stream.Stream.concat(List.of(args).subList(0, 3).stream(), rest.stream()).toArray(String[]::new);
        ConsoleSummary.Style style = ConsoleSummary.Style.detect(System.getenv(), ConsoleSummary.terminal());
        switch (args[0]) {
            case "tests" -> {
                boolean expand = false;
                String demoBase = "";
                java.util.Map<String, String> runPages = new java.util.LinkedHashMap<>();
                List<String> tagButtons = new ArrayList<>();
                List<TestRun> runs = new ArrayList<>();
                for (int i = 3; i < args.length; i++) {
                    if (args[i].equals("--expand")) {
                        expand = true;
                        continue;
                    }
                    if (args[i].equals("--tag-buttons")) {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--tag-buttons needs a value, like db=Database,web");
                        }
                        tagButtons.addAll(List.of(args[++i].split(",")));
                        continue;
                    }
                    if (args[i].equals("--demo-base") || args[i].equals("--run-page")) {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException(args[i] + " needs a value");
                        }
                        String value = args[++i];
                        if (args[i - 1].equals("--demo-base")) {
                            demoBase = value;
                        } else {
                            int sep = value.indexOf('=');
                            if (sep <= 0) {
                                throw new IllegalArgumentException("--run-page needs NAME=HREF, not " + value);
                            }
                            runPages.put(value.substring(0, sep), value.substring(sep + 1));
                        }
                        continue;
                    }
                    int eq = args[i].indexOf('=');
                    Path xml = Path.of(args[i].substring(eq + 1));
                    if (Files.isRegularFile(xml) || Files.isDirectory(xml)) {
                        runs.add(TestRun.read(eq < 0 ? xml.getParent().getFileName().toString() : args[i].substring(0, eq), xml));
                    }
                }
                TestReportPage.write(title, runs, out, new TestReportPage.Options(expand, demoBase, runPages, tagButtons));
                if (summary) {
                    ConsoleSummary.tests(runs, style).forEach(System.out::println);
                }
            }
            case "coverage" -> {
                List<Path> sources = new ArrayList<>();
                for (int i = 4; i < args.length; i++) {
                    sources.add(Path.of(args[i]));
                }
                CoverageReport report = CoverageReport.read(Path.of(args[3]));
                CoverageReportPage.write(title, report, sources, out);
                if (summary) {
                    ConsoleSummary.coverage(report, ConsoleSummary.DEFAULT_FILES, style).forEach(System.out::println);
                }
            }
            default -> throw new IllegalArgumentException("unknown report: " + args[0] + " (tests or coverage)");
        }
    }

    private Reports() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
