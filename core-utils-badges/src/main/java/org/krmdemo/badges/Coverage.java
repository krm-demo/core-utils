package org.krmdemo.badges;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Code coverage of a whole project from a <a href="https://www.jacoco.org/jacoco/">JaCoCo</a> XML report
 * ({@code build/reports/jacoco/test/jacocoTestReport.xml} in Gradle, {@code target/site/jacoco/jacoco.xml} in Maven).
 *
 * @param counters the totals of the report by counter type
 */
public record Coverage(Map<Counter, Count> counters) {

    /** what JaCoCo counts */
    public enum Counter {
        /** bytecode instructions */
        INSTRUCTION,
        /** branches of {@code if} and {@code switch} */
        BRANCH,
        /** source lines */
        LINE,
        /** cyclomatic complexity */
        COMPLEXITY,
        /** methods */
        METHOD,
        /** classes */
        CLASS
    }

    /**
     * @param missed  not covered by tests
     * @param covered covered by tests
     */
    public record Count(long missed, long covered) {

        /** @return missed + covered */
        public long total() {
            return missed + covered;
        }

        /** @return covered in percent, or {@link Double#NaN} when there is nothing to cover */
        public double percent() {
            return total() == 0 ? Double.NaN : 100.0 * covered / total();
        }
    }

    /**
     * How good a coverage is, with the colors that coverage badges usually have.
     */
    public enum Range {
        /** 95% and more */
        GOOD(95, "4c1"),
        /** from 90% up to 95% */
        ACCEPTABLE(90, "a3c51c"),
        /** from 75% up to 90% */
        MEDIUM(75, "dfb317"),
        /** below 75% */
        LOW(0, "e05d44"),
        /** no data */
        UNKNOWN(-1, "9f9f9f");

        private final int from;
        private final String color;

        Range(int from, String color) {
            this.from = from;
            this.color = color;
        }

        /** @return the lowest percent of this range */
        public int from() {
            return from;
        }

        /** @return the badge color of this range (hex digits) */
        public String color() {
            return color;
        }

        /**
         * @param percent a coverage in percent
         * @return its range
         */
        public static Range of(double percent) {
            if (Double.isNaN(percent) || percent < 0 || percent > 100) {
                return UNKNOWN;
            }
            // from the highest range down; LOW starts at 0, so it takes whatever the others do not
            return Arrays.stream(values()).filter(range -> percent >= range.from).findFirst().orElseThrow();
        }
    }

    /**
     * @param counters the totals of the report by counter type
     */
    public Coverage {
        counters = Map.copyOf(counters);
    }

    /**
     * @param counter a counter type
     * @return its total, if the report has it
     */
    public Optional<Count> count(Counter counter) {
        return Optional.ofNullable(counters.get(counter));
    }

    /**
     * @return line coverage in percent (what coverage badges usually show), or {@link Double#NaN}
     */
    public double linePercent() {
        return count(Counter.LINE).map(Count::percent).orElse(Double.NaN);
    }

    /**
     * Reads the totals of a JaCoCo XML report (the counters right under {@code <report>}).
     *
     * @param jacocoXml the report file
     * @return the coverage of the whole report
     */
    public static Coverage fromJacocoXml(Path jacocoXml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // JaCoCo reports declare a DTD that is not available offline: never load it
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            Document doc = factory.newDocumentBuilder().parse(jacocoXml.toFile());
            Map<Counter, Count> counters = new EnumMap<>(Counter.class);
            for (Node node = doc.getDocumentElement().getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element el && el.getTagName().equals("counter")) {
                    counters.put(Counter.valueOf(el.getAttribute("type")), new Count(
                        Long.parseLong(el.getAttribute("missed")), Long.parseLong(el.getAttribute("covered"))));
                }
            }
            return new Coverage(counters);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read the JaCoCo report " + jacocoXml, ioEx);
        } catch (Exception ex) {
            throw new IllegalArgumentException("not a JaCoCo XML report: " + jacocoXml, ex);
        }
    }
}
