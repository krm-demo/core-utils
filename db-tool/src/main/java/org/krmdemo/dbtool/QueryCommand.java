package org.krmdemo.dbtool;

import org.krmdemo.core.dump.CuDump;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;
import java.util.concurrent.Callable;

/**
 * {@code db-tool query}: runs one SQL statement and prints its result.
 */
@Command(name = "query", mixinStandardHelpOptions = true,
    description = {
        "Runs one SQL statement and prints its result: a table in the console, JSON, YAML or an HTML page.",
        "The connection is read-only. The password is never an option: it comes from an environment variable."
    },
    footer = {
        "",
        "Examples:",
        "  db-tool query --url jdbc:h2:mem: \"select 1 as one, current_date as today\"",
        "  DB_TOOL_PASSWORD=... db-tool query --url jdbc:postgresql://localhost:5432/app --user app \"select * from orders\"",
        "  echo \"select 42 as answer\" | db-tool query --url jdbc:h2:mem: --format yaml -",
        "  db-tool query --url jdbc:h2:mem: --output tables.html \"select * from information_schema.tables\""
    })
public class QueryCommand implements Callable<Integer> {

    /** how the result is printed */
    enum Format { table, json, yaml, html }

    /** when the console table and the dumps get ANSI styles */
    enum Color { auto, always, never }

    @Option(names = "--url", required = true, defaultValue = "${env:DB_TOOL_URL}",
        description = "the JDBC URL, like jdbc:postgresql://host:5432/db or jdbc:h2:mem: (default: $DB_TOOL_URL)")
    String url;

    @Option(names = "--user", defaultValue = "${env:DB_TOOL_USER}", description = "the user (default: $DB_TOOL_USER)")
    String user;

    @Option(names = "--password-env", defaultValue = "DB_TOOL_PASSWORD", paramLabel = "<variable>",
        description = "the environment variable with the password (default: ${DEFAULT-VALUE})")
    String passwordEnv;

    @Option(names = "--format", description = "table, json, yaml or html (default: from the extension of --output, else table)")
    Format format;

    @Option(names = {"-o", "--output"}, paramLabel = "<file>",
        description = "write the result to this file, without colours (default: the standard output)")
    java.nio.file.Path output;

    @Option(names = "--color", defaultValue = "auto",
        description = "auto (styles only in a terminal), always or never (default: ${DEFAULT-VALUE})")
    Color color;

    @Option(names = "--max-rows", defaultValue = "1000", description = "the most rows to print (default: ${DEFAULT-VALUE})")
    int maxRows;

    @Parameters(index = "0", paramLabel = "<sql>", description = "the statement, or - to read it from the standard input")
    String sql;

    /** the environment, replaced in the tests */
    java.util.function.Function<String, String> env = System::getenv;

    @Override
    public Integer call() throws Exception {
        String statement = "-".equals(sql) ? new String(System.in.readAllBytes(), StandardCharsets.UTF_8).strip() : sql;
        Properties props = new Properties();
        if (user != null && !user.isBlank()) {
            props.setProperty("user", user);
        }
        String password = env.apply(passwordEnv);
        if (password != null) {
            props.setProperty("password", password);
        }
        QueryResult result;
        try (Connection connection = DriverManager.getConnection(url, props)) {
            result = QueryRunner.run(connection, statement, maxRows);
        }
        if (output == null) {
            print(result, statement, System.out, format == null ? Format.table : format, ansi());
        } else {
            Format f = format != null ? format : formatOf(output);
            try (PrintStream out = new PrintStream(java.nio.file.Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
                print(result, statement, out, f, false);
            }
            System.err.println("db-tool: wrote " + output + " (" + result.rows().size() + " rows as " + f + ")");
        }
        return 0;
    }

    static Format formatOf(java.nio.file.Path file) {
        String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".html") || name.endsWith(".htm") ? Format.html
            : name.endsWith(".json") ? Format.json
            : name.endsWith(".yaml") || name.endsWith(".yml") ? Format.yaml : Format.table;
    }

    boolean ansi() {
        return switch (color) {
            case always -> true;
            case never -> false;
            case auto -> System.console() != null && env.apply("NO_COLOR") == null;
        };
    }

    static void print(QueryResult result, String statement, PrintStream out, Format format, boolean ansi) throws IOException {
        switch (format) {
            case table -> out.print(ConsoleTable.render(result, ansi));
            case json -> out.println(ansi ? CuDump.json(result.rowMaps()).ansi() : CuDump.json(result.rowMaps()).text());
            case yaml -> out.println(ansi ? CuDump.yaml(result.rowMaps()).ansi() : CuDump.yaml(result.rowMaps()).text());
            case html -> out.print(HtmlTable.page(result, statement));
        }
        out.flush();
    }
}
