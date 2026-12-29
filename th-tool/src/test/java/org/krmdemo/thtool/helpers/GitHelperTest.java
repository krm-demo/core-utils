package org.krmdemo.thtool.helpers;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Status;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.DumpUtils;

import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.core.dump.DumpUtils.dumpAsYamlTxt;
import static org.krmdemo.core.collect.CuStreams.sortedMap;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link GitHelper}.
 */
@Slf4j
public class GitHelperTest {

    GitHelper gitLogHelper = new GitHelper();

    /**
     * The remotes of a repository of its own: the checkout of core-utils may come from anywhere (a clone over SSH, a
     * mirror on Bitbucket), and publishing it locally runs these tests.
     */
    @Test
    void testRemoteUrls(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        try (org.eclipse.jgit.api.Git git = org.eclipse.jgit.api.Git.init().setDirectory(dir.toFile()).call()) {
            assertThat(new GitHelper(dir).getRemoteUrls()).isEmpty();
            org.eclipse.jgit.lib.StoredConfig config = git.getRepository().getConfig();
            config.setString("remote", "origin", "url", "git@bitbucket.example.com:team/core-utils.git");
            config.setString("remote", "upstream", "url", "https://github.com/krm-demo/core-utils");
            config.save();
        }
        assertThat(new GitHelper(dir).getRemoteUrls()).containsExactly(
            java.util.Map.entry("origin", "git@bitbucket.example.com:team/core-utils.git"),
            java.util.Map.entry("upstream", "https://github.com/krm-demo/core-utils"));
        log.info("remoteURLs of this checkout = " + gitLogHelper.getRemoteUrls());
    }

    @Test
    void testGitStatus() {
        Status gitStatus = gitLogHelper.getGitStatus();
        log.info("gitLogHelper.getGitStatus() --> " + DumpUtils.dumpAsJsonTxt(gitStatus));
        assertThat(gitStatus).isNotNull();
    }

    @Test
    void testVersionTags() {
        SequencedSet<VersionTag> versionTags = gitLogHelper.getVersionTags();
        log.info(String.format("%n--- testVersionTags(): %d version-tags were found ---", versionTags.size()));
        log.info(dumpAsYamlTxt(versionTags));
    }

    @Test
    void testTagInfos() {
        SequencedSet<CommitTagInfo> tagInfos = gitLogHelper.getTagInfos();
        log.info(String.format("%n--- testTagInfos(): %d version tags were found ---", tagInfos.size()));
        log.info(dumpAsYamlTxt(tagInfos));
    }

    @Test
    void testGitLog() {
        SequencedMap<String, CommitInfo> commitsMap = gitLogHelper.getGitLog();
        log.info(String.format("%n--- testGitLog(): %d version tags were found ---", commitsMap.size()));
        log.info(dumpAsYamlTxt(commitsMap));
    }

    @Test
    void testGitLogInfo() {
        log.info("--------------  GitLogInfo: ----------------");
        log.info("" + gitLogHelper.getGitLogInfo());
    }

    @Test
    void testReleaseCatalog() {
        log.info("--------------  Release Catalog: ----------------");
        log.info("" + gitLogHelper.getReleaseCatalog());
    }

    @Test
    void testCommitterSummary() {
        GitLogInfo gitLog = gitLogHelper.getGitLogInfo();
        Map<String, List<CommitInfo>> commitsByCommiterName =
            sortedMap(gitLog.commitsList().stream().collect(
                Collectors.groupingBy(CommitInfo::getCommitterName)));

        Map<Boolean, List<CommitInfo>> commitsByTechnical =
            gitLog.commitsList().stream().collect(
                Collectors.partitioningBy(CommitInfo::isTechnical));
        int countWorking = commitsByTechnical.get(Boolean.FALSE).size();
        int countTechnical = commitsByTechnical.get(Boolean.TRUE).size();
        assertThat(countWorking + countTechnical).isEqualTo(gitLog.commitsList().size());

        // none in a shallow clone, or in a fork without the release bot
        List<CommitInfo> technicalCommits = commitsByCommiterName.getOrDefault(CommitInfo.TECH_COMMITTER_NAME, List.of());
        assertThat(technicalCommits.size()).isEqualTo(countTechnical);
    }
}
