package org.krmdemo.javadoc;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import java.nio.file.Path;
import java.util.Map;

/**
 * {@code {@cu.tested}} - the results of the tests of the documented element from the same build:
 * ✅ when all of them passed, ❌ when some failed, with the counts, a link to the test class on GitHub
 * and a link to the HTML test report.
 * <ul>
 *   <li>{@code {@cu.tested}} on a class looks for the test class {@code <Class>Test} in the same package;</li>
 *   <li>{@code {@cu.tested}} on a method or field counts only the test cases whose names contain its name;</li>
 *   <li>{@code {@cu.tested OtherTest}} or {@code {@cu.tested org.pkg.OtherTest}} names the test class.</li>
 * </ul>
 */
public class TestedTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.tested";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        String resultsDir = setting(PROP_TEST_RESULTS, null);
        if (resultsDir == null) {
            return error(NAME, "system property '" + PROP_TEST_RESULTS + "' is not set");
        }
        TypeElement top = topLevelType(element);
        String testClass = testClassName(text, top);
        if (testClass == null) {
            return error(NAME, "name the test class, like {@" + NAME + " MyTest}");
        }
        Map<String, TestResults.Suite> suites = TestResults.load(Path.of(resultsDir));
        TestResults.Suite suite = suites.get(testClass);
        if (suite == null) {
            return "<span class=\"cu-tested cu-tested-none\" title=\"no results for " + escape(testClass)
                + "\">⚪ not tested</span>";
        }
        // without a text the test class comes from the top-level class of the element (see testClassName),
        // so here the element is a type or a member of one, never null or a package
        boolean member = text.isEmpty()
            && element.getKind() != ElementKind.CLASS && element.getKind() != ElementKind.INTERFACE
            && element.getKind() != ElementKind.ENUM && element.getKind() != ElementKind.RECORD
            && element.getKind() != ElementKind.ANNOTATION_TYPE;
        TestResults.Suite shown = suite;
        String scope = simpleName(testClass);
        if (member) {
            String word = element.getKind() == ElementKind.CONSTRUCTOR
                ? element.getEnclosingElement().getSimpleName().toString()
                : element.getSimpleName().toString();
            TestResults.Suite matching = suite.matching(word);
            if (!matching.cases().isEmpty()) {
                shown = matching;
                scope = simpleName(testClass) + " (" + word + ")";
            }
        }
        long total = shown.cases().size();
        long failed = shown.failed();
        long skipped = shown.skipped();
        String icon = failed > 0 ? "❌" : "✅";
        String summary = failed > 0
            ? failed + " of " + total + " failed"
            : shown.passed() + " passed" + (skipped > 0 ? ", " + skipped + " skipped" : "");
        StringBuilder sb = new StringBuilder();
        sb.append("<span class=\"cu-tested ").append(failed > 0 ? "cu-tested-failed" : "cu-tested-passed")
            .append("\" title=\"").append(escape(String.join(", ", shown.cases().stream().map(c ->
                (c.failed() ? "❌ " : c.skipped() ? "⏭ " : "✅ ") + c.name()).toList()))).append("\">")
            .append(icon).append(' ');
        String report = setting(PROP_TEST_REPORT, null);
        if (report != null) {
            sb.append("<a href=\"").append(escape(docRoot(element) + report.replaceAll("/+$", "")
                    + "/classes/" + testClass + ".html")).append("\">")
                .append(escape(scope)).append("</a>");
        } else {
            sb.append(escape(scope));
        }
        sb.append(": ").append(escape(summary));
        String sourceUrl = repoFileUrl(testSourcePath(testClass, element), 0);
        if (sourceUrl != null) {
            sb.append(" <a class=\"cu-src\" href=\"").append(escape(sourceUrl)).append("\">source</a>");
        }
        return sb.append("</span>").toString();
    }

    private static String testClassName(String text, TypeElement top) {
        String pkg = top == null ? null : packageOf(top.getQualifiedName().toString());
        if (!text.isEmpty()) {
            String name = text.split("\\s+")[0];
            return name.contains(".") || pkg == null || pkg.isEmpty() ? name : pkg + "." + name;
        }
        return top == null ? null : top.getQualifiedName() + "Test";
    }

    /** the test source next to the main source: .../src/main/java/... becomes .../src/test/java/... */
    private String testSourcePath(String testClass, Element element) {
        SourcePosition position = sourcePosition(element);
        String testFile = "src/test/java/" + testClass.replace('.', '/') + ".java";
        if (position == null) {
            return testFile;
        }
        int idx = position.relativePath().indexOf("src/main/java/");
        return idx < 0 ? testFile : position.relativePath().substring(0, idx) + testFile;
    }

    private static String packageOf(String qualifiedName) {
        int dot = qualifiedName.lastIndexOf('.');
        return dot < 0 ? "" : qualifiedName.substring(0, dot);
    }

    private static String simpleName(String qualifiedName) {
        return qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
    }
}
