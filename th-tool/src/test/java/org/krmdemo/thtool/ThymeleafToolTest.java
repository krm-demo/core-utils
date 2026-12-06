package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestMethodOrder;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.krmdemo.core.io.CuFiles.loadFileAsText;

/**
 * A functional-test for {@link ThymeleafTool} that executes it as the command-line application from the same JVM
 */
@TestMethodOrder(MethodOrderer.MethodName.class)
public class ThymeleafToolTest {

    // what th-tool writes goes into build/ of th-tool (tests run in the root directory), never next to the templates
    private static final String RELEASE_CATALOG = "th-tool/build/test-output/th-release-catalog/index.html";
    private static final String TEST_SITE_PROCESSED = "th-tool/build/test-output/th-test-site/processed";

    @Test
    void testEval_SimpleExpression() {
        int exitCode = ThymeleafTool.executeMain("eval", "2 + 2");
        if (!sbErr.isEmpty()) {
            stdErr.println(sbErr);
        }
        // stdErr.println(sbOut);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isZero();
        assertThat(sbErr).isEmpty();
        assertThat(sbOut.toString()).isEqualToNormalizingNewlines("4\n");
    }

    @Test
    @Tag("integration-test")
    void testProcess_Readme() {
        int exitCode = ThymeleafTool.executeMain("process",
            "site/th-templates/ROOT-Readme.md.th"
        );
        if (!sbErr.isEmpty()) {
            stdErr.println(sbErr);
        }
        // stdErr.println(sbOut);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isZero();
        assertThat(sbErr).isEmpty();
        assertThat(sbOut).isNotBlank();

        assertThat(sbOut).contains("core-utils");
        assertThat(sbOut).contains("utility-classes to simplify working with core-java API");
        assertThat(sbOut).containsAnyOf("on-main-push.yml/badge.svg?event=push");

        assertThat(sbOut).contains("[![Latest-Public]");
        assertThat(sbOut).contains("[![Release-Catalog]" +
            "(https://img.shields.io/badge/Release_Catalog-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)]" +
            "(https://krm-demo.github.io/core-utils)");
    }

    @Test
    void testProcess_ReleaseCatalog() {
        int exitCode = ThymeleafTool.executeMain("process",
            "--output",
            RELEASE_CATALOG,
            "site/th-templates/release-catalog.html.th"
        );
        if (!sbErr.isEmpty()) {
            stdErr.println(sbErr);
        }
        // stdErr.println(sbOut);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isZero();
        assertThat(sbErr.toString()).isEqualToNormalizingNewlines("wrote " + Path.of(RELEASE_CATALOG) + "\n");
        assertThat(sbOut).isEmpty();

        assertThat(loadFileAsText(RELEASE_CATALOG))
            .contains("core-utils · release catalog")
            .contains("https://github.com/krm-demo/core-utils/commit/");
    }

    @Test
    @Tag("integration-test")
    void testProcessDir_TestSite_DryRun() {
        int exitCode = ThymeleafTool.executeMain("process-dir",
            "--input-dir",
            "site/th-test-site/original"
        );
        if (!sbErr.isEmpty()) {
            stdErr.println(sbErr);
        }
        // stdErr.println(sbOut);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isZero();
        assertThat(sbErr).isEmpty();
        assertThat(sbOut).isNotBlank();
    }

    @Test
    @Tag("integration-test")
    void testProcessDir_TestSite() {
        int exitCode = ThymeleafTool.executeMain("process-dir",
            "--input-dir",
            "site/th-test-site/original",
            "--output-dir",
            TEST_SITE_PROCESSED,
            "--clean-output"
        );
        if (!sbErr.isEmpty()) {
            stdErr.println(sbErr);
        }
        // stdErr.println(sbOut);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isZero();
        assertThat(sbErr).isEmpty();
        assertThat(sbOut).isNotBlank();

        assertThat(loadFileAsText(TEST_SITE_PROCESSED + "/root-one.html"))
            .contains("[&#8203;[${ mh.projectCatalogName }]&#8203;] = core-utils-21");
    }

    // --------------------------------------------------------------------------------------------

    @Test
    @Tag("integration-test")
    @DisplayName("This is just a marker-test that must be executed only by 'failsafe'-plugin")
    void testHelloIntegrationTests(TestInfo testInfo) {
        System.out.println("Hello! " + testInfo.getDisplayName());
    }

    // --------------------------------------------------------------------------------------------

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();

    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void beforeEach() {
        sbOut.clear();
        sbErr.clear();
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void afterEach() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
