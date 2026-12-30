package org.krmdemo.badges.maven;

import org.krmdemo.badges.report.ConsoleSummary;

import java.util.Map;

/** The style of the console summary in Maven. */
final class SummaryStyle {

    /**
     * @param styleColor  Maven's {@code style.color}: {@code always}, {@code never} or {@code auto}
     * @param interactive false in batch mode ({@code -B})
     * @return colors with {@code always}; plain text with {@code never} or {@code -B}; otherwise as
     *         {@link ConsoleSummary.Style#detect} finds the environment and the console
     */
    static ConsoleSummary.Style of(String styleColor, boolean interactive) {
        return of(styleColor, interactive, System.getenv(), ConsoleSummary.terminal());
    }

    static ConsoleSummary.Style of(String styleColor, boolean interactive, Map<String, String> env, boolean terminal) {
        return switch (styleColor == null ? "auto" : styleColor) {
            case "always" -> ConsoleSummary.Style.COLOR;
            case "never" -> ConsoleSummary.Style.PLAIN;
            default -> interactive ? ConsoleSummary.Style.detect(env, terminal) : ConsoleSummary.Style.PLAIN;
        };
    }

    private SummaryStyle() {
    }
}
