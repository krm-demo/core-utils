package org.krmdemo.badges.report;

import org.krmdemo.badges.report.TestRun.Attachment;
import org.krmdemo.badges.report.TestRun.Counts;
import org.krmdemo.badges.report.TestRun.Item;
import org.krmdemo.badges.report.TestRun.Status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The test report of a module as one HTML page, without JavaScript: the runs of JUnit ({@link TestRun}), each class
 * a section that opens, failures open from the start with their stack traces, and the files the tests published
 * (pictures shown, text inline, other files linked). Three buttons show all tests, only the failed ones or only the
 * skipped ones (CSS: radio buttons and {@code :has()}); the search of the browser finds text in closed sections too.
 * <p>
 * The styles are a file next to the page, {@value #CSS_FILE}, which {@link #write} writes too: the page has no
 * {@code <style>}, no {@code style="…"} and no script, so it keeps its look behind the Content-Security-Policy of
 * Jenkins ({@code style-src 'self'}). Without the file the page is still readable. One look, light, whatever the
 * system's dark setting.
 * <p>
 * Demo tests ({@link TestRun#DEMO_TAG}) stand out: a mark with an icon and the word "demo", a colored bar, the first
 * picture of a closed one in its line, a line with their number under the totals and a button that shows only them.
 * A demo test that published nothing says so; in a report with demo tests, a test without the tag that published files
 * gets a paperclip with their number. The demo pages that tests name ({@link TestRun#DEMO_PAGE}) are listed at the top and linked from the tests,
 * when {@link Options#demoBase()} says where they are.
 * <p>
 * Two kinds are found from the output itself, whatever the tags: a test that published pictures gets a teal edge and a
 * picture mark with their number, a test that names a demo page an orange edge and a page mark that keeps the link.
 * A class shows the same marks with the number of such tests, a button for each kind shows only those tests, and a
 * short legend says what the marks mean. The color is never the only sign: every mark has an icon and a word or a
 * number. A report without pictures, demo pages or the tag looks as it did before.
 */
public final class TestReportPage {

    /** the stylesheet of the page, next to it */
    public static final String CSS_FILE = "cu-tests.css";

    /** the largest text attachment shown inline; a larger one is linked */
    static final long INLINE_TEXT_LIMIT = 256 * 1024;

    /**
     * How the page is written.
     *
     * @param expand   open every class and every test with files (a demo report), not only the failed ones
     * @param demoBase where the demo pages are, seen from the report: an {@code http(s)} or a relative address that the
     *                 relative addresses of {@link TestRun#DEMO_PAGE} are resolved against; empty: they stay text
     * @param runPages by the names of runs: a run with a page of its own, listed with its numbers (and counted in the
     *                 totals) and linked to that page (an {@code http(s)} or a relative address) instead of shown here
     * @param tagButtons which JUnit tags get a button, in this order, each {@code tag} or {@code tag=words on the
     *                 button}; empty: a button for each tag the tests have (the most used first, at most
     *                 {@value #MAX_TAG_BUTTONS}). {@code demo} and {@code regular} only change the words of those buttons.
     */
    public record Options(boolean expand, String demoBase, Map<String, String> runPages, List<String> tagButtons) {

        /**
         * @param expand   see {@link #expand()}
         * @param demoBase see {@link #demoBase()}
         * @param runPages see {@link #runPages()}
         */
        public Options(boolean expand, String demoBase, Map<String, String> runPages) {
            this(expand, demoBase, runPages, List.of());
        }

        /** checks the addresses */
        public Options {
            demoBase = demoBase == null ? "" : demoBase.strip();
            if (!demoBase.isEmpty() && !linkable(demoBase)) {
                throw new IllegalArgumentException("the demo base is not an http(s) or a relative address: " + demoBase);
            }
            runPages = Map.copyOf(runPages == null ? Map.of() : runPages);
            tagButtons = tagButtons == null ? List.of() : tagButtons.stream().map(String::strip).filter(t -> !t.isEmpty()).toList();
            for (String button : tagButtons) {
                if (button.startsWith("=") || button.endsWith("=")) {
                    throw new IllegalArgumentException("a tag button is TAG or TAG=WORDS: " + button);
                }
            }
            for (Map.Entry<String, String> page : runPages.entrySet()) {
                if (!linkable(page.getValue())) {
                    throw new IllegalArgumentException("the page of the run " + page.getKey()
                        + " is not an http(s) or a relative address: " + page.getValue());
                }
            }
        }

        /**
         * @param expand see {@link #expand()}
         * @return no demo base, no runs with pages of their own
         */
        public static Options of(boolean expand) {
            return new Options(expand, "", Map.of());
        }
    }

    /** at most this many buttons for tags other than demo: the slots t1 ... t8 of the stylesheet */
    public static final int MAX_TAG_BUTTONS = 8;

    /** the button of a tag: the tag, the words on it, its number of tests on the page */
    private record TagButton(String tag, String words, long tests) {
    }

    private final StringBuilder sb = new StringBuilder();
    /** the buttons of tags other than demo, in their order: the slot of a tag is its index + 1 */
    private List<TagButton> tagButtons = List.of();
    private final java.util.Set<String> ids = new java.util.HashSet<>();
    private final Path outDir;
    private final boolean expand;
    private final Options options;
    /** the report has demo tests: only then a test without the tag that published files gets a paperclip */
    private boolean demoReport;

    private TestReportPage(Path outDir, Options options) {
        this.outDir = outDir.toAbsolutePath();
        this.expand = options.expand();
        this.options = options;
    }

    /**
     * @param title  the title of the page
     * @param runs   the runs of JUnit, like {@code test} and {@code integrationTest}
     * @param outDir where the page goes: links to attached files are relative to it
     * @param expand open every class and every test with files (a demo report), not only the failed ones
     * @return the page
     */
    public static String html(String title, List<TestRun> runs, Path outDir, boolean expand) {
        return html(title, runs, outDir, Options.of(expand));
    }

    /**
     * @param title   the title of the page
     * @param runs    the runs of JUnit, like {@code test} and {@code integrationTest}
     * @param outDir  where the page goes: links to attached files are relative to it
     * @param options how the page is written
     * @return the page
     */
    public static String html(String title, List<TestRun> runs, Path outDir, Options options) {
        return new TestReportPage(outDir, options).page(title, runs);
    }

    /** @return the stylesheet that the page links, {@value #CSS_FILE} */
    public static String css() {
        return CSS;
    }

    /**
     * @param title  the title of the page
     * @param runs   the runs of JUnit
     * @param file   the page to write, and {@value #CSS_FILE} next to it; its directory is created
     * @param expand see {@link #html(String, List, Path, boolean)}
     */
    public static void write(String title, List<TestRun> runs, Path file, boolean expand) {
        write(title, runs, file, Options.of(expand));
    }

    /**
     * @param title   the title of the page
     * @param runs    the runs of JUnit
     * @param file    the page to write, and {@value #CSS_FILE} next to it; its directory is created
     * @param options how the page is written
     */
    public static void write(String title, List<TestRun> runs, Path file, Options options) {
        Path dir = file.toAbsolutePath().getParent();
        try {
            Files.createDirectories(dir);
            Files.writeString(file, html(title, runs, dir, options), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve(CSS_FILE), CSS, StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write " + file, ioEx);
        }
    }

    private String page(String title, List<TestRun> runs) {
        Counts all = runs.stream().map(TestRun::counts).reduce(Counts.ZERO, Counts::plus);
        Duration time = runs.stream().map(TestRun::duration).reduce(Duration.ZERO, Duration::plus);
        long demo = runs.stream().mapToLong(TestRun::demoTests).sum();
        Map<String, Item> pages = new java.util.LinkedHashMap<>();
        runs.forEach(run -> run.demoPages().forEach(p -> pages.putIfAbsent(p.getKey(), p.getValue())));
        demoReport = demo > 0;
        // the button shows the demo tests of this page: those of a run with a page of its own are only counted
        List<TestRun> shown = runs.stream().filter(run -> !options.runPages().containsKey(run.name())).toList();
        long shownDemo = shown.stream().mapToLong(TestRun::demoTests).sum();
        long shownPics = shown.stream().flatMap(run -> run.roots().stream()).mapToLong(Item::pictureTests).sum();
        long shownPages = shown.stream().mapToLong(run -> run.demoPages().size()).sum();
        Map<String, Long> tagCounts = new java.util.HashMap<>();
        shown.forEach(run -> run.roots().forEach(root -> countTags(root, List.of(), tagCounts)));
        long shownTests = shown.stream().mapToLong(run -> run.counts().total()).sum();
        long shownRegular = shownTests - shownDemo;
        tagButtons = tagButtons(tagCounts);
        String demoWords = words(TestRun.DEMO_TAG, "demo");
        String regularWords = words("regular", "regular");
        StringBuilder radios = new StringBuilder();
        for (int k = 1; k <= tagButtons.size(); k++) {
            radios.append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-t").append(k).append("\">");
        }
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            .append("<title>").append(esc(title)).append("</title>\n<link rel=\"stylesheet\" href=\"").append(CSS_FILE).append("\">\n</head>\n<body>\n")
            // index.html#demo opens with the demo tests shown, until another button is chosen (no script: :target)
            .append(shownDemo > 0 ? "<span id=\"demo\" class=\"cu-target\"></span>" : "")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-all\" checked>")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-failed\">")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-skipped\">")
            .append(shownDemo > 0 ? "<input type=\"radio\" name=\"cu-show\" id=\"cu-show-demo\">" : "")
            .append(shownDemo > 0 && shownRegular > 0 ? "<input type=\"radio\" name=\"cu-show\" id=\"cu-show-regular\">" : "")
            .append(radios)
            .append(shownPics > 0 ? "<input type=\"radio\" name=\"cu-show\" id=\"cu-show-pics\">" : "")
            .append(shownPages > 0 ? "<input type=\"radio\" name=\"cu-show\" id=\"cu-show-pages\">" : "").append('\n')
            .append("<main class=\"cu-report\">\n<h1>").append(esc(title)).append("</h1>\n");
        sb.append("<p class=\"cu-total ").append(all.failed() > 0 ? "bad" : "ok").append("\">")
            .append(all.failed() > 0 ? "✘ " : "✔ ").append(tests(all.total())).append(": ")
            .append(all.passed()).append(" passed, ").append(all.failed()).append(" failed, ")
            .append(all.skipped()).append(" skipped, in ").append(duration(time)).append("</p>\n");
        bar(all);
        if (demo > 0 || !pages.isEmpty()) {
            sb.append("<p class=\"cu-kinds\">").append(plural(demo, "demo test", "demo tests")).append(" · ")
                .append(all.total() - demo).append(" regular · ").append(plural(pages.size(), "demo page", "demo pages"))
                .append("</p>\n");
        }
        if (!pages.isEmpty()) {
            sb.append("<ul class=\"cu-pages\">\n");
            for (Map.Entry<String, Item> page : pages.entrySet()) {
                String href = demoHref(page.getKey());
                Item test = page.getValue();
                sb.append("<li>").append(href == null ? "<code>" + esc(page.getKey()) + "</code>"
                        : "<a href=\"" + esc(href) + "\">" + esc(page.getKey()) + "</a>")
                    .append(" <span class=\"cu-meta\">").append(esc(String.join(" › ", java.util.stream.Stream.of(
                        simpleName(test.className()), test.test() ? test.name() : "").filter(t -> !t.isEmpty()).toList())))
                    .append("</span></li>\n");
            }
            sb.append("</ul>\n");
        }
        sb.append("<nav class=\"cu-show\"><label for=\"cu-show-all\">all ").append(all.total()).append("</label>")
            .append("<label for=\"cu-show-failed\">failed ").append(all.failed()).append("</label>")
            .append("<label for=\"cu-show-skipped\">skipped ").append(all.skipped()).append("</label>");
        if (shownDemo > 0) {
            sb.append("<label for=\"cu-show-demo\">").append(esc(demoWords)).append(' ').append(shownDemo).append("</label>");
        }
        if (shownDemo > 0 && shownRegular > 0) {
            sb.append("<label for=\"cu-show-regular\">").append(esc(regularWords)).append(' ').append(shownRegular).append("</label>");
        }
        for (int k = 1; k <= tagButtons.size(); k++) {
            TagButton b = tagButtons.get(k - 1);
            sb.append("<label for=\"cu-show-t").append(k).append("\" class=\"cu-b-tag\" title=\"the tests tagged ")
                .append(esc(b.tag())).append("\">").append(esc(b.words())).append(' ').append(b.tests()).append("</label>");
        }
        if (shownPics > 0) {
            sb.append("<label for=\"cu-show-pics\">").append(PIC_ICON).append(" pictures ").append(shownPics).append("</label>");
        }
        if (shownPages > 0) {
            sb.append("<label for=\"cu-show-pages\">").append(PAGE_ICON).append(" demo page ").append(shownPages).append("</label>");
        }
        sb.append("</nav>\n");
        if (shownDemo > 0 || shownPics > 0 || shownPages > 0 || !tagCounts.isEmpty()) {
            long clips = demoReport ? shown.stream().flatMap(run -> run.roots().stream()).mapToLong(r -> clipTests(r, false)).sum() : 0;
            legend(shownDemo > 0, shownPics > 0, shownPages > 0, clips > 0, !tagCounts.isEmpty());
        }
        if (runs.size() > 1) {
            sb.append("<table class=\"cu-runs\"><thead><tr><th>run</th><th>tests</th><th>passed</th><th>failed</th>")
                .append("<th>skipped</th><th>time</th></tr></thead><tbody>\n");
            for (TestRun run : runs) {
                Counts c = run.counts();
                String own = options.runPages().get(run.name());
                sb.append("<tr><td><a href=\"").append(own == null ? "#" + esc(anchor(run.name())) : esc(own)).append("\">")
                    .append(esc(run.name())).append("</a>").append(own == null ? "" : " <span class=\"cu-meta\">its own page</span>")
                    .append("</td><td>").append(c.total()).append("</td><td>").append(c.passed())
                    .append("</td><td").append(c.failed() > 0 ? " class=\"bad\"" : "").append(">").append(c.failed())
                    .append("</td><td>").append(c.skipped()).append("</td><td>").append(duration(run.duration()))
                    .append("</td></tr>\n");
            }
            sb.append("</tbody></table>\n");
        }
        for (TestRun run : runs) {
            Counts c = run.counts();
            sb.append("<section id=\"").append(esc(anchor(run.name()))).append("\">\n<h2>").append(esc(run.name()))
                .append(" <small>").append(summary(c)).append(", ").append(duration(run.duration())).append("</small></h2>\n");
            String own = options.runPages().get(run.name());
            if (own != null) {
                sb.append("<p class=\"cu-own\">The tests of this run have <a href=\"").append(esc(own))
                    .append("\">a page of their own</a>.</p>\n</section>\n");
                continue;
            }
            for (Item engine : run.roots()) {
                if (run.roots().size() > 1) {
                    sb.append("<h3>").append(esc(engine.name())).append("</h3>\n");
                }
                if (engine.status().bad() && !engine.reason().isEmpty()) {
                    sb.append("<pre class=\"cu-trace\">").append(esc(engine.reason())).append("</pre>\n");
                }
                for (Item child : engine.children()) {
                    item(run, child, 0, engine.tags(), engine.demoTagged());
                }
                if (engine.children().isEmpty()) {
                    sb.append("<p class=\"cu-none\">no tests</p>\n");
                }
            }
            sb.append("</section>\n");
        }
        if (!runs.isEmpty() && !runs.getFirst().system().isEmpty()) {
            sb.append("<footer>");
            String sep = "";
            for (Map.Entry<String, String> e : runs.getFirst().system().entrySet()) {
                sb.append(sep).append(esc(e.getKey())).append(" <code>")
                    .append(esc(e.getKey().equals("commit") ? e.getValue().substring(0, Math.min(12, e.getValue().length())) : e.getValue()))
                    .append("</code>");
                sep = " · ";
            }
            sb.append("</footer>\n");
        }
        sb.append("</main>\n</body>\n</html>\n");
        return sb.toString();
    }

    private void bar(Counts c) {
        if (c.total() == 0) {
            return;
        }
        svgBar(sb, summary(c), "100%", new long[] {c.passed(), c.failed(), c.skipped()},
            new String[] {"ok", "bad", "skip"}, new String[] {"#1a7f37", "#cf222e", "#8c959f"});
        sb.append('\n');
    }

    /**
     * A bar of shares as an SVG, no {@code style="…"}: the viewBox is as wide as the total, every part a rectangle as
     * wide as its count, colored by its attribute {@code fill} (a page without its stylesheet keeps the colors).
     *
     * @param sb     where the SVG goes
     * @param label  what the bar says (the tooltip, and the name for a screen reader)
     * @param width  the attribute {@code width}: {@code 100%} or pixels
     * @param counts the parts
     * @param names  the classes of the parts
     * @param colors their colors
     */
    static void svgBar(StringBuilder sb, String label, String width, long[] counts, String[] names, String[] colors) {
        long total = java.util.Arrays.stream(counts).sum();
        sb.append("<svg class=\"cu-bar\" width=\"").append(width).append("\" height=\"8\" viewBox=\"0 0 ")
            .append(Math.max(total, 1)).append(" 1\" preserveAspectRatio=\"none\" role=\"img\" aria-label=\"")
            .append(esc(label)).append("\"><title>").append(esc(label)).append("</title>");
        long x = 0;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0) {
                sb.append("<rect class=\"").append(names[i]).append("\" x=\"").append(x).append("\" width=\"")
                    .append(counts[i]).append("\" height=\"1\" fill=\"").append(colors[i]).append("\"/>");
                x += counts[i];
            }
        }
        sb.append("</svg>");
    }

    private void item(TestRun run, Item item, int depth, List<String> parentTags, boolean inheritedDemo) {
        Counts c = item.counts();
        boolean demo = inheritedDemo || item.demoTagged();
        long demoTests = item.demoTests(inheritedDemo);
        String classes = (item.test() ? "cu-t " : "cu-c ") + state(item.test() || skipped(item) ? item.status() : null, item)
            + (c.skipped() > 0 || skipped(item) ? " has-skip" : "")
            + (item.test() ? demo ? " demo" : "" : demoTests > 0 ? " has-demo" : "")
            + (item.test() ? item.images() > 0 ? " pic" : "" : item.pictureTests() > 0 ? " has-pic" : "")
            + (item.test() ? item.demoPage().isEmpty() ? "" : " page" : item.demoPages().isEmpty() ? "" : " has-page")
            + tagClasses(item, parentTags, demo);
        boolean folds = !item.test() || !item.attachments().isEmpty() || !item.entries().isEmpty() || !item.reason().isEmpty();
        if (!folds) {
            sb.append("<div class=\"").append(classes).append("\">");
            head(run, item, c, parentTags, demo, demoTests, false);
            sb.append("</div>\n");
            return;
        }
        boolean open = item.bad() || expand || (item.test() && !item.reason().isEmpty()
            && item.status() != Status.SKIPPED && item.status() != Status.ABORTED);
        sb.append("<details class=\"").append(classes).append("\"").append(open ? " open" : "").append("><summary>");
        head(run, item, c, parentTags, demo, demoTests, !open);
        sb.append("</summary>\n<div class=\"cu-body\"");
        if (!item.test() && item.methodName().isEmpty() && !item.className().isEmpty() && ids.add(item.className())) {
            // the links of {@cu.tested}: a link to something inside a closed <details> opens it
            sb.append(" id=\"").append(esc(classAnchor(item.className()))).append('"');
        }
        sb.append(">\n");
        if (!item.reason().isEmpty()) {
            sb.append("<pre class=\"cu-trace").append(item.status().bad() ? " bad" : "").append("\">")
                .append(esc(item.reason())).append("</pre>\n");
        }
        for (Map.Entry<String, String> e : item.entries().entrySet()) {
            String page = e.getKey().equals(TestRun.DEMO_PAGE) ? demoHref(e.getValue().strip()) : null;
            sb.append("<div class=\"cu-entry\"><b>").append(esc(e.getKey())).append("</b> ");
            if (page != null) {
                sb.append("<a href=\"").append(esc(page)).append("\">").append(esc(e.getValue().strip())).append("</a></div>\n");
            } else {
                sb.append("<pre>").append(esc(e.getValue())).append("</pre></div>\n");
            }
        }
        if (!item.attachments().isEmpty()) {
            sb.append("<div class=\"cu-files\">\n");
            for (Attachment a : item.attachments()) {
                attachment(run, a);
            }
            sb.append("</div>\n");
        }
        for (Item child : item.children()) {
            item(run, child, depth + 1, union(parentTags, item.tags()), demo);
        }
        sb.append("</div></details>\n");
    }

    private void head(TestRun run, Item item, Counts c, List<String> parentTags, boolean demo, long demoTests, boolean closed) {
        Status shown = item.test() ? item.status() : item.bad() ? Status.FAILED
            : skipped(item) || c.total() > 0 && c.passed() == 0 ? Status.SKIPPED : Status.SUCCESSFUL;
        sb.append("<span class=\"cu-st\">").append(icon(shown)).append("</span> <span class=\"cu-name\"")
            .append(item.className().isEmpty() || !item.methodName().isEmpty() ? "" : " title=\"" + esc(item.className()) + "\"")
            .append(">").append(esc(item.name())).append("</span>");
        for (String tag : item.tags().stream().filter(t -> !parentTags.contains(t) && !t.equals(TestRun.DEMO_TAG)).toList()) {
            sb.append(" <span class=\"cu-tag\">").append(esc(tag)).append("</span>");
        }
        if (item.test() && demo) {
            sb.append(" <span class=\"cu-demo\">").append(DEMO_ICON).append(" demo</span>");
            if (!item.published() && !skipped(item)) {
                sb.append(" <span class=\"cu-warn\">published nothing</span>");
            }
        } else if (item.test() && demoReport && item.attachments().size() > item.images()) {
            long n = item.attachments().size() - item.images();
            sb.append(" <span class=\"cu-clip\" title=\"").append(plural(n, "file", "files"))
                .append(" published, without the tag demo\">").append(CLIP_ICON).append(' ').append(n).append("</span>");
        } else if (!item.test() && demoTests > 0) {
            sb.append(" <span class=\"cu-demo\">").append(DEMO_ICON).append(' ').append(demoTests).append(" demo</span>");
        }
        long pics = item.test() ? item.images() : item.pictureTests();
        if (pics > 0) {
            sb.append(" <span class=\"cu-pics\" title=\"").append(item.test() ? plural(pics, "picture", "pictures")
                    : plural(pics, "test", "tests") + " with pictures").append("\">").append(PIC_ICON).append(' ')
                .append(pics).append("</span>");
        }
        String page = item.demoPage();
        String pageHref = page.isEmpty() ? null : demoHref(page);
        if (pageHref != null) {
            sb.append(" <a class=\"cu-page\" href=\"").append(esc(pageHref)).append("\">").append(PAGE_ICON).append(" demo page</a>");
        } else if (!page.isEmpty()) {
            // not linked (no demo base, or not an address): the mark stays, the page is in the body
            sb.append(" <span class=\"cu-page\" title=\"").append(esc(page)).append("\">").append(PAGE_ICON).append(" demo page</span>");
        }
        long innerPages = item.test() ? 0 : item.demoPages().size() - (page.isEmpty() ? 0 : 1);
        if (innerPages > 0) {
            sb.append(" <span class=\"cu-page\" title=\"").append(plural(innerPages, "demo page", "demo pages"))
                .append(" named inside\">").append(PAGE_ICON).append(' ').append(innerPages).append("</span>");
        }
        if (item.test() && demo && closed) {
            item.firstImage().ifPresent(a -> sb.append(" <img class=\"cu-thumb\" src=\"")
                .append(href(run.dir().resolve(a.path()))).append("\" alt=\"\" height=\"28\" loading=\"lazy\">"));
        }
        sb.append(" <span class=\"cu-meta\">");
        if (!item.test()) {
            sb.append(summary(c)).append(", ");
        }
        sb.append(duration(item.duration())).append("</span>");
    }

    private void attachment(TestRun run, Attachment a) {
        Path file = run.dir().resolve(a.path());
        String href = href(file);
        String caption = caption(a.fileName());
        if (a.image()) {
            sb.append("<figure><a href=\"").append(href).append("\"><img src=\"").append(href)
                .append("\" alt=\"").append(esc(caption)).append("\" loading=\"lazy\"></a><figcaption>")
                .append(esc(caption)).append("</figcaption></figure>\n");
        } else if (a.text() && !a.mediaType().contains("html") && size(file) <= INLINE_TEXT_LIMIT) {
            sb.append("<details class=\"cu-text\" open><summary>").append(esc(caption)).append("</summary><pre>")
                .append(esc(read(file))).append("</pre></details>\n");
        } else {
            sb.append("<p class=\"cu-link\"><a href=\"").append(href).append("\">").append(esc(caption))
                .append("</a> <span class=\"cu-meta\">").append(esc(a.mediaType())).append("</span></p>\n");
        }
    }

    /** what the marks mean, one line under the buttons, each mark as it looks in the rows */
    private void legend(boolean demo, boolean pics, boolean pages, boolean clips, boolean tags) {
        sb.append("<p class=\"cu-legend\">");
        String sep = "";
        if (demo) {
            sb.append("<span><span class=\"cu-demo\">").append(DEMO_ICON).append(" demo</span> tagged demo</span>");
            sep = " ";
        }
        if (pics) {
            sb.append(sep).append("<span><span class=\"cu-pics\">").append(PIC_ICON)
                .append(" n</span> n pictures; on a class, n tests with them</span>");
            sep = " ";
        }
        if (pages) {
            sb.append(sep).append("<span><span class=\"cu-page\">").append(PAGE_ICON).append(" demo page</span> links its demo page</span>");
            sep = " ";
        }
        if (clips) {
            sb.append(sep).append("<span><span class=\"cu-clip\">").append(CLIP_ICON)
                .append(" n</span> n other files, not tagged demo</span>");
            sep = " ";
        }
        if (tags) {
            sb.append(sep).append("<span><span class=\"cu-tag\">tag</span> a JUnit tag</span>");
        }
        sb.append("</p>\n");
    }

    /**
     * @param item      a test or a container
     * @param inherited the tags of the containers above it
     * @param counts    the number of tests by tag (other than demo), counted into
     */
    private static void countTags(Item item, List<String> inherited, Map<String, Long> counts) {
        List<String> tags = union(inherited, item.tags());
        if (item.test()) {
            tags.stream().filter(t -> !t.equals(TestRun.DEMO_TAG)).forEach(t -> counts.merge(t, 1L, Long::sum));
        }
        for (Item child : item.children()) {
            countTags(child, tags, counts);
        }
    }

    /** @return the buttons of the tags: as {@link Options#tagButtons()} says, or the most used tags */
    private List<TagButton> tagButtons(Map<String, Long> counts) {
        List<TagButton> buttons = new ArrayList<>();
        if (options.tagButtons().isEmpty()) {
            counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(MAX_TAG_BUTTONS)
                .forEach(e -> buttons.add(new TagButton(e.getKey(), e.getKey(), e.getValue())));
            return List.copyOf(buttons);
        }
        for (String spec : options.tagButtons()) {
            int eq = spec.indexOf('=');
            String tag = (eq < 0 ? spec : spec.substring(0, eq)).strip();
            long n = counts.getOrDefault(tag, 0L);
            boolean taken = buttons.stream().anyMatch(b -> b.tag().equals(tag));
            if (n > 0 && !taken && buttons.size() < MAX_TAG_BUTTONS && !tag.equals(TestRun.DEMO_TAG) && !tag.equals("regular")) {
                buttons.add(new TagButton(tag, (eq < 0 ? tag : spec.substring(eq + 1)).strip(), n));
            }
        }
        return List.copyOf(buttons);
    }

    /** @return the words on the button of demo or regular: {@code demo=...} in {@link Options#tagButtons()}, else the default */
    private String words(String tag, String fallback) {
        return options.tagButtons().stream().filter(spec -> spec.startsWith(tag + "="))
            .map(spec -> spec.substring(tag.length() + 1).strip()).findFirst().orElse(fallback);
    }

    /** @return the classes of the tag buttons: on a test those of its tags, on a container those of the tests in it */
    private String tagClasses(Item item, List<String> parentTags, boolean demo) {
        StringBuilder classes = new StringBuilder();
        if (item.test()) {
            classes.append(demo || !demoReport ? "" : " regular");
            List<String> tags = union(parentTags, item.tags());
            for (int k = 1; k <= tagButtons.size(); k++) {
                if (tags.contains(tagButtons.get(k - 1).tag())) {
                    classes.append(" t").append(k);
                }
            }
            return classes.toString();
        }
        if (demoReport && item.counts().total() > item.demoTests(demo)) {
            classes.append(" has-regular");
        }
        Map<String, Long> counts = new java.util.HashMap<>();
        if (!tagButtons.isEmpty()) {
            countTags(item, parentTags, counts);
        }
        for (int k = 1; k <= tagButtons.size(); k++) {
            if (counts.containsKey(tagButtons.get(k - 1).tag())) {
                classes.append(" has-t").append(k);
            }
        }
        return classes.toString();
    }

    private static List<String> union(List<String> a, List<String> b) {
        List<String> all = new ArrayList<>(a);
        b.stream().filter(t -> !all.contains(t)).forEach(all::add);
        return all;
    }

    /** @return the tests in it that get a paperclip: files other than pictures, without the tag demo */
    private static long clipTests(Item item, boolean inheritedDemo) {
        boolean demo = inheritedDemo || item.demoTagged();
        long count = item.test() && !demo && item.attachments().size() > item.images() ? 1 : 0;
        for (Item child : item.children()) {
            count += clipTests(child, demo);
        }
        return count;
    }

    /** the mark of a demo test: an eye, worth a look (no style attribute: the color is the text's) */
    static final String DEMO_ICON = "<svg class=\"cu-icon\" width=\"12\" height=\"12\" viewBox=\"0 0 16 16\" aria-hidden=\"true\">"
        + "<path d=\"M1.2 8S3.8 3.5 8 3.5 14.8 8 14.8 8 12.2 12.5 8 12.5 1.2 8 1.2 8z\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.4\"/>"
        + "<circle cx=\"8\" cy=\"8\" r=\"2.2\" fill=\"currentColor\"/></svg>";

    /** the mark of pictures in the output: a picture in a frame */
    static final String PIC_ICON = "<svg class=\"cu-icon\" width=\"12\" height=\"12\" viewBox=\"0 0 16 16\" aria-hidden=\"true\">"
        + "<rect x=\"1.5\" y=\"2.5\" width=\"13\" height=\"11\" rx=\"1.5\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.5\"/>"
        + "<path d=\"M3.5 12 7 7.5l2.5 3 1.5-1.5 2 3z\" fill=\"currentColor\"/><circle cx=\"11\" cy=\"6\" r=\"1.4\" fill=\"currentColor\"/></svg>";

    /** the mark of a demo page: a page with lines */
    static final String PAGE_ICON = "<svg class=\"cu-icon\" width=\"12\" height=\"12\" viewBox=\"0 0 16 16\" aria-hidden=\"true\">"
        + "<path d=\"M3.5 1.5h6l3 3v10h-9z\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.4\" stroke-linejoin=\"round\"/>"
        + "<path d=\"M9.5 1.5v3h3M5.5 8h5M5.5 10.5h5\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.2\"/></svg>";

    /** a paperclip: files published by a test without the tag demo */
    static final String CLIP_ICON = "<svg class=\"cu-icon\" width=\"12\" height=\"12\" viewBox=\"0 0 16 16\" aria-hidden=\"true\">"
        + "<path d=\"M10.5 4.5v6a2.5 2.5 0 0 1-5 0v-7a1.5 1.5 0 0 1 3 0v6.5a.5.5 0 0 1-1 0V5\" fill=\"none\""
        + " stroke=\"currentColor\" stroke-width=\"1.3\" stroke-linecap=\"round\"/></svg>";

    /**
     * @param href an address
     * @return it is an {@code http(s)} address, or a relative one (no scheme, no {@code //} host, no backslash, no
     *         spaces); anything else ({@code javascript:}, {@code file:}, {@code data:}) is never linked
     */
    static boolean linkable(String href) {
        if (href.isEmpty() || href.chars().anyMatch(ch -> ch <= ' ' || ch == '\\' || ch == '"' || ch == '<' || ch == '>')) {
            return false;
        }
        if (href.matches("(?i)https?://[^/?#]+.*")) {
            return true;
        }
        return !href.startsWith("//") && !href.matches("[A-Za-z][A-Za-z0-9+.-]*:.*");
    }

    /**
     * @param page the value of {@link TestRun#DEMO_PAGE}
     * @return its address seen from the report: an {@code http(s)} address as it is, a relative one under
     *         {@link Options#demoBase()}; {@code null} when it stays text (no demo base, or not a linkable address)
     */
    String demoHref(String page) {
        if (!linkable(page)) {
            return null;
        }
        if (page.matches("(?i)https?://.*")) {
            return page;
        }
        String base = options.demoBase();
        if (base.isEmpty()) {
            return null;
        }
        return base.endsWith("/") || page.startsWith("#") ? base + page : base + "/" + page;
    }

    private static String plural(long n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static String simpleName(String className) {
        return className.substring(className.lastIndexOf('.') + 1);
    }

    /** {@code 2-picture--parabola.svg} becomes {@code picture: parabola.svg}; {@code .txt} after a name with a type goes */
    static String caption(String fileName) {
        String name = fileName.replaceFirst("^\\d+-", "");
        if (name.matches(".*\\.[a-z]+\\.txt")) {
            name = name.substring(0, name.length() - 4);
        }
        int sep = name.indexOf("--");
        return sep < 0 ? name : name.substring(0, sep).replace('-', ' ') + ": " + name.substring(sep + 2);
    }

    private String href(Path file) {
        String rel = outDir.relativize(file.toAbsolutePath()).toString().replace('\\', '/');
        StringBuilder url = new StringBuilder();
        for (byte b : rel.getBytes(StandardCharsets.UTF_8)) {
            int ch = b & 0xFF;
            if (Character.isLetterOrDigit(ch) && ch < 0x80 || "-._~/".indexOf(ch) >= 0) {
                url.append((char) ch);
            } else {
                url.append('%').append(String.format(Locale.ROOT, "%02X", ch));
            }
        }
        return url.toString();
    }

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException ioEx) {
            return Long.MAX_VALUE;
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            return "(could not read " + file.getFileName() + ")";
        }
    }

    /** a container that did not run at all: disabled, or its assumption was not met */
    private static boolean skipped(Item item) {
        return item.status() == Status.SKIPPED || item.status() == Status.ABORTED;
    }

    private static String state(Status status, Item item) {
        if (status == null) {
            return item.bad() ? "bad" : "ok";
        }
        return switch (status) {
            case SUCCESSFUL -> "ok";
            case FAILED, UNKNOWN -> "bad";
            case SKIPPED, ABORTED -> "skip";
        };
    }

    private static String icon(Status status) {
        return switch (status) {
            case SUCCESSFUL -> "✔";
            case FAILED -> "✘";
            case UNKNOWN -> "?";
            case SKIPPED, ABORTED -> "–";
        };
    }

    static String summary(Counts c) {
        String text = tests(c.total());
        if (c.failed() > 0) {
            text += ", " + c.failed() + " failed";
        }
        if (c.skipped() > 0) {
            text += ", " + c.skipped() + " skipped";
        }
        return text;
    }

    private static String tests(long n) {
        return n + (n == 1 ? " test" : " tests");
    }

    /**
     * @param d a duration
     * @return {@code 12 ms}, {@code 1.3 s} or {@code 2 min 5 s}
     */
    static String duration(Duration d) {
        long ms = d.toMillis();
        if (ms < 1000) {
            return ms + " ms";
        }
        if (ms < 60_000) {
            return String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
        }
        return ms / 60_000 + " min " + (ms % 60_000) / 1000 + " s";
    }

    /**
     * @param className a test class, like {@code org.krmdemo.core.StringsTest}
     * @return the id of its section in the page: {@code index.html#c-org.krmdemo.core.StringsTest} opens on it
     */
    public static String classAnchor(String className) {
        return "c-" + className;
    }

    private static String anchor(String name) {
        return "run-" + name.replaceAll("[^A-Za-z0-9_-]", "-");
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    static final String CSS = baseCss() + filterCss();

    /**
     * @return the rules of the buttons that are not in {@link #baseCss()}: regular, the slots of the tags
     *         ({@code t1} ... {@code t8}), {@code index.html#demo}, and the pictures of demo tests shown without a click
     *         while the demo tests are shown (closed {@code <details>} show their content: {@code ::details-content},
     *         Chrome 131, Safari 18.4, Firefox 143; older browsers show the small first picture and open on a click)
     */
    private static String filterCss() {
        StringBuilder css = new StringBuilder("/* regular (not demo) and the buttons of tags: slots t1 ... t%d */\n".formatted(MAX_TAG_BUTTONS));
        List<String> ids = new ArrayList<>(List.of("regular"));
        for (int k = 1; k <= MAX_TAG_BUTTONS; k++) {
            ids.add("t" + k);
        }
        css.append(String.join(",\n", ids.stream().map(id -> "#cu-show-" + id + ":checked ~ main label[for=\"cu-show-" + id + "\"]").toList()))
            .append(" { background: var(--fg); color: var(--bg); border-color: var(--fg); }\n");
        css.append(String.join(",\n", ids.stream().map(id -> "#cu-show-" + id + ":focus-visible ~ main label[for=\"cu-show-" + id + "\"]").toList()))
            .append(" { outline: 2px solid var(--link); }\n");
        css.append(String.join(",\n", ids.stream().map(id -> "#cu-show-" + id + ":checked ~ main .cu-t:not(." + id + "), #cu-show-"
            + id + ":checked ~ main .cu-c:not(.has-" + id + ")").toList())).append(" { display: none; }\n");
        css.append("""
            /* index.html#demo: the demo tests, while the button all is chosen (any other button wins) */
            .cu-target { position: absolute; top: 0; }
            #demo:target ~ #cu-show-all:checked ~ main .cu-t:not(.demo),
            #demo:target ~ #cu-show-all:checked ~ main .cu-c:not(.has-demo) { display: none; }
            #demo:target ~ #cu-show-all:checked ~ main label[for="cu-show-demo"] { background: var(--fg); color: var(--bg); border-color: var(--fg); }
            #demo:target ~ #cu-show-all:checked ~ main label[for="cu-show-all"] { background: none; color: inherit; border-color: var(--line); }
            /* the demo tests shown: their pictures too, without a click on each (the small first picture goes) */
            #cu-show-demo:checked ~ main details.cu-t.demo::details-content,
            #cu-show-demo:checked ~ main details.cu-c.has-demo::details-content,
            #demo:target ~ #cu-show-all:checked ~ main details.cu-t.demo::details-content,
            #demo:target ~ #cu-show-all:checked ~ main details.cu-c.has-demo::details-content { content-visibility: visible; display: block; }
            @supports selector(::details-content) {
              #cu-show-demo:checked ~ main .cu-thumb, #demo:target ~ #cu-show-all:checked ~ main .cu-thumb { display: none; }
            }
            .cu-b-tag { font-style: italic; }
            """);
        return css.toString();
    }

    private static String baseCss() {
        return """
        /* the test report of cu-reports (org.krmdemo.badges.report.TestReportPage): one look, light */
        :root { color-scheme: only light;
          --bg: #ffffff; --fg: #1f2328; --mute: #656d76; --line: #d0d7de; --box: #f6f8fa;
          --ok: #1a7f37; --bad: #cf222e; --skip: #8c959f; --bad-bg: #ffebe9; --link: #0969da; --demo: #8250df;
          --pic: #0a7480; --page: #b04400; }
        body { margin: 0; background: var(--bg); color: var(--fg);
          font: 15px/1.45 system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
        body > input[name="cu-show"] { position: absolute; opacity: 0; pointer-events: none; }
        .cu-report { max-width: 1100px; margin: 0 auto; padding: 16px 20px 40px; overflow-wrap: anywhere; }
        h1 { font-size: 1.6em; margin: .4em 0 .2em; } h2 { font-size: 1.25em; margin: 1.4em 0 .5em; }
        h2 small, .cu-meta { color: var(--mute); font-weight: normal; font-size: .85em; }
        a { color: var(--link); }
        .ok > .cu-st, .ok > summary > .cu-st, .cu-total.ok { color: var(--ok); }
        .bad > .cu-st, .bad > summary > .cu-st, .cu-total.bad, td.bad { color: var(--bad); }
        .skip > .cu-st, .skip > summary > .cu-st { color: var(--skip); }
        .cu-total { font-size: 1.1em; font-weight: 600; margin: .3em 0; }
        .cu-bar { display: block; width: 100%; height: 8px; border-radius: 4px; overflow: hidden; margin: 6px 0 12px; background: var(--line); }
        .cu-show label { display: inline-block; padding: 3px 12px; margin-right: 6px; border: 1px solid var(--line);
          border-radius: 14px; cursor: pointer; user-select: none; }
        #cu-show-all:checked ~ main label[for="cu-show-all"], #cu-show-failed:checked ~ main label[for="cu-show-failed"],
        #cu-show-skipped:checked ~ main label[for="cu-show-skipped"],
        #cu-show-demo:checked ~ main label[for="cu-show-demo"], #cu-show-pics:checked ~ main label[for="cu-show-pics"],
        #cu-show-pages:checked ~ main label[for="cu-show-pages"] { background: var(--fg); color: var(--bg); border-color: var(--fg); }
        #cu-show-all:focus-visible ~ main label[for="cu-show-all"], #cu-show-failed:focus-visible ~ main label[for="cu-show-failed"],
        #cu-show-skipped:focus-visible ~ main label[for="cu-show-skipped"],
        #cu-show-demo:focus-visible ~ main label[for="cu-show-demo"], #cu-show-pics:focus-visible ~ main label[for="cu-show-pics"],
        #cu-show-pages:focus-visible ~ main label[for="cu-show-pages"] { outline: 2px solid var(--link); }
        #cu-show-failed:checked ~ main .cu-t:not(.bad), #cu-show-failed:checked ~ main .cu-c:not(.bad),
        #cu-show-skipped:checked ~ main .cu-t:not(.skip), #cu-show-skipped:checked ~ main .cu-c:not(.has-skip),
        #cu-show-demo:checked ~ main .cu-t:not(.demo), #cu-show-demo:checked ~ main .cu-c:not(.has-demo),
        #cu-show-pics:checked ~ main .cu-t:not(.pic), #cu-show-pics:checked ~ main .cu-c:not(.has-pic),
        #cu-show-pages:checked ~ main .cu-t:not(.page), #cu-show-pages:checked ~ main .cu-c:not(.has-page) { display: none; }
        .cu-show label { margin-bottom: 4px; white-space: nowrap; }
        .cu-legend { margin: 2px 0 10px; color: var(--mute); font-size: .85em; line-height: 1.9; }
        .cu-legend > span { display: inline-block; max-width: 100%; margin-right: 14px; }
        .cu-kinds { margin: 0 0 8px; color: var(--mute); }
        .cu-pages { margin: 4px 0 12px; padding-left: 1.2em; }
        .cu-own { color: var(--mute); }
        .cu-runs { border-collapse: collapse; margin: 14px 0; display: block; max-width: 100%; overflow-x: auto; }
        .cu-runs th, .cu-runs td { padding: 3px 12px; border-bottom: 1px solid var(--line); text-align: right; }
        .cu-runs th, .cu-runs td { overflow-wrap: normal; white-space: nowrap; }
        .cu-runs th:first-child, .cu-runs td:first-child { text-align: left; white-space: normal; overflow-wrap: anywhere; min-width: 9em; }
        details { margin: 0; } summary { cursor: pointer; padding: 3px 0; }
        .cu-c { border-top: 1px solid var(--line); }
        .cu-c > summary .cu-name { font-weight: 600; }
        .cu-body { padding-left: 22px; scroll-margin-top: 2.5em; }
        .cu-t { padding: 2px 0; }
        .cu-st { display: inline-block; width: 1.1em; text-align: center; font-weight: bold; }
        .cu-tag { font-size: .75em; padding: 0 6px; border: 1px solid var(--line); border-radius: 8px; color: var(--mute); }
        .cu-t.demo { border-left: 3px solid var(--demo); padding-left: 6px; }
        .cu-t.pic, .cu-t.page { border-left: 3px solid var(--pic); padding-left: 6px; }
        .cu-t.page { border-left-color: var(--page); }
        .cu-demo { font-size: .75em; padding: 0 6px; border: 1px solid var(--demo); border-radius: 8px; color: var(--demo); white-space: nowrap; }
        .cu-warn { font-size: .75em; padding: 0 6px; border: 1px dashed var(--bad); border-radius: 8px; color: var(--bad); white-space: nowrap; }
        .cu-clip { font-size: .8em; color: var(--mute); white-space: nowrap; }
        .cu-icon { vertical-align: -1px; }
        .cu-pics, .cu-page { font-size: .75em; padding: 0 6px; border: 1px solid var(--pic); border-radius: 8px;
          color: var(--pic); white-space: nowrap; }
        .cu-page { border-color: var(--page); color: var(--page); }
        a.cu-page:hover { background: var(--page); color: var(--bg); text-decoration: none; }
        .cu-thumb { height: 28px; width: auto; max-width: 120px; vertical-align: middle; border: 1px solid var(--line);
          border-radius: 3px; background: var(--bg); }
        details[open] > summary .cu-thumb { display: none; }
        pre { background: var(--box); border: 1px solid var(--line); border-radius: 6px; padding: 8px 10px; overflow: auto;
          font: 12.5px/1.4 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; margin: 4px 0 8px; max-height: 32em; }
        pre.cu-trace.bad { background: var(--bad-bg); }
        .cu-files { display: flex; flex-wrap: wrap; gap: 10px; align-items: flex-start; margin: 6px 0; }
        .cu-files > * { min-width: 0; max-width: 100%; }
        .cu-files > details.cu-text { flex: 1 1 100%; }
        figure { margin: 0; max-width: 100%; } figure img { max-width: 100%; height: auto; display: block; }
        figcaption, .cu-text > summary { font-size: .8em; color: var(--mute); }
        .cu-link { margin: 0; }
        .cu-none { color: var(--mute); }
        /* a phone: less indentation, so that six levels of nesting still leave room for the names */
        @media (max-width: 600px) {
          .cu-report { padding: 12px 10px 32px; } h1 { font-size: 1.3em; }
          .cu-body { padding-left: 12px; } .cu-t.demo, .cu-t.pic, .cu-t.page { padding-left: 4px; }
        }
        footer { margin-top: 2em; padding-top: 8px; border-top: 1px solid var(--line); color: var(--mute); font-size: .85em; }
        """;
    }
}
