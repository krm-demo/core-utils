package org.krmdemo.thtool.jacoco;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.jacoco.CoverageTree.Counter;
import org.krmdemo.thtool.jacoco.CoverageTree.Kind;
import org.krmdemo.thtool.jacoco.CoverageTree.Node;
import org.krmdemo.thtool.jacoco.CoverageTree.SortKey;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CoverageTree} turns a JaCoCo XML report into one tree: report, groups, nested packages, classes, methods.
 * The tests read {@code jacoco-sample/jacoco.xml} (see the comment at its top for what is covered there).
 */
class CoverageTreeTest {

    static final Path SAMPLE = resource("jacoco-sample/jacoco.xml");
    static final Path GROUPS = resource("jacoco-sample/jacoco-groups.xml");

    final Node report = CoverageTree.fromXml(SAMPLE);

    @Nested
    @DisplayName("the shape of the tree")
    class Shape {

        @Test
        @DisplayName("the root is the report with the name of the report")
        void root() {
            assertThat(report.getKind()).isEqualTo(Kind.REPORT);
            assertThat(report.getName()).isEqualTo("sample-app");
            assertThat(report.getDepth()).isZero();
            assertThat(report.getId()).isEqualTo("n1");
        }

        @Test
        @DisplayName("packages are nested by their names; a package with only one sub-package and no classes is merged with it")
        void nestedAndMergedPackages() {
            assertThat(names(report.getChildren())).containsExactly("(default package)", "org.sample");
            Node orgSample = report.getChildren().get(1);
            assertThat(orgSample.getFullName()).as("org and sample are one row: org has nothing else").isEqualTo("org.sample");
            assertThat(names(orgSample.getChildren())).containsExactly("app", "util");
            assertThat(orgSample.getChildren().getFirst().getFullName()).isEqualTo("org.sample.app");
        }

        @Test
        @DisplayName("classes are named like in Java source (Main.Inner), their full names are binary names")
        void classes() {
            Node app = find("org.sample.app");
            assertThat(names(app.getChildren())).containsExactly("Main", "Main.Inner");
            assertThat(app.getChildren().get(1).getFullName()).isEqualTo("org.sample.app.Main$Inner");
            assertThat(report.getChildren().getFirst().getChildren().getFirst().getFullName()).isEqualTo("Script");
        }

        @Test
        @DisplayName("methods show simple parameter types; constructors use the class name, static initializers 'static {...}'")
        void methods() {
            assertThat(names(find("org.sample.app.Main").getChildren()))
                .containsExactly("Main()", "main(String[], int[][], long, boolean)", "static {...}");
            assertThat(names(find("org.sample.app.Main$Inner").getChildren()))
                .containsExactly("lambda$run$0(int)", "run(Map.Entry, byte, char, short, float, double)");
            assertThat(find("org.sample.app.Main").getChildren().get(1).getFullName())
                .isEqualTo("org.sample.app.Main.main([Ljava/lang/String;[[IJZ)V");
        }

        @Test
        @DisplayName("ids are unique, depth grows by one per level, flatten() lists the subtree depth first")
        void idsAndDepth() {
            List<Node> all = report.flatten();
            assertThat(all).hasSize(1 + 4 + 4 + 7);  // report, 4 packages, 4 classes, 7 methods
            assertThat(all.stream().map(Node::getId).distinct()).hasSameSizeAs(all);
            assertThat(find("org.sample.app.Main").getDepth()).isEqualTo(3);
            assertThat(all.stream().filter(Node::isParent).map(Node::getKindName).distinct())
                .containsExactlyInAnyOrder("report", "package", "class");
        }

        @Test
        @DisplayName("a multi-module report has groups above the packages, and the root sums them")
        void groups() {
            Node multi = CoverageTree.fromXml(GROUPS);
            assertThat(names(multi.getChildren())).containsExactly("module-a", "module-b");
            assertThat(multi.getChildren().getFirst().getKind()).isEqualTo(Kind.GROUP);
            assertThat(multi.getInstructions()).isEqualTo(new Counter(17 + 1, 24 + 1));
        }
    }

    @Nested
    @DisplayName("the counters")
    class Counters {

        @Test
        @DisplayName("a class keeps its own counters, a package and the report sum their children")
        void sums() {
            assertThat(find("org.sample.app.Main$Inner").getInstructions()).isEqualTo(new Counter(9, 5));
            assertThat(find("org.sample.app").getInstructions()).isEqualTo(new Counter(9, 22));
            assertThat(report.getInstructions()).isEqualTo(new Counter(17, 24));
            assertThat(report.getBranches()).isEqualTo(new Counter(5, 3));
            assertThat(report.getLines()).isEqualTo(new Counter(4, 8));
            assertThat(report.getComplexity()).isEqualTo(new Counter(5, 6));
            assertThat(report.getMethods()).isEqualTo(new Counter(2, 5));
            assertThat(report.getClasses()).isEqualTo(new Counter(1, 3));
        }

        @Test
        @DisplayName("a missing counter is NONE: nothing to cover is 'n/a' and counts as fully covered")
        void missingCounter() {
            Node script = find("Script");
            assertThat(script.getBranches()).isSameAs(Counter.NONE);
            assertThat(script.getBranches().percent()).isEqualTo("n/a");
            assertThat(script.getBranches().ratio()).isEqualTo(1.0);
            assertThat(script.isFullyCovered()).isTrue();
            assertThat(find("org.sample.app.Main$Inner").isFullyCovered()).isFalse();
            assertThat(find("org.sample.util.Strings").counter("BRANCH")).isEqualTo(new Counter(4, 0));
        }

        @Test
        @DisplayName("percents are rounded down: 100% means nothing is missed")
        void percentRoundedDown() {
            assertThat(new Counter(1, 999).percent()).isEqualTo("99%");
            assertThat(new Counter(0, 3).percent()).isEqualTo("100%");
            assertThat(new Counter(2, 1).percent()).isEqualTo("33%");
            assertThat(new Counter(2, 1).total()).isEqualTo(3);
        }

        @Test
        @DisplayName("toString() tells the kind, the full name and the coverage of instructions")
        void text() {
            assertThat(find("org.sample.app").toString()).isEqualTo("package org.sample.app 70%");
        }
    }

    @Nested
    @DisplayName("sorting without JavaScript: ranks among siblings")
    class Ranks {

        @Test
        @DisplayName("every node has a rank for every sort key; the page uses them as the CSS 'order' of the rows")
        void everyKey() {
            Node util = find("org.sample.util");
            assertThat(util.getRanks().keySet())
                .containsExactlyInAnyOrder("name", "instructions", "branches", "complexity", "lines", "methods", "classes");
            assertThat(util.getRankStyle()).isEqualTo(
                "--branches:1;--classes:1;--complexity:1;--instructions:1;--lines:2;--methods:2;--name:2");
            assertThat(SortKey.COMPLEXITY.cssName()).isEqualTo("complexity");
        }

        @Test
        @DisplayName("by name packages come before classes; every other key puts the worst first, equal values by name")
        void worstFirst() {
            assertThat(rank(report, SortKey.NAME)).containsExactly("(default package)", "org.sample");
            Node app = find("org.sample.app");
            assertThat(rank(app, SortKey.INSTRUCTIONS)).containsExactly("Main.Inner", "Main");
            assertThat(rank(app, SortKey.METHODS)).as("1 missed method before 0").containsExactly("Main.Inner", "Main");
            assertThat(rank(app, SortKey.CLASSES)).as("both 0 missed: by name").containsExactly("Main", "Main.Inner");
            assertThat(rank(find("org.sample"), SortKey.BRANCHES)).containsExactly("util", "app");
            assertThat(rank(find("org.sample"), SortKey.LINES)).containsExactly("app", "util");  // 2 missed each: by name
            assertThat(rank(find("org.sample"), SortKey.COMPLEXITY)).containsExactly("util", "app");
        }

        @Test
        @DisplayName("names are compared ignoring case first; names that differ only in case keep a stable order")
        void caseOfNames(@TempDir Path dir) throws IOException {
            Path xml = Files.writeString(dir.resolve("cases.xml"), """
                <report name="cases"><package name="p">
                  <class name="p/b"/><class name="p/B"/><class name="p/a"/>
                </package></report>""");
            assertThat(names(CoverageTree.fromXml(xml).getChildren().getFirst().getChildren())).containsExactly("a", "B", "b");
        }

        private List<String> rank(Node parent, SortKey key) {
            return parent.getChildren().stream()
                .sorted(java.util.Comparator.comparing((Node child) -> child.getRanks().get(key.cssName())))
                .map(Node::getName).toList();
        }
    }

    @Nested
    @DisplayName("what is not a JaCoCo XML report")
    class Errors {

        @Test
        @DisplayName("a missing file")
        void missing(@TempDir Path dir) {
            Path none = dir.resolve("none.xml");
            assertThatThrownBy(() -> CoverageTree.fromXml(none)).isInstanceOf(UncheckedIOException.class)
                .hasMessage("no JaCoCo XML report at '" + none + "'");
        }

        @Test
        @DisplayName("a directory instead of a file")
        void directory(@TempDir Path dir) {
            assertThatThrownBy(() -> CoverageTree.fromXml(dir)).isInstanceOf(UncheckedIOException.class)
                .hasMessage("could not read the JaCoCo XML report '" + dir + "'");
        }

        @Test
        @DisplayName("XML with another root element")
        void otherXml() {
            Path other = resource("jacoco-sample/not-jacoco.xml");
            assertThatThrownBy(() -> CoverageTree.fromXml(other)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("not a JaCoCo XML report: '" + other + "' (its root is <testsuite>)");
        }

        @Test
        @DisplayName("a file that is not well-formed XML")
        void broken() {
            Path broken = resource("jacoco-sample/broken.xml");
            assertThatThrownBy(() -> CoverageTree.fromXml(broken)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("not a JaCoCo XML report: '" + broken + "' (");
        }

        @Test
        @DisplayName("an external entity is never read")
        void noExternalEntities(@TempDir Path dir) throws IOException {
            Path secret = Files.writeString(dir.resolve("secret.txt"), "SECRET");
            Path xml = Files.writeString(dir.resolve("xxe.xml"), """
                <?xml version="1.0"?>
                <!DOCTYPE report [<!ENTITY x SYSTEM "%s">]>
                <report name="&x;"/>""".formatted(secret.toUri()));
            assertThatThrownBy(() -> CoverageTree.fromXml(xml)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("JVM descriptors become simple parameter types")
    void parameterTypes() {
        assertThat(CoverageTree.parameterTypes("()V")).isEmpty();
        assertThat(CoverageTree.parameterTypes("(ZBCSIJFD)V"))
            .containsExactly("boolean", "byte", "char", "short", "int", "long", "float", "double");
        assertThat(CoverageTree.parameterTypes("([[Ljava/util/Map$Entry;[I)V")).containsExactly("Map.Entry[][]", "int[]");
        assertThat(CoverageTree.parameterTypes("")).as("no descriptor at all").isEmpty();
    }

    @Test
    @DisplayName("CoverageTree is a utility class")
    void utilityClass() throws Exception {
        var ctor = CoverageTree.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertThatThrownBy(ctor::newInstance).isInstanceOf(InvocationTargetException.class)
            .hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    // ------------------------------------------------------------------------------------------------

    private Node find(String fullName) {
        return report.flatten().stream().filter(node -> node.getFullName().equals(fullName)).findFirst().orElseThrow();
    }

    private static List<String> names(List<Node> nodes) {
        return nodes.stream().map(Node::getName).toList();
    }

    static Path resource(String name) {
        try {
            return Path.of(CoverageTreeTest.class.getClassLoader().getResource(name).toURI());
        } catch (Exception ex) {
            throw new IllegalStateException(name, ex);
        }
    }

}
