package org.krmdemo.dbtool;

import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;

/**
 * A {@link QueryResult} as a table with box-drawing lines, with ANSI styles or plain:
 * the header bold, numbers to the right, NULL dimmed, and a last line with the number of rows and the time.
 */
public final class ConsoleTable {

    /** the widest a cell gets; longer values end with "…" */
    static final int MAX_WIDTH = 60;

    private static final String RESET = "\u001b[0m";
    private static final String BOLD = "\u001b[1m";
    private static final String DIM = "\u001b[2m";
    private static final String CYAN = "\u001b[36m";
    private static final String GREEN = "\u001b[32m";
    private static final String YELLOW = "\u001b[33m";

    private ConsoleTable() {
    }

    /**
     * @param result the result
     * @param ansi   {@code true} for ANSI styles, {@code false} for plain text
     * @return the table, every line ending with a line break
     */
    public static String render(QueryResult result, boolean ansi) {
        List<QueryResult.Column> columns = result.columns();
        List<List<String>> cells = new ArrayList<>();
        for (List<Object> row : result.rows()) {
            List<String> line = new ArrayList<>();
            for (Object value : row) {
                line.add(cut(text(value)));
            }
            cells.add(line);
        }
        int[] widths = new int[columns.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = cut(columns.get(i).name()).length();
            for (List<String> line : cells) {
                widths[i] = Math.max(widths[i], line.get(i).length());
            }
        }
        StringBuilder sb = new StringBuilder();
        rule(sb, widths, '┌', '┬', '┐', ansi);
        sb.append(style(ansi, DIM, "│"));
        for (int i = 0; i < widths.length; i++) {
            String name = cut(columns.get(i).name());
            String padded = columns.get(i).numeric() ? pad(name, widths[i], true) : pad(name, widths[i], false);
            sb.append(' ').append(style(ansi, BOLD + CYAN, padded)).append(' ').append(style(ansi, DIM, "│"));
        }
        sb.append('\n');
        rule(sb, widths, '├', '┼', '┤', ansi);
        for (int r = 0; r < cells.size(); r++) {
            sb.append(style(ansi, DIM, "│"));
            for (int i = 0; i < widths.length; i++) {
                Object value = result.rows().get(r).get(i);
                String padded = pad(cells.get(r).get(i), widths[i], columns.get(i).numeric() || value instanceof Number);
                String color = value == null ? DIM : value instanceof Number ? GREEN
                    : value instanceof TemporalAccessor ? YELLOW : "";
                sb.append(' ').append(style(ansi, color, padded)).append(' ').append(style(ansi, DIM, "│"));
            }
            sb.append('\n');
        }
        rule(sb, widths, '└', '┴', '┘', ansi);
        int n = result.rows().size();
        String footer = "(" + n + (n == 1 ? " row" : " rows") + (result.truncated() ? ", more were cut off by the limit" : "")
            + ", " + result.millis() + " ms)";
        sb.append(style(ansi, DIM, footer)).append('\n');
        return sb.toString();
    }

    static String text(Object value) {
        if (value == null) {
            return "NULL";
        }
        return value.toString().replace("\r\n", "↵").replace('\n', '↵').replace('\t', ' ');
    }

    static String cut(String text) {
        return text.length() <= MAX_WIDTH ? text : text.substring(0, MAX_WIDTH - 1) + "…";
    }

    private static String pad(String text, int width, boolean right) {
        String spaces = " ".repeat(width - text.length());
        return right ? spaces + text : text + spaces;
    }

    private static String style(boolean ansi, String codes, String text) {
        return ansi && !codes.isEmpty() ? codes + text + RESET : text;
    }

    private static void rule(StringBuilder sb, int[] widths, char left, char middle, char right, boolean ansi) {
        StringBuilder line = new StringBuilder().append(left);
        for (int i = 0; i < widths.length; i++) {
            line.append("─".repeat(widths[i] + 2)).append(i == widths.length - 1 ? right : middle);
        }
        sb.append(style(ansi, DIM, line.toString())).append('\n');
    }
}
