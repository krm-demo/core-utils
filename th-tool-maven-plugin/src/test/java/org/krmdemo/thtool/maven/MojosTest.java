package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.SystemStreamLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The goals without Maven: the command line each one gives th-tool (recorded instead of starting a JVM), skip, the
 * exit codes, and a JVM that cannot start.
 */
class MojosTest {

    @TempDir
    Path dir;

    final List<List<String>> runs = new ArrayList<>();
    final List<String> infos = new ArrayList<>();
    int exitCode;

    /** records what th-tool would get, and what the goal logs */
    <M extends AbstractThToolMojo> M recorded(M mojo) {
        mojo.setLog(new SystemStreamLog() {
            @Override
            public void info(CharSequence content) {
                infos.add(content.toString());
            }
        });
        return mojo;
    }

    RunMojo run(String argsLine) {
        RunMojo mojo = recorded(new RunMojo() {
            @Override
            protected int runThTool(List<String> args) {
                runs.add(args);
                return exitCode;
            }
        });
        mojo.argsLine = argsLine;
        return mojo;
    }

    @Test
    void theVarsDirComesFirst() throws Exception {
        RunMojo mojo = run("eval 'a.b'");
        mojo.varsDir = dir.toFile();
        mojo.execute();
        assertThat(runs).containsExactly(List.of("--vars-dir", dir.toFile().getAbsolutePath(), "eval", "a.b"));
    }

    @Test
    void skipRunsNothing() throws Exception {
        RunMojo mojo = run("eval 1");
        mojo.skip = true;
        mojo.execute();
        assertThat(runs).isEmpty();
        assertThat(infos).containsExactly("th-tool is skipped");
    }

    @Test
    void noCommandLine() {
        assertThatThrownBy(() -> run(" ").execute()).isInstanceOf(MojoExecutionException.class)
            .hasMessageStartingWith("no command line for th-tool: give -Dth-tool.args=");
    }

    @Test
    void theExitCodeFailsTheBuild() {
        exitCode = 2;
        assertThatThrownBy(() -> run("evl 1").execute()).isInstanceOf(MojoFailureException.class)
            .hasMessage("th-tool evl 1 failed with exit code 2 (a wrong command line: see the error above)");
        exitCode = 1;
        assertThatThrownBy(() -> run("eval nope").execute()).isInstanceOf(MojoFailureException.class)
            .hasMessage("th-tool eval nope failed with exit code 1 (see the error above)");
    }

    @Test
    void processDirWithItsOptions() throws Exception {
        ProcessDirMojo mojo = recorded(new ProcessDirMojo() {
            @Override
            protected int runThTool(List<String> args) {
                runs.add(args);
                return 0;
            }
        });
        mojo.inputDir = new File("in");
        mojo.outputDir = new File("out");
        mojo.cleanOutput = false;
        mojo.threads = 2;
        mojo.patterns = List.of("**/*.html", "!drafts/**");
        mojo.execute();
        assertThat(runs).containsExactly(List.of("process-dir", "--input-dir", new File("in").getAbsolutePath(),
            "--output-dir", new File("out").getAbsolutePath(), "--threads", "2", "**/*.html", "!drafts/**"));
    }

    @Test
    void aJvmThatCannotStart() {
        RunMojo mojo = recorded(new RunMojo());
        mojo.argsLine = "eval 1";
        mojo.pluginArtifacts = List.of();
        mojo.workingDirectory = dir.resolve("no-such-folder").toFile();
        assertThatThrownBy(mojo::execute).isInstanceOf(MojoExecutionException.class)
            .hasMessageStartingWith("cannot start the JVM of th-tool: ");
    }
}
