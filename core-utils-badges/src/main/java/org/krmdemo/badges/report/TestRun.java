package org.krmdemo.badges.report;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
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

    /** @return from the start of the first engine to the end of the last */
    public Duration duration() {
        return roots.stream().map(Item::duration).reduce(Duration.ZERO, Duration::plus);
    }

    /**
     * Reads an Open Test Reporting XML file (the event format: {@code <e:started>}, {@code <e:reported>},
     * {@code <e:finished>}).
     *
     * @param name the name of the run
     * @param xml  the file
     * @return the run
     */
    public static TestRun read(String name, Path xml) {
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            doc = factory.newDocumentBuilder().parse(xml.toFile());
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read " + xml, ioEx);
        } catch (Exception ex) {
            throw new IllegalArgumentException("not an Open Test Reporting XML file: " + xml, ex);
        }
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
