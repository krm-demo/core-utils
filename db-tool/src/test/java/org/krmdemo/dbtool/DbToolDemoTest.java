package org.krmdemo.dbtool;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.dbtool.DbToolTest.run;

/**
 * The demo tests of db-tool (#321): one query on H2 in memory in every output, each file attached to the test report
 * next to the command that made it. The test page of db-tool with the button demo shows them
 * ({@code main/db-tool/tests/index.html#demo}); no server, no network.
 */
@Tag("demo")
@DisplayName("db-tool: one query in every output")
class DbToolDemoTest {

    static final String URL = "jdbc:h2:mem:shop;DB_CLOSE_DELAY=0";
    static final String QUERY = "select city, orders, revenue, last_order from sales order by revenue desc";

    static Connection keepAlive;

    @BeforeAll
    static void createTable() throws SQLException {
        keepAlive = DriverManager.getConnection(URL);
        try (Statement st = keepAlive.createStatement()) {
            st.execute("create table sales (city varchar(20), orders int, revenue decimal(10, 2), last_order date)");
            st.execute("""
                insert into sales values
                  ('Lisbon', 42, 1890.50, date '2026-12-28'), ('Oslo', 17, 2310.00, date '2026-12-30'),
                  ('Tokyo', 63, 4120.75, date '2026-12-29'), ('Quito', 8, 310.20, date '2026-12-11'),
                  ('Cairo', 25, 990.00, date '2026-12-24'), ('Perth', 31, 1475.40, date '2026-12-27')""");
        }
    }

    @AfterAll
    static void dropTable() throws SQLException {
        keepAlive.close();
    }

    @ParameterizedTest(name = "--format {0}")
    @CsvSource(textBlock = """
        table, sales.txt,  text/plain; charset=UTF-8
        json,  sales.json, application/json
        yaml,  sales.yaml, text/plain; charset=UTF-8
        html,  sales.html, text/html; charset=UTF-8
        svg,   sales.svg,  image/svg+xml
        png,   sales.png,  image/png
        gif,   sales.gif,  image/gif
        """)
    void everyOutput(String format, String file, String mediaType, @TempDir Path dir, TestReporter reporter) throws Exception {
        Path out = dir.resolve(file);
        String command = "db-tool query --url jdbc:h2:mem:shop --format " + format + " -o " + file + " --title Sales \\\n    \"" + QUERY + "\"";
        DbToolTest.Run run = run("query", "--url", URL, "--format", format, "-o", out.toString(), "--title", "Sales", QUERY);
        assertThat(run.exitCode()).as(run.err()).isZero();
        assertThat(out).isNotEmptyFile();
        reporter.publishFile("command.sh", MediaType.parse("text/plain; charset=UTF-8"),
            f -> Files.writeString(f, command + "\n", StandardCharsets.UTF_8));
        reporter.publishFile(file, MediaType.parse(mediaType), f -> Files.copy(out, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING));
    }
}
