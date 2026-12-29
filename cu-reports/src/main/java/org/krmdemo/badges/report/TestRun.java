package org.krmdemo.badges.report;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One run of JUnit as its <a href="https://github.com/ota4j-team/open-test-reporting">Open Test Reporting</a> XML
 * tells it ({@code open-test-report.xml}, written when {@code junit.platform.reporting.open.xml.enabled=true}): the
 * tree of containers and tests, the result and the time of each, the stack trace of a failure, the tags, and the
 * files and values that the tests published ({@code TestReporter.publishFile}, {@code publishEntry}).
 *
 * @param name   the name of the run (the Gradle task, like {@code test} or {@code integrationTest})
 * @param dir    the directory of the XML file: the paths of the attached files are relative to it
 * @param system where it ran: the operating system, Java, the host, the git branch and commit
 * @param roots  the engines (JUnit Jupiter, ...) with their containers and tests
 */
public record TestRun(String name, Path dir, Map<String, String> system, List<Item> roots) {

    /**
     * The tag of a demo test: its output is worth a look (pictures, HTML, colored text), which it publishes with
     * {@code TestReporter.publishFile}. A test is a demo test when it, or a container around it, has this tag.
     */
    public static final String DEMO_TAG = "demo";

    /**
     * The key of the entry that names a demo page, a page for readers that the test makes or checks:
     * {@code publishEntry("demo page", "gallery/index.html")}, relative to where the pages are published.
     */
    public static final String DEMO_PAGE = "demo page";

    /** the result of a container or a test */
    public enum Status {
        /** passed */
        SUCCESSFUL,
        /** an assumption was not met: the test did not count */
        ABORTED,
        /** disabled */
        SKIPPED,
        /** failed */
        FAILED,
        /** started and never finished (the JVM ended) */
        UNKNOWN;

        /** @return a failure of a test or of its container */
        public boolean bad() {
            return this == FAILED || this == UNKNOWN;
        }
    }

    /**
     * A file that a test published.
     *
     * @param path      relative to {@link TestRun#dir()}
     * @param mediaType like {@code image/svg+xml} or {@code text/plain; charset=UTF-8}
     */
    public record Attachment(String path, String mediaType) {

        /** @return the name of the file without its directories */
        public String fileName() {
            return path.substring(path.lastIndexOf('/') + 1);
        }

        /** @return a picture that a browser shows */
        public boolean image() {
            return mediaType.startsWith("image/");
        }

        /** @return text, shown as it is */
        public boolean text() {
            return mediaType.startsWith("text/") || mediaType.contains("json") || mediaType.contains("xml");
        }
    }

    /**
     * A container (an engine, a class, a parameterized test, a test factory) or a test.
     *
     * @param id          the id of the XML
     * @param name        what JUnit shows: the display name
     * @param test        a test, not a container
     * @param className   the class of its source, or empty
     * @param methodName  the method of its source, or empty
     * @param tags        the tags
     * @param status      the result
     * @param reason      why it was skipped, or the stack trace of a failure or an abort, or empty
     * @param duration    from the start to the end
     * @param attachments the files it published
     * @param entries     the values it published
     * @param children    what it contains
     */
    public record Item(String id, String name, boolean test, String className, String methodName, List<String> tags,
                       Status status, String reason, Duration duration, List<Attachment> attachments,
                       Map<String, String> entries, List<Item> children) {

        /** @return the tests in it (itself when it is one) */
        public Counts counts() {
            Counts counts = test ? Counts.of(status) : Counts.ZERO;
            for (Item child : children) {
                counts = counts.plus(child.counts());
            }
            if (!test && status.bad() && counts.failed() == 0) {
                counts = counts.plus(Counts.of(Status.FAILED));   // a container failed before its tests ran
            }
            return counts;
        }

        /** @return the container or test, or one inside it, failed */
        public boolean bad() {
            return status.bad() || children.stream().anyMatch(Item::bad);
        }

        /** @return it has the tag {@value TestRun#DEMO_TAG} itself */
        public boolean demoTagged() {
            return tags.contains(DEMO_TAG);
        }

        /**
         * @param inherited a container around it has the tag {@value TestRun#DEMO_TAG}
         * @return the demo tests in it (itself when it is one)
         */
        public long demoTests(boolean inherited) {
            boolean demo = inherited || demoTagged();
            long count = test && demo ? 1 : 0;
            for (Item child : children) {
                count += child.demoTests(demo);
            }
            return count;
        }

        /** @return it published something to look at: a file, or a value other than its output */
        public boolean published() {
            return !attachments.isEmpty()
                || entries.keySet().stream().anyMatch(k -> !k.equals("stdout") && !k.equals("stderr"));
        }

        /** @return the first picture it published */
        public java.util.Optional<Attachment> firstImage() {
            return attachments.stream().filter(Attachment::image).findFirst();
        }

        /** @return the pictures it published itself: the files a browser shows, whatever the tags */
        public long images() {
            return attachments.stream().filter(Attachment::image).count();
        }

        /** @return the tests in it (itself when it is one) that published a picture, whatever the tags */
        public long pictureTests() {
            long count = test && images() > 0 ? 1 : 0;
            for (Item child : children) {
                count += child.pictureTests();
            }
            return count;
        }

        /** @return the demo page it names itself (the entry {@value TestRun#DEMO_PAGE}), or empty */
        public String demoPage() {
            return entries.getOrDefault(DEMO_PAGE, "").strip();
        }

        /** @return the demo pages it or a test in it names (the entry {@value TestRun#DEMO_PAGE}), with the tests */
        public List<Map.Entry<String, Item>> demoPages() {
            List<Map.Entry<String, Item>> pages = new ArrayList<>();
            String page = demoPage();
            if (!page.isEmpty()) {
                pages.add(Map.entry(page, this));
            }
            for (Item child : children) {
                pages.addAll(child.demoPages());
            }
            return pages;
        }

    }

    /**
     * How many tests ended how.
     *
     * @param passed  passed
     * @param failed  failed
     * @param skipped skipped, disabled or aborted
     */
    public record Counts(long passed, long failed, long skipped) {

        /** no tests */
        public static final Counts ZERO = new Counts(0, 0, 0);

        static Counts of(Status status) {
            return switch (status) {
                case SUCCESSFUL -> new Counts(1, 0, 0);
                case FAILED, UNKNOWN -> new Counts(0, 1, 0);
                case ABORTED, SKIPPED -> new Counts(0, 0, 1);
            };
        }

        /** @return all tests */
        public long total() {
            return passed + failed + skipped;
        }

        /**
         * @param other more tests
         * @return the sum
         */
        public Counts plus(Counts other) {
            return new Counts(passed + other.passed, failed + other.failed, skipped + other.skipped);
        }
    }

    /** @return the tests of the whole run */
    public Counts counts() {
        return roots.stream().map(Item::counts).reduce(Counts.ZERO, Counts::plus);
    }

    /** @return the demo tests of the whole run: tagged {@value #DEMO_TAG}, themselves or by a container around them */
    public long demoTests() {
        return roots.stream().mapToLong(r -> r.demoTests(false)).sum();
    }

    /** @return the demo pages that the tests of the run name, with the tests, in the order of the run */
    public List<Map.Entry<String, Item>> demoPages() {
        return roots.stream().flatMap(r -> r.demoPages().stream()).toList();
    }

    /** @return from the start of the first engine to the end of the last */
    public Duration duration() {
        return roots.stream().map(Item::duration).reduce(Duration.ZERO, Duration::plus);
    }

    /**
     * Reads the results of a test run, in either format:
     * <ul>
     *   <li>an Open Test Reporting XML file (the event format: {@code <e:started>}, {@code <e:reported>},
     *       {@code <e:finished>}), with attachments and published values;</li>
     *   <li>the ordinary JUnit XML of Maven Surefire and Gradle ({@code <testsuite>} with {@code <testcase>}): a file,
     *       or a directory with {@code TEST-*.xml} files, like {@code target/surefire-reports} or
     *       {@code build/test-results/test}.</li>
     * </ul>
     *
     * @param name the name of the run
     * @param xml  the file or the directory
     * @return the run
     */
    public static TestRun read(String name, Path xml) {
        if (Files.isDirectory(xml)) {
            List<Path> files;
            try (var list = Files.list(xml)) {
                files = list.filter(f -> f.getFileName().toString().matches("TEST-.*\\.xml")).sorted().toList();
            } catch (IOException ioEx) {
                throw new UncheckedIOException("could not read " + xml, ioEx);
            }
            List<Document> docs = files.stream().map(TestRun::parse).toList();
            return junit(name, xml.toAbsolutePath(), docs);
        }
        Document doc = parse(xml);
        String root = local(doc.getDocumentElement());
        if (root.equals("testsuite") || root.equals("testsuites")) {
            return junit(name, xml.toAbsolutePath().getParent(), List.of(doc));
        }
        return openTestReporting(name, xml, doc);
    }

    /**
     * @param name the name of the run
     * @param file a file that may be JUnit XML of Maven Surefire or Gradle ({@code <testsuite>} or {@code <testsuites>})
     * @return its run; empty when the file is not XML or is another XML (an Open Test Reporting XML, a JaCoCo report)
     */
    public static java.util.Optional<TestRun> junitXml(String name, Path file) {
        Document doc;
        try {
            doc = parse(file);
        } catch (IllegalArgumentException notXml) {
            return java.util.Optional.empty();
        }
        String root = local(doc.getDocumentElement());
        return root.equals("testsuite") || root.equals("testsuites")
            ? java.util.Optional.of(junit(name, file.toAbsolutePath().getParent(), List.of(doc))) : java.util.Optional.empty();
    }

    /**
     * @param dir the directory that JUnit writes its Open Test Reporting XML into
     *            ({@code junit.platform.reporting.output.dir})
     * @return the newest {@code open-test-report*.xml} directly in it; empty when there is none (or no directory)
     */
    public static java.util.Optional<Path> openXml(Path dir) {
        if (!Files.isDirectory(dir)) {
            return java.util.Optional.empty();
        }
        try (var list = Files.list(dir)) {
            return list.filter(f -> f.getFileName().toString().matches("open-test-report.*\\.xml") && Files.isRegularFile(f))
                .max(java.util.Comparator.comparing((Path f) -> f.toFile().lastModified()).thenComparing(Path::toString));
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read " + dir, ioEx);
        }
    }

    private static Document parse(Path xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            return factory.newDocumentBuilder().parse(xml.toFile());
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read " + xml, ioEx);
        } catch (Exception ex) {
            throw new IllegalArgumentException("not an XML file of test results: " + xml, ex);
        }
    }

    /**
     * The JUnit XML of Surefire and Gradle: one engine "JUnit" with a container for each test class (a
     * {@code <testsuite>}) and a test for each {@code <testcase>}.
     */
    private static TestRun junit(String name, Path dir, List<Document> docs) {
        Map<String, String> system = new LinkedHashMap<>();
        Map<String, Builder> classes = new LinkedHashMap<>();
        for (Document doc : docs) {
            Element top = doc.getDocumentElement();
            List<Element> suites = local(top).equals("testsuites")
                ? elements(top).stream().filter(el -> local(el).equals("testsuite")).toList() : List.of(top);
            for (Element suite : suites) {
                for (Element el : elements(suite)) {
                    if (local(el).equals("properties")) {
                        for (Element p : elements(el)) {
                            switch (p.getAttribute("name")) {   // Surefire writes the system properties, Gradle none
                                case "os.name" -> system.putIfAbsent("system", p.getAttribute("value"));
                                case "java.version" -> system.putIfAbsent("Java", p.getAttribute("value"));
                                default -> { }
                            }
                        }
                    }
                }
                Instant start = suite.hasAttribute("timestamp") ? timestamp(suite.getAttribute("timestamp")) : Instant.EPOCH;
                Builder cls = classes.computeIfAbsent(suite.getAttribute("name"),
                    n -> container("[class:" + n + "]", n.substring(n.lastIndexOf('.') + 1), n, start));
                Instant at = start;
                for (Element el : elements(suite)) {
                    switch (local(el)) {
                        case "testcase" -> {
                            String method = el.getAttribute("name");
                            String className = el.hasAttribute("classname") ? el.getAttribute("classname") : cls.className;
                            Builder test = new Builder(cls.id + "/[test:" + method + "]", method, at);
                            test.test = true;
                            test.className = className;
                            test.methodName = method.replaceAll("[(\\[].*", "");
                            test.status = Status.SUCCESSFUL;
                            for (Element r : elements(el)) {
                                switch (local(r)) {
                                    case "failure", "error" -> {
                                        test.status = Status.FAILED;
                                        test.reason = (r.getTextContent().isBlank() ? r.getAttribute("message") : r.getTextContent()).strip();
                                    }
                                    case "skipped" -> {
                                        test.status = Status.SKIPPED;
                                        test.reason = r.getAttribute("message").strip();
                                    }
                                    case "system-out" -> output(test, "stdout", r);
                                    case "system-err" -> output(test, "stderr", r);
                                    default -> { }
                                }
                            }
                            at = at.plus(seconds(el.getAttribute("time")));
                            test.end = at;
                            cls.children.add(test);
                        }
                        case "system-out" -> output(cls, "stdout", el);
                        case "system-err" -> output(cls, "stderr", el);
                        default -> { }
                    }
                }
                Instant end = start.plus(seconds(suite.getAttribute("time")));
                cls.end = cls.end == null || end.isAfter(cls.end) ? end : cls.end;
            }
        }
        Builder engine = container("[engine:junit]", "JUnit", "", classes.values().stream().map(b -> b.start)
            .min(Instant::compareTo).orElse(Instant.EPOCH));
        engine.children.addAll(classes.values());
        for (Builder cls : classes.values()) {
            cls.status = cls.children.stream().anyMatch(t -> t.status.bad()) ? Status.FAILED : Status.SUCCESSFUL;
            engine.end = engine.end == null || cls.end.isAfter(engine.end) ? cls.end : engine.end;
        }
        engine.status = classes.values().stream().anyMatch(c -> c.status.bad()) ? Status.FAILED : Status.SUCCESSFUL;
        List<Builder> roots = classes.isEmpty() ? List.of() : List.of(engine);
        return new TestRun(name, dir, system, roots.stream().map(Builder::build).toList());
    }

    private static Builder container(String id, String name, String className, Instant start) {
        Builder b = new Builder(id, name, start);
        b.className = className;
        b.status = Status.SUCCESSFUL;
        return b;
    }

    private static void output(Builder b, String key, Element el) {
        if (!el.getTextContent().isBlank()) {
            b.entries.merge(key, el.getTextContent(), String::concat);
        }
    }

    private static Duration seconds(String time) {
        try {
            return Duration.ofNanos(Math.round(Double.parseDouble(time.replace(",", "")) * 1e9));
        } catch (NumberFormatException noTime) {
            return Duration.ZERO;
        }
    }

    private static Instant timestamp(String text) {
        try {   // "2026-12-09T22:46:29" without a zone (Surefire, Gradle): taken as UTC
            return java.time.LocalDateTime.parse(text).toInstant(java.time.ZoneOffset.UTC);
        } catch (java.time.format.DateTimeParseException notLocal) {
            try {
                return Instant.parse(text);
            } catch (java.time.format.DateTimeParseException noTime) {
                return Instant.EPOCH;
            }
        }
    }

    private static TestRun openTestReporting(String name, Path xml, Document doc) {
        Map<String, String> system = new LinkedHashMap<>();
        Map<String, Builder> byId = new LinkedHashMap<>();
        List<Builder> roots = new ArrayList<>();
        for (Element event : elements(doc.getDocumentElement())) {
            switch (local(event)) {
                case "infrastructure" -> {
                    for (Element el : elements(event)) {
                        switch (local(el)) {
                            case "operatingSystem" -> system.put("system", el.getTextContent());
                            case "javaVersion" -> system.put("Java", el.getTextContent());
                            case "hostName" -> system.put("host", el.getTextContent());
                            case "branch" -> system.put("branch", el.getTextContent());
                            case "commit" -> system.put("commit", el.getTextContent());
                            default -> { }   // no user name, no git status: nothing personal in a published page
                        }
                    }
                }
                case "started" -> {
                    Builder b = new Builder(event.getAttribute("id"), event.getAttribute("name"),
                        Instant.parse(event.getAttribute("time")));
                    for (Element el : descendants(event)) {
                        switch (local(el)) {
                            case "type" -> b.test = el.getTextContent().startsWith("TEST");
                            case "classSource" -> b.className = el.getAttribute("className");
                            case "methodSource" -> {
                                b.className = el.getAttribute("className");
                                b.methodName = el.getAttribute("methodName");
                            }
                            case "tag" -> b.tags.add(el.getTextContent());
                            default -> { }
                        }
                    }
                    byId.put(b.id, b);
                    Builder parent = byId.get(event.getAttribute("parentId"));
                    (parent == null ? roots : parent.children).add(b);
                }
                case "reported" -> {
                    Builder b = byId.get(event.getAttribute("id"));
                    if (b != null) {
                        for (Element el : descendants(event)) {
                            switch (local(el)) {
                                case "file" -> b.attachments.add(new Attachment(el.getAttribute("path"),
                                    el.getAttribute("mediaType")));
                                case "entry" -> b.entries.put(el.getAttribute("key"), el.getTextContent());
                                case "output" -> b.entries.merge(el.getAttribute("source"), el.getTextContent(), String::concat);
                                default -> { }
                            }
                        }
                    }
                }
                case "finished" -> {
                    Builder b = byId.get(event.getAttribute("id"));
                    if (b != null) {
                        b.end = Instant.parse(event.getAttribute("time"));
                        for (Element el : descendants(event)) {
                            switch (local(el)) {
                                case "result" -> b.status = Status.valueOf(el.getAttribute("status"));
                                case "throwable", "reason" -> b.reason = el.getTextContent().strip();
                                default -> { }
                            }
                        }
                    }
                }
                default -> { }
            }
        }
        return new TestRun(name, xml.toAbsolutePath().getParent(), system, roots.stream().map(Builder::build).toList());
    }

    private static final class Builder {
        final String id;
        final String name;
        final Instant start;
        Instant end;
        boolean test;
        String className = "";
        String methodName = "";
        final List<String> tags = new ArrayList<>();
        Status status = Status.UNKNOWN;
        String reason = "";
        final List<Attachment> attachments = new ArrayList<>();
        final Map<String, String> entries = new LinkedHashMap<>();
        final List<Builder> children = new ArrayList<>();

        Builder(String id, String name, Instant start) {
            this.id = id;
            this.name = name;
            this.start = start;
        }

        Item build() {
            return new Item(id, name, test, className, methodName, List.copyOf(tags), status, reason,
                end == null ? Duration.ZERO : Duration.between(start, end), List.copyOf(attachments),
                java.util.Collections.unmodifiableMap(new LinkedHashMap<>(entries)), children.stream().map(Builder::build).toList());
        }
    }

    private static String local(Element el) {
        String tag = el.getTagName();
        return tag.substring(tag.indexOf(':') + 1);
    }

    private static List<Element> elements(Element parent) {
        List<Element> list = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element el) {
                list.add(el);
            }
        }
        return list;
    }

    private static List<Element> descendants(Element parent) {
        List<Element> list = new ArrayList<>();
        var nodes = parent.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            list.add((Element) Objects.requireNonNull(nodes.item(i)));
        }
        return list;
    }
}
