package org.krmdemo.dbtool;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A result as a picture (#306): screens for pages and orders, a still or animated SVG, a PNG and a GIF.
 */
class SvgTableTest {

    static QueryResult squares(int count) {
        List<List<Object>> rows = new ArrayList<>();
        for (int x = 1; x <= count; x++) {
            rows.add(Arrays.asList(x, x * x, x % 2 == 0 ? "even" : null));
        }
        return new QueryResult(List.of(
            new QueryResult.Column("N", "INTEGER", java.sql.Types.INTEGER),
            new QueryResult.Column("SQUARE", "INTEGER", java.sql.Types.INTEGER),
            new QueryResult.Column("KIND", "VARCHAR", java.sql.Types.VARCHAR)), rows, false, 3);
    }

    static SvgTable.Layout layout(int pageRows, String... orders) {
        return new SvgTable.Layout(pageRows, 2, Arrays.stream(orders).map(SvgTable.Order::parse).toList(), null);
    }

    @Test
    void pagesAndOrders() {
        List<String> screens = SvgTable.screens(squares(12), layout(5, "SQUARE:desc", "kind"));
        assertThat(screens).hasSize(9);
        assertThat(CuAnsi.strip(screens.get(0))).contains("│  1 │", "│  5 │", "(rows 1–5 of 12, page 1 of 3)").doesNotContain("│  6 │");
        assertThat(CuAnsi.strip(screens.get(2))).contains("│ 11 │", "│ 12 │", "(rows 11–12 of 12, page 3 of 3)");
        assertThat(CuAnsi.strip(screens.get(3))).contains("│ 12 │    144 │", "page 1 of 3 · sorted by SQUARE ↓)");
        // ascending by KIND: "even" first, NULL last
        assertThat(CuAnsi.strip(screens.get(6))).contains("│  2 │      4 │ even │", "sorted by KIND ↑)");
        assertThat(CuAnsi.strip(screens.get(8))).contains("│ NULL │").doesNotContain("even");
    }

    @Test
    void descendingKeepsNullLast() {
        List<String> screens = SvgTable.screens(squares(4), layout(10, "KIND:desc"));
        String sorted = CuAnsi.strip(screens.get(1));
        assertThat(sorted.indexOf("even")).isLessThan(sorted.indexOf("NULL"));
    }

    @Test
    void stillAndAnimated() {
        String still = SvgTable.svg(squares(3), layout(20));
        assertThat(still).startsWith("<svg").doesNotContain("@keyframes").doesNotContain("<script");
        String animated = SvgTable.svg(squares(12), layout(5));
        assertThat(animated).startsWith("<svg").contains("@keyframes").doesNotContain("<script");
    }

    @Test
    void pngAndGif() {
        byte[] png = SvgTable.png(squares(12), layout(5));
        assertThat(Arrays.copyOf(png, 4)).containsExactly(0x89, 'P', 'N', 'G');
        byte[] gif = SvgTable.gif(squares(12), layout(5));
        assertThat(new String(gif, 0, 6, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("GIF89a");
    }

    @Test
    void unknownColumn() {
        assertThatThrownBy(() -> SvgTable.screens(squares(3), layout(5, "nope")))
            .hasMessage("no column nope to sort by; the columns are N, SQUARE, KIND");
    }

    @Test
    void fromTheCommandLine(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws java.io.IOException {
        String sql = "select x as n, x*x as square from system_range(1, 12)";
        java.nio.file.Path svg = dir.resolve("squares.svg"), gif = dir.resolve("squares.gif");
        assertThat(DbToolTest.run("query", "--url", "jdbc:h2:mem:", "-o", svg.toString(), "--page-rows", "5",
            "--order-by", "SQUARE:desc", "--title", "squares", sql).exitCode()).isZero();
        assertThat(java.nio.file.Files.readString(svg)).contains("squares", "@keyframes");
        assertThat(DbToolTest.run("query", "--url", "jdbc:h2:mem:", "-o", gif.toString(), sql).exitCode()).isZero();
        assertThat(java.nio.file.Files.size(gif)).isPositive();
        DbToolTest.Run noFile = DbToolTest.run("query", "--url", "jdbc:h2:mem:", "--format", "png", sql);
        assertThat(noFile.exitCode()).isEqualTo(2);
        assertThat(noFile.err()).contains("--format png needs --output <file>: it is not text");
        DbToolTest.Run badOrder = DbToolTest.run("query", "--url", "jdbc:h2:mem:", "--format", "svg", "--order-by", "x", sql);
        assertThat(badOrder.exitCode()).isEqualTo(1);
        assertThat(badOrder.err()).startsWith("db-tool: no column x to sort by; the columns are N, SQUARE");
    }
}
