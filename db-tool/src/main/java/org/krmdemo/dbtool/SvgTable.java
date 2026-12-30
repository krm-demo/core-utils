package org.krmdemo.dbtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.plot.SvgRaster;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A {@link QueryResult} as a picture (#306): the console table drawn by {@link CuAnsi}.
 * <ul>
 *     <li>A result that fits on one page, in one order, is a still SVG.</li>
 *     <li>More pages, or more orders ({@code --order-by}), are screens of a recording that the SVG plays one
 *     after another, in a loop, with CSS animations only (no JavaScript, so it moves in an {@code <img>} too).
 *     The first screen is also the last, so that it is what is seen where the animation does not run.</li>
 *     <li>Mail clients and messengers that show no SVG get a {@link #png} of the first screen,
 *     or a {@link #gif} that plays the same screens.</li>
 * </ul>
 */
public final class SvgTable {

    /**
     * One order of the rows: by a column, ascending or descending.
     *
     * @param column     the name of the column, as in the result (case ignored)
     * @param descending {@code true} for the largest first
     */
    public record Order(String column, boolean descending) {

        /**
         * @param spec {@code COLUMN}, {@code COLUMN:asc} or {@code COLUMN:desc}
         * @return the order
         */
        public static Order parse(String spec) {
            int colon = spec.lastIndexOf(':');
            String suffix = colon < 0 ? "" : spec.substring(colon + 1).toLowerCase(Locale.ROOT);
            if (suffix.equals("asc") || suffix.equals("desc")) {
                return new Order(spec.substring(0, colon), suffix.equals("desc"));
            }
            return new Order(spec, false);
        }
    }

    /**
     * How a result is cut into screens.
     *
     * @param pageRows    the most rows on one screen
     * @param seconds     how long each screen is shown
     * @param orders      the orders after the one of the query; each starts again at its first page
     * @param title       the title of the terminal window ({@code null} for none)
     */
    public record Layout(int pageRows, double seconds, List<Order> orders, String title) {
    }

    private SvgTable() {
    }

    /**
     * @param result the result
     * @param layout how it is cut into screens
     * @return the screens: ANSI text, the table of a page with a line that says which page and which order
     * @throws IllegalArgumentException when an order names a column that the result does not have
     */
    public static List<String> screens(QueryResult result, Layout layout) {
        List<String> screens = new ArrayList<>();
        List<Order> orders = new ArrayList<>();
        orders.add(null);
        orders.addAll(layout.orders());
        int total = result.rows().size();
        int pages = Math.max(1, (total + layout.pageRows() - 1) / layout.pageRows());
        int[] widths = ConsoleTable.widths(result);   // the same on every screen: the table does not jump
        for (Order order : orders) {
            List<List<Object>> rows = new ArrayList<>(result.rows());
            String sorted = "";
            if (order != null) {
                int c = columnIndex(result, order.column());
                Comparator<List<Object>> cmp = (a, b) -> HtmlTable.compare(a.get(c), b.get(c));
                rows.sort(order.descending() ? (a, b) -> {
                    // NULL stays last in both directions
                    Object x = a.get(c), y = b.get(c);
                    return x == null || y == null ? HtmlTable.compare(x, y) : -cmp.compare(a, b);
                } : cmp);
                sorted = " · sorted by " + result.columns().get(c).name() + (order.descending() ? " ↓" : " ↑");
            }
            for (int p = 0; p < pages; p++) {
                int from = p * layout.pageRows(), to = Math.min(total, from + layout.pageRows());
                QueryResult page = new QueryResult(result.columns(), rows.subList(from, to), false, result.millis());
                String footer = (total == 0 ? "(0 rows" : pages == 1 ? "(" + total + (total == 1 ? " row" : " rows")
                    : "(rows " + (from + 1) + "–" + to + " of " + total)
                    + (result.truncated() ? ", more were cut off by the limit" : "")
                    + (pages > 1 ? ", page " + (p + 1) + " of " + pages : "") + sorted + ")";
                screens.add(ConsoleTable.render(page, true, footer, widths));
            }
        }
        return screens;
    }

    static int columnIndex(QueryResult result, String name) {
        for (int i = 0; i < result.columns().size(); i++) {
            if (result.columns().get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("no column " + name + " to sort by; the columns are "
            + String.join(", ", result.columns().stream().map(QueryResult.Column::name).toList()));
    }

    /**
     * @param result the result
     * @param layout how it is cut into screens
     * @return the screens as {@link CuAnsi}: a still text for one screen, else a recording that plays them in a loop
     */
    static CuAnsi ansi(QueryResult result, Layout layout) {
        List<String> screens = screens(result, layout);
        CuAnsi ansi;
        if (screens.size() == 1) {
            ansi = CuAnsi.of(screens.getFirst());
        } else {
            int width = 0, height = 0;
            for (String screen : screens) {
                List<String> lines = CuAnsi.strip(screen).lines().toList();
                height = Math.max(height, lines.size());
                for (String line : lines) {
                    width = Math.max(width, line.codePointCount(0, line.length()));
                }
            }
            // the last screen is what is seen where the animation does not run (a renderer without CSS animations,
            // a mail client that turns the SVG into a picture): so the first screen comes again at the end
            screens = new ArrayList<>(screens);
            screens.add(screens.getFirst());
            StringBuilder cast = new StringBuilder();
            cast.append("{\"version\": 2, \"width\": ").append(width).append(", \"height\": ").append(height)
                .append(", \"idle_time_limit\": ").append(layout.seconds()).append("}\n");
            for (int i = 0; i < screens.size(); i++) {
                String out = "\u001b[2J\u001b[H" + screens.get(i).stripTrailing().replace("\n", "\r\n");
                cast.append('[').append(String.format(Locale.ROOT, "%.3f", i * layout.seconds())).append(", \"o\", ")
                    .append(json(out)).append("]\n");
            }
            ansi = CuAnsi.cast(cast.toString(), layout.seconds()).loop(true);
        }
        return layout.title() == null ? ansi : ansi.terminal(layout.title());
    }

    /**
     * @return the SVG: still for one screen, else animated with CSS
     */
    public static String svg(QueryResult result, Layout layout) {
        return ansi(result, layout).svg();
    }

    /**
     * @return a GIF that plays the same screens (one frame for one screen)
     */
    public static byte[] gif(QueryResult result, Layout layout) {
        return ansi(result, layout).gif();
    }

    /**
     * @return a PNG of the first screen, twice the size for sharp text
     */
    public static byte[] png(QueryResult result, Layout layout) {
        String first = screens(result, layout).getFirst();
        CuAnsi still = CuAnsi.of(first);
        return SvgRaster.png((layout.title() == null ? still : still.terminal(layout.title())).svg(), 2);
    }

    private static String json(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : text.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                default -> sb.append(ch < 0x20 ? String.format("\\u%04x", (int) ch) : String.valueOf(ch));
            }
        }
        return sb.append('"').toString();
    }
}
