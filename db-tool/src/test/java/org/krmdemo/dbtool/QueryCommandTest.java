package org.krmdemo.dbtool;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.dbtool.DbToolTest.run;

/**
 * {@code db-tool query} on H2 in memory (#304): no server, no network.
 */
class QueryCommandTest {

    /** the database lives as long as this connection is open */
    static final String URL = "jdbc:h2:mem:orders;DB_CLOSE_DELAY=0";

    static Connection keepAlive;

    @BeforeAll
    static void createTables() throws SQLException {
        keepAlive = DriverManager.getConnection(URL);
        try (Statement st = keepAlive.createStatement()) {
            st.execute("""
                create table orders (id int primary key, customer varchar(40), total decimal(10, 2),
                                     placed date, note varchar(200))""");
            st.execute("""
                insert into orders values
                  (1, 'Ann', 19.99, date '2026-12-01', null),
                  (2, 'Bob', 250.00, date '2026-12-15', 'gift wrap'),
                  (3, 'Cy', 7.50, date '2026-12-29', 'two lines\nof text')""");
        }
    }

    @AfterAll
    static void dropTables() throws SQLException {
        keepAlive.close();
    }

    @Test
    void table() {
        DbToolTest.Run run = run("query", "--url", URL, "select id, customer, total, placed, note from orders order by id");
        assertThat(run.exitCode()).as(run.err()).isZero();
        assertThat(run.out()).isEqualTo("""
            ┌────┬──────────┬────────┬────────────┬───────────────────┐
            │ ID │ CUSTOMER │  TOTAL │ PLACED     │ NOTE              │
            ├────┼──────────┼────────┼────────────┼───────────────────┤
            │  1 │ Ann      │  19.99 │ 2026-12-01 │ NULL              │
            │  2 │ Bob      │ 250.00 │ 2026-12-15 │ gift wrap         │
            │  3 │ Cy       │   7.50 │ 2026-12-29 │ two lines↵of text │
            └────┴──────────┴────────┴────────────┴───────────────────┘
            """ + run.out().lines().reduce((a, b) -> b).orElseThrow() + "\n");
        assertThat(run.out().lines().reduce((a, b) -> b).orElseThrow()).matches("\\(3 rows, \\d+ ms\\)");
    }

    @Test
    void ansiStyles() {
        DbToolTest.Run run = run("query", "--url", URL, "--color", "always", "select customer, total from orders where id = 1");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("\u001b[1m\u001b[36mCUSTOMER", "\u001b[32m19.99\u001b[0m", "\u001b[2m(1 row, ");
        assertThat(CuAnsi.strip(run.out())).contains("│ CUSTOMER │ TOTAL │", "│ Ann      │ 19.99 │");
    }

    @Test
    void json() {
        DbToolTest.Run run = run("query", "--url", URL, "--format", "json", "select id, customer, note from orders where id < 3 order by id");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("\"ID\": 1", "\"CUSTOMER\": \"Ann\"", "\"NOTE\": null", "\"NOTE\": \"gift wrap\"");
    }

    @Test
    void yaml() {
        DbToolTest.Run run = run("query", "--url", URL, "--format", "yaml", "select id, placed from orders where id = 2");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("ID: 2", "PLACED: \"2026-12-15\"");
    }

    @Test
    void htmlFile(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws java.io.IOException {
        java.nio.file.Path file = dir.resolve("orders.html");
        DbToolTest.Run run = run("query", "--url", URL, "-o", file.toString(), "select id, customer from orders order by id");
        assertThat(run.exitCode()).as(run.err()).isZero();
        assertThat(run.out()).isEmpty();
        assertThat(run.err()).isEqualTo("db-tool: wrote " + file + " (3 rows as html)\n");
        assertThat(java.nio.file.Files.readString(file)).startsWith("<!DOCTYPE html>").contains("<td>Ann</td>");
        assertThat(QueryCommand.formatOf(java.nio.file.Path.of("a.YML"))).isEqualTo(QueryCommand.Format.yaml);
        assertThat(QueryCommand.formatOf(java.nio.file.Path.of("a.txt"))).isEqualTo(QueryCommand.Format.table);
    }

    @Test
    void maxRows() {
        DbToolTest.Run run = run("query", "--url", URL, "--max-rows", "2", "select id from orders order by id");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("│  1 │", "│  2 │").doesNotContain("│  3 │")
            .contains("(2 rows, more were cut off by the limit, ");
    }

    @Test
    void readOnly() {
        DbToolTest.Run run = run("query", "--url", URL, "delete from orders");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).startsWith("db-tool: ").contains("hint: the connection is read-only");
        assertThat(run("query", "--url", URL, "select count(*) as n from orders").out()).contains("│ 3 │");
    }

    @Test
    void onlyReadingStatements() {
        assertThat(QueryRunner.firstWord("  -- the orders\n /* all */ (select 1)")).isEqualTo("SELECT");
        assertThat(QueryRunner.firstWord("with t as (select 1) select * from t")).isEqualTo("WITH");
        assertThat(QueryRunner.firstWord("")).isEmpty();
        DbToolTest.Run run = run("query", "--url", URL, "/* harmless? */ drop table orders");
        assertThat(run.err()).isEqualTo("""
            db-tool: only statements that read are run, like SELECT, WITH, SHOW or EXPLAIN, not DROP
            hint: the connection is read-only: db-tool runs no statements that change data
            """);
    }

    @Test
    void unknownTable() {
        DbToolTest.Run run = run("query", "--url", URL, "select * from no_such_table");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).contains("NO_SUCH_TABLE", "hint: the database did not accept the statement")
            .doesNotContain("at org.");
    }

    @Test
    void noDriver() {
        DbToolTest.Run run = run("query", "--url", "jdbc:nosuchdb://localhost/x", "select 1");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).isEqualTo("""
            db-tool: no JDBC driver for this URL
            hint: db-tool has the drivers of H2 (jdbc:h2:...) so far; check the start of the URL
            """);
    }

    @Test
    void urlIsRequired() {
        DbToolTest.Run run = run("query", "select 1");
        assertThat(run.exitCode()).isEqualTo(2);
        assertThat(run.err()).contains("Missing required option: '--url");
    }
}
