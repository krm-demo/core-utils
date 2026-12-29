package org.krmdemo.badges.report;

import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.Coverage.Range;
import org.krmdemo.badges.report.CoverageReport.Cls;
import org.krmdemo.badges.report.CoverageReport.Line;
import org.krmdemo.badges.report.CoverageReport.Method;
import org.krmdemo.badges.report.CoverageReport.Pkg;
import org.krmdemo.badges.report.CoverageReport.SourceFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.krmdemo.badges.report.TestReportPage.esc;

/**
 * The coverage of a module as one HTML page, without JavaScript, from a JaCoCo XML report and the sources:
 * <ul>
 *     <li>on the left a tree that opens and closes: the module, its folders (a chain of folders without files in
 *     one row, like {@code org.krmdemo.core}), files, classes (when a file has several) and methods, each row with
 *     a bar and the percent of instructions, the percent of branches, missed lines and missed methods;</li>
 *     <li>a package row is tinted with a bold name, a file or class row stays white, a method row is lighter; each
 *     kind has its own icon too, so the color is never the only sign; the numbers follow: bold with a thick bar for a
 *     package, plain for a file, smaller and lighter, set in from the edge, for a class or a method;</li>
 *     <li>the right pane (a package, a file) has its own compact header: a tinted bar with the kind, the name (cut
 *     with "…", whole on hover) and one line of numbers;</li>
 *     <li>on the right the source of the file in the address ({@code #f-path/Name.java}, a line
 *     {@code #f-path/Name.java-L5}), its lines colored as covered, partly covered and not covered, the branches of
 *     a line written at its end, each missed block linked to the next one, and a strip that shows where they are;
 *     before the first click the totals and the ten files with the most missed lines;</li>
 *     <li>a package (its name in the tree, or above a source) shows on the right its numbers, its sub-packages and
 *     its own files, the most missed lines first, and its row in the tree is marked; the rest of its row opens and
 *     closes it;</li>
 *     <li>the whole width of the window, with the side margins of the krm-demo.org header; from 900 pixels the page
 *     is one window high and never scrolls (a link never moves the header), the two panes side by side, each
 *     scrolling on its own, and in an open source only the code scrolls, below its title: the tree as wide as its widest package or file (estimated from the
 *     letters, at most half the window, a longer name cut with "…" and whole on hover, the border dragged with
 *     {@code resize}), the source the rest; below, the tree fills the width and an open source covers the screen
 *     ("← tree", or Back, returns);</li>
 *     <li>"only what is missed" hides the complete rows, "every source" shows all files at once (for the search of
 *     the browser), "all folders" opens every folder (only in browsers with {@code ::details-content}).</li>
 * </ul>
 * The styles are a file next to the page, {@value #CSS_FILE}, which {@link #write} writes too, with one rule per
 * file that marks the row of the open file: no {@code <style>}, no {@code style="…"}, no script (the
 * Content-Security-Policy of Jenkins). One look, light.
 */
public final class CoverageReportPage {

    /** the stylesheet of the page, next to it */
    public static final String CSS_FILE = "cu-coverage.css";

    private static final List<Counter> TOTALS = List.of(Counter.INSTRUCTION, Counter.BRANCH, Counter.LINE,
        Counter.METHOD, Counter.CLASS);

    private static final String ICON_MODULE = "<path d=\"M8 1l6 3v8l-6 3-6-3V4z\"/>";
    private static final String ICON_DIR = "<path d=\"M1 3h5l2 2h7v8H1z\"/>";
    private static final String ICON_FILE = "<path d=\"M3 1h7l3 3v11H3z\"/>";
    private static final String ICON_CLASS = "<circle cx=\"8\" cy=\"8\" r=\"5.5\"/>";
    private static final String ICON_METHOD = "<rect x=\"4.5\" y=\"4.5\" width=\"7\" height=\"7\" rx=\"1.5\"/>";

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

    /** @return the stylesheet without the rules of the files of a report */
    public static String css() {
        return CSS;
    }

    /**
     * @param report the report
     * @return the stylesheet that the page of this report links, {@value #CSS_FILE}: {@link #css()} and one rule
     *     per file that marks its row in the tree while its source is open (CSS cannot compare a link with the
     *     address)
     */
    public static String css(CoverageReport report) {
        CoverageReportPage widest = new CoverageReportPage(List.of());
        widest.page("", report);
        StringBuilder css = new StringBuilder(CSS)
            .append("/* the tree as wide as its widest row: the indentation and the name of the longest one */\n")
            .append(".cu-tree { --cu-names: calc(").append(widest.widestDepth).append(" * (.95em + 1px) + ")
            .append(String.format(java.util.Locale.ROOT, "%.1f", widest.widestName)).append("em); }\n")
            .append("/* the files of the package in the address, on the right */\n");
        for (Pkg pkg : report.packages()) {
            css.append("main:has([id=").append(cssString("p-" + pkg.name())).append("]:target) [id=")
                .append(cssString("v-" + pkg.name())).append("] { display: block; }\n");
        }
        css.append("/* the row of the open file */\n");
        for (Pkg pkg : report.packages()) {
            for (SourceFile file : pkg.files()) {
                String f = cssString("f-" + file.path());
                css.append("main:has([id=").append(f).append("]:target, [id=").append(f).append("] :target) [id=")
                    .append(cssString("t-" + file.path())).append("] > summary { background: var(--sel); }\n");
            }
        }
        return css.toString();
    }

    /**
     * @param title      the title of the page
     * @param report     the report
     * @param sourceDirs where the sources are
     * @param file       the page to write, and {@value #CSS_FILE} next to it; its directory is created
     */
    public static void write(String title, CoverageReport report, List<Path> sourceDirs, Path file) {
        try {
            Path dir = Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, html(title, report, sourceDirs), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve(CSS_FILE), css(report), StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write " + file, ioEx);
        }
    }

    // ------------------------------------------------------------------------------------------------ the page

    private String page(String title, CoverageReport report) {
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            .append("<title>").append(esc(title)).append("</title>\n<link rel=\"stylesheet\" href=\"").append(CSS_FILE)
            .append("\">\n</head>\n<body>\n")
            .append("<input type=\"checkbox\" id=\"cu-every-source\"><input type=\"checkbox\" id=\"cu-only-missed\">")
            .append("<input type=\"checkbox\" id=\"cu-all-open\">\n")
            .append("<main class=\"cu-report\">\n<header class=\"cu-head\">\n<h1>").append(esc(title)).append("</h1>\n")
            .append("<div class=\"cu-totals\">\n");
        for (Counter counter : TOTALS) {
            Optional<Count> count = report.counters().count(counter).filter(c -> c.total() > 0);
            sb.append("<div class=\"cu-total\"><div class=\"cu-label\">").append(label(counter)).append("</div>");
            if (count.isPresent()) {
                Count c = count.get();
                sb.append("<div class=\"cu-pct\">").append(pct1(c)).append(" %</div>");
                bar(c, "100%");
                sb.append("<div class=\"cu-of\">").append(c.covered()).append(" of ").append(c.total()).append("</div>");
            } else {
                sb.append("<div class=\"cu-pct\">–</div>");
            }
            sb.append("</div>\n");
        }
        sb.append("</div>\n<nav class=\"cu-opts\"><label for=\"cu-only-missed\">only what is missed</label>")
            .append("<label for=\"cu-every-source\">every source</label>")
            .append("<label for=\"cu-all-open\" class=\"cu-opt-all\">all folders</label>")
            .append("<span class=\"cu-key\"><span class=\"fc\">covered</span> <span class=\"pc\">partly</span> ")
            .append("<span class=\"nc\">not covered</span> <span class=\"cu-k-pkg\">package</span></span></nav>\n</header>\n");

        sb.append("<div class=\"cu-split\">\n<nav class=\"cu-tree\" aria-label=\"folders and files\">\n")
            .append("<div class=\"cu-row cu-th\"><span class=\"cu-name\">name</span>")
            .append("<span class=\"cu-c cu-ins\">instructions</span><span class=\"cu-c cu-br\">branches</span>")
            .append("<span class=\"cu-c cu-ln\">missed lines</span><span class=\"cu-c cu-mt\">missed methods</span></div>\n");
        Folder root = Folder.of(report);
        sb.append("<details class=\"cu-node cu-dir cu-root\" id=\"cu-all\" open><summary class=\"cu-row\">");
        name(null, ICON_MODULE, report.name().isEmpty() ? title : report.name(), "every file of the report");
        cells(report.counters());
        sb.append("</summary>\n<div class=\"cu-kids\">\n");
        depth++;
        for (Folder kid : root.kids.values()) {
            folder(kid.collapsed());
        }
        depth--;
        sb.append("</div></details>\n</nav>\n<div class=\"cu-panel\">\n");
        start(report);
        for (Pkg pkg : report.packages()) {
            int keepDepth = widestDepth;     // the rows on the right do not set the width of the tree
            double keepName = widestName;
            pkgView(pkg, report.packages());
            widestDepth = keepDepth;
            widestName = keepName;
        }
        for (Pkg pkg : report.packages()) {
            for (SourceFile file : pkg.files()) {
                source(pkg, file);
            }
        }
        sb.append("</div>\n</div>\n</main>\n</body>\n</html>\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------------------------------------ the tree

    /** a folder of the tree: the packages below it are summed up, its files are those of its own package */
    private static final class Folder {
        final String path;
        final String label;
        final Map<String, Folder> kids = new TreeMap<>();
        final List<String> pkgs = new ArrayList<>();
        final List<SourceFile> files = new ArrayList<>();
        final Map<Counter, long[]> sums = new EnumMap<>(Counter.class);

        Folder(String path, String label) {
            this.path = path;
            this.label = label;
        }

        static Folder of(CoverageReport report) {
            Folder root = new Folder("", "");
            for (Pkg pkg : report.packages()) {
                Folder at = root;
                if (pkg.name().isEmpty()) {
                    at = root.kids.computeIfAbsent("", k -> new Folder("", "(the default package)"));
                } else {
                    for (String part : pkg.name().split("/")) {
                        String path = at.path.isEmpty() ? part : at.path + "/" + part;
                        at = at.kids.computeIfAbsent(part, k -> new Folder(path, part));
                    }
                }
                at.pkgs.add(pkg.name());
                at.files.addAll(pkg.files());
            }
            for (Pkg pkg : report.packages()) {
                // every folder on the way down counts the package: sub-packages included
                Folder at = root;
                List<Folder> way = new ArrayList<>();
                if (pkg.name().isEmpty()) {
                    way.add(root.kids.get(""));
                } else {
                    for (String part : pkg.name().split("/")) {
                        at = at.kids.get(part);
                        way.add(at);
                    }
                }
                for (Folder f : way) {
                    pkg.counters().counters().forEach((counter, count) -> {
                        long[] sum = f.sums.computeIfAbsent(counter, k -> new long[2]);
                        sum[0] += count.missed();
                        sum[1] += count.covered();
                    });
                }
            }
            return root;
        }

        Coverage counters() {
            Map<Counter, Count> map = new EnumMap<>(Counter.class);
            sums.forEach((counter, sum) -> map.put(counter, new Count(sum[0], sum[1])));
            return new Coverage(map);
        }

        /** @return this folder, or the one row of a chain of folders that have no files and one child each */
        Folder collapsed() {
            Folder at = this;
            String label = this.label;
            List<String> pkgs = new ArrayList<>(this.pkgs);
            while (at.files.isEmpty() && at.pkgs.isEmpty() && at.kids.size() == 1) {
                at = at.kids.values().iterator().next();
                label += "." + at.label;
                pkgs.addAll(at.pkgs);
            }
            if (at == this) {
                return this;
            }
            Folder row = new Folder(at.path, label);
            row.kids.putAll(at.kids);
            row.pkgs.addAll(pkgs);
            row.files.addAll(at.files);
            row.sums.putAll(at.sums);
            return row;
        }
    }

    private void folder(Folder folder) {
        Coverage counters = folder.counters();
        sb.append("<details class=\"cu-node cu-dir").append(complete(counters) ? " cu-complete" : "")
            .append("\" id=\"").append(esc("p-" + folder.path)).append("\"><summary class=\"cu-row\">");
        // a package's name opens its numbers and files on the right; the rest of the row opens and closes it
        name(folder.pkgs.contains(folder.path) ? "#p-" + folder.path : null, ICON_DIR, folder.label, folder.label);
        for (String pkg : folder.pkgs) {
            if (!pkg.equals(folder.path)) {
                // a package merged into this row keeps its address
                sb.append("<span class=\"cu-anchor\" id=\"").append(esc("p-" + pkg)).append("\"></span>");
            }
        }
        cells(counters);
        sb.append("</summary>\n<div class=\"cu-kids\">\n");
        depth++;
        for (Folder kid : folder.kids.values()) {
            folder(kid.collapsed());
        }
        for (SourceFile file : folder.files) {
            file(file);
        }
        depth--;
        sb.append("</div></details>\n");
    }

    private void file(SourceFile file) {
        sb.append("<details class=\"cu-node cu-file").append(complete(file.counters()) ? " cu-complete" : "")
            .append("\" id=\"").append(esc("t-" + file.path())).append("\"><summary class=\"cu-row\">");
        name("#f-" + file.path(), ICON_FILE, file.name(), file.path());
        cells(file.counters());
        sb.append("</summary>\n<div class=\"cu-kids\">\n");
        depth++;
        if (file.classes().size() > 1) {
            for (Cls cls : file.classes()) {
                sb.append("<details class=\"cu-node cu-cls").append(complete(cls.counters()) ? " cu-complete" : "")
                    .append("\"><summary class=\"cu-row\">");
                name(null, ICON_CLASS, cls.simpleName(), cls.name().replace('/', '.').replace('$', '.'));
                cells(cls.counters());
                sb.append("</summary>\n<div class=\"cu-kids\">\n");
                depth++;
                for (Method m : cls.methods()) {
                    method(file, m);
                }
                depth--;
                sb.append("</div></details>\n");
            }
        } else {
            for (Method m : file.methods()) {
                method(file, m);
            }
        }
        depth--;
        sb.append("</div></details>\n");
    }

    private void method(SourceFile file, Method m) {
        boolean complete = missed(m.counters(), Counter.INSTRUCTION) == 0 && missed(m.counters(), Counter.BRANCH) == 0;
        sb.append("<div class=\"cu-row cu-m").append(complete ? " cu-complete" : "").append("\">");
        String cls = m.className().substring(m.className().lastIndexOf('/') + 1).replace('$', '.');
        String shown = methodName(m);
        String full = cls + " · " + shown + (m.line() > 0 ? " · line " + m.line() : "");
        name("#f-" + file.path() + (m.line() > 0 ? "-L" + m.line() : ""), ICON_METHOD, shown, full);
        cells(m.counters());
        sb.append("</div>\n");
    }

    /** a name that may be cut with "…", whole in its title */
    /** the depth of the rows being written: the root is 0 */
    private int depth;
    /** the row that needs the most width: its depth and the width of its name in em */
    private int widestDepth;
    private double widestName;

    private void name(String href, String icon, String name, String title) {
        // a letter is about .45em (measured .44em: names of methods with their parameters; ch differs too much
        // from font to font), a bold one (a package) .55em, an indentation .95em: the widest row sets the tree's width
        // classes and methods do not count: they show only inside an open file, and a long signature would always
        // take half the window; theirs are cut with "…" (whole on hover), or the tree is dragged wider
        double em = ICON_METHOD.equals(icon) || ICON_CLASS.equals(icon) ? 0
            : name.length() * (ICON_DIR.equals(icon) || ICON_MODULE.equals(icon) ? 0.55 : 0.45);
        if (depth * 0.95 + em > widestDepth * 0.95 + widestName) {
            widestDepth = depth;
            widestName = em;
        }
        sb.append(href == null ? "<span" : "<a href=\"" + esc(href) + "\"").append(" class=\"cu-name\" title=\"")
            .append(esc(title)).append("\"><svg class=\"cu-i\" viewBox=\"0 0 16 16\" width=\"14\" height=\"14\"")
            .append(" aria-hidden=\"true\">").append(icon).append("</svg><span class=\"cu-label-t\">").append(esc(name))
            .append("</span>").append(href == null ? "</span>" : "</a>");
    }

    /** the numbers of a row: they are never cut */
    private void cells(Coverage counters) {
        Optional<Count> ins = counters.count(Counter.INSTRUCTION).filter(c -> c.total() > 0);
        sb.append("<span class=\"cu-c cu-ins\">");
        if (ins.isPresent()) {
            bar(ins.get(), "44");
            pct(ins.get());
        } else {
            sb.append("<span class=\"cu-n\">–</span>");
        }
        sb.append("</span><span class=\"cu-c cu-br\">");
        Optional<Count> br = counters.count(Counter.BRANCH).filter(c -> c.total() > 0);
        if (br.isPresent()) {
            pct(br.get());
        } else {
            sb.append("<span class=\"cu-n cu-none\" title=\"no branches\">–</span>");
        }
        sb.append("</span>");
        for (Counter counter : List.of(Counter.LINE, Counter.METHOD)) {
            Optional<Count> c = counters.count(counter).filter(n -> n.total() > 0);
            sb.append("<span class=\"cu-c ").append(counter == Counter.LINE ? "cu-ln" : "cu-mt").append("\">");
            if (c.isPresent()) {
                long missed = c.get().missed();
                sb.append("<span class=\"cu-n").append(missed > 0 ? " cu-missed" : " cu-zero").append("\" title=\"")
                    .append(missed).append(" of ").append(c.get().total()).append(' ')
                    .append(label(counter).toLowerCase(Locale.ROOT)).append(" missed\">").append(missed).append("</span>");
            } else {
                sb.append("<span class=\"cu-n cu-none\">–</span>");
            }
            sb.append("</span>");
        }
    }

    private void pct(Count c) {
        sb.append("<span class=\"cu-n cu-pc ").append(rangeClass(c)).append("\" title=\"").append(c.covered())
            .append(" of ").append(c.total()).append(" covered\">").append(pct0(c)).append(" %</span>");
    }

    private void bar(Count c, String width) {
        TestReportPage.svgBar(sb, c.covered() + " of " + c.total() + " covered", width,
            new long[] {c.covered(), c.missed()}, new String[] {"c", "m"}, new String[] {"#2da44e", "#cf222e"});
    }

    // ------------------------------------------------------------------------------------------------ the panel

    private void start(CoverageReport report) {
        sb.append("<section class=\"cu-start\">\n<div class=\"cu-ring-box\">");
        Optional<Count> ins = report.counters().count(Counter.INSTRUCTION).filter(c -> c.total() > 0);
        if (ins.isPresent()) {
            long tenths = tenths(ins.get());
            sb.append("<svg class=\"cu-ring\" viewBox=\"0 0 36 36\" width=\"84\" height=\"84\" role=\"img\" aria-label=\"")
                .append(pct1(ins.get())).append(" % of the instructions covered\">")
                .append("<circle cx=\"18\" cy=\"18\" r=\"15.9155\" fill=\"none\" stroke=\"#ffd8d3\" stroke-width=\"3.6\"/>")
                .append("<circle cx=\"18\" cy=\"18\" r=\"15.9155\" fill=\"none\" stroke=\"#").append(Range.of(tenths / 10.0).color())
                .append("\" stroke-width=\"3.6\" stroke-dasharray=\"").append(tenths / 10).append('.').append(tenths % 10)
                .append(" 100\" transform=\"rotate(-90 18 18)\"/>")
                .append("<text x=\"18\" y=\"20.5\" text-anchor=\"middle\" font-size=\"7.5\" font-weight=\"600\" fill=\"#1f2328\">")
                .append(pct0(ins.get())).append(" %</text></svg>");
        }
        sb.append("<p>").append(report.packages().stream().mapToInt(p -> p.files().size()).sum()).append(" files in ")
            .append(report.packages().size()).append(report.packages().size() == 1 ? " package" : " packages")
            .append(ins.map(c -> ", " + pct1(c) + " % of the instructions covered").orElse("")).append(".</p></div>\n");
        List<SourceFile> worst = report.packages().stream().flatMap(p -> p.files().stream())
            .filter(f -> missed(f.counters(), Counter.LINE) > 0)
            .sorted(Comparator.comparingLong((SourceFile f) -> missed(f.counters(), Counter.LINE)).reversed()
                .thenComparing(SourceFile::path))
            .limit(10).toList();
        if (worst.isEmpty()) {
            sb.append("<p class=\"cu-hint\">No file misses a line.</p>\n");
        } else {
            sb.append("<h2>The ").append(worst.size() == 1 ? "file" : worst.size() + " files")
                .append(" with the most missed lines</h2>\n<ol class=\"cu-worst\">\n");
            for (SourceFile f : worst) {
                sb.append("<li><a href=\"#f-").append(esc(f.path())).append("\" title=\"").append(esc(f.path()))
                    .append("\">").append(esc(f.name())).append("</a> <span class=\"cu-hint\">")
                    .append(esc(f.pkg().replace('/', '.'))).append("</span> <span class=\"cu-missed\">")
                    .append(missed(f.counters(), Counter.LINE)).append(" missed</span></li>\n");
            }
            sb.append("</ol>\n");
        }
        sb.append("<p class=\"cu-hint\">A file opens by its name in the tree; the rest of its row opens its methods.</p>\n")
            .append("</section>\n");
    }

    /**
     * A package of the address, on the right (its row in the tree is marked): its numbers as boxes, then its
     * sub-packages (with everything below them) and its own files, the most missed lines first, each with a link.
     */
    private void pkgView(Pkg pkg, List<Pkg> all) {
        String prefix = pkg.name().isEmpty() ? "" : pkg.name() + "/";
        List<Pkg> below = all.stream().filter(p -> !p.name().isEmpty() && !p.name().equals(pkg.name())
            && p.name().startsWith(prefix)).toList();
        // the direct sub-packages: no other package below this one lies between
        List<Pkg> subs = pkg.name().isEmpty() ? List.of() : below.stream()
            .filter(p -> below.stream().noneMatch(q -> p.name().startsWith(q.name() + "/"))).toList();
        sb.append("<section class=\"cu-pkgv\" id=\"").append(esc("v-" + pkg.name())).append("\">\n")
            .append("<header class=\"cu-pane-head\"><div class=\"cu-pane-title\" title=\"")
            .append(esc(pkg.name().isEmpty() ? "(the default package)" : pkg.dotted())).append("\"><span class=\"cu-kind\">package</span> <b>")
            .append(esc(pkg.name().isEmpty() ? "(the default package)" : pkg.dotted())).append("</b> <span class=\"cu-hint\">")
            .append(pkg.files().size()).append(pkg.files().size() == 1 ? " file" : " files");
        if (!subs.isEmpty()) {
            sb.append(", ").append(subs.size()).append(subs.size() == 1 ? " sub-package" : " sub-packages");
        }
        sb.append("</span></div>\n");
        minis(pkg.counters());
        sb.append("</header>\n");
        if (subs.isEmpty() && pkg.files().isEmpty()) {
            sb.append("<p class=\"cu-hint\">No files of its own.</p>\n</section>\n");
            return;
        }
        sb.append("<div class=\"cu-pkgv-files\">\n<div class=\"cu-row cu-th\"><span class=\"cu-name\">")
            .append(subs.isEmpty() ? "file" : "sub-package or file").append("</span>")
            .append("<span class=\"cu-c cu-ins\">instructions</span><span class=\"cu-c cu-br\">branches</span>")
            .append("<span class=\"cu-c cu-ln\">missed lines</span><span class=\"cu-c cu-mt\">missed methods</span></div>\n");
        for (Pkg sub : subs) {
            Map<Counter, long[]> sums = new EnumMap<>(Counter.class);
            all.stream().filter(p -> p.name().equals(sub.name()) || p.name().startsWith(sub.name() + "/"))
                .forEach(p -> p.counters().counters().forEach((counter, count) -> {
                    long[] sum = sums.computeIfAbsent(counter, k -> new long[2]);
                    sum[0] += count.missed();
                    sum[1] += count.covered();
                }));
            Map<Counter, Count> counts = new EnumMap<>(Counter.class);
            sums.forEach((counter, sum) -> counts.put(counter, new Count(sum[0], sum[1])));
            sb.append("<div class=\"cu-row cu-pkgv-sub\">");
            name("#p-" + sub.name(), ICON_DIR, sub.name().substring(prefix.length()).replace('/', '.'), sub.dotted());
            cells(new Coverage(counts));
            sb.append("</div>\n");
        }
        List<SourceFile> files = pkg.files().stream()
            .sorted(Comparator.comparingLong((SourceFile f) -> missed(f.counters(), Counter.LINE)).reversed()
                .thenComparing(SourceFile::name))
            .toList();
        for (SourceFile file : files) {
            sb.append("<div class=\"cu-row\">");
            name("#f-" + file.path(), ICON_FILE, file.name(), file.path());
            cells(file.counters());
            sb.append("</div>\n");
        }
        sb.append("</div>\n<p class=\"cu-hint\">The numbers above are those of the package's own files; a sub-package counts ")
            .append("everything below it. The most missed lines come first.</p>\n</section>\n");
    }

    /** the numbers of the right pane in one compact line: a label, the percent, a short bar, covered of all */
    private void minis(Coverage counters) {
        sb.append("<div class=\"cu-minis\">");
        for (Counter counter : List.of(Counter.INSTRUCTION, Counter.BRANCH, Counter.LINE, Counter.METHOD)) {
            Optional<Count> count = counters.count(counter).filter(c -> c.total() > 0);
            sb.append("<span class=\"cu-mini\"><span class=\"cu-mini-l\">").append(label(counter).toLowerCase(Locale.ROOT))
                .append("</span> ");
            if (count.isPresent()) {
                Count c = count.get();
                sb.append("<b>").append(pct1(c)).append(" %</b>");
                bar(c, "40");
                sb.append("<span class=\"cu-mini-of\">").append(c.covered()).append(" of ").append(c.total()).append("</span>");
            } else {
                sb.append("<b>–</b>");
            }
            sb.append("</span>");
        }
        sb.append("</div>\n");
    }

    private void source(Pkg pkg, SourceFile file) {
        String id = "f-" + file.path();
        sb.append("<section class=\"cu-src\" id=\"").append(esc(id)).append("\">\n<header class=\"cu-src-head cu-pane-head\">")
            .append("<div class=\"cu-pane-title\" title=\"").append(esc(file.path())).append("\"><a class=\"cu-back\" href=\"#").append(esc("t-" + file.path())).append("\">← tree</a> ")
            .append("<span class=\"cu-kind\">file</span> <span class=\"cu-path\"><a href=\"#").append(esc("p-" + pkg.name())).append("\">")
            .append(esc(pkg.name().isEmpty() ? "(the default package)" : pkg.dotted())).append("</a> / <b>")
            .append(esc(file.name())).append("</b></span></div>\n");
        minis(file.counters());
        List<Method> missed = file.methods().stream()
            .filter(m -> missed(m.counters(), Counter.INSTRUCTION) > 0 || missed(m.counters(), Counter.BRANCH) > 0)
            .toList();
        if (!missed.isEmpty()) {
            sb.append("<p class=\"cu-methods\">Missing something: ");
            String comma = "";
            for (Method m : missed) {
                sb.append(comma).append("<a href=\"#").append(esc(id)).append("-L").append(m.line()).append("\">")
                    .append(esc(shortName(m))).append("</a>");
                comma = ", ";
            }
            sb.append("</p>\n");
        }
        sb.append("</header>\n");
        Optional<Path> found = sourceDirs.stream().map(dir -> dir.resolve(file.path())).filter(Files::isRegularFile).findFirst();
        if (found.isEmpty()) {
            sb.append("<p class=\"cu-hint\">The source of this file was not found.</p>\n</section>\n");
            return;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(found.get(), StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read " + found.get(), ioEx);
        }
        // the missed blocks: lines that miss something, not broken by lines without code
        List<int[]> blocks = new ArrayList<>();
        int[] open = null;
        for (Map.Entry<Integer, Line> e : file.lines().entrySet()) {
            if (e.getKey() > lines.size()) {
                break;
            }
            if (e.getValue().state().equals("fc")) {
                open = null;
            } else if (open == null) {
                open = new int[] {e.getKey(), e.getKey()};
                blocks.add(open);
            } else {
                open[1] = e.getKey();
            }
        }
        Map<Integer, Integer> next = new TreeMap<>();
        for (int i = 0; i + 1 < blocks.size(); i++) {
            next.put(blocks.get(i)[0], blocks.get(i + 1)[0]);
        }
        sb.append("<div class=\"cu-code-box\">\n<pre class=\"cu-code\">");
        for (int nr = 1; nr <= lines.size(); nr++) {
            Line line = file.lines().get(nr);
            String code = esc(lines.get(nr - 1).replace("\t", "    "));
            if (line == null) {
                sb.append("<span>").append(code).append("</span>");
                continue;
            }
            sb.append("<span class=\"").append(line.state()).append("\" id=\"").append(esc(id)).append("-L").append(nr).append('"');
            if (!line.branches().isEmpty()) {
                // a line with branches: what is missed written at its end, a quiet mark when nothing is
                sb.append(" data-br=\"").append(line.mb() > 0 ? line.branches() : "").append('"')
                    .append(" title=\"").append(line.branches()).append('"');
            }
            sb.append(">").append(code);
            Integer to = next.get(nr);
            if (to != null) {
                sb.append("<a class=\"cu-next\" href=\"#").append(esc(id)).append("-L").append(to)
                    .append("\" title=\"the next missed block, line ").append(to).append("\">↓ ").append(to).append("</a>");
            }
            sb.append("</span>");
        }
        sb.append("</pre>\n");
        if (!blocks.isEmpty()) {
            int n = Math.max(lines.size(), 1);
            double min = n / 120.0;
            sb.append("<svg class=\"cu-strip\" viewBox=\"0 0 1 ").append(n).append("\" preserveAspectRatio=\"none\"")
                .append(" role=\"img\" aria-label=\"where the missed blocks are\">");
            for (int[] b : blocks) {
                double h = Math.max(b[1] - b[0] + 1, min);
                sb.append("<a href=\"#").append(esc(id)).append("-L").append(b[0]).append("\"><title>lines ").append(b[0])
                    .append(b[1] > b[0] ? "–" + b[1] : "").append("</title><rect x=\"0\" y=\"").append(b[0] - 1)
                    .append("\" width=\"1\" height=\"").append(String.format(Locale.ROOT, "%.2f", h))
                    .append("\" fill=\"#cf222e\"/></a>");
            }
            sb.append("</svg>\n");
        }
        sb.append("</div>\n</section>\n");
    }

    // ------------------------------------------------------------------------------------------------ helpers

    /**
     * @param m a method
     * @return its name for a row: {@code div(int, int)}, the constructor by the name of its class, {@code static {}},
     *     {@code a lambda in div}; the parameters are those of the descriptor, without generic types
     */
    static String methodName(Method m) {
        String name = shortName(m);
        if (m.name().startsWith("lambda$") || m.name().equals("<clinit>")) {
            return name;
        }
        return name + "(" + String.join(", ", params(m.desc())) + ")";
    }

    private static String shortName(Method m) {
        String cls = m.className().substring(m.className().lastIndexOf('/') + 1);
        return m.name().equals("<init>") ? cls.substring(cls.lastIndexOf('$') + 1)
            : m.name().equals("<clinit>") ? "static {}"
            : m.name().startsWith("lambda$") && m.name().split("\\$").length > 1 ? "a lambda in " + m.name().split("\\$")[1]
            : m.name();
    }

    /**
     * @param desc like {@code (ILjava/lang/String;[J)V}
     * @return like {@code int, String, long[]}
     */
    static List<String> params(String desc) {
        List<String> list = new ArrayList<>();
        int i = desc.indexOf('(') + 1;
        int end = desc.indexOf(')');
        if (i <= 0 || end < i) {
            return list;
        }
        while (i < end) {
            int dims = 0;
            while (desc.charAt(i) == '[') {
                dims++;
                i++;
            }
            String type;
            char c = desc.charAt(i);
            if (c == 'L') {
                int semi = desc.indexOf(';', i);
                String full = desc.substring(i + 1, semi);
                type = full.substring(full.lastIndexOf('/') + 1).replace('$', '.');
                i = semi + 1;
            } else {
                type = switch (c) {
                    case 'B' -> "byte";
                    case 'C' -> "char";
                    case 'D' -> "double";
                    case 'F' -> "float";
                    case 'I' -> "int";
                    case 'J' -> "long";
                    case 'S' -> "short";
                    case 'Z' -> "boolean";
                    default -> String.valueOf(c);
                };
                i++;
            }
            list.add(type + "[]".repeat(dims));
        }
        return list;
    }

    /** @return the percent in tenths, rounded down: 99.96 % is 999, never 1000 while something is missed */
    static long tenths(Count c) {
        return c.total() == 0 ? 0 : c.covered() * 1000 / c.total();
    }

    /** @return like {@code 99.9}, rounded down */
    static String pct1(Count c) {
        long t = tenths(c);
        return t / 10 + "." + t % 10;
    }

    /** @return like {@code 99}, rounded down */
    static String pct0(Count c) {
        return String.valueOf(c.total() == 0 ? 0 : c.covered() * 100 / c.total());
    }

    private static String rangeClass(Count c) {
        return "r-" + Range.of(tenths(c) / 10.0).name().toLowerCase(Locale.ROOT);
    }

    private static long missed(Coverage counters, Counter counter) {
        return counters.count(counter).map(Count::missed).orElse(0L);
    }

    private static boolean complete(Coverage counters) {
        return TOTALS.stream().allMatch(c -> missed(counters, c) == 0);
    }

    private static String cssString(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20 || c == 0x7f) {
                out.append('\\').append(Integer.toHexString(c)).append(' ');
            } else {
                out.append(c);
            }
        }
        return out.append('"').toString();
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
        /* the coverage report of cu-reports (org.krmdemo.badges.report.CoverageReportPage): one look, light */
        :root { color-scheme: only light;
          --bg: #ffffff; --fg: #1f2328; --mute: #656d76; --line: #d0d7de; --box: #f6f8fa; --link: #0969da;
          --cov: #2da44e; --miss: #cf222e; --fc: #eefbf1; --pc: #fff7dd; --nc: #ffeceb; --brk: #9a6700;
          --hover: #f3f6f9; --sel: #ddf4ff; --row: 1.9em;
          --pkg: #eef3f9; --pkg-hover: #e1eaf4; }
        body { margin: 0; background: var(--bg); color: var(--fg);
          font: 15px/1.45 system-ui, -apple-system, "Segoe UI", Roboto, Helvetica, Arial, sans-serif; }
        body > input[type="checkbox"] { position: absolute; opacity: 0; pointer-events: none; }
        /* the whole width of the window, with the side margins of the krm-demo.org header (added on GitHub Pages),
           whose edges line up with the report's */
        .krm-head { --krm-head-width: none; }
        .cu-report { margin: 0; padding: 12px 1.25rem 20px; overflow-wrap: anywhere; }
        h1 { font-size: 1.5em; margin: .2em 0 .4em; } h2 { font-size: 1.05em; margin: 1.2em 0 .4em; }
        a { color: var(--link); text-decoration: none; } a:hover { text-decoration: underline; }
        .cu-totals { display: flex; flex-wrap: wrap; gap: 10px; }
        .cu-total { flex: 1 1 130px; border: 1px solid var(--line); border-radius: 8px; padding: 6px 12px; min-width: 0; }
        .cu-label, .cu-of, .cu-hint { color: var(--mute); font-size: .85em; }
        .cu-pct { font-size: 1.4em; font-weight: 600; }
        .cu-total .cu-bar { display: block; width: 100%; margin: 4px 0; }
        .cu-bar { display: inline-block; height: 8px; border-radius: 4px; overflow: hidden; background: var(--cov);
          vertical-align: middle; flex: none; }
        .cu-opts { margin: 12px 0 10px; display: flex; flex-wrap: wrap; gap: 6px; align-items: center; }
        .cu-opts label { display: inline-block; padding: 2px 12px; border: 1px solid var(--line);
          border-radius: 14px; cursor: pointer; user-select: none; }
        .cu-opts .cu-opt-all { display: none; }
        #cu-every-source:checked ~ main label[for="cu-every-source"], #cu-only-missed:checked ~ main label[for="cu-only-missed"],
        #cu-all-open:checked ~ main label[for="cu-all-open"] { background: var(--fg); color: var(--bg); border-color: var(--fg); }
        #cu-every-source:focus-visible ~ main label[for="cu-every-source"], #cu-only-missed:focus-visible ~ main label[for="cu-only-missed"],
        #cu-all-open:focus-visible ~ main label[for="cu-all-open"] { outline: 2px solid var(--link); }
        #cu-only-missed:checked ~ main .cu-complete { display: none; }
        .cu-key span { padding: 1px 6px; border-radius: 3px; font-size: .85em; }
        .cu-key { margin-left: 6px; }
        .cu-key .fc { background: #dafbe1; } .cu-key .pc { background: #fff1c2; } .cu-key .nc { background: #ffd8d3; }
        .cu-key .cu-k-pkg { background: var(--pkg); font-weight: 600; border: 1px solid var(--line); }
        .cu-missed { color: var(--miss); }

        /* the tree */
        .cu-split { display: grid; grid-template-columns: minmax(0, 1fr); border-top: 1px solid var(--line); }
        .cu-tree { min-width: 0; font-size: .92em; padding-bottom: 12px; }
        .cu-row { display: grid; grid-template-columns: 1.1em minmax(0, 1fr) 8.2em 4.6em 6.4em 8.2em;
          align-items: center; column-gap: 6px; min-height: var(--row); padding-right: 6px; border-radius: 4px; }
        .cu-row::before { content: ""; color: var(--mute); font-size: .8em; text-align: center; }
        summary.cu-row { cursor: pointer; list-style: none; }
        summary.cu-row::-webkit-details-marker { display: none; }
        summary.cu-row::before { content: "▸"; }
        details[open] > summary.cu-row::before { content: "▾"; }
        .cu-row:hover { background: var(--hover); }
        summary.cu-row:focus-visible { outline: 2px solid var(--link); outline-offset: -2px; }
        /* the headings in a smaller font, their columns in the font of the rows (em), so both line up; the columns
           fit "missed methods" also in the wider fonts of Linux (108 px there, 95 on macOS) */
        .cu-th { position: sticky; top: 0; z-index: 2; background: var(--bg); color: var(--mute); font-weight: 600;
          line-height: 1.2; border-bottom: 1px solid var(--line); padding-top: 4px; padding-bottom: 4px; }
        .cu-th:hover { background: var(--bg); }
        .cu-th > * { font-size: .85em; }
        .cu-th .cu-c { white-space: nowrap; overflow-wrap: normal; }
        .cu-name { display: flex; align-items: center; gap: 5px; min-width: 0; overflow: hidden; }
        .cu-label-t { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; min-width: 0; }
        span.cu-name { color: var(--fg); }
        .cu-i { flex: none; fill: #8c959f; }
        .cu-root > summary .cu-i { fill: #8250df; } .cu-dir > summary .cu-i { fill: #54aeff; }
        .cu-file > summary .cu-i { fill: #8c959f; } .cu-cls > summary .cu-i { fill: #bf8700; } .cu-m .cu-i { fill: #a475f9; }
        .cu-root > summary { font-weight: 600; }
        /* a package: a tinted row and a bold name; a class stays white; a method is lighter (the icons differ too) */
        .cu-dir > summary.cu-row { background: var(--pkg); margin-bottom: 1px; }
        .cu-dir > summary.cu-row:hover { background: var(--pkg-hover); }
        .cu-dir > summary .cu-label-t { font-weight: 600; }
        .cu-m .cu-label-t { color: var(--mute); }
        .cu-m a.cu-name:hover .cu-label-t { color: var(--link); }
        .cu-c { display: flex; justify-content: flex-end; align-items: center; gap: 5px; white-space: nowrap;
          min-width: 0; text-align: right; font-variant-numeric: tabular-nums; }
        .cu-n { white-space: nowrap; flex: none; }
        .cu-pc { display: inline-block; min-width: 3.1em; padding: 0 4px; border-radius: 3px; font-weight: 600; text-align: right; }
        .r-good { background: #4c1; } .r-acceptable { background: #a3c51c; } .r-medium { background: #dfb317; }
        .r-low { background: #e05d44; } .r-unknown { background: #9f9f9f; }
        .cu-zero, .cu-none { color: var(--mute); }
        /* the numbers show what is part of what: the module's and a package's bold on a tinted row, a file's
           plain, a class's and a method's smaller, lighter, with thinner bars and set in from the right edge */
        .cu-root > summary .cu-n { font-weight: 700; }
        .cu-dir > summary .cu-n, .cu-pkgv-sub .cu-n { font-weight: 600; }
        .cu-root > summary .cu-pc, .cu-dir > summary .cu-pc, .cu-pkgv-sub .cu-pc { font-weight: 700; }
        .cu-dir > summary .cu-bar, .cu-pkgv-sub .cu-bar { height: 9px; }
        .cu-file > summary .cu-n:not(.cu-pc) { font-weight: 400; }
        .cu-file > summary .cu-bar { height: 7px; }
        .cu-cls > summary .cu-c, .cu-m .cu-c { font-size: .86em; padding-right: .6em; }
        .cu-cls > summary .cu-n:not(.cu-missed):not(.cu-pc), .cu-m .cu-n:not(.cu-missed):not(.cu-pc) { color: var(--mute); }
        .cu-cls > summary .cu-pc, .cu-m .cu-pc { font-weight: 500; }
        .cu-cls > summary .cu-bar, .cu-m .cu-bar { height: 4px; }
        .cu-kids { margin-left: .5em; padding-left: .45em; border-left: 1px solid var(--line); }
        /* a package merged into a row: its address scrolls to the row and marks it */
        .cu-anchor { position: absolute; width: 0; height: 0; overflow: hidden; scroll-margin-top: 3em; }
        .cu-node:target > summary, .cu-dir:has(> summary > .cu-anchor:target) > summary { box-shadow: inset 0 0 0 2px var(--link); }
        .cu-node, .cu-src > header, pre.cu-code > span { scroll-margin-top: 3em; }
        @supports selector(::details-content) {
          .cu-opts .cu-opt-all { display: inline-block; }
          #cu-all-open:checked ~ main details.cu-dir::details-content { content-visibility: visible; display: block; }
          #cu-all-open:checked ~ main details.cu-dir > summary.cu-row::before { content: "▾"; }
        }

        /* the panel */
        .cu-panel { min-width: 0; }
        .cu-start { padding: 10px 4px 16px; }
        .cu-ring-box { display: flex; align-items: center; gap: 14px; }
        .cu-ring { flex: none; }
        .cu-worst { padding-left: 1.6em; margin: 0; } .cu-worst li { margin: 2px 0; }
        .cu-src, .cu-pkgv { display: none; }
        .cu-pkgv { padding: 10px 4px 16px; }
        .cu-pkgv-files { font-size: .92em; max-width: 60em; margin-top: 14px; }
        .cu-pkgv-sub { background: var(--pkg); margin-bottom: 1px; }
        .cu-pkgv-sub .cu-label-t, .cu-dir > summary a.cu-name .cu-label-t { font-weight: 600; }
        .cu-pkgv-sub .cu-i { fill: #54aeff; }
        .cu-dir > summary a.cu-name { color: var(--fg); }
        .cu-dir > summary a.cu-name:hover .cu-label-t { color: var(--link); text-decoration: underline; }
        main:has(.cu-tree .cu-dir:not(.cu-root):target, .cu-tree .cu-anchor:target) .cu-start { display: none; }
        .cu-src:target, .cu-src:has(:target), #cu-every-source:checked ~ main .cu-src { display: block; }
        .cu-panel:has(.cu-src:target, .cu-src :target) > .cu-start { display: none; }
        .cu-src-head { position: sticky; top: 0; z-index: 2; background: var(--bg); padding: 8px 4px 6px;
          border-bottom: 1px solid var(--line); }
        /* the header of the right pane (a package, a file): one compact tinted bar, not the boxes of the page */
        .cu-pane-head { background: var(--box); border: 1px solid var(--line); border-left: 4px solid var(--link);
          border-radius: 6px; padding: 6px 10px; font-size: .92em; }
        .cu-pane-title { line-height: 1.5; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
        .cu-kind { display: inline-block; font-size: .72em; font-weight: 600; letter-spacing: .06em; text-transform: uppercase;
          color: var(--mute); background: var(--bg); border: 1px solid var(--line); border-radius: 3px; padding: 0 5px;
          vertical-align: 1px; margin-right: 2px; }
        .cu-minis { display: flex; flex-wrap: wrap; gap: 2px 18px; margin-top: 3px; }
        .cu-mini { display: inline-flex; align-items: center; gap: 5px; white-space: nowrap; }
        .cu-mini-l, .cu-mini-of { color: var(--mute); font-size: .88em; }
        .cu-mini .cu-bar { height: 6px; }
        .cu-back { margin-right: 6px; white-space: nowrap; }
        .cu-methods { font-size: .88em; margin: 4px 0 0; }
        .cu-code-box { display: grid; grid-template-columns: minmax(0, 1fr) 10px; gap: 4px; margin: 6px 0 12px; }
        .cu-strip { position: sticky; top: 7em; width: 10px; height: calc(100vh - 9em); max-height: 100%;
          background: var(--box); border: 1px solid var(--line); border-radius: 3px; box-sizing: border-box; }
        pre.cu-code { counter-reset: ln; background: var(--bg); border: 1px solid var(--line); border-radius: 6px;
          padding: 6px 0; overflow: auto; margin: 0; overflow-wrap: normal;
          font: 12.5px/1.45 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }
        pre.cu-code > span { display: block; min-height: 1.45em; padding-right: 12px; counter-increment: ln; width: max-content; min-width: 100%; box-sizing: border-box; }
        pre.cu-code > span::before { content: counter(ln); display: inline-block; width: 4em; padding-right: .8em; margin-right: .6em;
          text-align: right; color: var(--mute); user-select: none; border-right: 3px solid transparent; }
        pre.cu-code > span.fc { background: var(--fc); } pre.cu-code > span.fc::before { border-right-color: var(--cov); }
        pre.cu-code > span.pc { background: var(--pc); } pre.cu-code > span.pc::before { border-right-color: #d4a72c; }
        pre.cu-code > span.nc { background: var(--nc); } pre.cu-code > span.nc::before { border-right-color: var(--miss); }
        pre.cu-code > span[data-br]::after { content: "  ◆ " attr(data-br); color: var(--brk); font-style: italic; }
        pre.cu-code > span[data-br=""]::after { content: "  ◆"; color: var(--mute); font-style: normal; }
        pre.cu-code > span:target { outline: 2px solid var(--link); outline-offset: -2px; }
        .cu-next { margin-left: 1.5em; font-size: .9em; user-select: none; }

        /* from 900 pixels: the page is one window high and never scrolls, so a link never moves the header; below
           the header the two panes side by side, each scrolling on its own, the border dragged (resize: CSS only).
           The tree is as wide as its widest row (--cu-names, set per report, plus the numbers), at most half the
           window; a longer name is cut with "…" and shown whole on hover. The source gets the rest. */
        @media (min-width: 900px) {
          body { display: flex; flex-direction: column; height: 100vh; height: 100dvh; }
          .krm-head, .cu-head { flex: none; }
          .cu-report { flex: 1 1 auto; min-height: 0; display: flex; flex-direction: column; box-sizing: border-box; }
          .cu-split { flex: 1 1 0; min-height: 18rem; grid-template-columns: auto minmax(0, 1fr);
            grid-template-rows: minmax(0, 1fr); }
          .cu-tree { --cu-numbers: calc(27.4em + 30px); box-sizing: border-box;
            width: min(calc(var(--cu-names, 16em) + 1.1em + 19px + var(--cu-numbers) + 6px + 4px + 16px), 50vw);
            min-width: 300px; max-width: 80vw; overflow: auto; resize: horizontal;
            border-right: 1px solid var(--line); padding-right: 4px; }
          .cu-panel { overflow: auto; padding-left: 14px; container-type: size; }
          .cu-back { display: none; }
          /* one source: its title stays where it is and only the code scrolls, so a line of the address is never
             under the title */
          #cu-every-source:not(:checked) ~ main .cu-src:is(:target, :has(:target)) {
            display: flex; flex-direction: column; height: 100%; }
          #cu-every-source:not(:checked) ~ main .cu-src-head { position: static; flex: none; max-height: 40%; overflow: auto; }
          #cu-every-source:not(:checked) ~ main .cu-code-box { flex: 1 1 0; min-height: 0;
            grid-template-rows: minmax(0, 1fr); margin-bottom: 0; }
          #cu-every-source:not(:checked) ~ main .cu-strip { position: static; height: 100%; }
          /* every source: one under the other, the title of each above its code */
          #cu-every-source:checked ~ main pre.cu-code > span { scroll-margin-top: 10em; }
          #cu-every-source:checked ~ main .cu-strip { top: 6.5em; height: calc(100cqh - 7.5em); }
        }
        /* a narrow desktop: the tree is narrow too, so its rows keep the bar and the percents only */
        @media (min-width: 900px) and (max-width: 1279.98px) {
          .cu-row { grid-template-columns: 1.1em minmax(0, 1fr) 8.2em 4.6em; }
          .cu-tree { --cu-numbers: calc(12.8em + 18px); }
          .cu-ln, .cu-mt { display: none; }
        }
        /* below 1280 pixels the header of the right pane keeps the percents and the bars, not the counts */
        @media (max-width: 1279.98px) {
          .cu-mini-of { display: none; }
          .cu-mini { white-space: normal; flex-wrap: wrap; }
        }
        /* a phone: the tree fills the width with name, bar and percent; an open source covers the screen */
        @media (max-width: 899.98px) {
          .cu-report { padding: 10px 1.25rem 16px; }
          h1 { font-size: 1.25em; }
          .cu-row { grid-template-columns: 1em minmax(0, 1fr) 7.6em; }
          .cu-br, .cu-ln, .cu-mt { display: none; }
          .cu-kids { margin-left: .35em; padding-left: .3em; }
          .cu-panel:has(.cu-src:target, .cu-src :target) { position: fixed; inset: 0; z-index: 10; overflow: auto;
            background: var(--bg); padding: 0 8px; }
          .cu-strip { display: none; } .cu-code-box { grid-template-columns: minmax(0, 1fr); }
          .cu-src-head { position: static; }
          pre.cu-code > span::before { width: 3em; }
        }
        /* a phone like the header: smaller side margins */
        @media (max-width: 40rem) {
          .cu-report { padding-left: 1rem; padding-right: 1rem; }
        }
        """;
}
