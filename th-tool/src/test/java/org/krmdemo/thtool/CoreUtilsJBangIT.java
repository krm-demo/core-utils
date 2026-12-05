package org.krmdemo.thtool;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The JBang scripts of {@code examples/jbang} with core-utils of the version {@code cu.jbang.version}, as users run
 * them, in bash (on Windows the bash of Git for Windows). Skipped without that system property, because JBang takes
 * the jars from a Maven repository:
 * <pre>
 * ./gradlew publishToMavenLocal :th-tool:cliExamplesTest -Pcu.jbang.version=21.33-SNAPSHOT
 * </pre>
 */
@Tag("cli-examples")
class CoreUtilsJBangIT {

    static final Path SCRIPTS = Path.of("../examples/jbang").toAbsolutePath().normalize();

    @TempDir
    Path dir;

    String version;
    Shells.Shell bash;

    @BeforeEach
    void version() {
        version = System.getProperty("cu.jbang.version", "").strip();
        Assumptions.assumeFalse(version.isEmpty(), "no -Pcu.jbang.version: JBang would not find these jars");
        bash = Shells.posix().getFirst();
    }

    private String script(String name) {
        return "'" + SCRIPTS.resolve(name).toString().replace('\\', '/') + "'";
    }

    @Test
    void smokeTest() throws IOException, InterruptedException {
        Shells.Result result = Shells.run(bash, "jbang -Dcu.version=" + version + " " + script("SmokeTest.java"), dir);
        assertThat(result.exitCode()).as("exit code of%n%s", result.report()).isZero();
        assertThat(result.out()).as(result.report())
            .contains("ok   JSON keeps types")
            .contains("core-utils " + version + ": all checks passed");
    }

    @Test
    void dumpJsonAsYaml() throws IOException, InterruptedException {
        Files.writeString(dir.resolve("input.json"), "{\"name\":\"core-utils\",\"tags\":[\"json\",\"yaml\"],\"yes\":\"yes\"}");
        Shells.Result result = Shells.run(bash,
            "jbang -Dcu.version=" + version + " " + script("DumpJson.java") + " input.json --yaml", dir);
        assertThat(result.exitCode()).as("exit code of%n%s", result.report()).isZero();
        assertThat(result.out().stripTrailing()).as(result.report())
            .isEqualTo("name: core-utils\ntags:\n- json\n- yaml\n\"yes\": \"yes\"");
    }
}
