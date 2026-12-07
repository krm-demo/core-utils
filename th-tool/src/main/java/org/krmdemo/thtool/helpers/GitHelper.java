package org.krmdemo.thtool.helpers;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.errors.NoWorkTreeException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.Spliterator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.StreamSupport;

import static org.krmdemo.core.collect.CuCollectors.toLinkedMap;
import static org.krmdemo.core.collect.CuCollectors.toLinkedSet;
import static org.krmdemo.core.collect.CuCollectors.toSortedMap;

/**
 * This class represents a <b>{@code th-tool}</b>-helper to work with local <b>{@code git}</b>-repository.
 * The properties of this helper are available from <b>{@code th-tool}</b>-templates by name {@code git}.
 * <hr/>
 * The implementation is based on <i>porcelain-API</i> of a library <b>JGit</b>.
 *
 * @see <a href="https://git-scm.com/book/en/v2">
 *     <code>git</code> - Book
 * </a>
 * @see <a href="https://git-scm.com/docs/git-log">
 *     <code>git log</code> - Show commit logs
 * </a>
 * @see <a href="https://git-scm.com/book/pl/v2/Appendix-B:-Embedding-Git-in-your-Applications-JGit">
 *     <b>JGit</b> - Embedding Git in your Applications
 * </a>
 * @see <a href="https://www.baeldung.com/jgit">
 *     (Baeldung) A Guide to <b>JGit</b>
 * </a>
 * @see <a href="https://wiki.eclipse.org/JGit/User_Guide">
 *     <b>JGit</b> / User Guide
 * </a>
 */
public class GitHelper {

    /**
     * The name of <b>{@code th-tool}</b>-variable for helper-object {@link GitHelper}
     */
    public static final String VAR_NAME__HELPER = "git";

    /**
     * A factory-method that returns an instance of {@link GitHelper}
     * that was previously registered with {@link #register(ThymeleafToolCtx)}.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to wrap
     * @return an instance of {@link GitHelper} for access from other helpers
     */
    public static GitHelper fromCtx(ThymeleafToolCtx ttCtx) {
        GitHelper helper = ttCtx.typedVar(VAR_NAME__HELPER, GitHelper.class);
        if (helper == null) {
            register(ttCtx);
            helper = ttCtx.typedVar(VAR_NAME__HELPER, GitHelper.class);
        }
        return helper;
    }

    /**
     * Context-registering method of functional type {@link Consumer Consumer&lt;ThymeleafToolCtx&gt;}.
     * Should be used when initializing the instance of {@link ThymeleafTool},
     * which allows to decouple the dependencies between <b>{@code th-tool}</b> and helper-objects.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new GitHelper());
    }

    /**
     * An empty constructor implies that the current working directory is the root of local <b>{@code git}</b>-repository.
     * In most cases such directory has a hidden direct subdirectory "{@code .git}".
     */
    public GitHelper() {
        // in most of file-systems the dot "." means the current working-directory:
        this(".");
    }

    private final File gitRepoDir;
    private ReleaseCatalog releaseCatalog = null;

    /**
     * @param girRepoDirPathStr a directory at local file-system that represents a local git-repository (as {@link String})
     */
    public GitHelper(String girRepoDirPathStr) {
        this(Paths.get(girRepoDirPathStr));
    }

    /**
     * @param gitRepoDirPath a directory at local file-system that represents a local git-repository (as {@link Path})
     */
    public GitHelper(Path gitRepoDirPath) {
        this(gitRepoDirPath.toFile());
    }

    /**
     * @param gitRepoDir a directory at local file-system that represents a local git-repository (as {@link File})
     */
    private GitHelper(File gitRepoDir) {
        this.gitRepoDir = Objects.requireNonNull(gitRepoDir);
    }

    // --------------------------------------------------------------------------------------------

    /**
     * Getting the map of remote local-names (like {@code 'origin'}) to remote URLs
     * <hr/>
     * P.S.: useful git-CLI command is also {@code git config --list --show-origin}
     *
     * @return similar to what {@code git remote -v} returns
     */
    public NavigableMap<String,String> getRemoteUrls() {
        try (Git git = Git.open(gitRepoDir)) {
            Repository repo = git.getRepository();
            StoredConfig config = repo.getConfig();
//            System.out.println("remoteNames = " + repo.getRemoteNames());
//            System.out.println("remoteName[origin] = " + repo.getRemoteName("origin"));
            return repo.getRemoteNames().stream().collect(toSortedMap(
                Function.identity(),
                remoteName -> config.getString("remote", remoteName, "url")
            ));
        } catch (IOException ioEx) {
            throw new IllegalStateException(String.format(
                "could not get the remote-names of a local git-repository '%s'",
                gitRepoDir.getPath()), ioEx);
        }
    }

    /**
     * @return similar to what {@code git status} returns
     */
    public Status getGitStatus() {
        try (Git git = Git.open(gitRepoDir)) {
            return git.status().call();
        } catch (IOException | GitAPIException | NoWorkTreeException gitEx) {
            throw new IllegalStateException(String.format(
                "Could not get the status of a local git-repository '%s'",
                gitRepoDir.getPath()), gitEx);
        }
    }

    /**
     * @return similar to what {@code git tag} returns
     */
    @JsonIgnore
    public SequencedSet<VersionTag> getVersionTags() {
        return getGitLog().values().stream()
            .filter(CommitInfo::hasVersionTag)
            .map(CommitInfo::getVersionTag)
            .collect(toLinkedSet());
    }

    @JsonIgnore
    public SequencedSet<CommitTagInfo> getTagInfos() {
        try (Git git = Git.open(gitRepoDir)) {
            Repository repo = git.getRepository();
            return repo.getRefDatabase().getRefsByPrefix(Constants.R_TAGS).stream()
                .map(tagRef -> new CommitTagInfo(repo, tagRef))
                .collect(toLinkedSet());
        } catch (IOException | NoWorkTreeException gitEx) {
            throw new IllegalStateException(String.format(
                "Could not get the linked-set of tags from a local git-repository '%s'",
                gitRepoDir.getPath()), gitEx);
        }
    }

    /**
     * @return similar to what {@code git log} returns
     */
    @JsonIgnore
    public SequencedMap<String, CommitInfo> getGitLog() {
        try (Git git = Git.open(gitRepoDir)) {
            Spliterator<RevCommit> revCommitsSI = git.log().call().spliterator();
            SequencedMap<String, CommitInfo> commitsMap = StreamSupport.stream(revCommitsSI, false)
                .map(CommitInfo::new)
                .collect(toLinkedMap(
                    CommitInfo::getCommitID,
                    Function.identity()
                ));
            Repository repo = git.getRepository();
            repo.getRefDatabase().getRefsByPrefix(Constants.R_TAGS).forEach(tagRef -> {
                CommitTagInfo cti = new CommitTagInfo(repo, tagRef);
                CommitInfo ci = commitsMap.get(cti.commitID);
                if (ci != null) {
                    ci.acceptTagInfo(cti);
                }
            });
            return commitsMap;
        } catch (IOException | GitAPIException | NoWorkTreeException gitEx) {
            throw new IllegalStateException(String.format(
                "Could not get the log of commits with tags from a local git-repository '%s'",
                gitRepoDir.getPath()), gitEx);
        }
    }

    /**
     * @return similar to what {@code git log --oneline} returns
     */
    @JsonIgnore
    public GitLogInfo getGitLogInfo() {
        return new GitLogInfo(this.getGitLog());
    }

    /**
     * Build the release catalog from the <b>{@code git}</b>-log (returned by {@link #getGitLog()}.
     * Once invoked the same result will be returned subsequently in the same instance of this {@link GitHelper}.
     *
     * @return new or previously built instance of {@link ReleaseCatalog release-catalog}
     */
    public synchronized ReleaseCatalog getReleaseCatalog() {
        if (this.releaseCatalog == null) {
            this.releaseCatalog = new ReleaseCatalog(this.getGitLog());
        }
        return this.releaseCatalog;
    }

    /**
     * When files first appeared, last changed and were first released ({@code v*} tags), e.g. for an article page:
     * {@code ${git.pathHistory('docs/fft{.json,.md,.*.md}')}}.
     *
     * @param glob a path glob relative to the repository root ({@code {a,b}} for alternatives)
     * @return see {@link PathHistory}
     */
    public PathHistory pathHistory(String glob) {
        return PathHistory.of(gitRepoDir, "v", glob);
    }

    @Override
    public String toString() {
        return DumpUtils.dumpAsJsonTxt(this);
    }
}
