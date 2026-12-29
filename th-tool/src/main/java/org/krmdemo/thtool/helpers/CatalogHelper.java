package org.krmdemo.thtool.helpers;

import org.krmdemo.thtool.ThymeleafToolCtx;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The model of the release catalog page ({@code site/th-templates/release-catalog.html.th}),
 * available in templates as {@code catalog}.
 * <p>
 * It reads the git history (commits and version tags) and groups it the way the release process works:
 * <ul>
 *   <li>a <b>release line</b> is the first two parts of a version ({@code 21.30});</li>
 *   <li>a <b>release</b> is a version tag ({@code 21.30.4}) with the commits made since the previous tag;</li>
 *   <li>a release is <b>public</b> when it was promoted to Maven Central (its GitHub release is not a pre-release),
 *       or when it is a legacy two-part tag ({@code 21.28});</li>
 *   <li>the commits after the newest tag are <b>unreleased</b>.</li>
 * </ul>
 * Two optional variables make the links exact:
 * <ul>
 *   <li>{@code pagesDirs} - the names of the top-level directories on GitHub Pages
 *       (to link only to documentation that exists);</li>
 *   <li>{@code ghReleases} - the GitHub releases as {@code gh release list --json tagName,isPrerelease} prints them.</li>
 * </ul>
 */
public class CatalogHelper {

    /** the name of the variable in templates */
    public static final String VAR_NAME__HELPER = "catalog";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd (EEE)", Locale.US);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.US);

    /** one commit */
    public record Commit(String id, String shortId, String url, String date, String time, String message,
                         boolean technical, boolean sameDayAsPrevious, boolean tagged) {
    }

    /**
     * One release (a version tag and the commits since the previous one). Its pages on GitHub Pages are there for the
     * 10 newest releases ({@code docsUrl}, {@code testsUrl}, and since {@value #FIRST_WITH_GALLERY} {@code galleryUrl}
     * and {@code demoUrl}); a public release whose folder went keeps its JavaDoc on javadoc.io ({@code javadocIoUrl}).
     */
    public record Release(String version, boolean isPublic, String date, String time,
                          String treeUrl, String releaseUrl, String docsUrl, String testsUrl, String mavenCentralUrl,
                          String galleryUrl, String demoUrl, String javadocIoUrl, List<Commit> commits) {
        /** @return the anchor of this release on the page */
        public String anchor() {
            return "v" + version;
        }
    }

    /** one release line, like {@code 21.30} */
    public record Line(String name, boolean current, List<Release> releases, Release latestPublic,
                       String firstDate, String lastDate) {
        /** @return the anchor of this line on the page */
        public String anchor() {
            return "line-" + name;
        }
    }

    /** the whole page */
    public record Page(String project, String repoUrl, String mavenCentralUrl, String pagesUrl,
                       String nextVersion, List<Commit> unreleased, List<Line> lines,
                       Release latestInternal, Release latestPublic, String generatedAt,
                       String since, int olderReleases) {

        /**
         * Since every public release is an internal one promoted, the newest release that is internal only is often
         * older than the latest public release, and showing it as "the latest internal" misleads.
         *
         * @return {@code true} when {@link #latestInternal()} was released after {@link #latestPublic()}
         *         (an internal release not promoted yet), or there is no public release
         */
        public boolean internalAhead() {
            if (latestInternal == null) {
                return false;
            }
            if (latestPublic == null) {
                return true;
            }
            for (Line line : lines) {
                for (Release release : line.releases()) {   // the newest first
                    if (release == latestInternal) {
                        return true;
                    }
                    if (release == latestPublic) {
                        return false;
                    }
                }
            }
            return false;
        }
    }

    private final ThymeleafToolCtx ttCtx;
    private Page page;

    private CatalogHelper(ThymeleafToolCtx ttCtx) {
        this.ttCtx = Objects.requireNonNull(ttCtx);
    }

    /**
     * @param ttCtx th-tool context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new CatalogHelper(ttCtx));
    }

    /**
     * @return the model of the page, built once
     */
    public synchronized Page getPage() {
        if (page == null) {
            Object since = ttCtx.getVariable(VAR_NAME__SINCE);
            page = build(GitHelper.fromCtx(ttCtx).getGitLog().values(), pagesDirs(), publicReleases(), existingReleases(),
                since == null ? SINCE_LINE : String.valueOf(since).isBlank() ? null : String.valueOf(since));
        }
        return page;
    }

    // ------------------------------------------------------------------------------------------------

    /**
     * The first release line the catalog shows: 21.46, the first one whose pages (JavaDoc, test reports, coverage)
     * carry the krm-demo.org header (owner, 8 Dec 2026). Older releases stay in git as tags and GitHub releases, and
     * their documentation stays on GitHub Pages (nothing is deleted), unlinked; the page counts them with a link to
     * all tags; the template variable {@code catalogSince} changes it.
     */
    static final String SINCE_LINE = "21.46";
    static final String VAR_NAME__SINCE = "catalogSince";

    static final String REPO_URL = "https://github.com/krm-demo/core-utils";
    static final String PAGES_URL = "https://krm-demo.github.io/core-utils/";
    static final String CENTRAL_URL = "https://central.sonatype.com/artifact/io.github.krm-demo/core-utils";
    static final String JAVADOC_IO_URL = "https://javadoc.io/doc/io.github.krm-demo/core-utils/";
    /** the first release with its own gallery and demo tests on GitHub Pages (#270) */
    static final String FIRST_WITH_GALLERY = "21.64.1";

    /**
     * @param gitLogNewestFirst commits as {@link GitHelper#getGitLog()} returns them (the newest first)
     * @param pagesDirs         top-level directories on GitHub Pages ({@code null} - unknown, link to everything)
     * @param publicTags        tags whose GitHub releases are public
     * @param releaseTags       tags that have GitHub releases ({@code null} - unknown)
     * @return the model of the page
     */
    static Page build(Collection<CommitInfo> gitLogNewestFirst, Set<String> pagesDirs,
                      Set<String> publicTags, Set<String> releaseTags) {
        return build(gitLogNewestFirst, pagesDirs, publicTags, releaseTags, null);
    }

    /**
     * @param gitLogNewestFirst commits as {@link GitHelper#getGitLog()} returns them (the newest first)
     * @param pagesDirs         top-level directories on GitHub Pages ({@code null} - unknown, link to everything)
     * @param publicTags        tags whose GitHub releases are public
     * @param releaseTags       tags that have GitHub releases ({@code null} - unknown)
     * @param sinceLine         the first release line to show, like {@code 21.30} ({@code null} - all)
     * @return the model of the page
     */
    static Page build(Collection<CommitInfo> gitLogNewestFirst, Set<String> pagesDirs,
                      Set<String> publicTags, Set<String> releaseTags, String sinceLine) {
        List<CommitInfo> oldestFirst = new ArrayList<>(gitLogNewestFirst).reversed();
        List<CommitInfo> pending = new ArrayList<>();
        List<Release> releasesOldestFirst = new ArrayList<>();
        for (CommitInfo commit : oldestFirst) {
            pending.add(commit);
            VersionTag tag = commit.versionTag;
            if (tag != null) {
                String version = tag.toString();
                boolean isPublic = tag.isPublicRelease() || publicTags.contains(version);
                ZonedDateTime at = utc(commit.commitTime);
                String docs = docsUrl(version, pagesDirs);
                boolean folder = docs != null && docs.endsWith("/core-utils/");
                boolean gallery = folder && compareLines(version, FIRST_WITH_GALLERY) >= 0;
                releasesOldestFirst.add(new Release(
                    version, isPublic, DATE.format(at), TIME.format(at),
                    REPO_URL + "/tree/" + version,
                    releaseTags == null || releaseTags.contains(version) ? REPO_URL + "/releases/tag/" + version : null,
                    docs,
                    folder ? docs + "test-report/" : null,
                    isPublic ? CENTRAL_URL + "/" + version : null,
                    gallery ? version + "/gallery/index.html" : null,
                    gallery ? version + "/th-tool/demo/index.html" : null,
                    isPublic && docs == null ? JAVADOC_IO_URL + version : null,
                    commits(pending)));
                pending = new ArrayList<>();
            }
        }
        int older = 0;
        if (sinceLine != null) {
            int before = releasesOldestFirst.size();
            releasesOldestFirst.removeIf(r -> compareLines(Objects.requireNonNull(VersionTag.parse(r.version())).line(), sinceLine) < 0);
            older = before - releasesOldestFirst.size();
        }
        Map<String, List<Release>> byLine = new LinkedHashMap<>();
        for (Release release : releasesOldestFirst.reversed()) {
            String line = Objects.requireNonNull(VersionTag.parse(release.version())).line();
            byLine.computeIfAbsent(line, k -> new ArrayList<>()).add(release);
        }
        List<Line> lines = new ArrayList<>();
        boolean first = true;
        for (Map.Entry<String, List<Release>> entry : byLine.entrySet()) {
            List<Release> releases = entry.getValue();
            Release latestPublic = releases.stream().filter(Release::isPublic).findFirst().orElse(null);
            lines.add(new Line(entry.getKey(), first, List.copyOf(releases), latestPublic,
                releases.getLast().date(), releases.getFirst().date()));
            first = false;
        }
        List<Release> newestFirst = releasesOldestFirst.reversed();
        Release latestInternal = newestFirst.stream().filter(r -> !r.isPublic()).findFirst().orElse(null);
        Release latestPublic = newestFirst.stream().filter(Release::isPublic).findFirst().orElse(null);
        return new Page("core-utils", REPO_URL, CENTRAL_URL, PAGES_URL, nextVersion(snapshotVersion(), newestFirst),
            commits(pending), List.copyOf(lines), latestInternal, latestPublic,
            DATE.format(ZonedDateTime.now(ZoneOffset.UTC)) + " " + TIME.format(ZonedDateTime.now(ZoneOffset.UTC)) + " UTC",
            sinceLine, older);
    }

    /** {@code 21.9} before {@code 21.30}: compared as numbers, part by part */
    static int compareLines(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int x = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int y = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    /** the commits of one group, the newest first, with the date shown only when it changes */
    private static List<Commit> commits(List<CommitInfo> oldestFirst) {
        List<Commit> result = new ArrayList<>();
        String previousDate = null;
        for (CommitInfo c : oldestFirst.reversed()) {
            ZonedDateTime at = utc(c.commitTime);
            String date = DATE.format(at);
            result.add(new Commit(c.commitID, c.getShortCommitHash(), REPO_URL + "/commit/" + c.commitID,
                date, TIME.format(at), c.messageShort, c.isTechnical(), date.equals(previousDate),
                c.hasVersionTag()));
            previousDate = date;
        }
        return List.copyOf(result);
    }

    /**
     * @param snapshotVersion the version of main, like {@code 21.30-SNAPSHOT} (only its line matters)
     * @param newestFirst     all releases, the newest first
     * @return the version the next internal release will get, like {@code 21.30.3}
     */
    static String nextVersion(String snapshotVersion, List<Release> newestFirst) {
        String line = snapshotVersion == null ? null : snapshotVersion.replaceFirst("^(\\d+\\.\\d+).*$", "$1");
        if (line == null || !line.matches("\\d+\\.\\d+")) {
            line = newestFirst.isEmpty() ? "0.0" : Objects.requireNonNull(VersionTag.parse(newestFirst.getFirst().version())).line();
        }
        String prefix = line + ".";
        int last = newestFirst.stream()
            .map(Release::version)
            .filter(v -> v.startsWith(prefix))   // a release is a valid version: digits follow the line
            .mapToInt(v -> Integer.parseInt(v.substring(prefix.length())))
            .max().orElse(0);
        return prefix + (last + 1);
    }

    private static String docsUrl(String version, Set<String> pagesDirs) {
        if (pagesDirs == null || pagesDirs.contains(version)) {
            return version + "/core-utils/";
        }
        if (pagesDirs.contains("core-utils-" + version)) {
            return "core-utils-" + version + "/";
        }
        return null;
    }

    private static ZonedDateTime utc(int epochSeconds) {
        return Instant.ofEpochSecond(epochSeconds).atZone(ZoneOffset.UTC);
    }

    private static String snapshotVersion() {
        return org.krmdemo.core.buildinfo.CoreUtilsBuildInfo.getInstance().getProjectVersion();
    }

    private Set<String> pagesDirs() {
        Object dirs = ttCtx.getVariable("pagesDirs");
        if (dirs instanceof Collection<?> collection) {
            Set<String> set = new LinkedHashSet<>();
            collection.forEach(item -> set.add(String.valueOf(item)));
            return set;
        }
        return null;
    }

    private List<Map<?, ?>> ghReleases() {
        Object releases = ttCtx.getVariable("ghReleases");
        List<Map<?, ?>> list = new ArrayList<>();
        if (releases instanceof Collection<?> collection) {
            collection.forEach(item -> {
                if (item instanceof Map<?, ?> map) {
                    list.add(map);
                }
            });
        }
        return list;
    }

    private Set<String> publicReleases() {
        Set<String> set = new LinkedHashSet<>();
        ghReleases().stream()
            .filter(map -> Boolean.FALSE.equals(map.get("isPrerelease")))
            .forEach(map -> set.add(String.valueOf(map.get("tagName"))));
        return set;
    }

    private Set<String> existingReleases() {
        List<Map<?, ?>> releases = ghReleases();
        if (releases.isEmpty()) {
            return null;
        }
        Set<String> set = new LinkedHashSet<>();
        releases.forEach(map -> set.add(String.valueOf(map.get("tagName"))));
        return set;
    }
}
