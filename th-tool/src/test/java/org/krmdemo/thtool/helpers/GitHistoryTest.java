package org.krmdemo.thtool.helpers;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefDatabase;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link GitHelper}, {@link CommitInfo}, {@link CommitTagInfo}, {@link ReleaseCatalog}, the commit groups and
 * {@link CatalogHelper} on a small git repository that this test creates, with this history (the oldest first):
 * <pre>
 *   init                              (a person)
 *   feature a        tag 21.1.1       (annotated, a message of several lines)
 *   feature b        tag 21.1.2       (lightweight, the same day; committed by GitHub Actions)
 *   release 21.1     tag 21.1         (annotated, one line; the PUBLIC release of line 21.1)
 *   feature c        tags 21.2.1, zzz-note
 *   feature d        tag docs-only    (not a version)
 *   feature e        tag 21.3.1       (line 21.2 ends without a public release)
 *   wip                               (not released yet)
 * </pre>
 */
class GitHistoryTest {

    @TempDir
    static Path repoDir;

    static Map<String, CommitInfo> byMessage;
    static ReleaseCatalog catalog;

    @BeforeAll
    static void createRepository() throws Exception {
        try (Git git = Git.init().setDirectory(repoDir.toFile()).setInitialBranch("main").call()) {
            PersonIdent ann = person("Ann", "ann@example.org", "2026-01-01T10:00:00Z");
            commit(git, "init", ann);
            RevCommit a = commit(git, "feature a", person("Ann", "ann@example.org", "2026-01-02T09:00:00Z"));
            git.tag().setName("21.1.1").setObjectId(a).setAnnotated(true).setTagger(ann)
                .setMessage("Internal 21.1.1\n\nthe notes").setSigned(false).call();
            RevCommit b = commit(git, "feature b",
                person(CommitInfo.TECH_COMMITTER_NAME, CommitInfo.TECH_COMMITTER_EMAIL, "2026-01-02T11:00:00Z"));
            git.tag().setName("21.1.2").setObjectId(b).setAnnotated(false).call();
            RevCommit release = commit(git, "release 21.1",
                person(CommitInfo.TECH_COMMITTER_NAME, CommitInfo.TECH_COMMITTER_EMAIL, "2026-01-03T12:00:00Z"));
            git.tag().setName("21.1").setObjectId(release).setAnnotated(true).setTagger(ann).setMessage("Public 21.1").setSigned(false).call();
            RevCommit c = commit(git, "feature c",   // the name of GitHub Actions, but another e-mail: not technical
                person(CommitInfo.TECH_COMMITTER_NAME, "someone@example.org", "2026-01-05T08:00:00Z"));
            git.tag().setName("21.2.1").setObjectId(c).setAnnotated(true).setTagger(ann).setMessage("Internal 21.2.1").setSigned(false).call();
            git.tag().setName("zzz-note").setObjectId(c).setAnnotated(true).setTagger(ann).setMessage("just a note").setSigned(false).call();
            RevCommit d = commit(git, "feature d", person("Ann", "ann@example.org", "2026-01-06T08:00:00Z"));
            git.tag().setName("docs-only").setObjectId(d).setAnnotated(false).call();
            RevCommit e = commit(git, "feature e", person("Ann", "ann@example.org", "2026-01-07T08:00:00Z"));
            git.tag().setName("21.3.1").setObjectId(e).setAnnotated(true).setTagger(ann).setMessage("Internal 21.3.1").setSigned(false).call();
            commit(git, "wip", person("Ann", "ann@example.org", "2026-01-08T08:00:00Z"));

            StoredConfig config = git.getRepository().getConfig();
            config.setString("remote", "origin", "url", "https://github.com/owner/repo.git");
            config.save();
        }
        GitHelper gitHelper = new GitHelper(repoDir);
        byMessage = gitHelper.getGitLog().values().stream()
            .collect(Collectors.toMap(ci -> ci.messageShort, Function.identity()));
        catalog = gitHelper.getReleaseCatalog();
    }

    // ------------------------------------------- GitHelper -------------------------------------------

    @Test
    void gitHelper() {
        GitHelper git = new GitHelper(repoDir.toString());
        assertThat(git.getRemoteUrls()).containsExactly(Map.entry("origin", "https://github.com/owner/repo.git"));
        assertThat(git.getGitStatus().isClean()).isTrue();
        assertThat(git.getGitLog()).hasSize(8);
        assertThat(git.getVersionTags()).map(VersionTag::toString).containsExactly("21.3.1", "21.2.1", "21.1", "21.1.2", "21.1.1");
        assertThat(git.getTagInfos()).map(CommitTagInfo::getTagName)
            .containsExactlyInAnyOrder("refs/tags/21.1", "refs/tags/21.1.1", "refs/tags/21.1.2", "refs/tags/21.2.1",
                "refs/tags/21.3.1", "refs/tags/docs-only", "refs/tags/zzz-note");
        assertThat(git.getGitLogInfo().dumpOneLine()).contains("feature a");
        assertThat(git.getReleaseCatalog()).as("built once").isSameAs(git.getReleaseCatalog());
        assertThat(git.toString()).contains("remoteUrls");
    }

    @Test
    void gitHelperOutsideOfRepository(@TempDir Path notRepo) {
        GitHelper git = new GitHelper(notRepo);
        assertThatIllegalStateException().isThrownBy(git::getRemoteUrls).withMessageContaining("could not get the remote-names");
        assertThatIllegalStateException().isThrownBy(git::getGitStatus).withMessageContaining("Could not get the status");
        assertThatIllegalStateException().isThrownBy(git::getTagInfos).withMessageContaining("Could not get the linked-set of tags");
        assertThatIllegalStateException().isThrownBy(git::getGitLog).withMessageContaining("Could not get the log of commits");
    }

    @Test
    void gitHelperRegisteredOnDemand() {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        assertThat(GitHelper.fromCtx(ttCtx)).as("the repository of the current directory").isNotNull()
            .isSameAs(GitHelper.fromCtx(ttCtx));
    }

    // ------------------------------------------- commits and tags -------------------------------------------

    @Test
    void commitsAndTags() {
        CommitInfo a = byMessage.get("feature a");
        assertThat(a.hasVersionTag()).isTrue();
        assertThat(a.getVersionTag()).hasToString("21.1.1");
        assertThat(a.tagInfo.getMessage()).as("several lines").isEqualTo(List.of("Internal 21.1.1", "", "the notes"));
        assertThat(a.isTechnical()).isFalse();

        CommitInfo b = byMessage.get("feature b");
        assertThat(b.isTechnical()).isTrue();
        assertThat(b.tagInfo.getMessage()).as("a lightweight tag has no message").isNull();
        assertThat(b.tagInfo.commitID).isEqualTo(b.getCommitID()).isEqualTo(b.tagInfo.tagID);

        assertThat(byMessage.get("release 21.1").tagInfo.getMessage()).as("one line").isEqualTo("Public 21.1");
        assertThat(byMessage.get("feature c").isTechnical()).as("only the name of GitHub Actions").isFalse();
        assertThat(byMessage.get("feature c").tagInfo.tagName).as("the version tag wins").isEqualTo("refs/tags/21.2.1");
        assertThat(byMessage.get("feature c").tagInfoAll).hasSize(2);
        assertThat(byMessage.get("feature d").hasVersionTag()).isFalse();
        assertThat(byMessage.get("feature d").tagInfo.tagName).isEqualTo("refs/tags/docs-only");
        assertThat(byMessage.get("wip").tagInfo).isNull();

        // equality by the commit, by the tag name
        assertThat(a).isEqualTo(byMessage.get("feature a")).isNotEqualTo(b).isNotEqualTo("feature a")
            .hasSameHashCodeAs(byMessage.get("feature a"));
        assertThat(a.toString()).contains(a.getCommitID());
        assertThat(a.tagInfo).isEqualTo(a.tagInfo).isNotEqualTo(b.tagInfo).isNotEqualTo("21.1.1");
        assertThat(a.tagInfo.hashCode()).isEqualTo(a.tagInfo.tagName.hashCode());
    }

    @Test
    void tagThatCannotBePeeled() throws IOException {
        Repository repo = mock(Repository.class);
        RefDatabase refDb = mock(RefDatabase.class);
        Ref tagRef = mock(Ref.class);
        ObjectId id = ObjectId.fromString("0123456789012345678901234567890123456789");
        when(repo.getRefDatabase()).thenReturn(refDb);
        when(tagRef.getName()).thenReturn("refs/tags/21.9.9");
        when(tagRef.getObjectId()).thenReturn(id);
        when(refDb.peel(tagRef)).thenThrow(new IOException("broken"));
        CommitTagInfo info = new CommitTagInfo(repo, tagRef);
        assertThat(info.commitID).as("the tag itself").isEqualTo(id.getName());
        assertThat(info.getMessage()).isNull();
    }

    @Test
    void annotatedTagThatCannotBeRead() throws IOException {
        Repository repo = mock(Repository.class);
        RefDatabase refDb = mock(RefDatabase.class);
        Ref tagRef = mock(Ref.class);
        Ref peeled = mock(Ref.class);
        ObjectId tagId = ObjectId.fromString("0123456789012345678901234567890123456789");
        ObjectId commitId = ObjectId.fromString("9876543210987654321098765432109876543210");
        ObjectReader reader = mock(ObjectReader.class);
        when(repo.getRefDatabase()).thenReturn(refDb);
        when(repo.newObjectReader()).thenReturn(reader);
        when(reader.open(any(AnyObjectId.class), anyInt())).thenThrow(new MissingObjectException(tagId, "tag"));
        when(reader.open(any(AnyObjectId.class))).thenThrow(new MissingObjectException(tagId, "tag"));
        when(tagRef.getName()).thenReturn("refs/tags/21.9.9");
        when(tagRef.getObjectId()).thenReturn(tagId);
        when(refDb.peel(tagRef)).thenReturn(peeled);
        when(peeled.getObjectId()).thenReturn(tagId);
        when(peeled.getPeeledObjectId()).thenReturn(commitId);
        CommitTagInfo info = new CommitTagInfo(repo, tagRef);
        assertThat(info.commitID).as("the commit of the tag").isEqualTo(commitId.getName());
        assertThat(info.getMessage()).as("the tag object could not be read").isNull();
    }

    // ------------------------------------------- release catalog -------------------------------------------

    @Test
    void releaseCatalog() {
        assertThat(catalog.getFinalMajor().versionTag()).hasToString("21.1");
        assertThat(catalog.getFinalMajor().getGroupInfo()).contains("21.1 (finalized major group with 2 finalized minor groups)");
        assertThat(catalog.getFinalMajor().finalMinor().versionTag()).hasToString("21.1.2");
        assertThat(catalog.getFinalMajor().finalDateTimeStr()).isNotBlank();
        assertThat(catalog.getFinalMinor().versionTag()).hasToString("21.3.1");
        assertThat(catalog.getSnapshotGroup().commits()).map(ci -> ci.messageShort).containsExactly("wip");
        assertThat(catalog.getSnapshotYearAndMonth()).isNotBlank();
        assertThat(catalog.getSnapshotDayOfMonthAndWeek()).isNotBlank();
        assertThat(catalog.getSnapshotHoursMinutes()).isNotBlank();

        CommitInfo wip = byMessage.get("wip");
        assertThat(catalog.get(wip.getCommitID())).isEqualTo(wip);
        assertThat(catalog.linkedParts(wip.getCommitID())).isNotNull();
    }

    @Test
    void releaseCatalogWithoutSnapshot() {
        CommitInfo e = byMessage.get("feature e");
        ReleaseCatalog upToRelease = new ReleaseCatalog(byMessage.values().stream()
            .filter(ci -> !ci.messageShort.equals("wip"))
            .sorted((x, y) -> Integer.compare(y.commitTime, x.commitTime))
            .collect(java.util.stream.Collectors.toMap(CommitInfo::getCommitID, Function.identity(),
                (x, y) -> x, java.util.LinkedHashMap::new)));
        assertThat(upToRelease.getSnapshotGroup().isEmpty()).isTrue();
        assertThat(upToRelease.getSnapshotLinkedParts()).isNull();
        assertThat(upToRelease.getSnapshotYearAndMonth()).isNull();
        assertThat(upToRelease.getSnapshotDayOfMonthAndWeek()).isNull();
        assertThat(upToRelease.getSnapshotHoursMinutes()).isNull();
        assertThat(upToRelease.getFinalMinor().finalCommit()).isEqualTo(e);
    }

    @Test
    void releaseCatalogOfOnlyInternalReleases() {
        CommitInfo a = byMessage.get("feature a");
        ReleaseCatalog onlyInternal = new ReleaseCatalog(new java.util.LinkedHashMap<>(Map.of(a.getCommitID(), a)));
        assertThat(onlyInternal.getFinalMajor()).as("no public release, no closed line").isNull();

        CommitInfo c = byMessage.get("feature c");
        CommitInfo e = byMessage.get("feature e");
        java.util.LinkedHashMap<String, CommitInfo> twoLines = new java.util.LinkedHashMap<>();
        twoLines.put(e.getCommitID(), e);
        twoLines.put(c.getCommitID(), c);
        ReleaseCatalog closedLine = new ReleaseCatalog(twoLines);
        assertThat(closedLine.getFinalMajor().versionTag()).as("the newest closed line").hasToString("21.2.1");
    }

    @Test
    void commitGroups() {
        CommitInfo a = byMessage.get("feature a");
        CommitInfo wip = byMessage.get("wip");
        CommitInfo release = byMessage.get("release 21.1");

        CommitGroupMajor empty = new CommitGroupMajor();
        assertThat(empty.isEmpty()).isTrue();
        assertThat(empty.getGroupInfo()).isEqualTo("empty current major group");
        assertThat(empty.finalMinor()).isNull();
        assertThat(empty.finalDateTimeStr()).isNull();
        assertThat(empty.currentMinor().finalDateTimeStr()).isNull();
        assertThatIllegalStateException().isThrownBy(empty::closeLine)
            .withMessage("there is no internal release to close the line with");

        CommitGroupMajor open = new CommitGroupMajor();
        open.acceptCommit(wip);
        assertThat(open.getGroupInfo()).isEqualTo("null (open current major group without any finalized minor groups)");

        CommitGroupMajor allFinalized = new CommitGroupMajor();
        allFinalized.acceptCommit(a);
        assertThat(allFinalized.isEmpty()).isFalse();
        assertThat(allFinalized.getGroupInfo()).isEqualTo("null (current major group with all 1 minor groups finalized)");

        CommitGroupMajor openWithMinors = new CommitGroupMajor();
        openWithMinors.acceptCommit(a);
        openWithMinors.acceptCommit(wip);
        assertThat(openWithMinors.getGroupInfo()).isEqualTo("null (open current major group with 1 minor groups finalized)");
        assertThat(new CommitGroupMinor().finalCommit()).isNull();

        CommitGroupMajor finalized = new CommitGroupMajor();
        finalized.acceptCommit(release);
        assertThatIllegalStateException().isThrownBy(() -> finalized.acceptCommit(wip))
            .withMessage("major commit-group is already finalized !!!");
        CommitGroupMinor minor = new CommitGroupMinor();
        minor.acceptCommit(release);
        assertThatIllegalStateException().isThrownBy(() -> minor.acceptCommit(wip))
            .withMessage("minor commit-group is already finalized !!!");
        assertThat(minor.finalDateTimeStr()).isNotBlank();
    }

    /** the line of a minor group in the release catalog: public or internal, with its working commits */
    @Test
    void theInfoOfAMinorGroup() {
        CommitInfo d = byMessage.get("feature d");
        CommitGroupMinor open = new CommitGroupMinor();
        open.acceptCommit(d);
        assertThat(open.getGroupInfo()).isEqualTo("<< unreleased >> 1 commits");
        open.acceptCommit(byMessage.get("release 21.1"));
        assertThat(open.getGroupInfo()).isEqualTo("<< PUBLIC 21.1 >> 1 working commits");
        CommitGroupMinor onlyRelease = new CommitGroupMinor();
        onlyRelease.acceptCommit(byMessage.get("release 21.1"));
        assertThat(onlyRelease.getGroupInfo()).isEqualTo("<< PUBLIC 21.1 >> only one technical commit");
        CommitGroupMinor internal = new CommitGroupMinor();
        internal.acceptCommit(d);
        internal.acceptCommit(byMessage.get("feature c"));
        assertThat(internal.getGroupInfo()).isEqualTo("<< INTERNAL 21.2.1 >> 1 working commits");
        CommitGroupMinor onlyInternal = new CommitGroupMinor();
        onlyInternal.acceptCommit(byMessage.get("feature c"));
        assertThat(onlyInternal.getGroupInfo()).isEqualTo("<< INTERNAL 21.2.1 >> only one technical commit");
        assertThat(onlyInternal.toString()).startsWith("minor-group-info: << INTERNAL 21.2.1 >> only one technical commit");
    }

    @Test
    void versionTags() {
        assertThat(VersionTag.parse("-1.2").isValid()).isFalse();
        assertThat(VersionTag.parse("1.-2").isValid()).isFalse();
        assertThat(new VersionTag("1", "2", "-3").isValid()).as("not from a tag: parse() refuses it").isFalse();
        assertThat(VersionTag.parse("1.2.x").isValid()).isFalse();
        assertThat(VersionTag.parse("-1.2").isPublicRelease()).isFalse();
        assertThat(VersionTag.parse(" .1")).as("blank major").isNull();
        assertThat(VersionTag.parse("1. ")).as("blank minor").isNull();
        assertThat(VersionTag.parse("refs/tags/21.4").isPublicRelease()).isTrue();
    }

    // ------------------------------------------- catalog page -------------------------------------------

    @Test
    void catalogPageWithPagesAndReleases() {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        ttCtx.setVariable(GitHelper.VAR_NAME__HELPER, new GitHelper(repoDir));
        ttCtx.setVariable("pagesDirs", List.of("21.1.1", "core-utils-21.1.2", "latest"));
        ttCtx.setVariable("ghReleases", List.of(
            Map.of("tagName", "21.1", "isPrerelease", false),
            Map.of("tagName", "21.1.2", "isPrerelease", false),   // an internal tag released as public
            Map.of("tagName", "21.2.1", "isPrerelease", true),
            "not a release"));
        ttCtx.setVariable(CatalogHelper.VAR_NAME__SINCE, ""); // the test repository has only old lines
        CatalogHelper.register(ttCtx);
        CatalogHelper helper = ttCtx.typedVar(CatalogHelper.VAR_NAME__HELPER, CatalogHelper.class);
        CatalogHelper.Page page = helper.getPage();
        assertThat(helper.getPage()).as("built once").isSameAs(page);

        Map<String, CatalogHelper.Release> releases = page.lines().stream().flatMap(line -> line.releases().stream())
            .collect(Collectors.toMap(CatalogHelper.Release::version, Function.identity()));
        assertThat(releases.keySet()).containsExactlyInAnyOrder("21.1.1", "21.1.2", "21.1", "21.2.1", "21.3.1");
        assertThat(releases.get("21.1.1").docsUrl()).isEqualTo("21.1.1/core-utils/");
        assertThat(releases.get("21.1.1").testsUrl()).isEqualTo("21.1.1/core-utils/test-report/");
        assertThat(releases.get("21.1.1").releaseUrl()).as("no GitHub release").isNull();
        assertThat(releases.get("21.1.2").docsUrl()).isEqualTo("core-utils-21.1.2/");
        assertThat(releases.get("21.1.2").testsUrl()).isNull();
        assertThat(releases.get("21.1.2").isPublic()).isTrue();
        assertThat(releases.get("21.1").docsUrl()).isNull();
        // a public release whose folder left the site keeps its JavaDoc on javadoc.io; one with a folder does not need it
        assertThat(releases.get("21.1").javadocIoUrl()).isEqualTo("https://javadoc.io/doc/io.github.krm-demo/core-utils/21.1");
        assertThat(releases.get("21.1.2").javadocIoUrl()).isNull();
        assertThat(releases.get("21.2.1").javadocIoUrl()).as("internal: not on Maven Central").isNull();
        // the gallery and the demo tests of a release are on the site since 21.64.1 (#270)
        assertThat(releases.get("21.1.1").galleryUrl()).isNull();
        assertThat(releases.get("21.1.1").demoUrl()).isNull();
        assertThat(CatalogHelper.compareLines("21.64.1", CatalogHelper.FIRST_WITH_GALLERY)).isZero();
        assertThat(CatalogHelper.compareLines("21.64.2", CatalogHelper.FIRST_WITH_GALLERY)).isPositive();
        assertThat(CatalogHelper.compareLines("21.63.9", CatalogHelper.FIRST_WITH_GALLERY)).isNegative();
        assertThat(releases.get("21.1").releaseUrl()).endsWith("/releases/tag/21.1");
        assertThat(releases.get("21.2.1").isPublic()).isFalse();
        assertThat(page.latestInternal().version()).isEqualTo("21.3.1");
        assertThat(page.latestPublic().version()).isEqualTo("21.1");
        assertThat(page.internalAhead()).as("21.3.1 is not promoted yet").isTrue();
        assertThat(page.unreleased()).map(CatalogHelper.Commit::message).containsExactly("wip");
        assertThat(releases.get("21.1.2").commits()).map(CatalogHelper.Commit::sameDayAsPrevious).containsExactly(false);
        assertThat(releases.get("21.1.1").commits()).map(CatalogHelper.Commit::tagged).containsExactly(true, false);
    }

    @Test
    void catalogPageWithoutPagesAndReleases() {
        ThymeleafToolCtx ttCtx = new ThymeleafToolCtx();
        ttCtx.setVariable(GitHelper.VAR_NAME__HELPER, new GitHelper(repoDir));
        ttCtx.setVariable("pagesDirs", "not a list");
        ttCtx.setVariable(CatalogHelper.VAR_NAME__SINCE, ""); // the test repository has only old lines
        CatalogHelper.register(ttCtx);
        CatalogHelper.Page page = ttCtx.typedVar(CatalogHelper.VAR_NAME__HELPER, CatalogHelper.class).getPage();
        CatalogHelper.Release first = page.lines().getLast().releases().getLast();
        assertThat(first.version()).isEqualTo("21.1.1");
        assertThat(first.docsUrl()).as("unknown pages: link to everything").isEqualTo("21.1.1/core-utils/");
        assertThat(first.releaseUrl()).as("unknown releases: link to everything").endsWith("/releases/tag/21.1.1");
    }

    @Test
    void nextVersion() {
        CatalogHelper.Page page = CatalogHelper.build(new GitHelper(repoDir).getGitLog().values(), null, Set.of(), null);
        List<CatalogHelper.Release> newestFirst = page.lines().stream().flatMap(line -> line.releases().stream()).toList();
        assertThat(CatalogHelper.nextVersion("21.3-SNAPSHOT", newestFirst)).isEqualTo("21.3.2");
        assertThat(CatalogHelper.nextVersion("21.9-SNAPSHOT", newestFirst)).as("a new line").isEqualTo("21.9.1");
        assertThat(CatalogHelper.nextVersion(null, newestFirst)).as("the line of the newest release").isEqualTo("21.3.2");
        assertThat(CatalogHelper.nextVersion("unknown", newestFirst)).isEqualTo("21.3.2");
        assertThat(CatalogHelper.nextVersion(null, List.of())).isEqualTo("0.0.1");

        List<CommitInfo> upToPublic = new GitHelper(repoDir).getGitLog().values().stream()
            .filter(ci -> ci.commitTime <= byMessage.get("release 21.1").commitTime).toList();
        CatalogHelper.Page publicLast = CatalogHelper.build(upToPublic, null, Set.of(), null);
        assertThat(publicLast.latestPublic().version()).isEqualTo("21.1");
        assertThat(publicLast.latestInternal().version()).as("an older one").isEqualTo("21.1.2");
        assertThat(publicLast.internalAhead()).as("21.1.2 < 21.1 as numbers, but released before it").isFalse();
    }

    @Test
    void catalogSinceLine() {
        List<CommitInfo> log = List.copyOf(new GitHelper(repoDir).getGitLog().values());
        CatalogHelper.Page all = CatalogHelper.build(log, null, Set.of(), null);
        CatalogHelper.Page cut = CatalogHelper.build(log, null, Set.of(), null, "21.2");
        assertThat(cut.lines()).map(CatalogHelper.Line::name).doesNotContain("21.1");
        assertThat(cut.olderReleases()).isPositive();
        assertThat(cut.lines().stream().mapToInt(l -> l.releases().size()).sum() + cut.olderReleases())
            .isEqualTo(all.lines().stream().mapToInt(l -> l.releases().size()).sum());
        assertThat(cut.latestPublic()).as("21.1 is cut").isNull();
        assertThat(cut.latestInternal().version()).isEqualTo("21.3.1");
        assertThat(cut.internalAhead()).as("no public release").isTrue();
        assertThat(CatalogHelper.compareLines("21.9", "21.30")).isNegative();
        assertThat(CatalogHelper.compareLines("22.1", "21.30")).isPositive();
    }

    // ------------------------------------------------------------------------------------------------

    private static PersonIdent person(String name, String email, String instant) {
        return new PersonIdent(name, email, Instant.parse(instant), ZoneOffset.UTC);
    }

    private static RevCommit commit(Git git, String message, PersonIdent who) throws Exception {
        Files.writeString(repoDir.resolve("file.txt"), message);
        git.add().addFilepattern("file.txt").call();
        return git.commit().setMessage(message).setAuthor(who).setCommitter(who).setSign(false).call();
    }
}
