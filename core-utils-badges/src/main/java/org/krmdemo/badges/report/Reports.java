package org.krmdemo.badges.report;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The command line of the reports, for a build tool:
 * <pre>
 * java org.krmdemo.badges.report.Reports tests OUT.html TITLE [--expand] NAME=open-test-report.xml ...
 * java org.krmdemo.badges.report.Reports tests OUT.html TITLE NAME=target/surefire-reports ...   (JUnit XML)
 * java org.krmdemo.badges.report.Reports coverage OUT.html TITLE jacoco.xml SOURCE_DIR ...
 * </pre>
 * A run is an Open Test Reporting XML file, or JUnit XML: a {@code TEST-*.xml} file or a directory of them. A missing
 * file or directory of a run is left out (the task did not run).
 */
public final class Reports {

    /**
     * @param args see the class
     */
    public static void main(String... args) {
        if (args.length < 3) {
            throw new IllegalArgumentException(
                "usage: Reports tests OUT.html TITLE [--expand] NAME=XML ... | coverage OUT.html TITLE JACOCO_XML SOURCE_DIR ...");
        }
        Path out = Path.of(args[1]);
        String title = args[2];
        switch (args[0]) {
            case "tests" -> {
                boolean expand = false;
                List<TestRun> runs = new ArrayList<>();
                for (int i = 3; i < args.length; i++) {
                    if (args[i].equals("--expand")) {
                        expand = true;
                        continue;
                    }
                    int eq = args[i].indexOf('=');
                    Path xml = Path.of(args[i].substring(eq + 1));
                    if (Files.isRegularFile(xml) || Files.isDirectory(xml)) {
                        runs.add(TestRun.read(eq < 0 ? xml.getParent().getFileName().toString() : args[i].substring(0, eq), xml));
                    }
                }
                TestReportPage.write(title, runs, out, expand);
            }
            case "coverage" -> {
                List<Path> sources = new ArrayList<>();
                for (int i = 4; i < args.length; i++) {
                    sources.add(Path.of(args[i]));
                }
                CoverageReportPage.write(title, CoverageReport.read(Path.of(args[3])), sources, out);
            }
            default -> throw new IllegalArgumentException("unknown report: " + args[0] + " (tests or coverage)");
        }
    }

    private Reports() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
