package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper
 */
public class MavenHelperTest {

    private final MavenHelper mavenHelper = new MavenHelper(
        "test-project-group", "test-project-artifact01");
    private final MavenHelper mavenHelperInternal = new MavenHelper(
        "test-project-group", "test-project-artifact02");
    private final MavenHelper mavenHelperPublic = new MavenHelper(
        "test-project-group", "test-project-artifact03");

    @Test
    void testResourcePath() {
        assertThat(mavenHelper.getResourcePath()).isEqualTo(
            "/META-INF/maven/test-project-group/test-project-artifact01/maven-project.properties");
        assertThat(mavenHelperInternal.getResourcePath()).isEqualTo(
            "/META-INF/maven/test-project-group/test-project-artifact02/maven-project.properties");
        assertThat(mavenHelperPublic.getResourcePath()).isEqualTo(
            "/META-INF/maven/test-project-group/test-project-artifact03/maven-project.properties");
    }

    @Test
    void testCatalogName() {
        assertThat(mavenHelper.getProjectCatalogName())
            .isEqualTo("test-project-artifact01-21.0.2-SNAPSHOT");
        assertThat(mavenHelperInternal.getProjectCatalogName())
            .isEqualTo("test-project-artifact02-21.0.25");
        assertThat(mavenHelperPublic.getProjectCatalogName())
            .isEqualTo("test-project-artifact03-21.0");
    }

    @Test
    void testCurrentVersions() {

        assertThat(mavenHelper.getCurrentProjectVersion())
            .isEqualTo("21.0.2-SNAPSHOT");
        assertThat(mavenHelper.getCalculatedProjectVersion())
            .isEqualTo("21.0.2-SNAPSHOT");
    }

    @Test
    void testNextVersions() {
    }

    @Test
    void testCurrentVersions_Internal() {

        assertThat(mavenHelperInternal.getCurrentProjectVersion())
            .isEqualTo("21.0.25");
        assertThat(mavenHelperInternal.getCalculatedProjectVersion())
            .isEqualTo("21.0.25-SNAPSHOT");
    }

    @Test
    void testNextVersions_Internal() {
    }

    @Test
    void testCurrentVersions_Public() {

        assertThat(mavenHelperPublic.getCurrentProjectVersion())
            .isEqualTo("21.0");
        assertThat(mavenHelperPublic.getCalculatedProjectVersion())
            .isEqualTo("21.15.0-SNAPSHOT");
    }

    @Test
    void testNextVersions_Public() {
    }
}
