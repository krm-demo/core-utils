package org.krmdemo.thtool.helpers;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTag;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.AndTreeFilter;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.time.OffsetDateTime;

/**
 * When some files first appeared in the history of a git repository, when they last changed, and which release tag
 * first contained them — for "created / updated / published" dates of pages built from those files.
 *
 * @param first    the commit time of the oldest commit that changed a matching file (null: none)
 * @param last     the commit time of the newest such commit (null: none)
 * @param tag      the earliest tag (by its own date) whose commit contains the oldest commit (null: none)
 * @param tagged   when that tag was made: the tagger time of an annotated tag, the commit time of a lightweight one
 */
public record PathHistory(OffsetDateTime first, OffsetDateTime last, String tag, OffsetDateTime tagged) {

    /**
     * @return {@code true} if a commit changed one of the files
     */
    public boolean isKnown() {
        return first != null;
    }

    /**
     * Reads the history from HEAD. A shallow clone knows only its part of the history.
     *
     * @param repoDir   the work tree (or {@code .git}) directory of the repository
     * @param tagPrefix only tags whose name starts with it count ({@code "v"}; empty: every tag)
     * @param glob      a path glob relative to the repository root, e.g. {@code docs/fft{.json,.md,.*.md}}
     * @return the history of the matching files
     */
    public static PathHistory of(File repoDir, String tagPrefix, String glob) {
        try (Git git = Git.open(repoDir); RevWalk walk = new RevWalk(git.getRepository())) {
            Repository repo = git.getRepository();
            ObjectId head = repo.resolve(Constants.HEAD);
            if (head == null) {
                return new PathHistory(null, null, null, null);
            }
            walk.markStart(walk.parseCommit(head));
            walk.setTreeFilter(AndTreeFilter.create(new GlobFilter(glob), TreeFilter.ANY_DIFF));
            RevCommit newest = null;
            RevCommit oldest = null;
            for (RevCommit c : walk) {
                if (newest == null) {
                    newest = c;
                }
                oldest = c;
            }
            if (oldest == null) {
                return new PathHistory(null, null, null, null);
            }
            return released(repo, oldest, newest, tagPrefix);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the git history of " + repoDir, e);
        }
    }

    /**
     * The tags are checked with a walk of their own: the path filter above rewrote the parents of the commits it
     * parsed, so the same walk would see a different history.
     */
    private static PathHistory released(Repository repo, RevCommit oldest, RevCommit newest, String tagPrefix)
            throws IOException {
        try (RevWalk walk = new RevWalk(repo)) {
            String tag = null;
            OffsetDateTime tagged = null;
            RevCommit base = walk.parseCommit(oldest);
            for (Ref ref : repo.getRefDatabase().getRefsByPrefix(Constants.R_TAGS + tagPrefix)) {
                RevCommit tagCommit = walk.parseCommit(ref.getObjectId());   // peels an annotated tag
                if (!walk.isMergedInto(base, tagCommit)) {
                    continue;
                }
                OffsetDateTime when = walk.parseAny(ref.getObjectId()) instanceof RevTag annotated
                    ? time(annotated.getTaggerIdent())
                    : time(tagCommit.getCommitterIdent());
                if (tagged == null || when.isBefore(tagged)) {
                    tag = Repository.shortenRefName(ref.getName());
                    tagged = when;
                }
            }
            return new PathHistory(time(oldest.getCommitterIdent()), time(newest.getCommitterIdent()), tag, tagged);
        }
    }

    private static OffsetDateTime time(PersonIdent who) {
        return who.getWhenAsInstant().atOffset(who.getZoneOffset());
    }

    /**
     * Files whose path matches the glob; directories are always entered.
     */
    static final class GlobFilter extends TreeFilter {

        private final String glob;
        private final PathMatcher matcher;

        GlobFilter(String glob) {
            this.glob = glob;
            this.matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
        }

        @Override
        public boolean include(TreeWalk walker) {
            return walker.isSubtree() || matcher.matches(Path.of(walker.getPathString()));
        }

        @Override
        public boolean shouldBeRecursive() {
            return true;
        }

        @Override
        public TreeFilter clone() {
            return new GlobFilter(glob);
        }
    }
}
