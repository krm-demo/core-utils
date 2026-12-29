package org.krmdemo.badges.report;

import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * A <a href="https://www.jacoco.org/jacoco/">JaCoCo</a> XML report down to its lines: the totals, each package, each
 * source file with its methods and the coverage of each line (instructions and branches).
 *
 * @param name     the name of the report (the module)
 * @param counters the totals
 * @param packages the packages, as in the report
 */
public record CoverageReport(String name, Coverage counters, List<Pkg> packages) {

    /**
     * @param name     like {@code org/krmdemo/core}
     * @param counters the totals of the package
     * @param files    its source files
     */
    public record Pkg(String name, Coverage counters, List<SourceFile> files) {

        /** @return the name with dots */
        public String dotted() {
            return name.replace('/', '.');
        }
    }

    /**
     * @param pkg      the package, like {@code org/krmdemo/core}
     * @param name     like {@code Strings.java}
     * @param counters the totals of the file
     * @param methods  its methods, in the order of their lines
     * @param classes  its classes (nested ones too), with their own counters, in the order of their first lines
     * @param lines    the lines that have code, by number
     */
    public record SourceFile(String pkg, String name, Coverage counters, List<Method> methods, List<Cls> classes,
                             SortedMap<Integer, Line> lines) {

        /** @return like {@code org/krmdemo/core/Strings.java} */
        public String path() {
            return pkg.isEmpty() ? name : pkg + "/" + name;
        }
    }

    /**
     * A class with JaCoCo's own counters: the lines of a class are not the sum of its methods.
     *
     * @param name     like {@code org/krmdemo/core/Strings$Inner}
     * @param counters its totals
     * @param methods  its methods, in the order of their lines
     */
    public record Cls(String name, Coverage counters, List<Method> methods) {

        /** @return the name without its package, nested classes after a dot: {@code Strings.Inner} */
        public String simpleName() {
            return name.substring(name.lastIndexOf('/') + 1).replace('$', '.');
        }

        /** @return the first line of its methods, or {@link Integer#MAX_VALUE} without any */
        public int line() {
            return methods.stream().mapToInt(Method::line).filter(l -> l > 0).min().orElse(Integer.MAX_VALUE);
        }
    }

    /**
     * @param className the class, like {@code org/krmdemo/core/Strings$Inner}
     * @param name      the method, {@code <init>} for a constructor
     * @param desc      its descriptor
     * @param line      its first line, or 0
     * @param counters  its totals
     */
    public record Method(String className, String name, String desc, int line, Coverage counters) {
    }

    /**
     * @param mi missed instructions
     * @param ci covered instructions
     * @param mb missed branches
     * @param cb covered branches
     */
    public record Line(int mi, int ci, int mb, int cb) {

        /** @return {@code nc} not covered, {@code pc} partly, {@code fc} fully */
        public String state() {
            if (ci == 0 && mi > 0) {
                return "nc";
            }
            return mi > 0 || mb > 0 ? "pc" : "fc";
        }

        /** @return like {@code 1 of 4 branches missed}, or empty without branches */
        public String branches() {
            int all = mb + cb;
            if (all == 0) {
                return "";
            }
            return mb == 0 ? "all " + all + " branches covered" : mb + " of " + all + " branches missed";
        }
    }

    /**
     * @param jacocoXml the report
     * @return the report down to its lines
     */
    public static CoverageReport read(Path jacocoXml) {
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            doc = factory.newDocumentBuilder().parse(jacocoXml.toFile());
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read the JaCoCo report " + jacocoXml, ioEx);
        } catch (Exception ex) {
            throw new IllegalArgumentException("not a JaCoCo XML report: " + jacocoXml, ex);
        }
        Element report = doc.getDocumentElement();
        List<Pkg> packages = new ArrayList<>();
        for (Element pkg : children(report, "package")) {
            String pkgName = pkg.getAttribute("name");
            Map<String, List<Method>> methods = new TreeMap<>();
            Map<String, List<Cls>> classes = new TreeMap<>();
            for (Element cls : children(pkg, "class")) {
                String file = cls.getAttribute("sourcefilename");
                List<Method> own = new ArrayList<>();
                for (Element m : children(cls, "method")) {
                    String line = m.getAttribute("line");
                    own.add(new Method(cls.getAttribute("name"), m.getAttribute("name"), m.getAttribute("desc"),
                        line.isEmpty() ? 0 : Integer.parseInt(line), counters(m)));
                }
                own.sort((a, b) -> Integer.compare(a.line(), b.line()));
                methods.computeIfAbsent(file, k -> new ArrayList<>()).addAll(own);
                classes.computeIfAbsent(file, k -> new ArrayList<>())
                    .add(new Cls(cls.getAttribute("name"), counters(cls), List.copyOf(own)));
            }
            List<SourceFile> files = new ArrayList<>();
            for (Element sf : children(pkg, "sourcefile")) {
                SortedMap<Integer, Line> lines = new TreeMap<>();
                for (Element l : children(sf, "line")) {
                    lines.put(Integer.parseInt(l.getAttribute("nr")), new Line(num(l, "mi"), num(l, "ci"),
                        num(l, "mb"), num(l, "cb")));
                }
                List<Method> ms = new ArrayList<>(methods.getOrDefault(sf.getAttribute("name"), List.of()));
                ms.sort((a, b) -> Integer.compare(a.line(), b.line()));
                List<Cls> cs = new ArrayList<>(classes.getOrDefault(sf.getAttribute("name"), List.of()));
                cs.sort((a, b) -> a.line() != b.line() ? Integer.compare(a.line(), b.line()) : a.name().compareTo(b.name()));
                files.add(new SourceFile(pkgName, sf.getAttribute("name"), counters(sf), List.copyOf(ms),
                    List.copyOf(cs), Collections.unmodifiableSortedMap(lines)));
            }
            files.sort((a, b) -> a.name().compareTo(b.name()));
            packages.add(new Pkg(pkgName, counters(pkg), List.copyOf(files)));
        }
        packages.sort((a, b) -> a.name().compareTo(b.name()));
        return new CoverageReport(report.getAttribute("name"), counters(report), List.copyOf(packages));
    }

    private static Coverage counters(Element el) {
        Map<Counter, Count> map = new EnumMap<>(Counter.class);
        for (Element c : children(el, "counter")) {
            map.put(Counter.valueOf(c.getAttribute("type")),
                new Count(Long.parseLong(c.getAttribute("missed")), Long.parseLong(c.getAttribute("covered"))));
        }
        return new Coverage(map);
    }

    private static int num(Element el, String attr) {
        String v = el.getAttribute(attr);
        return v.isEmpty() ? 0 : Integer.parseInt(v);
    }

    private static List<Element> children(Element parent, String tag) {
        List<Element> list = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element el && el.getTagName().equals(tag)) {
                list.add(el);
            }
        }
        return list;
    }
}
