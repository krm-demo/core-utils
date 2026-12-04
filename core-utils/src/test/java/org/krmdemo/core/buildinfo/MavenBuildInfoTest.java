package org.krmdemo.core.buildinfo;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.time.DateTimeParts;

import java.util.NavigableMap;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A unit-test to verify {@link MavenBuildInfo} and the defaults of {@link CuBuildInfo}, with the resources
 * {@code META-INF/maven/test.group/<case>/maven-project.properties} of the tests (one per case)
 */
public class MavenBuildInfoTest {

    @Test
    void testComplete() {
        MavenBuildInfo info = new MavenBuildInfo("test.group", "complete");
        assertThat(info.getLoadingErrors()).isEmpty();
        assertThat(info.getResourcePath()).isEqualTo("/META-INF/maven/test.group/complete/maven-project.properties");
        assertThat(info.getMavenCoordinates()).isEqualTo("test.group:complete:1.2.3");
        assertThat(info.getMinimalJavaVersion()).isEqualTo("21");
        assertThat(info.getBuildDateTimeStr()).startsWith("2026-12-03");
        assertThat(info.getProjectProps()).containsEntry("maven-project.version", "1.2.3");
        assertThatThrownBy(() -> info.getProjectProps().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void testOfThisLibrary() {
        CoreUtilsBuildInfo info = CoreUtilsBuildInfo.getInstance();
        assertThat(info.getLoadingErrors()).isEmpty();
        assertThat(info.getProjectGroup()).isEqualTo("io.github.krm-demo");
        assertThat(info.getProjectArtifact()).isEqualTo("core-utils");
        assertThat(info.getMinimalJavaVersion()).as("the value, not the name of a build property").isEqualTo("21");
    }

    @Test
    void testBlankCoordinates() {
        assertThatIllegalArgumentException().isThrownBy(() -> new MavenBuildInfo(" ", "a"))
            .withMessage("'mavenProjectGroup' must not be blank");
        assertThatIllegalArgumentException().isThrownBy(() -> new MavenBuildInfo("g", null))
            .withMessage("'mavenProjectArtifact' must not be blank");
    }

    @Test
    void testMissingResource() {
        MavenBuildInfo info = new MavenBuildInfo("test.group", "missing");
        assertThat(info.getLoadingErrors()).containsExactly(
            "no property 'maven-project.build-date-time' to get the build date-time value",
            "loaded props-map is empty - most probably the resource "
                + "'/META-INF/maven/test.group/missing/maven-project.properties' is not available");
        assertThat(info.getBuildDateTime()).isNull();
        assertThat(info.getBuildDateTimeStr()).isNull();
    }

    @Test
    void testWrongGroupArtifactAndBlankVersion() {
        MavenBuildInfo info = new MavenBuildInfo("test.group", "wrong-ids");
        assertThat(info.getLoadingErrors()).hasSize(3).satisfiesExactly(
            group -> assertThat(group).startsWith("value of maven-project group 'other.group'"),
            artifact -> assertThat(artifact).startsWith("value of maven-project artifact 'other-artifact'"),
            version -> assertThat(version).startsWith("value of maven-project version (property 'maven-project.version') is blank"));
    }

    @Test
    void testNoOrBadDate() {
        assertThat(new MavenBuildInfo("test.group", "no-date").getLoadingErrors())
            .containsExactly("no property 'maven-project.build-date-time' to get the build date-time value");
        assertThat(new MavenBuildInfo("test.group", "bad-date").getLoadingErrors()).singleElement().asString()
            .startsWith("could not parse the property 'maven-project.build-date-time' to get the build date-time value - ");
    }

    @Test
    void testDefaultsOfBuildInfo() {
        CuBuildInfo minimal = new CuBuildInfo() {
            public String getResourcePath() { return "none"; }
            public NavigableMap<String, String> getProjectProps() { return new TreeMap<>(); }
            public String getProjectGroup() { return "g"; }
            public String getProjectArtifact() { return "a"; }
            public String getProjectVersion() { return "v"; }
            public DateTimeParts getBuildDateTime() { return null; }
            public String getMinimalJavaVersion() { return "21"; }
        };
        assertThat(minimal.getLoadingErrors()).isEmpty();
        assertThat(minimal.getBuildDateTimeStr()).isNull();
        assertThat(minimal.getMavenCoordinates()).isEqualTo("g:a:v");
    }
}
