package org.krmdemo.core.sysinfo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.json.CuJson;
import org.krmdemo.core.lang.ObjectProps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.krmdemo.core.sysinfo.SysDump.dumpEnvVars;
import static org.krmdemo.core.sysinfo.SysDump.dumpEnvVarsAsJson;
import static org.krmdemo.core.sysinfo.SysDump.dumpEnvVarsEx;
import static org.krmdemo.core.sysinfo.SysDump.dumpEnvVarsExAsJson;
import static org.krmdemo.core.sysinfo.SysDump.dumpSysProps;
import static org.krmdemo.core.sysinfo.SysDump.dumpSysPropsAsJson;
import static org.krmdemo.core.sysinfo.SysDump.dumpSysPropsEx;
import static org.krmdemo.core.sysinfo.SysDump.dumpSysPropsExAsJson;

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
        // every variable of this process, whatever it has: no USER in a container, Path instead of PATH on Windows
        assertThat(dumpEnvVars()).isNotEmpty().containsAllEntriesOf(System.getenv());
        assertThat(dumpEnvVars().get(pathName())).isInstanceOf(String.class);
        assertThat(dumpEnvVarsAsJson()).matches("(?s)^\\{.*\"" + pathName() + "\".*}$");
    }

    @Test
    void testDumpEnvEx() {
        log.debug("dumpEnvVarsExAsJson() --> " + dumpEnvVarsExAsJson());
        assertThat(dumpEnvVarsEx()).hasSize(dumpEnvVars().size());
        assertThat(dumpEnvVarsEx().get(pathName())).isInstanceOf(List.class);
        assertThat(dumpEnvVarsExAsJson()).matches("(?s)^\\{.*\"" + pathName() + "\": \\[.*].*}$");
    }

    /** {@code PATH}, or {@code Path} on Windows */
    private static String pathName() {
        return System.getenv().keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst().orElseThrow();
    }

    @Test
    void testFileAttrsAsJson(@TempDir Path tempDir) throws IOException {
        Path file = Files.writeString(tempDir.resolve("five.txt"), "12345");
        Map<String, Object> attrs = CuJson.jsonObjFromString(SysDump.fileAttrsAsJson(file.toFile()));
        assertThat(attrs).containsEntry("fileSize", 5).containsEntry("isRegular", true).containsEntry("isDirectory", false)
            .containsKeys("filePath", "creationTime", "lastAccessTime", "lastModifiedTime", "isSymbolicLink", "isOther");
        Map<String, Object> error = CuJson.jsonObjFromString(SysDump.fileAttrsAsJson(tempDir.resolve("missing")));
        assertThat(error).containsEntry("exceptionClass", "java.nio.file.NoSuchFileException");
    }

    @Test
    void testSeqAndMapAsJson() {
        assertThat(SysDump.seqAsJson(null, 0)).isEqualTo("null");
        assertThat(SysDump.seqAsJson(List.of(), 0)).isEqualTo("[]");
        assertThat(SysDump.mapAsJson(null, 0)).isEqualTo("null");
        assertThat(SysDump.mapAsJson(Map.of(), 0)).isEqualTo("{}");
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("quote \"q\"", "line\nbreak \\ \"quoted\"");
        nested.put("list", Arrays.asList("x", null, Map.of("k", "v")));
        nested.put("nothing", null);
        String json = SysDump.mapAsJson(nested, 0);
        assertThat(CuJson.jsonObjFromString(json)).as("valid JSON, the same values: " + json).isEqualTo(nested);
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(SysDump.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.sysinfo.SysDump");
    }
}
