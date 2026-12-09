package org.krmdemo.badges.report;

import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.report.CoverageReport.Line;
import org.krmdemo.badges.report.CoverageReport.Method;
import org.krmdemo.badges.report.CoverageReport.Pkg;
import org.krmdemo.badges.report.CoverageReport.SourceFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.krmdemo.badges.report.TestReportPage.esc;

/**
 * The coverage of a module as one HTML page, without JavaScript, from a JaCoCo XML report and the sources:
 * <ul>
 *     <li>the totals (instructions, branches, lines, methods, classes), the packages and their files, with bars;</li>
 *     <li>every source file in the page: a link to it ({@code #f-path/Name.java}) shows it, its lines colored as
 *     covered, partly covered and not covered, the branches of a line written at its end
 *     ({@code ◆ 1 of 4 branches missed}), and its methods that miss something linked to their lines;</li>
 *     <li>"every source": all files open at once, for the search of the browser; "only what is missed": the
 *     tables without the files and packages that are covered completely.</li>
 * </ul>
 * Light and dark follow the system, or the page ({@code data-theme} or the class {@code dark} on {@code <html>}).
 */
public final class CoverageReportPage {

    private static final List<Counter> COLUMNS = List.of(Counter.INSTRUCTION, Counter.BRANCH, Counter.LINE,
        Counter.METHOD, Counter.CLASS);

    private final StringBuilder sb = new StringBuilder();
    private final List<Path> sourceDirs;

    private CoverageReportPage(List<Path> sourceDirs) {
        this.sourceDirs = sourceDirs;
    }

    /**
     * @param title      the title of the page
     * @param report     the report
     * @param sourceDirs where the sources are (like {@code src/main/java}); a file found in none is described
     *                   without its lines
     * @return the page
     */
    public static String html(String title, CoverageReport report, List<Path> sourceDirs) {
        return new CoverageReportPage(sourceDirs).page(title, report);
    }

    /**
     * @param title      the title of the page
     * @param report     the report
     * @param sourceDirs where the sources are
     * @param file       the page to write; its directory is created
     */
    public static void write(String title, CoverageReport report, List<Path> sourceDirs, Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, html(title, report, sourceDirs), StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write " + file, ioEx);
        }
    }

    private String page(String title, CoverageReport report) {
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            .append("<title>").append(esc(title)).append("</title>\n<style>\n").append(CSS).append("</style>\n</head>\n<body>\n")
            .append("<input type=\"checkbox\" id=\"cu-every-source\"><input type=\"checkbox\" id=\"cu-only-missed\">\n")
            .append("<main class=\"cu-report\">\n<h1>").append(esc(title)).append("</h1>\n<div class=\"cu-totals\">\n");
        for (Counter counter : COLUMNS) {
            Optional<Count> count = report.counters().count(counter);
            sb.append("<div class=\"cu-total\"><div class=\"cu-label\">").append(label(counter)).append("</div>");
            if (count.isPresent() && count.get().total() > 0) {
                Count c = count.get();
                sb.append("<div class=\"cu-pct\">").append(String.format(Locale.ROOT, "%.1f", c.percent())).append(" %</div>");
                bar(c);
                sb.append("<div class=\"cu-of\">").append(c.covered()).append(" of ").append(c.total()).append("</div>");
            } else {
                sb.append("<div class=\"cu-pct\">–</div>");
            }
            sb.append("</div>\n");
        }
        sb.append("</div>\n<nav class=\"cu-opts\"><label for=\"cu-only-missed\">only what is missed</label>")
            .append("<label for=\"cu-every-source\">every source</label>")
            .append("<span class=\"cu-key\"><span class=\"fc\">covered</span> <span class=\"pc\">partly</span> ")
            .append("<span class=\"nc\">not covered</span></span></nav>\n");

        sb.append("<h2>Packages</h2>\n");
        tableHead("package");
        for (Pkg pkg : report.packages()) {
            row("#p-" + pkg.name(), pkg.dotted(), pkg.counters());
        }
        sb.append("</tbody></table>\n");

        for (Pkg pkg : report.packages()) {
            sb.append("<section class=\"cu-pkg\" id=\"p-").append(esc(pkg.name())).append("\"><h2>")
                .append(esc(pkg.dotted())).append("</h2>\n");
            tableHead("file");
            for (SourceFile file : pkg.files()) {
                row("#f-" + file.path(), file.name(), file.counters());
            }
            sb.append("</tbody></table>\n</section>\n");
        }

        sb.append("<h2>Sources</h2>\n<p class=\"cu-hint\">A file opens by its link above; "
            + "\"every source\" opens them all.</p>\n");
        for (Pkg pkg : report.packages()) {
            for (SourceFile file : pkg.files()) {
                source(pkg, file);
            }
        }
        sb.append("</main>\n</body>\n</html>\n");
        return sb.toString();
    }

    private void tableHead(String first) {
        sb.append("<table class=\"cu-table\"><thead><tr><th>").append(first).append("</th>");
        for (Counter counter : COLUMNS) {
            sb.append("<th>").append(label(counter)).append("</th>");
        }
        sb.append("</tr></thead><tbody>\n");
    }

    private void row(String href, String name, Coverage counters) {
        boolean complete = COLUMNS.stream().allMatch(c -> counters.count(c).map(n -> n.missed() == 0).orElse(true));
        sb.append("<tr").append(complete ? " class=\"cu-complete\"" : "").append("><td><a href=\"").append(esc(href))
            .append("\">").append(esc(name)).append("</a></td>");
        for (Counter counter : COLUMNS) {
            Optional<Count> count = counters.count(counter);
            sb.append("<td>");
            if (count.isPresent() && count.get().total() > 0) {
                Count c = count.get();
                if (counter == Counter.INSTRUCTION || counter == Counter.BRANCH) {
                    bar(c);
                    sb.append("<span class=\"cu-num\">").append(Math.round(Math.floor(c.percent()))).append(" %</span>");
                } else {
                    sb.append("<span class=\"cu-num").append(c.missed() > 0 ? " cu-missed" : "").append("\">")
                        .append(c.missed() > 0 ? c.missed() + " of " + c.total() + " missed" : "all " + c.total())
                        .append("</span>");
                }
            } else {
                sb.append("<span class=\"cu-num\">–</span>");
            }
            sb.append("</td>");
        }
        sb.append("</tr>\n");
    }

    private void bar(Count c) {
        sb.append("<span class=\"cu-bar\" title=\"").append(c.covered()).append(" of ").append(c.total())
            .append("\"><span style=\"flex-grow:").append(c.covered()).append("\"></span><span class=\"m\" style=\"flex-grow:")
            .append(c.missed()).append("\"></span></span>");
    }

    private void source(Pkg pkg, SourceFile file) {
        String id = "f-" + file.path();
        sb.append("<section class=\"cu-src\" id=\"").append(esc(id)).append("\">\n<h3><a href=\"#p-")
            .append(esc(pkg.name())).append("\">").append(esc(pkg.dotted())).append("</a> / ").append(esc(file.name()))
            .append(" <small>");
        String sep = "";
        for (Counter counter : List.of(Counter.INSTRUCTION, Counter.BRANCH, Counter.LINE)) {
            Optional<Count> count = file.counters().count(counter);
            if (count.isPresent() && count.get().total() > 0) {
                sb.append(sep).append(label(counter).toLowerCase(Locale.ROOT)).append(' ')
                    .append(Math.round(Math.floor(count.get().percent()))).append(" %");
                sep = " · ";
            }
        }
        sb.append("</small></h3>\n<div class=\"cu-code-box\">\n");
        List<Method> missed = file.methods().stream()
            .filter(m -> m.counters().count(Counter.INSTRUCTION).map(c -> c.missed() > 0).orElse(false)
                || m.counters().count(Counter.BRANCH).map(c -> c.missed() > 0).orElse(false))
            .toList();
        if (!missed.isEmpty()) {
            sb.append("<p class=\"cu-methods\">Missing something: ");
            String comma = "";
            for (Method m : missed) {
                String cls = m.className().substring(m.className().lastIndexOf('/') + 1);
                String name = m.name().equals("<init>") ? cls.substring(cls.lastIndexOf('$') + 1)
                    : m.name().equals("<clinit>") ? "static {}"
                    : m.name().startsWith("lambda$") ? "a lambda in " + m.name().split("\\$")[1] : m.name();
                sb.append(comma).append("<a href=\"#").append(esc(id)).append("-L").append(m.line()).append("\">")
                    .append(esc(name)).append("</a>");
                comma = ", ";
            }
            sb.append("</p>\n");
        }
        Optional<Path> found = sourceDirs.stream().map(dir -> dir.resolve(file.path())).filter(Files::isRegularFile).findFirst();
        if (found.isEmpty()) {
            sb.append("<p class=\"cu-hint\">The source of this file was not found.</p>\n</div></section>\n");
            return;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(found.get(), StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read " + found.get(), ioEx);
        }
        sb.append("<pre class=\"cu-code\">");
        for (int nr = 1; nr <= lines.size(); nr++) {
            Line line = file.lines().get(nr);
            String code = esc(lines.get(nr - 1).replace("\t", "    "));
            if (line == null) {
                sb.append("<span>").append(code).append("</span>");
            } else {
                sb.append("<span class=\"").append(line.state()).append("\" id=\"").append(esc(id)).append("-L").append(nr).append('"');
                if (!line.branches().isEmpty()) {
                    // a line with branches: what is missed written at its end, a quiet mark when nothing is
                    sb.append(" data-br=\"").append(line.mb() > 0 ? line.branches() : "").append('"')
                        .append(" title=\"").append(line.branches()).append('"');
                }
                sb.append(">").append(code).append("</span>");
            }
        }
        sb.append("</pre>\n</div></section>\n");
    }

    private static String label(Counter counter) {
        return switch (counter) {
            case INSTRUCTION -> "Instructions";
            case BRANCH -> "Branches";
            case LINE -> "Lines";
            case COMPLEXITY -> "Complexity";
            case METHOD -> "Methods";
            case CLASS -> "Classes";
        };
    }

    static final String CSS = """
        :root { color-scheme: light dark;
          --bg: #ffffff; --fg: #1f2328; --mute: #656d76; --line: #d0d7de; --box: #f6f8fa; --link: #0969da;
          --cov: #2da44e; --miss: #cf222e; --fc: #dafbe1; --pc: #fff1c2; --nc: #ffd8d3; --brk: #9a6700; }
        @media (prefers-color-scheme: dark) { :root:not([data-theme="light"]):not(.light) {
          --bg: #0d1117; --fg: #e6edf3; --mute: #8d96a0; --line: #30363d; --box: #161b22; --link: #4493f8;
          --cov: #3fb950; --miss: #f85149; --fc: #12361f; --pc: #3b2e05; --nc: #4a1619; --brk: #d29922; } }
        :root[data-theme="dark"], :root.dark {
          --bg: #0d1117; --fg: #e6edf3; --mute: #8d96a0; --line: #30363d; --box: #161b22; --link: #4493f8;
          --cov: #3fb950; --miss: #f85149; --fc: #12361f; --pc: #3b2e05; --nc: #4a1619; --brk: #d29922; }
        body { margin: 0; background: var(--bg); color: var(--fg);
          font: 15px/1.45 system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
        body > input[type="checkbox"] { position: absolute; opacity: 0; pointer-events: none; }
        .cu-report { max-width: 1200px; margin: 0 auto; padding: 16px 20px 40px; }
        h1 { font-size: 1.6em; margin: .4em 0 .4em; } h2 { font-size: 1.2em; margin: 1.6em 0 .4em; }
        h3 { font-size: 1.05em; margin: 0 0 .4em; } h3 small { color: var(--mute); font-weight: normal; }
        a { color: var(--link); text-decoration: none; } a:hover { text-decoration: underline; }
        .cu-totals { display: flex; flex-wrap: wrap; gap: 12px; }
        .cu-total { flex: 1 1 150px; border: 1px solid var(--line); border-radius: 8px; padding: 8px 12px; }
        .cu-label, .cu-of, .cu-hint { color: var(--mute); font-size: .85em; }
        .cu-pct { font-size: 1.5em; font-weight: 600; }
        .cu-total .cu-bar { display: flex; width: 100%; margin: 4px 0; }
        .cu-bar { display: inline-flex; width: 110px; height: 8px; border-radius: 4px; overflow: hidden;
          background: var(--cov); vertical-align: middle; }
        .cu-bar > span { background: var(--cov); } .cu-bar > span.m { background: var(--miss); }
        .cu-opts { margin: 14px 0 4px; }
        .cu-opts label { display: inline-block; padding: 3px 12px; margin-right: 6px; border: 1px solid var(--line);
          border-radius: 14px; cursor: pointer; user-select: none; }
        #cu-every-source:checked ~ main label[for="cu-every-source"],
        #cu-only-missed:checked ~ main label[for="cu-only-missed"] { background: var(--fg); color: var(--bg); border-color: var(--fg); }
        #cu-every-source:focus-visible ~ main label[for="cu-every-source"],
        #cu-only-missed:focus-visible ~ main label[for="cu-only-missed"] { outline: 2px solid var(--link); }
        #cu-only-missed:checked ~ main tr.cu-complete { display: none; }
        .cu-key span { padding: 1px 6px; border-radius: 3px; font-size: .85em; }
        .cu-key { margin-left: 10px; }
        .fc { background: var(--fc); } .pc { background: var(--pc); } .nc { background: var(--nc); }
        .cu-table { border-collapse: collapse; width: 100%; font-size: .92em; }
        .cu-table th, .cu-table td { padding: 3px 10px; border-bottom: 1px solid var(--line); text-align: right; white-space: nowrap; }
        .cu-table th:first-child, .cu-table td:first-child { text-align: left; white-space: normal; }
        .cu-table th { color: var(--mute); font-weight: 600; }
        .cu-num { display: inline-block; min-width: 3.2em; } .cu-bar + .cu-num { margin-left: 6px; }
        .cu-missed { color: var(--miss); }
        .cu-src { border-top: 1px solid var(--line); padding: 8px 0; }
        .cu-code-box { display: none; }
        .cu-src:target .cu-code-box, .cu-src:has(:target) .cu-code-box,
        #cu-every-source:checked ~ main .cu-code-box { display: block; }
        .cu-src:target, .cu-src:has(:target) { scroll-margin-top: 8px; }
        .cu-methods { font-size: .9em; margin: 4px 0; }
        pre.cu-code { counter-reset: ln; background: var(--box); border: 1px solid var(--line); border-radius: 6px;
          padding: 6px 0; overflow: auto; margin: 4px 0; font: 12.5px/1.45 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
        pre.cu-code > span { display: block; min-height: 1.45em; padding-right: 12px; counter-increment: ln; }
        pre.cu-code > span::before { content: counter(ln); display: inline-block; width: 4em; padding-right: 1em;
          text-align: right; color: var(--mute); user-select: none; }
        pre.cu-code > span[data-br]::after { content: "  ◆ " attr(data-br); color: var(--brk); font-style: italic; }
        pre.cu-code > span[data-br=""]::after { content: "  ◆"; color: var(--mute); font-style: normal; }
        pre.cu-code > span:target { outline: 2px solid var(--link); outline-offset: -2px; }
        """;
}
