package org.krmdemo.javadoc;

import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.UnknownInlineTagTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.TreePath;
import jdk.javadoc.doclet.Doclet;
import jdk.javadoc.doclet.DocletEnvironment;
import jdk.javadoc.doclet.Taglet;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The common part of the inline taglets {@code {@cu.*}}: their settings, the text of a tag and
 * the facts about the documented element (its source file, line, top-level class, path to the root of the docs).
 * <p>
 * Settings are Java system properties of the {@code javadoc} process, given with {@code -J-D<name>=<value>}:
 * <table>
 *   <caption>settings</caption>
 *   <tr><th>property</th><th>meaning</th><th>used by</th></tr>
 *   <tr><td>{@code cu.repo.url}</td><td>web address of the repository, like {@code https://github.com/owner/repo}</td>
 *       <td>{@code cu.src}, {@code cu.tested}</td></tr>
 *   <tr><td>{@code cu.repo.ref}</td><td>the tag, branch or commit to link to (default {@code main})</td>
 *       <td>{@code cu.src}, {@code cu.tested}</td></tr>
 *   <tr><td>{@code cu.repo.root}</td><td>local path of the repository root, to make source paths relative</td>
 *       <td>{@code cu.src}, {@code cu.tested}, {@code cu.img}</td></tr>
 *   <tr><td>{@code cu.test.results}</td><td>directory with JUnit XML reports ({@code TEST-*.xml})</td>
 *       <td>{@code cu.tested}</td></tr>
 *   <tr><td>{@code cu.test.report}</td><td>path of the HTML test report, relative to the root of the docs</td>
 *       <td>{@code cu.tested}</td></tr>
 *   <tr><td>{@code cu.img.root}</td><td>directory that image paths are relative to (default: repository root)</td>
 *       <td>{@code cu.img}</td></tr>
 * </table>
 */
public abstract class CuTaglet implements Taglet {

    /** system property: web address of the repository */
    public static final String PROP_REPO_URL = "cu.repo.url";
    /** system property: the tag, branch or commit to link to */
    public static final String PROP_REPO_REF = "cu.repo.ref";
    /** system property: local path of the repository root */
    public static final String PROP_REPO_ROOT = "cu.repo.root";
    /** system property: directory with JUnit XML reports */
    public static final String PROP_TEST_RESULTS = "cu.test.results";
    /** system property: path of the HTML test report, relative to the root of the docs */
    public static final String PROP_TEST_REPORT = "cu.test.report";
    /** system property: directory that image paths are relative to */
    public static final String PROP_IMG_ROOT = "cu.img.root";

    /** the environment of the running doclet, set by {@link #init} */
    protected DocletEnvironment env;

    @Override
    public void init(DocletEnvironment env, Doclet doclet) {
        this.env = env;
    }

    @Override
    public boolean isInlineTag() {
        return true;
    }

    @Override
    public Set<Location> getAllowedLocations() {
        return EnumSet.allOf(Location.class);
    }

    @Override
    public String toString(List<? extends DocTree> tags, Element element) {
        return tags.stream()
            .map(tag -> render(tagText(tag), element))
            .collect(Collectors.joining());
    }

    /**
     * @param text    the text of one tag after its name, trimmed (may be empty)
     * @param element the documented element (may be {@code null}, for example in the overview)
     * @return HTML to put in place of the tag
     */
    protected abstract String render(String text, Element element);

    // ------------------------------------------- helpers --------------------------------------------

    static String tagText(DocTree tag) {
        if (tag instanceof UnknownInlineTagTree inline) {
            return inline.getContent().stream().map(Object::toString).collect(Collectors.joining()).strip();
        }
        String str = tag.toString();
        int start = str.indexOf(' ');
        int end = str.lastIndexOf('}');
        return start < 0 || end <= start ? "" : str.substring(start + 1, end).strip();
    }

    static String setting(String name, String defaultValue) {
        String value = System.getProperty(name);
        return value == null || value.isBlank() ? defaultValue : value.strip();
    }

    static Path repoRoot() {
        return realPath(Path.of(setting(PROP_REPO_ROOT, ".")));
    }

    /**
     * @param path a path
     * @return the real path (symbolic links resolved, like {@code /var -> /private/var} on macOS), so that a source
     *     file reported by javadoc and the repository root compare correctly; the absolute path if it does not exist
     */
    static Path realPath(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException ioEx) {
            return path.toAbsolutePath().normalize();
        }
    }

    /**
     * @param relativePath a path relative to the repository root, with '/' separators
     * @param line         a line to point at, or {@code 0}
     * @return the address of that file on the web (GitHub style), or {@code null} if {@code cu.repo.url} is not set
     */
    static String repoFileUrl(String relativePath, long line) {
        String repoUrl = setting(PROP_REPO_URL, null);
        if (repoUrl == null) {
            return null;
        }
        String url = repoUrl.replaceAll("/+$", "") + "/blob/" + setting(PROP_REPO_REF, "main") + "/" + relativePath;
        return line > 0 ? url + "#L" + line : url;
    }

    /** where the documented element is: its source file relative to the repository root, and its line */
    record SourcePosition(String relativePath, long line) {
    }

    SourcePosition sourcePosition(Element element) {
        if (element == null || env == null) {
            return null;
        }
        DocTrees trees = env.getDocTrees();
        TreePath path = trees.getPath(element);
        if (path == null) {
            return null;
        }
        CompilationUnitTree unit = path.getCompilationUnit();
        Path file = realPath(Path.of(unit.getSourceFile().toUri()));
        Path root = repoRoot();
        String relative = (file.startsWith(root) ? root.relativize(file) : file.getFileName()).toString()
            .replace('\\', '/');
        long line = 0;
        if (element.getKind() != ElementKind.PACKAGE) {
            long pos = trees.getSourcePositions().getStartPosition(unit, path.getLeaf());
            line = pos < 0 ? 0 : unit.getLineMap().getLineNumber(pos);
        }
        return new SourcePosition(relative, line);
    }

    /**
     * @param element an element
     * @return its top-level class, or {@code null} for packages, modules and the overview
     */
    static TypeElement topLevelType(Element element) {
        TypeElement top = null;
        for (Element e = element; e != null; e = e.getEnclosingElement()) {
            if (e instanceof TypeElement type) {
                top = type;
            }
            if (e instanceof PackageElement) {
                break;
            }
        }
        return top;
    }

    /**
     * @param element the documented element
     * @return the relative path from the page of that element to the root of the docs ({@code "../../"})
     */
    static String docRoot(Element element) {
        PackageElement pkg = null;
        for (Element e = element; e != null; e = e.getEnclosingElement()) {
            if (e instanceof PackageElement p) {
                pkg = p;
                break;
            }
        }
        if (pkg == null || pkg.isUnnamed()) {
            return "";
        }
        int depth = pkg.getQualifiedName().toString().split("\\.").length;
        return "../".repeat(depth);
    }

    static String escape(String str) {
        return str.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }

    static String error(String tagName, String message) {
        return "<span class=\"cu-error\" title=\"" + escape(message) + "\">{@" + escape(tagName) + ": "
            + escape(message) + "}</span>";
    }
}
