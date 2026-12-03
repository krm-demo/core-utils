package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link GithubBadgeHelper} in every state of a project: a PUBLIC, INTERNAL or SNAPSHOT build, with or without
 * earlier releases in the git history. The Maven, git and GitHub helpers are mocks, so no repository is needed.
 */
class GithubBadgeHelperStatesTest {

    /**
     * @param internal the Maven version has an incremental part ({@code 21.6.4}, {@code 21.6.4-SNAPSHOT})
     * @param snapshot the Maven version has a qualifier ({@code -SNAPSHOT})
     * @param major    the latest PUBLIC release in the history, or {@code null}
     * @param minor    the latest INTERNAL release in the history, or {@code null}
     */
    record State(String name, boolean internal, boolean snapshot, String major, String minor) {

        String mavenVersion() {
            return snapshot ? "21.6.4-SNAPSHOT" : internal ? "21.6.4" : "21.6";
        }

        String latestPublic() {
            return major == null ? "" : internal ? major : "21.6";
        }

        String latestInternal() {
            boolean available = internal && (!snapshot || minor != null);
            return !available ? "" : !snapshot ? "21.6.4" : minor;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<Arguments> states() {
        return Stream.of(
            new State("PUBLIC after a public one", false, false, "21.5", null),
            new State("PUBLIC, the first one", false, false, null, null),
            new State("INTERNAL after a public one", true, false, "21.5", null),
            new State("INTERNAL, the first one", true, false, null, null),
            new State("SNAPSHOT after both", true, true, "21.5", "21.6.3"),
            new State("SNAPSHOT without internal", true, true, "21.5", null),
            new State("SNAPSHOT of a new project", true, true, null, null)
        ).map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("states")
    void badgesOfState(State state) {
        GithubBadgeHelper gbh = helper(state);

        assertThat(gbh.isMavenSnapshot()).isEqualTo(state.snapshot());
        assertThat(gbh.isMavenInternal()).isEqualTo(state.internal());

        String pub = state.latestPublic();
        assertThat(gbh.isLatestPublicAvailable()).isEqualTo(!pub.isEmpty());
        assertThat(gbh.getLatestPublicVersion()).isEqualTo(pub);
        badges(pub, "Latest-Public", GithubBadgeHelper.GH_PAGES_ROOT + "/my-repo-", "https://github.com/o/my-repo/tree/",
            gbh.getBadgeLatestPublicJavaDocMD(), gbh.getBadgeLatestPublicJavaDocHTML(), gbh.getBadgeUrlLatestPublicJavaDoc(),
            gbh.getBadgeLatestPublicGitHubMD(), gbh.getBadgeLatestPublicGitHubHTML(), gbh.getBadgeUrlLatestPublicGitHub(),
            gbh.getLatestPublicJavaDocUrl(), gbh.getLatestPublicGitHubUrl());

        String internal = state.latestInternal();
        assertThat(gbh.isLatestInternalAvailable()).isEqualTo(!internal.isEmpty());
        assertThat(gbh.getLatestInternalVersion()).isEqualTo(internal);
        badges(internal, "Latest-Internal", GithubBadgeHelper.GH_PAGES_ROOT + "/my-repo-", "https://github.com/o/my-repo/tree/",
            gbh.getBadgeLatestInternalJavaDocMD(), gbh.getBadgeLatestInternalJavaDocHTML(), gbh.getBadgeUrlLatestInternalJavaDoc(),
            gbh.getBadgeLatestInternalGitHubMD(), gbh.getBadgeLatestInternalGitHubHTML(), gbh.getBadgeUrlLatestInternalGitHub(),
            gbh.getLatestInternalJavaDocUrl(), gbh.getLatestInternalGitHubUrl());

        String snapshot = state.snapshot() ? state.mavenVersion() : "";
        assertThat(gbh.getSnapshotJavaDocUrl()).isEqualTo(snapshot.isEmpty() ? "" : GithubBadgeHelper.GH_PAGES_ROOT + "/my-repo-" + snapshot);
        for (String badge : List.of(gbh.getBadgeSnapshotJavaDocMD(), gbh.getBadgeSnapshotJavaDocHTML(),
                gbh.getBadgeUrlSnapshotJavaDoc(), gbh.getBadgeSnapshotGitHubMD(), gbh.getBadgeSnapshotGitHubHTML(),
                gbh.getBadgeUrlSnapshotGitHub())) {
            if (snapshot.isEmpty()) {
                assertThat(badge).isEmpty();
            } else {
                assertThat(badge).contains(shields(snapshot));
            }
        }

        // the sources: at the tag of a release, on main for a snapshot
        String tree = "https://github.com/o/my-repo/tree/" + (state.snapshot() ? "main" : state.mavenVersion());
        assertThat(gbh.getGitHubCurrentRootUrl()).isEqualTo(tree);
        assertThat(gbh.githubSourceUrl(" / ")).isEqualTo(tree);
        assertThat(gbh.githubSourceUrl("src/A.java")).isEqualTo(tree + "/src/A.java");
        assertThat(gbh.badgeUrlGitHub()).startsWith("https://img.shields.io/badge/my--repo-" + shields(state.mavenVersion()) + "-");
        assertThat(gbh.toString()).contains("\"latestPublicVersion\"");
    }

    @Test
    void badgeWithOnePart() {
        GithubBadgeHelper gbh = helper(new State("any", false, false, null, null));
        assertThat(gbh.badgeUrlShiedsIO("left-part", " ", "blue", "github", "white", "black"))
            .isEqualTo("https://img.shields.io/badge/left--part-blue?logo=github&logoColor=white&labelColor=black");
        assertThat(gbh.badgeUrlShiedsIO(null, "right", "blue", "github", "white", "black"))
            .isEqualTo("https://img.shields.io/badge/right-blue?logo=github&logoColor=white&labelColor=black");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> gbh.badgeUrlShiedsIO("", null, "blue", "github", "white", "black"))
            .withMessage("either left and right part of badge name must be NOT blank");
    }

    // ------------------------------------------------------------------------------------------------

    private static void badges(String version, String alt, String pagesPrefix, String treePrefix,
                               String javaDocMD, String javaDocHTML, String javaDocUrl,
                               String gitHubMD, String gitHubHTML, String gitHubUrl,
                               String javaDocPage, String gitHubPage) {
        if (version.isEmpty()) {
            assertThat(List.of(javaDocMD, javaDocHTML, javaDocUrl, gitHubMD, gitHubHTML, gitHubUrl, javaDocPage, gitHubPage))
                .allMatch(String::isEmpty);
            return;
        }
        assertThat(javaDocPage).isEqualTo(pagesPrefix + version);
        assertThat(gitHubPage).isEqualTo(treePrefix + version);
        assertThat(javaDocUrl).contains(shields(version)).contains("logoColor=f8981d");
        assertThat(gitHubUrl).contains(shields(version)).contains("logoColor=white");
        assertThat(javaDocMD).isEqualTo("[![" + alt + "](" + javaDocUrl + ")](" + javaDocPage + ")");
        assertThat(gitHubMD).isEqualTo("[![" + alt + "](" + gitHubUrl + ")](" + gitHubPage + ")");
        assertThat(javaDocHTML).contains("href=\"" + javaDocPage + "\"").contains("src=\"" + javaDocUrl + "\"");
        assertThat(gitHubHTML).contains("href=\"" + gitHubPage + "\"").contains("src=\"" + gitHubUrl + "\"");
    }

    private static String shields(String version) {
        return version.replace("-", "--");
    }

    private static GithubBadgeHelper helper(State state) {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();

        MavenHelper mh = mock(MavenHelper.class);
        when(mh.versionHasIncrementalPart()).thenReturn(state.internal());
        when(mh.versionHasQualifierPart()).thenReturn(state.snapshot());
        when(mh.getCurrentProjectVersion()).thenReturn(state.mavenVersion());
        when(mh.getPublicReleaseVersion()).thenReturn("21.6");
        when(mh.getInternalReleaseVersion()).thenReturn("21.6.4");
        ttCtx.setVariable(MavenHelper.VAR_NAME__HELPER, mh);

        ReleaseCatalog catalog = mock(ReleaseCatalog.class);
        if (state.major() != null) {
            CommitGroupMajor major = mock(CommitGroupMajor.class);
            when(major.versionTag()).thenReturn(VersionTag.parse(state.major()));
            when(catalog.getFinalMajor()).thenReturn(major);
        }
        if (state.minor() != null) {
            CommitGroupMinor minor = mock(CommitGroupMinor.class);
            when(minor.versionTag()).thenReturn(VersionTag.parse(state.minor()));
            when(catalog.getFinalMinor()).thenReturn(minor);
        }
        GitHelper git = mock(GitHelper.class);
        when(git.getReleaseCatalog()).thenReturn(catalog);
        ttCtx.setVariable(GitHelper.VAR_NAME__HELPER, git);

        GithubHelper gh = mock(GithubHelper.class);
        when(gh.getRepoName()).thenReturn("my-repo");
        when(gh.getProjectRepoHtmlUrl()).thenReturn("https://github.com/o/my-repo");
        ttCtx.setVariable(GithubHelper.VAR_NAME__HELPER, gh);

        GithubBadgeHelper.register(ttCtx);
        return GithubBadgeHelper.fromCtx(ttCtx);
    }
}
