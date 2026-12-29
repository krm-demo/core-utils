package org.krmdemo.examples;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Writes the examples of the Agent Skill {@code skills/core-utils} into its pages: each example (a region of a test of
 * this package, see {@link SkillExample}) with exactly the imports it needs and what it prints, between
 * {@code <!-- generated:example:<id> -->} and {@code <!-- /generated:example:<id> -->}. {@code SkillDocsTest} fails
 * when a page is behind: {@code ./gradlew :core-utils:updateDocs}.
 */
public final class SkillDocs {

    /** the classes with the examples, in the order of the pages */
    static final List<Class<? extends SkillExample>> EXAMPLES = List.of(PicturesExamples.class, DumpsExamples.class,
        JsonFilesExamples.class, CollectionsTextExamples.class, ReactorExamples.class);

    static final Path ROOT = root();
    static final Path SKILL = ROOT.resolve("skills/core-utils");
    static final Path SOURCES = ROOT.resolve("core-utils/src/test/java/org/krmdemo/examples");

    private static final Pattern MARK = Pattern.compile(
        "(<!-- generated:example:([a-z0-9-]+) -->\\n)(.*?)(<!-- /generated:example:\\2 -->)", Pattern.DOTALL);
    private static final Pattern REGION = Pattern.compile(
        "void (\\w+)\\(\\)[^{]*\\{.*?\\n( *)// region ([a-z0-9-]+)\\n(.*?)\\n *// endregion", Pattern.DOTALL);
    private static final Pattern IMPORT = Pattern.compile("^import (static )?([\\w.]+)\\.(\\w+);$", Pattern.MULTILINE);

    private SkillDocs() {
    }

    /** One example: where it is, its code and its imports. */
    record Example(String id, Class<?> owner, String method, List<String> imports, String code) {

        /** @return the Markdown of the example: the code with its imports, and what it prints */
        String markdown(String printed) {
            StringBuilder md = new StringBuilder("```java\n");
            imports.forEach(i -> md.append(i).append('\n'));
            md.append(imports.isEmpty() ? "" : "\n").append(code).append("\n```\n");
            if (!printed.isEmpty()) {
                md.append("\nIt prints:\n\n```text\n").append(printed).append(printed.endsWith("\n") ? "" : "\n").append("```\n");
            }
            return md.toString();
        }
    }

    /** @return every example by its id, in the order of {@link #EXAMPLES} and of the methods */
    static Map<String, Example> examples() {
        Map<String, Example> all = new LinkedHashMap<>();
        for (Class<? extends SkillExample> owner : EXAMPLES) {
            String source = read(SOURCES.resolve(owner.getSimpleName() + ".java"));
            List<String[]> imports = new ArrayList<>();
            Matcher im = IMPORT.matcher(source);
            while (im.find()) {
                String pkg = im.group(2);
                if (!pkg.startsWith("org.junit") && !pkg.startsWith("org.assertj")) {
                    imports.add(new String[] {im.group(0), im.group(3)});
                }
            }
            Matcher region = REGION.matcher(source);
            while (region.find()) {
                String indent = region.group(2);
                String code = region.group(4).lines()
                    .map(line -> line.startsWith(indent) ? line.substring(indent.length()) : line.strip())
                    .reduce((a, b) -> a + "\n" + b).orElse("");
                List<String> used = imports.stream()
                    .filter(i -> Pattern.compile("\\b" + i[1] + "\\b").matcher(code).find())
                    .map(i -> i[0]).toList();
                Example ex = new Example(region.group(3), owner, region.group(1), used, code);
                if (all.put(ex.id(), ex) != null) {
                    throw new IllegalStateException("two examples have the id " + ex.id());
                }
            }
        }
        return all;
    }

    /**
     * @param ex an example
     * @return what it prints, run as its test runs it
     */
    static String run(Example ex) {
        try {
            SkillExample test = (SkillExample) ex.owner().getDeclaredConstructor().newInstance();
            test.captureOut();
            try {
                Method m = ex.owner().getDeclaredMethod(ex.method());
                m.setAccessible(true);
                m.invoke(test);
                return test.out();
            } finally {
                test.restoreOut();
            }
        } catch (ReflectiveOperationException ex2) {
            throw new IllegalStateException("the example " + ex.id() + " failed", ex2);
        }
    }

    /** @return the pages of the skill as they should be, by their paths */
    static Map<Path, String> expected() {
        Map<String, Example> examples = examples();
        Map<String, String> printed = new LinkedHashMap<>();
        Map<Path, String> pages = new LinkedHashMap<>();
        for (Path page : pages()) {
            String md = read(page);
            Matcher mark = MARK.matcher(md);
            StringBuilder out = new StringBuilder();
            while (mark.find()) {
                Example ex = examples.get(mark.group(2));
                if (ex == null) {
                    throw new IllegalStateException(ROOT.relativize(page) + " shows the example " + mark.group(2)
                        + ", which no test of org.krmdemo.examples has");
                }
                String text = ex.markdown(printed.computeIfAbsent(ex.id(), id -> run(ex)));
                mark.appendReplacement(out, Matcher.quoteReplacement(mark.group(1) + text + mark.group(4)));
            }
            mark.appendTail(out);
            pages.put(page, out.toString());
        }
        return pages;
    }

    /** @return SKILL.md and the pages of references/ */
    static List<Path> pages() {
        try (Stream<Path> refs = Files.list(SKILL.resolve("references"))) {
            List<Path> all = new ArrayList<>(List.of(SKILL.resolve("SKILL.md")));
            all.addAll(refs.filter(p -> p.toString().endsWith(".md")).sorted().toList());
            return all;
        } catch (IOException ioEx) {
            throw new UncheckedIOException(ioEx);
        }
    }

    /**
     * Writes the pages ({@code ./gradlew :core-utils:updateDocs}).
     *
     * @param args none
     * @throws IOException when a page cannot be written
     */
    public static void main(String[] args) throws IOException {
        for (Map.Entry<Path, String> page : expected().entrySet()) {
            if (!read(page.getKey()).equals(page.getValue())) {
                Files.writeString(page.getKey(), page.getValue());
                System.out.println("updated " + ROOT.relativize(page.getKey()));
            }
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException ioEx) {
            throw new UncheckedIOException(ioEx);
        }
    }

    /** the root of the repository: the working directory of Gradle's tests is the module, of updateDocs the root */
    private static Path root() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.isRegularFile(dir.resolve("settings.gradle.kts"))) {
            dir = dir.getParent();
        }
        if (dir == null) {
            throw new IllegalStateException("not inside the repository: " + Path.of("").toAbsolutePath());
        }
        return dir;
    }
}
