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
        "Runs one SQL statement and prints its result: a table in the console, JSON, YAML, an HTML page, or a picture (SVG, PNG, GIF).",
        "The connection is read-only. The password is never an option: it comes from an environment variable."
    },
    footer = {
        "",
        "Examples:",
        "  db-tool query --url jdbc:h2:mem: \"select 1 as one, current_date as today\"",
        "  DB_TOOL_PASSWORD=... db-tool query --url jdbc:postgresql://localhost:5432/app --user app \"select * from orders\"",
        "  echo \"select 42 as answer\" | db-tool query --url jdbc:h2:mem: --format yaml -",
        "  db-tool query --url jdbc:h2:mem: --output tables.html \"select * from information_schema.tables\"",
        "  db-tool query --url jdbc:h2:mem: -o squares.svg --page-rows 5 --order-by SQUARE:desc \"select x as n, x*x as square from system_range(1, 12)\""
    })
public class QueryCommand implements Callable<Integer> {

    /** how the result is printed */
    enum Format { table, json, yaml, html, svg, png, gif }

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

    @Option(names = "--format", description = "table, json, yaml, html, svg, png or gif (default: from the extension of --output, else table)")
    Format format;

    @Option(names = {"-o", "--output"}, paramLabel = "<file>",
        description = "write the result to this file, without colours (default: the standard output)")
    java.nio.file.Path output;

    @Option(names = "--color", defaultValue = "auto",
        description = "auto (styles only in a terminal), always or never (default: ${DEFAULT-VALUE})")
    Color color;

    @Option(names = "--page-rows", defaultValue = "20",
        description = "svg, png, gif: the most rows on one screen; more rows make more screens (default: ${DEFAULT-VALUE})")
    int pageRows;

    @Option(names = "--order-by", paramLabel = "<column[:desc]>",
        description = "svg, gif: after the order of the query, show the rows sorted by this column too (repeatable)")
    java.util.List<String> orderBy = new java.util.ArrayList<>();

    @Option(names = "--seconds", defaultValue = "3", description = "svg, gif: how long each screen is shown (default: ${DEFAULT-VALUE})")
    double seconds;

    @Option(names = "--title", description = "svg, png, gif: the title of the terminal window around the table (default: none)")
    String title;

    @Option(names = "--max-rows", defaultValue = "1000", description = "the most rows to print (default: ${DEFAULT-VALUE})")
    int maxRows;

    @Parameters(index = "0", paramLabel = "<sql>", description = "the statement, or - to read it from the standard input")
    String sql;

    @picocli.CommandLine.Spec
    picocli.CommandLine.Model.CommandSpec spec;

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
        if (pageRows < 1 || !(seconds > 0)) {
            throw new picocli.CommandLine.ParameterException(spec.commandLine(), "--page-rows and --seconds must be more than 0");
        }
        SvgTable.Layout layout = new SvgTable.Layout(pageRows, seconds, orderBy.stream().map(SvgTable.Order::parse).toList(), title);
        if (output == null) {
            Format f = format == null ? Format.table : format;
            if (f == Format.png || f == Format.gif) {
                throw new picocli.CommandLine.ParameterException(spec.commandLine(),
                    "--format " + f + " needs --output <file>: it is not text");
            }
            print(result, statement, System.out, f, ansi(), layout);
        } else {
            Format f = format != null ? format : formatOf(output);
            if (f == Format.png || f == Format.gif) {
                java.nio.file.Files.write(output, f == Format.png ? SvgTable.png(result, layout) : SvgTable.gif(result, layout));
            } else {
                try (PrintStream out = new PrintStream(java.nio.file.Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
                    print(result, statement, out, f, false, layout);
                }
            }
            System.err.println("db-tool: wrote " + output + " (" + result.rows().size() + " rows as " + f + ")");
        }
        return 0;
    }

    static Format formatOf(java.nio.file.Path file) {
        String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return name.endsWith(".html") || name.endsWith(".htm") ? Format.html
            : name.endsWith(".svg") ? Format.svg : name.endsWith(".png") ? Format.png : name.endsWith(".gif") ? Format.gif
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

    static void print(QueryResult result, String statement, PrintStream out, Format format, boolean ansi,
                      SvgTable.Layout layout) throws IOException {
        switch (format) {
            case table -> out.print(ConsoleTable.render(result, ansi));
            case json -> out.println(ansi ? CuDump.json(result.rowMaps()).ansi() : CuDump.json(result.rowMaps()).text());
            case yaml -> out.println(ansi ? CuDump.yaml(result.rowMaps()).ansi() : CuDump.yaml(result.rowMaps()).text());
            case html -> out.print(HtmlTable.page(result, statement));
            case svg -> out.print(SvgTable.svg(result, layout));
            case png, gif -> throw new IllegalStateException("written as bytes, in call()");
        }
        out.flush();
    }
}
