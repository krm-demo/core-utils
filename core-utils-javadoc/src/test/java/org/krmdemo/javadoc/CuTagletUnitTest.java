package org.krmdemo.javadoc;

import com.sun.source.doctree.DocTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.DocSourcePositions;
import com.sun.source.util.DocTrees;
import com.sun.source.util.TreePath;
import jdk.javadoc.doclet.DocletEnvironment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.PackageElement;
import javax.tools.JavaFileObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The cases of the taglets that a real javadoc run does not produce (see {@link TagletsJavadocTest} for the rest):
 * no doclet environment, an element without source, an unknown position, a tag of another kind.
 */
class CuTagletUnitTest {

    @AfterEach
    void clearSettings() {
        System.clearProperty(CuTaglet.PROP_TEST_RESULTS);
        System.clearProperty(CuTaglet.PROP_REPO_URL);
    }

    @Test
    void tagTextOfOtherTags() {
        assertThat(CuTaglet.tagText(tag("{@cu.dot a -> b }"))).isEqualTo("a -> b");
        assertThat(CuTaglet.tagText(tag("{@cu.dot}"))).as("no text").isEmpty();
        assertThat(CuTaglet.tagText(tag("{@cu.dot}x y"))).as("no text before the brace").isEmpty();
    }

    @Test
    void blankSettingMeansDefault() {
        System.setProperty(CuTaglet.PROP_REPO_URL, "  ");
        assertThat(CuTaglet.setting(CuTaglet.PROP_REPO_URL, "default")).isEqualTo("default");
        assertThat(CuTaglet.repoFileUrl("a/B.java", 3)).isNull();
    }

    @Test
    void noSourceForTheElement() {
        Element element = mock(Element.class);
        SrcTaglet withoutEnv = new SrcTaglet();
        assertThat(withoutEnv.render("", element)).isEqualTo(CuTaglet.error(SrcTaglet.NAME, "no source for this element"));
        assertThat(withoutEnv.render("", null)).isEqualTo(CuTaglet.error(SrcTaglet.NAME, "no source for this element"));

        SrcTaglet noPath = new SrcTaglet();
        DocletEnvironment env = mock(DocletEnvironment.class);
        DocTrees trees = mock(DocTrees.class);
        when(env.getDocTrees()).thenReturn(trees);
        when(trees.getPath(element)).thenReturn(null);
        noPath.init(env, null);
        assertThat(noPath.render("", element)).contains("no source for this element");
    }

    @Test
    void unknownPositionMeansNoLine(@TempDir Path dir) {
        Element element = mock(Element.class);
        when(element.getKind()).thenReturn(ElementKind.METHOD);
        DocletEnvironment env = mock(DocletEnvironment.class);
        DocTrees trees = mock(DocTrees.class);
        TreePath path = mock(TreePath.class);
        CompilationUnitTree unit = mock(CompilationUnitTree.class);
        JavaFileObject source = mock(JavaFileObject.class);
        DocSourcePositions positions = mock(DocSourcePositions.class);
        Tree leaf = mock(Tree.class);
        when(env.getDocTrees()).thenReturn(trees);
        when(trees.getPath(element)).thenReturn(path);
        when(trees.getSourcePositions()).thenReturn(positions);
        when(path.getCompilationUnit()).thenReturn(unit);
        when(path.getLeaf()).thenReturn(leaf);
        when(unit.getSourceFile()).thenReturn(source);
        when(source.toUri()).thenReturn(dir.resolve("Some.java").toUri());
        when(positions.getStartPosition(unit, leaf)).thenReturn(-1L);
        SrcTaglet taglet = new SrcTaglet();
        taglet.init(env, null);
        assertThat(taglet.render("", element)).isEqualTo("<code class=\"cu-src\">Some.java</code>");
    }

    @Test
    void testedWithoutElement(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("TEST-x.Q.xml"), "<testsuite><testcase classname=\"x.QTest\" name=\"q()\"/></testsuite>");
        System.setProperty(CuTaglet.PROP_TEST_RESULTS, dir.toString());
        System.setProperty(CuTaglet.PROP_REPO_URL, "https://github.com/o/r");
        assertThat(new TestedTaglet().render("x.QTest", null))
            .contains("QTest: 1 passed")
            .contains("href=\"https://github.com/o/r/blob/main/src/test/java/x/QTest.java\"");
    }

    @Test
    void elementsOutsideOfPackages() {
        assertThat(CuTaglet.topLevelType(null)).isNull();
        assertThat(CuTaglet.docRoot(null)).isEmpty();
        Element module = mock(Element.class);  // like a module: neither a type nor a package, nothing encloses it
        assertThat(CuTaglet.topLevelType(module)).isNull();
        assertThat(CuTaglet.docRoot(module)).isEmpty();
        PackageElement unnamed = mock(PackageElement.class);
        when(unnamed.isUnnamed()).thenReturn(true);
        assertThat(CuTaglet.docRoot(unnamed)).isEmpty();
    }

    @Test
    void testResultsCounts() {
        TestResults.Suite suite = new TestResults.Suite("x.QTest", List.of(
            new TestResults.Case("x.QTest", "a", false, false),
            new TestResults.Case("x.QTest", "b", true, false),
            new TestResults.Case("x.QTest", "c", false, true)));
        assertThat(suite.passed()).isEqualTo(1);
        assertThat(suite.failed()).isEqualTo(1);
        assertThat(suite.skipped()).isEqualTo(1);
        assertThat(TestResults.load(Path.of("no-such-directory"))).isEmpty();
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)  // POSIX permissions
    void unreadableResults(@TempDir Path dir) throws Exception {
        Path locked = Files.createDirectories(dir.resolve("locked"));
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
        try {
            assumeFalse(Files.isReadable(locked), "running as root");
            assertThat(TestResults.load(locked)).isEmpty();
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static DocTree tag(String text) {
        DocTree tag = mock(DocTree.class);
        when(tag.toString()).thenReturn(text);
        return tag;
    }
}
