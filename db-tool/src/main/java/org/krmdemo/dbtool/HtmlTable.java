package org.krmdemo.dbtool;

import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link QueryResult} as one self-contained HTML page, light and dark, with no JavaScript (#305).
 * <ul>
 *     <li><b>Sorting:</b> the arrows in a header sort by that column. Each order is a copy of the rows that CSS
 *     shows when its radio button is checked, so a page with many rows sorts only up to {@link #MAX_SORTED_CELLS}.</li>
 *     <li><b>Toggle filters:</b> a column with at most {@link #MAX_FILTER_VALUES} different values (NULL counts
 *     as one) gets a checkbox per value; an unchecked value hides its rows in every order.</li>
 * </ul>
 */
public final class HtmlTable {

    /** the most cells of all the sorted copies together; above it the page has no sorting */
    static final int MAX_SORTED_CELLS = 200_000;

    /** the most different values of a column that still gets toggle filters */
    static final int MAX_FILTER_VALUES = 8;

    private HtmlTable() {
    }

    /**
     * @param result the result
     * @param title  the title of the page (the statement, as a rule)
     * @return the page
     */
    public static String page(QueryResult result, String title) {
        List<QueryResult.Column> columns = result.columns();
        List<List<Object>> rows = result.rows();
        int n = columns.size();
        boolean sortable = !rows.isEmpty() && (long) rows.size() * n * (2L * n + 1) <= MAX_SORTED_CELLS;

        // the filters: the column -> its values in the order they appear
        Map<Integer, List<String>> filters = new LinkedHashMap<>();
        for (int c = 0; c < n; c++) {
            List<String> values = new ArrayList<>();
            for (List<Object> row : rows) {
                String v = ConsoleTable.text(row.get(c));
                if (!values.contains(v)) {
                    values.add(v);
                    if (values.size() > MAX_FILTER_VALUES) {
                        break;
                    }
                }
            }
            if (values.size() >= 2 && values.size() <= MAX_FILTER_VALUES && values.size() < rows.size()) {
                filters.put(c, values);
            }
        }

        StringBuilder css = new StringBuilder(STYLE);
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            .append("<title>").append(escape(title)).append("</title>\n<style>\n");
        int cssAt = sb.length();
        sb.append("</style>\n</head>\n<body>\n<main class=\"dbt\">\n")
            .append("<h1><code>").append(escape(title)).append("</code></h1>\n");

        // the inputs come first: CSS reaches the table through "~"
        List<String> orders = new ArrayList<>();
        if (sortable) {
            orders.add("s");
            for (int c = 0; c < n; c++) {
                orders.add("s" + c + "a");
                orders.add("s" + c + "d");
            }
            for (String id : orders) {
                sb.append("<input type=\"radio\" name=\"sort\" id=\"").append(id).append('"')
                    .append(id.equals("s") ? " checked" : "").append(" hidden>\n");
                css.append('#').append(id).append(":checked~table .").append(id).append("{display:table-row-group}\n");
                if (!id.equals("s")) {
                    css.append('#').append(id).append(":checked~table label[for=").append(id).append("]{opacity:1;color:var(--accent)}\n");
                }
            }
        }
        filters.forEach((c, values) -> {
            for (int v = 0; v < values.size(); v++) {
                String id = "f" + c + "-" + v;
                sb.append("<input type=\"checkbox\" id=\"").append(id).append("\" checked hidden>\n");
                css.append('#').append(id).append(":not(:checked)~table tr.").append(id).append("{display:none}\n");
                css.append('#').append(id).append(":not(:checked)~.filters label[for=").append(id).append("]{opacity:.45;text-decoration:line-through}\n");
            }
        });
        if (!filters.isEmpty()) {
            sb.append("<div class=\"filters\">\n");
            filters.forEach((c, values) -> {
                sb.append("<span class=\"group\"><b>").append(escape(columns.get(c).name())).append("</b>");
                for (int v = 0; v < values.size(); v++) {
                    sb.append(" <label for=\"f").append(c).append('-').append(v).append("\">").append(escape(values.get(v))).append("</label>");
                }
                sb.append("</span>\n");
            });
            sb.append("</div>\n");
        }

        sb.append("<table>\n<thead><tr>");
        for (int c = 0; c < n; c++) {
            QueryResult.Column col = columns.get(c);
            sb.append("<th").append(col.numeric() ? " class=\"num\"" : "").append(" title=\"").append(escape(col.typeName())).append("\">")
                .append(escape(col.name()));
            if (sortable) {
                sb.append(" <label for=\"s").append(c).append("a\" title=\"ascending\">▲</label>")
                    .append("<label for=\"s").append(c).append("d\" title=\"descending\">▼</label>");
            }
            sb.append("</th>");
        }
        sb.append("</tr></thead>\n");
        if (!sortable) {
            body(sb, result, filters, indices(rows.size()), null);
        } else {
            for (String id : orders) {
                List<Integer> order = indices(rows.size());
                if (!id.equals("s")) {
                    int c = Integer.parseInt(id.substring(1, id.length() - 1));
                    Comparator<Integer> cmp = (a, b) -> compare(rows.get(a).get(c), rows.get(b).get(c));
                    order.sort(id.endsWith("a") ? cmp : cmp.reversed());
                }
                body(sb, result, filters, order, id);
            }
        }
        sb.append("</table>\n");
        int count = rows.size();
        sb.append("<p class=\"foot\">").append(count).append(count == 1 ? " row" : " rows")
            .append(result.truncated() ? ", more were cut off by the limit" : "")
            .append(", ").append(result.millis()).append(" ms")
            .append(sortable || rows.isEmpty() ? "" : "; too many rows to sort on the page")
            .append(" · made by <a href=\"https://github.com/krm-demo/core-utils/tree/main/db-tool\">db-tool</a></p>\n");
        sb.append("</main>\n</body>\n</html>\n");
        sb.insert(cssAt, css);
        return sb.toString();
    }

    private static void body(StringBuilder sb, QueryResult result, Map<Integer, List<String>> filters,
                             List<Integer> order, String id) {
        sb.append(id == null ? "<tbody>\n" : "<tbody class=\"" + id + "\">\n");
        for (int r : order) {
            List<Object> row = result.rows().get(r);
            StringBuilder classes = new StringBuilder();
            filters.forEach((c, values) -> classes.append(classes.isEmpty() ? "" : " ")
                .append('f').append(c).append('-').append(values.indexOf(ConsoleTable.text(row.get(c)))));
            sb.append(classes.isEmpty() ? "<tr>" : "<tr class=\"" + classes + "\">");
            for (int c = 0; c < row.size(); c++) {
                Object v = row.get(c);
                String cls = v == null ? "null" : v instanceof Number ? "num" : v instanceof TemporalAccessor ? "time" : "";
                sb.append(cls.isEmpty() ? "<td>" : "<td class=\"" + cls + "\">").append(escape(v == null ? "NULL" : v.toString())).append("</td>");
            }
            sb.append("</tr>\n");
        }
        sb.append("</tbody>\n");
    }

    /** NULL last; numbers as numbers; the rest by its natural order when the values are comparable, else as text */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static int compare(Object a, Object b) {
        if (a == null || b == null) {
            return a == null ? (b == null ? 0 : 1) : -1;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return new java.math.BigDecimal(x.toString()).compareTo(new java.math.BigDecimal(y.toString()));
        }
        if (a instanceof Comparable ca && a.getClass() == b.getClass()) {
            return ca.compareTo(b);
        }
        return a.toString().compareToIgnoreCase(b.toString());
    }

    private static List<Integer> indices(int size) {
        List<Integer> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(i);
        }
        return list;
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static final String STYLE = """
        :root{color-scheme:light dark;--bg:#fff;--fg:#1f2328;--muted:#656d76;--line:#d0d7de;--head:#f6f8fa;
          --accent:#0969da;--num:#116329;--time:#953800;--zebra:#f6f8fa80}
        @media (prefers-color-scheme:dark){:root{--bg:#0d1117;--fg:#e6edf3;--muted:#8d96a0;--line:#30363d;
          --head:#161b22;--accent:#4493f8;--num:#3fb950;--time:#f0883e;--zebra:#161b2280}}
        body{margin:0;background:var(--bg);color:var(--fg);font:14px/1.45 -apple-system,BlinkMacSystemFont,"Segoe UI",Helvetica,Arial,sans-serif}
        .dbt{padding:16px 20px;max-width:100%;box-sizing:border-box}
        h1{font-size:14px;font-weight:600;margin:0 0 12px}
        h1 code{white-space:pre-wrap;word-break:break-word}
        table{border-collapse:collapse;font:13px/1.4 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace}
        th,td{border:1px solid var(--line);padding:4px 10px;text-align:left;vertical-align:top;white-space:pre-wrap}
        th{background:var(--head);position:sticky;top:0;white-space:nowrap}
        th.num,td.num{text-align:right}
        td.num{color:var(--num)} td.time{color:var(--time)} td.null{color:var(--muted);font-style:italic}
        tbody tr:nth-child(even){background:var(--zebra)}
        th label{cursor:pointer;opacity:.35;font-size:10px;padding:0 1px;user-select:none}
        th label:hover{opacity:.8}
        tbody[class]{display:none}
        .filters{display:flex;flex-wrap:wrap;gap:6px 18px;margin:0 0 10px;font-size:13px}
        .filters label{cursor:pointer;border:1px solid var(--line);border-radius:10px;padding:0 8px;margin-left:4px;user-select:none}
        .foot{color:var(--muted);font-size:12px;margin:8px 0 0}
        .foot a{color:inherit}
        """;
}
