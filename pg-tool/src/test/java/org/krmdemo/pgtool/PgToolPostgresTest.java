package org.krmdemo.pgtool;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.krmdemo.dbtool.DbTool;
import org.krmdemo.dbtool.Profile;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * pg-tool on a real PostgreSQL (#334): runs only when {@code CU_PG_URL} names one, with {@code CU_PG_USER} and the
 * password in {@code CU_PG_PASSWORD}. It creates the table {@code cu_pg_tool_test} and drops it at the end.
 * <pre>
 * initdb -D /tmp/pg -U pgtest --pwprompt -A scram-sha-256 &amp;&amp; pg_ctl -D /tmp/pg -o "-p 55432" start
 * CU_PG_URL=jdbc:postgresql://localhost:55432/postgres CU_PG_USER=pgtest CU_PG_PASSWORD=... ./gradlew :pg-tool:test
 * </pre>
 */
@EnabledIfEnvironmentVariable(named = "CU_PG_URL", matches = "jdbc:postgresql:.+")
class PgToolPostgresTest {

    record Run(int exitCode, String out, String err) {
    }

    static Run run(String... args) {
        String[] all = new String[args.length + 5];
        all[0] = args[0];
        all[1] = "--url=" + System.getenv("CU_PG_URL");
        all[2] = "--user=" + System.getenv("CU_PG_USER");
        all[3] = "--password-env=CU_PG_PASSWORD";
        all[4] = "--color=never";
        all[5] = "--timeout=20";
        System.arraycopy(args, 1, all, 6, args.length - 1);
        PrintStream out = System.out, err = System.err;
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream(), errBytes = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(outBytes, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(errBytes, true, StandardCharsets.UTF_8));
            int code = DbTool.commandLine(Profile.PG_TOOL).execute(all);
            return new Run(code, outBytes.toString(StandardCharsets.UTF_8), errBytes.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
    }

    @BeforeAll
    static void createTable() {
        run("query", "--write", "drop table if exists cu_pg_tool_test");
        Run create = run("query", "--write", """
            create table cu_pg_tool_test (id int primary key, name text, price numeric(8, 2), born date,
              at timestamptz, tags text[], doc jsonb, u uuid, ok boolean, b bytea, iv interval, ip inet)""");
        assertThat(create.exitCode()).as(create.err()).isZero();
        Run insert = run("query", "--write", """
            insert into cu_pg_tool_test values
              (1, 'alpha', 9.50, '2026-01-02', '2026-12-31 06:00+00', '{a,b}', '{"k": 1}',
               'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', true, '\\xdeadbeef', '1 day 2 hours', '10.0.0.1'),
              (2, 'бета 😀', null, null, null, '{x,NULL}', '[]', null, false, null, null, null)""");
        assertThat(insert.exitCode()).as(insert.err()).isZero();
        assertThat(insert.out()).contains("│       2 │");
    }

    @AfterAll
    static void dropTable() {
        run("query", "--write", "drop table if exists cu_pg_tool_test");
    }

    @Test
    void readsOnlyWithoutWrite() {
        Run run = run("query", "delete from cu_pg_tool_test");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).startsWith("pg-tool: only statements that read are run")
            .contains("hint: pg-tool only reads by default");
    }

    @Test
    void table() {
        Run run = run("query", "select id, name, at, tags, doc, iv, ip from cu_pg_tool_test order by id");
        assertThat(run.exitCode()).as(run.err()).isZero();
        assertThat(run.out())
            .contains("│  1 │ alpha   │ 2026-12-31T06:00Z │ [a, b]    │ {\"k\": 1} │ 1 days 2 hours │ 10.0.0.1 │")
            .contains("│  2 │ бета 😀 │ NULL              │ [x, NULL] │ []       │ NULL           │ NULL     │")
            .contains("(2 rows, ");
    }

    @Test
    void json() {
        Run run = run("query", "--format=json", "select id, price, born, at, tags, doc, u, ok, b, iv from cu_pg_tool_test where id = 1");
        assertThat(run.exitCode()).as(run.err()).isZero();
        assertThat(run.out().replaceAll("\\s+", "")).isEqualTo("""
            [{"id":1,"price":9.50,"born":"2026-01-02","at":"2026-12-31T06:00:00Z","tags":["a","b"],"doc":"{\\"k\\":1}",
            "u":"a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11","ok":true,"b":"0xdeadbeef","iv":"1days2hours"}]
            """.replaceAll("\\s+", ""));
    }

    @Test
    void pictureAndPage(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        for (String ext : new String[] {"html", "svg", "png", "gif"}) {
            Path file = dir.resolve("t." + ext);
            Run run = run("query", "--output=" + file, "select id, name, price from cu_pg_tool_test order by id");
            assertThat(run.exitCode()).as(run.err()).isZero();
            assertThat(run.err()).isEqualTo("pg-tool: wrote " + file + " (2 rows as " + ext + ")\n");
            assertThat(Files.size(file)).isPositive();
        }
    }

    @Test
    void sqlError() {
        Run run = run("query", "select * from no_such_table");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).contains("relation \"no_such_table\" does not exist")
            .contains("hint: the database did not accept the statement");
    }
}
