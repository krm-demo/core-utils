package org.krmdemo.dbtool;

import picocli.CommandLine;

import java.nio.file.Path;
import java.util.List;

/**
 * Who runs the commands: {@code db-tool} (any JDBC database, drivers loaded at run time) or {@code pg-tool} (#322), the
 * same commands with the PostgreSQL driver alone, for a native binary, which cannot load classes at run time.
 *
 * @param name          the name in the help, the version and the errors
 * @param postgresOnly  only {@code jdbc:postgresql:} URLs and no {@code --driver-jar}
 * @param description   the first lines of the help
 */
public record Profile(String name, boolean postgresOnly, String... description) {

    /** db-tool: any JDBC database */
    public static final Profile DB_TOOL = new Profile("db-tool", false,
        "Runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG.");

    /** pg-tool: PostgreSQL and the databases that speak its protocol */
    public static final Profile PG_TOOL = new Profile("pg-tool", true,
        "Runs SQL on PostgreSQL and the databases that speak its protocol (CockroachDB, YugabyteDB, Aurora,",
        "AlloyDB, Neon, Supabase) and shows the result in the console, as HTML and as SVG.",
        "For any other JDBC database: db-tool (Java, JBang), the same commands with any driver.");

    /** the end of the help of {@code pg-tool query}: the databases it serves, and examples */
    static final String[] PG_FOOTER = {
        "",
        "The databases that speak the protocol of PostgreSQL:",
        "  PostgreSQL, CockroachDB (port 26257), YugabyteDB (5433), Amazon Aurora",
        "  and RDS for PostgreSQL, AlloyDB, Neon, Supabase, Timescale; partly",
        "  Redshift (5439). The URL: jdbc:postgresql://host:port/database",
        "Any other database: db-tool (Java, JBang), the same commands, any JDBC driver.",
        "",
        "Examples:",
        "  export DB_TOOL_URL=jdbc:postgresql://localhost:5432/app DB_TOOL_USER=app",
        "  read -rs DB_TOOL_PASSWORD && export DB_TOOL_PASSWORD",
        "  pg-tool query \"select * from orders\"",
        "  pg-tool query -o activity.html \"select * from pg_stat_activity\"",
        "  echo \"select version()\" | pg-tool query --format yaml -"
    };

    /**
     * @param cmd  the command, for the error
     * @param url  the JDBC URL
     * @param jars the jars of --driver-jar
     * @throws CommandLine.ParameterException (exit code 2) for another database or a driver jar
     */
    void check(CommandLine cmd, String url, List<Path> jars) {
        if (!postgresOnly) {
            return;
        }
        if (!jars.isEmpty()) {
            throw new CommandLine.ParameterException(cmd, name + " has the PostgreSQL driver built in and takes no --driver-jar; "
                + "for other drivers use db-tool (Java, JBang): jbang db-tool@krm-demo/core-utils query ...");
        }
        if (url != null && !url.startsWith("jdbc:postgresql:")) {
            String scheme = url.matches("jdbc:[\\w-]+:.*") ? url.substring(0, url.indexOf(':', 5) + 1) + "..." : url;
            throw new CommandLine.ParameterException(cmd, name + " works with PostgreSQL (jdbc:postgresql://host:5432/database); "
                + "for " + scheme + " use db-tool (Java, JBang), which takes any JDBC driver: jbang db-tool@krm-demo/core-utils query ...");
        }
    }
}
