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
 */
public final class TestReportPage {

    /** the stylesheet of the page, next to it */
    public static final String CSS_FILE = "cu-tests.css";

    /** the largest text attachment shown inline; a larger one is linked */
    static final long INLINE_TEXT_LIMIT = 256 * 1024;

    private final StringBuilder sb = new StringBuilder();
    private final java.util.Set<String> ids = new java.util.HashSet<>();
    private final Path outDir;
    private final boolean expand;

    private TestReportPage(Path outDir, boolean expand) {
        this.outDir = outDir.toAbsolutePath();
        this.expand = expand;
    }

    /**
     * @param title  the title of the page
     * @param runs   the runs of JUnit, like {@code test} and {@code integrationTest}
     * @param outDir where the page goes: links to attached files are relative to it
     * @param expand open every class and every test with files (a demo report), not only the failed ones
     * @return the page
     */
    public static String html(String title, List<TestRun> runs, Path outDir, boolean expand) {
        return new TestReportPage(outDir, expand).page(title, runs);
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
        Path dir = file.toAbsolutePath().getParent();
        try {
            Files.createDirectories(dir);
            Files.writeString(file, html(title, runs, dir, expand), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve(CSS_FILE), CSS, StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write " + file, ioEx);
        }
    }

    private String page(String title, List<TestRun> runs) {
        Counts all = runs.stream().map(TestRun::counts).reduce(Counts.ZERO, Counts::plus);
        Duration time = runs.stream().map(TestRun::duration).reduce(Duration.ZERO, Duration::plus);
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            .append("<title>").append(esc(title)).append("</title>\n<link rel=\"stylesheet\" href=\"").append(CSS_FILE).append("\">\n</head>\n<body>\n")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-all\" checked>")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-failed\">")
            .append("<input type=\"radio\" name=\"cu-show\" id=\"cu-show-skipped\">\n")
            .append("<main class=\"cu-report\">\n<h1>").append(esc(title)).append("</h1>\n");
        sb.append("<p class=\"cu-total ").append(all.failed() > 0 ? "bad" : "ok").append("\">")
            .append(all.failed() > 0 ? "✘ " : "✔ ").append(tests(all.total())).append(": ")
            .append(all.passed()).append(" passed, ").append(all.failed()).append(" failed, ")
            .append(all.skipped()).append(" skipped, in ").append(duration(time)).append("</p>\n");
        bar(all);
        sb.append("<nav class=\"cu-show\"><label for=\"cu-show-all\">all ").append(all.total()).append("</label>")
            .append("<label for=\"cu-show-failed\">failed ").append(all.failed()).append("</label>")
            .append("<label for=\"cu-show-skipped\">skipped ").append(all.skipped()).append("</label></nav>\n");
        if (runs.size() > 1) {
            sb.append("<table class=\"cu-runs\"><thead><tr><th>run</th><th>tests</th><th>passed</th><th>failed</th>")
                .append("<th>skipped</th><th>time</th></tr></thead><tbody>\n");
            for (TestRun run : runs) {
                Counts c = run.counts();
                sb.append("<tr><td><a href=\"#").append(esc(anchor(run.name()))).append("\">").append(esc(run.name()))
                    .append("</a></td><td>").append(c.total()).append("</td><td>").append(c.passed())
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
            for (Item engine : run.roots()) {
                if (run.roots().size() > 1) {
                    sb.append("<h3>").append(esc(engine.name())).append("</h3>\n");
                }
                if (engine.status().bad() && !engine.reason().isEmpty()) {
                    sb.append("<pre class=\"cu-trace\">").append(esc(engine.reason())).append("</pre>\n");
                }
                for (Item child : engine.children()) {
                    item(run, child, 0, List.of());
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

    private void item(TestRun run, Item item, int depth, List<String> parentTags) {
        Counts c = item.counts();
        String classes = (item.test() ? "cu-t " : "cu-c ") + state(item.test() || skipped(item) ? item.status() : null, item)
            + (c.skipped() > 0 || skipped(item) ? " has-skip" : "");
        boolean folds = !item.test() || !item.attachments().isEmpty() || !item.entries().isEmpty() || !item.reason().isEmpty();
        if (!folds) {
            sb.append("<div class=\"").append(classes).append("\">");
            head(item, c, parentTags);
            sb.append("</div>\n");
            return;
        }
        boolean open = item.bad() || expand || (item.test() && !item.reason().isEmpty()
            && item.status() != Status.SKIPPED && item.status() != Status.ABORTED);
        sb.append("<details class=\"").append(classes).append("\"").append(open ? " open" : "").append("><summary>");
        head(item, c, parentTags);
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
            sb.append("<div class=\"cu-entry\"><b>").append(esc(e.getKey())).append("</b> <pre>")
                .append(esc(e.getValue())).append("</pre></div>\n");
        }
        if (!item.attachments().isEmpty()) {
            sb.append("<div class=\"cu-files\">\n");
            for (Attachment a : item.attachments()) {
                attachment(run, a);
            }
            sb.append("</div>\n");
        }
        for (Item child : item.children()) {
            item(run, child, depth + 1, item.tags());
        }
        sb.append("</div></details>\n");
    }

    private void head(Item item, Counts c, List<String> parentTags) {
        Status shown = item.test() ? item.status() : item.bad() ? Status.FAILED
            : skipped(item) || c.total() > 0 && c.passed() == 0 ? Status.SKIPPED : Status.SUCCESSFUL;
        sb.append("<span class=\"cu-st\">").append(icon(shown)).append("</span> <span class=\"cu-name\"")
            .append(item.className().isEmpty() || !item.methodName().isEmpty() ? "" : " title=\"" + esc(item.className()) + "\"")
            .append(">").append(esc(item.name())).append("</span>");
        for (String tag : item.tags().stream().filter(t -> !parentTags.contains(t)).toList()) {
            sb.append(" <span class=\"cu-tag\">").append(esc(tag)).append("</span>");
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

    static final String CSS = """
        /* the test report of cu-reports (org.krmdemo.badges.report.TestReportPage): one look, light */
        :root { color-scheme: only light;
          --bg: #ffffff; --fg: #1f2328; --mute: #656d76; --line: #d0d7de; --box: #f6f8fa;
          --ok: #1a7f37; --bad: #cf222e; --skip: #8c959f; --bad-bg: #ffebe9; --link: #0969da; }
        body { margin: 0; background: var(--bg); color: var(--fg);
          font: 15px/1.45 system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
        body > input[name="cu-show"] { position: absolute; opacity: 0; pointer-events: none; }
        .cu-report { max-width: 1100px; margin: 0 auto; padding: 16px 20px 40px; }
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
        #cu-show-skipped:checked ~ main label[for="cu-show-skipped"] { background: var(--fg); color: var(--bg); border-color: var(--fg); }
        #cu-show-all:focus-visible ~ main label[for="cu-show-all"], #cu-show-failed:focus-visible ~ main label[for="cu-show-failed"],
        #cu-show-skipped:focus-visible ~ main label[for="cu-show-skipped"] { outline: 2px solid var(--link); }
        #cu-show-failed:checked ~ main .cu-t:not(.bad), #cu-show-failed:checked ~ main .cu-c:not(.bad),
        #cu-show-skipped:checked ~ main .cu-t:not(.skip), #cu-show-skipped:checked ~ main .cu-c:not(.has-skip) { display: none; }
        .cu-runs { border-collapse: collapse; margin: 14px 0; }
        .cu-runs th, .cu-runs td { padding: 3px 12px; border-bottom: 1px solid var(--line); text-align: right; }
        .cu-runs th:first-child, .cu-runs td:first-child { text-align: left; }
        details { margin: 0; } summary { cursor: pointer; padding: 3px 0; }
        .cu-c { border-top: 1px solid var(--line); }
        .cu-c > summary .cu-name { font-weight: 600; }
        .cu-body { padding-left: 22px; scroll-margin-top: 2.5em; }
        .cu-t { padding: 2px 0; }
        .cu-st { display: inline-block; width: 1.1em; text-align: center; font-weight: bold; }
        .cu-tag { font-size: .75em; padding: 0 6px; border: 1px solid var(--line); border-radius: 8px; color: var(--mute); }
        pre { background: var(--box); border: 1px solid var(--line); border-radius: 6px; padding: 8px 10px; overflow: auto;
          font: 12.5px/1.4 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; margin: 4px 0 8px; max-height: 32em; }
        pre.cu-trace.bad { background: var(--bad-bg); }
        .cu-files { display: flex; flex-wrap: wrap; gap: 10px; align-items: flex-start; margin: 6px 0; }
        .cu-files > details.cu-text { flex: 1 1 100%; }
        figure { margin: 0; max-width: 100%; } figure img { max-width: 100%; height: auto; display: block; }
        figcaption, .cu-text > summary { font-size: .8em; color: var(--mute); }
        .cu-link { margin: 0; }
        .cu-none { color: var(--mute); }
        footer { margin-top: 2em; padding-top: 8px; border-top: 1px solid var(--line); color: var(--mute); font-size: .85em; }
        """;
}
