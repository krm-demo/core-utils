package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.badges.Badge;
import org.krmdemo.core.buildinfo.CuBuildInfo;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The parts of the helpers that templates use and the other tests do not reach: helpers registered on demand,
 * the badges of {@code core-utils-badges}, the edge cases of a version.
 */
class HelpersApiTest {

    @Test
    void helpersRegisteredOnDemand() {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        CoreUtilsHelper cu = CoreUtilsHelper.fromCtx(ttCtx);
        assertThat(cu).isNotNull().isSameAs(CoreUtilsHelper.fromCtx(ttCtx));
        assertThat(cu.getLight()).isSameAs(DumpTheme.LIGHT);

        MavenHelper mh = MavenHelper.fromCtx(ttCtx);
        assertThat(mh).isNotNull().isSameAs(MavenHelper.fromCtx(ttCtx));

        ArtifactoryHelper ah = ArtifactoryHelper.fromCtxLazy(ttCtx);
        assertThat(ArtifactoryHelper.fromCtxLazy(ttCtx)).as("registered once").isSameAs(ah);
        GithubInputsHelper gih = GithubInputsHelper.fromCtxLazy(ttCtx);
        assertThat(GithubInputsHelper.fromCtxLazy(ttCtx)).as("registered once").isSameAs(gih);
        ttCtx.setVariable(GithubHelper.VAR_NAME__GITHUB, java.util.Map.of("workflow", "build", "event", java.util.Map.of(
            "repository", java.util.Map.of("name", "my-repo", "html_url", "https://github.com/o/my-repo"))));
        GithubHelper gh = GithubHelper.fromCtxLazy(ttCtx);
        assertThat(gh.toString()).contains("\"repoName\": \"my-repo\"");
    }

    @Test
    void badgesOfTheBuild(@TempDir Path dir) throws Exception {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        BadgesHelper.register(ttCtx);
        BadgesHelper badges = ttCtx.typedVar(BadgesHelper.VAR_NAME__HELPER, BadgesHelper.class);

        Path jacocoXml = Files.writeString(dir.resolve("jacoco.xml"), """
            <report name="x"><counter type="LINE" missed="1" covered="3"/></report>""");
        Path junit = Files.createDirectories(dir.resolve("junit"));
        Files.writeString(junit.resolve("TEST-x.xml"), """
            <testsuite><testcase classname="X" name="a"/><testcase classname="X" name="b"><skipped/></testcase></testsuite>""");

        assertThat(badges.badge("build", "passing", "green").message()).isEqualTo("passing");
        assertThat(badges.coverage(jacocoXml.toString()).message()).isEqualTo("75.0%");
        assertThat(badges.tests(junit.toString()).message()).isEqualTo("1 passed, 1 skipped");
        assertThat(badges.version("core-utils", "21.30.1").message()).isEqualTo("21.30.1");
        assertThat(badges.mavenCentral("core-utils", "21.30.1").markdown()).contains("io.github.krm-demo/core-utils/21.30.1");
        Badge license = badges.license();
        assertThat(license.message()).isEqualTo("Apache-2.0");
    }

    @Test
    void versionWithoutNumericIncrementalPart() {
        CuBuildInfo buildInfo = mock(CuBuildInfo.class);
        TreeMap<String, String> props = new TreeMap<>();
        props.put("parsedVersion.incrementalVersion", "beta");
        when(buildInfo.getProjectProps()).thenReturn(props);
        MavenHelper mh = new MavenHelper(buildInfo);
        assertThat(mh.getIncrementalAsInt()).isZero();
        assertThat(mh.versionHasIncrementalPart()).isFalse();
    }

    @Test
    void zeroSpacesAtNegativePosition() {
        ZeroSpaceHelper zh = new ZeroSpaceHelper();
        assertThat(zh.insertPair("abcd", -1)).as("counted from the start like a positive one")
            .isEqualTo(zh.insertPair("abcd", 1));
    }
}
