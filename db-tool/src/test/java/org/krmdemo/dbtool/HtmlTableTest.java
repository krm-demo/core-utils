package org.krmdemo.dbtool;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The HTML page of a result (#305): sorting and toggle filters with CSS only.
 */
class HtmlTableTest {

    static final List<QueryResult.Column> COLUMNS = List.of(
        new QueryResult.Column("ID", "INTEGER", java.sql.Types.INTEGER),
        new QueryResult.Column("CUSTOMER", "VARCHAR", java.sql.Types.VARCHAR),
        new QueryResult.Column("PLACED", "DATE", java.sql.Types.DATE),
        new QueryResult.Column("STATUS", "VARCHAR", java.sql.Types.VARCHAR));

    static QueryResult orders() {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(Arrays.asList(2, "Bob <b>", LocalDate.of(2026, 12, 15), "paid"));
        rows.add(Arrays.asList(10, "Ann", LocalDate.of(2026, 12, 1), null));
        rows.add(Arrays.asList(1, "Cy", LocalDate.of(2026, 12, 29), "paid"));
        return new QueryResult(COLUMNS, rows, false, 5);
    }

    /** the first cells of the rows of the body with this class */
    static List<String> firstCells(String page, String order) {
        Matcher body = Pattern.compile("<tbody class=\"" + order + "\">(.*?)</tbody>", Pattern.DOTALL).matcher(page);
        assertThat(body.find()).as(order).isTrue();
        Matcher cell = Pattern.compile("<tr[^>]*><td[^>]*>([^<]*)</td>").matcher(body.group(1));
        List<String> cells = new ArrayList<>();
        while (cell.find()) {
            cells.add(cell.group(1));
        }
        return cells;
    }

    @Test
    void sorting() {
        String page = HtmlTable.page(orders(), "select * from orders");
        assertThat(firstCells(page, "s")).containsExactly("2", "10", "1");
        assertThat(firstCells(page, "s0a")).containsExactly("1", "2", "10");    // numbers as numbers
        assertThat(firstCells(page, "s0d")).containsExactly("10", "2", "1");
        assertThat(firstCells(page, "s2a")).containsExactly("10", "2", "1");    // dates
        assertThat(firstCells(page, "s3a")).containsExactly("2", "1", "10");    // NULL last
        assertThat(page).contains("<input type=\"radio\" name=\"sort\" id=\"s\" checked hidden>",
            "#s0d:checked~table .s0d{display:table-row-group}", "<label for=\"s0a\" title=\"ascending\">▲</label>");
    }

    @Test
    void filters() {
        String page = HtmlTable.page(orders(), "select * from orders");
        // STATUS has two values (paid, NULL) in three rows; ID, CUSTOMER and PLACED are all different
        assertThat(page).contains("<span class=\"group\"><b>STATUS</b> <label for=\"f3-0\">paid</label> <label for=\"f3-1\">NULL</label></span>",
            "#f3-1:not(:checked)~table tr.f3-1{display:none}", "<tr class=\"f3-1\"><td class=\"num\">10</td>");
        assertThat(page).doesNotContain("f0-0", "f1-0", "f2-0");
    }

    @Test
    void escapingAndNoScript() {
        String page = HtmlTable.page(orders(), "select * from orders where name <> '&'");
        assertThat(page).contains("<title>select * from orders where name &lt;&gt; '&amp;'</title>", "Bob &lt;b&gt;",
            "<td class=\"null\">NULL</td>", "<td class=\"time\">2026-12-15</td>", "prefers-color-scheme:dark")
            .doesNotContain("<script", "Bob <b>");
    }

    @Test
    void tooManyRowsToSort() {
        List<List<Object>> rows = new ArrayList<>();
        for (int i = 0; i < 6000; i++) {
            rows.add(Arrays.asList(i, "c" + i, LocalDate.of(2026, 1, 1).plusDays(i % 365), i % 2 == 0 ? "paid" : "open"));
        }
        String page = HtmlTable.page(new QueryResult(COLUMNS, rows, true, 9), "big");
        assertThat(page).doesNotContain("name=\"sort\"", "▲").contains("<tbody>\n",
            "6000 rows, more were cut off by the limit, 9 ms; too many rows to sort on the page", "<label for=\"f3-1\">open</label>");
    }

    /** SQL NULL inside an array shows like a NULL cell (#340); JSON keeps {@code null} */
    @Test
    void nullInsideArray() {
        assertThat(ConsoleTable.text(Arrays.asList("x", null))).isEqualTo("[x, NULL]");
        assertThat(ConsoleTable.text(Arrays.asList(List.of(1), Arrays.asList(null, 2)))).isEqualTo("[[1], [NULL, 2]]");
        assertThat(ConsoleTable.text(List.of())).isEqualTo("[]");
        List<List<Object>> rows = new ArrayList<>();
        rows.add(Arrays.asList(1, "Ann", LocalDate.of(2026, 12, 1), Arrays.asList("a", null)));
        String page = HtmlTable.page(new QueryResult(COLUMNS, rows, false, 1), "arrays");
        assertThat(page).contains("<td>[a, NULL]</td>").doesNotContain("[a, null]");
    }
}
