package org.krmdemo.thtool.jacoco;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

/**
 * The coverage of a JaCoCo XML report as one tree: the report, its groups (in a report of several modules),
 * the packages nested by their names, the classes and their methods, each with all its counters.
 * Built by {@link #fromXml(Path)}; rendered as a single page by {@code th-tool example jacoco-coverage}.
 * <p>
 * Packages are nested like directories: {@code org/krmdemo/core/collect} is in {@code org/krmdemo/core}.
 * A package that has no classes of its own and only one sub-package is shown together with it
 * ({@code org.krmdemo.core} instead of three levels {@code org}, {@code krmdemo}, {@code core}).
 * The counters of a package are those of all its classes and sub-packages.
 * <p>
 * Every node knows its rank among its siblings for each {@link SortKey}, so a page can sort the rows
 * with CSS alone (the {@code order} of flex items), see {@link Node#getRanks()}.
 */
public final class CoverageTree {

    /** the kinds of nodes, from the root down */
    public enum Kind { REPORT, GROUP, PACKAGE, CLASS, METHOD }

    /**
     * How the children of a node can be sorted. Every key but {@link #NAME} puts the worst first: the lowest covered
     * part of instructions or branches ({@code n/a} counts as fully covered), the most missed complexity, lines,
     * methods or classes. Equal values are sorted by name.
     */
    public enum SortKey {
        NAME(node -> 0),
        INSTRUCTIONS(node -> node.getInstructions().ratio()),
        BRANCHES(node -> node.getBranches().ratio()),
        COMPLEXITY(node -> -node.getComplexity().missed()),
        LINES(node -> -node.getLines().missed()),
        METHODS(node -> -node.getMethods().missed()),
        CLASSES(node -> -node.getClasses().missed());

        private final ToDoubleFunction<Node> value;

        SortKey(ToDoubleFunction<Node> value) {
            this.value = value;
        }

        /** @return the name of this key in CSS (the custom property of the rank), like {@code instructions} */
        public String cssName() {
            return name().toLowerCase(Locale.ROOT);
        }

        Comparator<Node> comparator() {
            return Comparator.comparingDouble(value).thenComparing(BY_NAME);
        }
    }

    /** packages (and groups) before classes, then by name */
    private static final Comparator<Node> BY_NAME = Comparator
        .comparing((Node node) -> node.kind == Kind.CLASS || node.kind == Kind.METHOD)
        .thenComparing(node -> node.name, String.CASE_INSENSITIVE_ORDER)
        .thenComparing(node -> node.name);

    /**
     * One counter of JaCoCo: how many items (instructions, branches, lines...) are missed and covered.
     *
     * @param missed  the items that no test reached
     * @param covered the items that the tests reached
     */
    public record Counter(long missed, long covered) {

        /** nothing to count */
        public static final Counter NONE = new Counter(0, 0);

        /** @return all items */
        public long total() {
            return missed + covered;
        }

        /** @return the covered part from 0 to 1; with nothing to cover it is 1 */
        public double ratio() {
            return total() == 0 ? 1.0 : (double) covered / total();
        }

        /**
         * @return the covered part in whole percents, rounded down (so 100% means that nothing is missed),
         *     or {@code n/a} with nothing to cover
         */
        public String percent() {
            return total() == 0 ? "n/a" : (covered * 100 / total()) + "%";
        }

        Counter plus(Counter that) {
            return new Counter(missed + that.missed, covered + that.covered);
        }
    }

    /** One node of the tree: the report, a group, a package, a class or a method */
    public static final class Node {

        private final Kind kind;
        private final String name;
        private final String fullName;
        private final List<Node> children = new ArrayList<>();
        private final Map<JacocoCounterType, Counter> counters = new EnumMap<>(JacocoCounterType.class);
        private final Map<String, Integer> ranks = new TreeMap<>();
        private String id;
        private int depth;

        Node(Kind kind, String name, String fullName) {
            this.kind = kind;
            this.name = name;
            this.fullName = fullName;
        }

        /** @return the kind of this node */
        public Kind getKind() {
            return kind;
        }

        /** @return the kind in lower case, for a CSS class: {@code package}, {@code class}... */
        public String getKindName() {
            return kind.name().toLowerCase(Locale.ROOT);
        }

        /** @return the name to show: {@code org.krmdemo.core}, {@code MoreStreams.Entry}, {@code sortedMap(Stream)} */
        public String getName() {
            return name;
        }

        /** @return the full name: the package with the class, the method with its JVM descriptor */
        public String getFullName() {
            return fullName;
        }

        /** @return an id that is unique in the tree, like {@code n12} (for the elements of a page) */
        public String getId() {
            return id;
        }

        /** @return how deep this node is: 0 for the root */
        public int getDepth() {
            return depth;
        }

        /** @return the children, sorted by {@link SortKey#NAME} */
        public List<Node> getChildren() {
            return Collections.unmodifiableList(children);
        }

        /** @return {@code true} if this node has children */
        public boolean isParent() {
            return !children.isEmpty();
        }

        /**
         * @param type a counter type, like {@code "BRANCH"}
         * @return that counter ({@link Counter#NONE} if the report has none for this node)
         */
        public Counter counter(String type) {
            return counters.getOrDefault(JacocoCounterType.valueOf(type), Counter.NONE);
        }

        /** @return the counter of instructions */
        public Counter getInstructions() {
            return counter("INSTRUCTION");
        }

        /** @return the counter of branches */
        public Counter getBranches() {
            return counter("BRANCH");
        }

        /** @return the counter of lines */
        public Counter getLines() {
            return counter("LINE");
        }

        /** @return the counter of the cyclomatic complexity */
        public Counter getComplexity() {
            return counter("COMPLEXITY");
        }

        /** @return the counter of methods */
        public Counter getMethods() {
            return counter("METHOD");
        }

        /** @return the counter of classes */
        public Counter getClasses() {
            return counter("CLASS");
        }

        /** @return {@code true} if no instruction and no branch is missed */
        public boolean isFullyCovered() {
            return getInstructions().missed() + getBranches().missed() == 0;
        }

        /**
         * @return the rank of this node among its siblings for each sort key, by {@link SortKey#cssName()}:
         *     1 is the first in ascending order
         */
        public Map<String, Integer> getRanks() {
            return Collections.unmodifiableMap(ranks);
        }

        /**
         * @return the ranks as CSS custom properties, like {@code --name:2;--instructions:5;...}, for the
         *     {@code style} of the element of this node
         */
        public String getRankStyle() {
            return ranks.entrySet().stream()
                .map(entry -> "--" + entry.getKey() + ":" + entry.getValue())
                .collect(Collectors.joining(";"));
        }

        /** @return all nodes of this subtree, this one first, depth first */
        public List<Node> flatten() {
            List<Node> all = new ArrayList<>();
            all.add(this);
            children.forEach(child -> all.addAll(child.flatten()));
            return all;
        }

        @Override
        public String toString() {
            return getKindName() + " " + fullName + " " + getInstructions().percent();
        }

        private void sumChildren() {
            children.forEach(child -> child.counters.forEach((type, counter) -> counters.merge(type, counter, Counter::plus)));
        }

        private void finish(AtomicInteger ids, int depth) {
            this.id = "n" + ids.incrementAndGet();
            this.depth = depth;
            children.sort(BY_NAME);
            for (SortKey key : SortKey.values()) {
                List<Node> sorted = new ArrayList<>(children);
                sorted.sort(key.comparator());
                for (int i = 0; i < sorted.size(); i++) {
                    sorted.get(i).ranks.put(key.cssName(), i + 1);
                }
            }
            children.forEach(child -> child.finish(ids, depth + 1));
        }
    }

    // ------------------------------------------------------------------------------------------------

    /**
     * @param jacocoXml a JaCoCo XML report ({@code jacocoTestReport.xml} of Gradle, {@code jacoco.xml} of Maven)
     * @return the root of its tree: the report
     * @throws UncheckedIOException     if the file cannot be read
     * @throws IllegalArgumentException if the file is not a JaCoCo XML report
     */
    public static Node fromXml(Path jacocoXml) {
        Element report = parse(jacocoXml).getDocumentElement();
        if (!report.getTagName().equals("report")) {
            throw new IllegalArgumentException(
                "not a JaCoCo XML report: '" + jacocoXml + "' (its root is <" + report.getTagName() + ">)");
        }
        Node root = new Node(Kind.REPORT, report.getAttribute("name"), report.getAttribute("name"));
        addContent(root, report);
        root.finish(new AtomicInteger(), 0);
        return root;
    }

    private static Document parse(Path jacocoXml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // a JaCoCo report names its DTD ("report.dtd") that is not there: never load it, nor anything external
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setExpandEntityReferences(false);
            try (InputStream in = Files.newInputStream(jacocoXml)) {
                return factory.newDocumentBuilder().parse(in);
            }
        } catch (NoSuchFileException noFile) {
            throw new UncheckedIOException("no JaCoCo XML report at '" + jacocoXml + "'", noFile);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read the JaCoCo XML report '" + jacocoXml + "'", ioEx);
        } catch (Exception parseEx) {
            throw new IllegalArgumentException("not a JaCoCo XML report: '" + jacocoXml + "' (" + parseEx.getMessage() + ")", parseEx);
        }
    }

    /** the groups and packages of a report or a group */
    private static void addContent(Node parent, Element element) {
        PackageTrie packages = new PackageTrie("", "");
        for (Element child : elements(element)) {
            switch (child.getTagName()) {
                case "group" -> {
                    Node group = new Node(Kind.GROUP, child.getAttribute("name"), child.getAttribute("name"));
                    addContent(group, child);
                    parent.children.add(group);
                }
                case "package" -> packages.add(child);
                default -> { /* sessioninfo, counters: the counters of a parent are the sums of its children */ }
            }
        }
        packages.toNodes().forEach(parent.children::add);
        parent.sumChildren();
    }

    /** packages by the segments of their names, before they become nodes */
    private static final class PackageTrie {
        private final String segment;
        private final String path;
        private final Map<String, PackageTrie> subPackages = new TreeMap<>();
        private final List<Node> classes = new ArrayList<>();

        PackageTrie(String segment, String path) {
            this.segment = segment;
            this.path = path;
        }

        void add(Element packageElement) {
            String packagePath = packageElement.getAttribute("name");
            PackageTrie trie = this;
            if (packagePath.isEmpty()) {
                trie = subPackages.computeIfAbsent("", k -> new PackageTrie("(default package)", ""));
            } else {
                for (String segment : packagePath.split("/")) {
                    String path = trie.path.isEmpty() ? segment : trie.path + "/" + segment;
                    trie = trie.subPackages.computeIfAbsent(segment, k -> new PackageTrie(segment, path));
                }
            }
            for (Element classElement : elements(packageElement)) {
                if (classElement.getTagName().equals("class")) {
                    trie.classes.add(classNode(classElement));
                }
            }
        }

        /** the nodes of the sub-packages of this trie (it is the root of a report or a group) */
        List<Node> toNodes() {
            return subPackages.values().stream().map(sub -> sub.toNode("")).toList();
        }

        private Node toNode(String namePrefix) {
            String name = namePrefix + segment;
            if (classes.isEmpty() && subPackages.size() == 1) {
                return subPackages.values().iterator().next().toNode(name + ".");
            }
            Node node = new Node(Kind.PACKAGE, name, path.replace('/', '.'));
            subPackages.values().forEach(sub -> node.children.add(sub.toNode("")));
            node.children.addAll(classes);
            node.sumChildren();
            return node;
        }
    }

    private static Node classNode(Element classElement) {
        String path = classElement.getAttribute("name");                 // org/krmdemo/core/Foo$Bar
        String binaryName = path.substring(path.lastIndexOf('/') + 1);   // Foo$Bar
        Node node = new Node(Kind.CLASS, binaryName.replace('$', '.'), path.replace('/', '.'));
        String simpleName = binaryName.substring(binaryName.lastIndexOf('$') + 1);
        for (Element child : elements(classElement)) {
            if (child.getTagName().equals("method")) {
                String desc = child.getAttribute("desc");
                String parameters = "(" + String.join(", ", parameterTypes(desc)) + ")";
                String methodName = switch (child.getAttribute("name")) {
                    case "<init>" -> simpleName + parameters;
                    case "<clinit>" -> "static {...}";
                    case String other -> other + parameters;
                };
                Node method = new Node(Kind.METHOD, methodName,
                    node.fullName + "." + child.getAttribute("name") + desc);
                readCounters(method, child);
                node.children.add(method);
            } else {   // the DTD of JaCoCo allows only <method> and <counter> in a <class>
                readCounter(node, child);
            }
        }
        return node;
    }

    private static void readCounters(Node node, Element element) {
        elements(element).stream().filter(child -> child.getTagName().equals("counter")).forEach(counter -> readCounter(node, counter));
    }

    private static void readCounter(Node node, Element counter) {
        node.counters.put(JacocoCounterType.valueOf(counter.getAttribute("type")), new Counter(
            Long.parseLong(counter.getAttribute("missed")), Long.parseLong(counter.getAttribute("covered"))));
    }

    private static List<Element> elements(Element parent) {
        List<Element> elements = new ArrayList<>();
        for (org.w3c.dom.Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                elements.add(element);
            }
        }
        return elements;
    }

    /**
     * @param descriptor a JVM method descriptor, like {@code (Ljava/lang/String;I[J)V}
     * @return the simple names of its parameter types, like {@code [String, int, long[]]}
     */
    static List<String> parameterTypes(String descriptor) {
        List<String> types = new ArrayList<>();
        int pos = descriptor.indexOf('(') + 1;
        int end = descriptor.indexOf(')');
        while (pos > 0 && pos < end) {
            int dims = 0;
            while (descriptor.charAt(pos) == '[') {
                dims++;
                pos++;
            }
            String type;
            if (descriptor.charAt(pos) == 'L') {
                int semicolon = descriptor.indexOf(';', pos);
                String className = descriptor.substring(pos + 1, semicolon);
                type = className.substring(className.lastIndexOf('/') + 1).replace('$', '.');
                pos = semicolon + 1;
            } else {
                type = switch (descriptor.charAt(pos)) {
                    case 'Z' -> "boolean";
                    case 'B' -> "byte";
                    case 'C' -> "char";
                    case 'S' -> "short";
                    case 'I' -> "int";
                    case 'J' -> "long";
                    case 'F' -> "float";
                    default -> "double";   // 'D': a valid descriptor has no other primitive type
                };
                pos++;
            }
            types.add(type + "[]".repeat(dims));
        }
        return types;
    }

    private CoverageTree() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
