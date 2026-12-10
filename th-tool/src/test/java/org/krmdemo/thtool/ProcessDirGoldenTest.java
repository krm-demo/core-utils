package org.krmdemo.thtool;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.krmdemo.thtool.ProcessDirGolden.Demo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Every demo directory of th-tool, rendered by {@code process-dir} one file after another and in parallel: the same
 * bytes as the committed output ({@link ProcessDirGolden#DEMOS}), so no demo goes stale and parallel rendering
 * changes nothing. After an intended change, the message of a failure gives the command that renders the demo again.
 */
class ProcessDirGoldenTest {

    @TempDir
    Path tmp;

    static Stream<Arguments> demosAndThreads() {
        return ProcessDirGolden.DEMOS.stream().flatMap(demo -> Stream.of(
            Arguments.of(demo, Named.of("1", 1)), Arguments.of(demo, Named.of("default", (Integer) null))));
    }

    @ParameterizedTest(name = "{0}, --threads {1}")
    @MethodSource("demosAndThreads")
    void renderedAsCommitted(Demo demo, Integer threads) {
        Path out = tmp.resolve("out");
        String stdout = ProcessDirGolden.render(demo, out, threads);
        assertThat(stdout).startsWith("rendered ").endsWith(" -> OUT\n");
        if (demo.expected() != null) {
            ProcessDirGolden.assertSameFiles(demo.expected(), out, demo.command());
        } else {
            // nothing committed (see DEMOS): the run with --threads 1 is the expected output
            Path one = tmp.resolve("one");
            assertThat(ProcessDirGolden.render(demo, one, 1)).isEqualTo(stdout);
            ProcessDirGolden.assertSameFiles(one, out, "a race: --threads " + threads + " gives other bytes");
        }
    }

    /**
     * Many threads, many times: a race between templates would show up as a run that differs from the others.
     * 20 runs in CI on {@code main} (and so in a release), 5 anywhere else (pull requests, a local build): a race
     * usually shows in the first runs, and 20 runs take about 30 s.
     * {@code ./gradlew :th-tool:test -Pth-tool.skipTags=race} leaves it out.
     */
    @Test
    @Tag("race")
    void galleryManyTimesOnSixteenThreads() {
        int runs = raceRuns(System.getenv());
        Demo gallery = ProcessDirGolden.DEMOS.getFirst();
        for (int run = 0; run < runs; run++) {
            Path out = tmp.resolve("run" + run);
            ProcessDirGolden.render(gallery, out, 16);
            ProcessDirGolden.assertSameFiles(gallery.expected(), out, "run " + run + " of " + runs + " differs: a race");
        }
    }

    /**
     * @param env the environment
     * @return 20 in GitHub Actions on main, else 5
     */
    static int raceRuns(java.util.Map<String, String> env) {
        return "refs/heads/main".equals(env.get("GITHUB_REF")) ? 20 : 5;
    }

    @Test
    void raceRunsByWhereTheyRun() {
        assertThat(raceRuns(java.util.Map.of("GITHUB_REF", "refs/heads/main"))).isEqualTo(20);
        assertThat(raceRuns(java.util.Map.of("GITHUB_REF", "refs/pull/136/merge"))).isEqualTo(5);
        assertThat(raceRuns(java.util.Map.of())).isEqualTo(5);
    }

    @Test
    void aDifferenceIsReportedWithTheCommand() throws IOException {
        Path expected = Files.createDirectories(tmp.resolve("expected/sub"));
        Path actual = Files.createDirectories(tmp.resolve("actual/sub"));
        Files.writeString(expected.resolve("a.txt"), "one\ntwo\nthree\n");
        Files.writeString(actual.resolve("a.txt"), "one\nTWO\nthree\n");
        assertThatThrownBy(() -> ProcessDirGolden.assertSameFiles(expected.getParent(), actual.getParent(), "FIX"))
            .hasMessageContaining("/sub/a.txt is out of date: line 2")
            .hasMessageContaining("expected: two").hasMessageContaining("rendered: TWO")
            .hasMessageEndingWith("to render it again: FIX");
        Files.writeString(actual.resolve("b.txt"), "extra");
        assertThatThrownBy(() -> ProcessDirGolden.assertSameFiles(expected.getParent(), actual.getParent(), "FIX"))
            .hasMessageContaining("not rendered [], not expected [sub/b.txt]");
        assertThat(ProcessDirGolden.firstDifference("a\n".getBytes(), "a\r\n".getBytes())).contains("line 1");
        assertThat(ProcessDirGolden.firstDifference("a".getBytes(), "a\n".getBytes())).contains("line 2");
        assertThat(ProcessDirGolden.DEMOS.getFirst().command()).isEqualTo("th-tool --vars-dir examples/th-tool/gallery/vars"
            + " process-dir --input-dir examples/th-tool/gallery/src --output-dir examples/th-tool/gallery/rendered"
            + " --clean-output");
    }
}
