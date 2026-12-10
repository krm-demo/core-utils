package org.krmdemo.thtool.helpers;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A unit-test for {@link PathHistory} and {@link GitHelper#pathHistory(String)}, on a small repository made here.
 */
public class PathHistoryTest {

    static final ZoneOffset EST = ZoneOffset.ofHours(-5);

    @TempDir
    Path dir;

    static PersonIdent at(String isoInstant) {
        return new PersonIdent("krm-demo", "krm-demo@example.org", Instant.parse(isoInstant), EST);
    }

    RevCommit commit(Git git, String isoInstant, String file, String text) throws Exception {
        Path path = dir.resolve(file);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text);
        git.add().addFilepattern(".").call();
        return git.commit().setMessage("change " + file).setAuthor(at(isoInstant)).setCommitter(at(isoInstant))
            .setSign(false).call();   // a global commit.gpgSign (ssh, say) must not reach this test repository
    }

    @Test
    void testFirstLastAndRelease() throws Exception {
        try (Git git = Git.init().setDirectory(dir.toFile()).setInitialBranch("main").call()) {
            commit(git, "2026-11-17T10:00:00Z", "docs/other.json", "{}");
            RevCommit created = commit(git, "2026-11-18T10:00:00Z", "docs/fft.json", "{}");
            git.tag().setName("draft").setObjectId(created).setAnnotated(false).call();        // not a v* tag
            commit(git, "2026-11-19T10:00:00Z", "docs/fft.en.md", "# FFT");
            RevCommit released = commit(git, "2026-11-20T10:00:00Z", "docs/other.md", "# Other");
            git.tag().setName("v1.0.0").setObjectId(released).setTagger(at("2026-11-21T10:00:00Z")).setSigned(false).call();
            RevCommit later = commit(git, "2026-11-22T10:00:00Z", "docs/fft.ru.md", "# БПФ");
            git.tag().setName("v1.1.0").setObjectId(later).setAnnotated(false).call();      // lightweight, later
            commit(git, "2026-11-23T10:00:00Z", "README.md", "readme");

            PathHistory h = new GitHelper(dir).pathHistory("docs/fft{.json,.md,.*.md}");
            assertThat(h.isKnown()).isTrue();
            assertThat(h.first()).isEqualTo(OffsetDateTime.parse("2026-11-18T05:00-05:00"));
            assertThat(h.last()).isEqualTo(OffsetDateTime.parse("2026-11-22T05:00-05:00"));
            assertThat(h.tag()).isEqualTo("v1.0.0");
            assertThat(h.tagged()).isEqualTo(OffsetDateTime.parse("2026-11-21T05:00-05:00"));

            // only the lightweight tag contains the first change of docs/fft.ru.md: its commit time counts
            PathHistory lw = PathHistory.of(dir.toFile(), "v", "docs/fft.ru.md");
            assertThat(lw.tag()).isEqualTo("v1.1.0");
            assertThat(lw.tagged()).isEqualTo(OffsetDateTime.parse("2026-11-22T05:00-05:00"));

            PathHistory unreleased = PathHistory.of(dir.toFile(), "v", "README.md");
            assertThat(unreleased.isKnown()).isTrue();
            assertThat(unreleased.tag()).isNull();

            assertThat(PathHistory.of(dir.toFile(), "v", "docs/nothing.*")).isEqualTo(new PathHistory(null, null, null, null));
            assertThat(new PathHistory.GlobFilter("*.md").clone()).isInstanceOf(PathHistory.GlobFilter.class);
        }
    }

    @Test
    void testEmptyRepositoryAndNoRepository() throws Exception {
        Git.init().setDirectory(dir.toFile()).call().close();
        assertThat(PathHistory.of(dir.toFile(), "v", "**").isKnown()).isFalse();
        File notRepo = Files.createDirectories(dir.resolve("plain")).toFile();
        assertThatThrownBy(() -> PathHistory.of(new File(notRepo, "missing"), "v", "**"))
            .isInstanceOf(UncheckedIOException.class);
    }
}
