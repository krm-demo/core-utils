package io.github.krmdemo.core.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import io.github.krmdemo.thtool.helpers.GitHelper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpEnvVars;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpEnvVarsAsJson;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpEnvVarsEx;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpEnvVarsExAsJson;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpSysProps;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpSysPropsAsJson;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpSysPropsEx;
import static io.github.krmdemo.core.sysinfo.SysDump.dumpSysPropsExAsJson;

/**
 * A unit-test of utility-class {@link SysDump}.
 */
public class SysDumpTest {

    private static final Logger log = LoggerFactory.getLogger(SysDumpTest.class);


    @Test
    void testDumpSysProps() {
        log.debug("dumpSysPropsAsJson() --> " + dumpSysPropsAsJson());
        assertThat(dumpSysProps())
            .isNotEmpty()
            .containsKeys(
                "file.separator",
                "sun.java.command",
                "user.dir",
                "user.home"
            );
        assertThat(dumpSysPropsAsJson())
            .matches("(?s)^\\{.*\"file\\.separator\".*}$")
            .matches("(?s)^\\{.*\"sun\\.java\\.command\".*}$")
            .matches("(?s)^\\{.*\"user\\.dir\".*}$")
            .matches("(?s)^\\{.*\"user\\.home\".*}$");
    }

    @Test
    void testDumpSysPropsEx() {
        log.debug("dumpSysPropsExAsJson() --> " + dumpSysPropsExAsJson());
        assertThat(dumpSysPropsEx()).hasSize(dumpSysProps().size());
        assertThat(dumpSysPropsEx().get("java.class.path")).isInstanceOf(List.class);
        assertThat(dumpSysPropsExAsJson())
            .matches("(?s)^\\{.*\"java\\.class\\.path\": \\[.*].*}$")
            .matches("(?s)^\\{.*\"sun\\.java\\.command\".*}$")
            .matches("(?s)^\\{.*\"user\\.dir\".*}$")
            .matches("(?s)^\\{.*\"user\\.home\".*}$");
    }

    @Test
    void testDumpEnv() {
        log.debug("dumpEnvVarsAsJson() --> " + dumpEnvVarsAsJson());
        assertThat(dumpEnvVars())
            .isNotEmpty()
            .containsKeys(
                "PATH",
                "PWD",
                "USER"
            );
        assertThat(dumpEnvVars().get("PATH")).isInstanceOf(String.class);
        assertThat(dumpEnvVarsAsJson())
            .matches("(?s)^\\{.*\"PATH\".*}$")
            .matches("(?s)^\\{.*\"PWD\".*}$")
            .matches("(?s)^\\{.*\"USER\".*}$");
    }

    @Test
    void testDumpEnvEx() {
        log.debug("dumpEnvVarsExAsJson() --> " + dumpEnvVarsExAsJson());
        assertThat(dumpEnvVarsEx()).hasSize(dumpEnvVars().size());
        assertThat(dumpEnvVarsEx().get("PATH")).isInstanceOf(List.class);
        assertThat(dumpEnvVarsExAsJson())
            .matches("(?s)^\\{.*\"PATH\": \\[.*].*}$")
            .matches("(?s)^\\{.*\"PWD\".*}$")
            .matches("(?s)^\\{.*\"USER\".*}$");
    }
}
