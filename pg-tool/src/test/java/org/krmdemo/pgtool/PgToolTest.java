package org.krmdemo.pgtool;

import org.junit.jupiter.api.Test;
import org.krmdemo.dbtool.DbTool;
import org.krmdemo.dbtool.Profile;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * pg-tool (#322): the commands of db-tool, PostgreSQL only. No database server here: what it refuses, and the hint
 * when the server cannot be reached.
 */
class PgToolTest {

    record Run(int exitCode, String out, String err) {
    }

    static Run run(String... args) {
        CommandLine cmd = DbTool.commandLine(Profile.PG_TOOL);
        StringWriter out = new StringWriter(), err = new StringWriter();
        cmd.setOut(new PrintWriter(out, true));
        cmd.setErr(new PrintWriter(err, true));
        int code = cmd.execute(args);
        return new Run(code, out.toString(), err.toString());
    }

    @Test
    void helpAndVersion() {
        assertThat(run("--help").out()).startsWith("Usage: pg-tool [-hV] [COMMAND]")
            .contains("Runs SQL on PostgreSQL and the databases that speak its protocol")
            .contains("For any other JDBC database: db-tool");
        assertThat(run("--version").out()).startsWith("pg-tool ");
    }

    @Test
    void anotherDatabaseNamesDbTool() {
        Run h2 = run("query", "--url", "jdbc:h2:mem:", "select 1");
        assertThat(h2.exitCode()).isEqualTo(2);
        assertThat(h2.err()).startsWith("pg-tool works with PostgreSQL (jdbc:postgresql://host:5432/database); for jdbc:h2:... "
            + "use db-tool (Java, JBang), which takes any JDBC driver");
        Run jar = run("query", "--url", "jdbc:postgresql://localhost/x", "--driver-jar", "mysql.jar", "select 1");
        assertThat(jar.exitCode()).isEqualTo(2);
        assertThat(jar.err()).startsWith("pg-tool has the PostgreSQL driver built in and takes no --driver-jar");
    }

    @Test
    void noServer() {
        Run run = run("query", "--url", "jdbc:postgresql://127.0.0.1:1/none", "--timeout", "5", "select 1");
        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.err()).startsWith("pg-tool: ").contains("hint: ");
    }

    @Test
    void noH2Inside() {
        assertThat(PgToolTest.class.getClassLoader().getResource("org/h2/Driver.class")).as("PostgreSQL alone").isNull();
    }
}
