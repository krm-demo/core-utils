# db-tool

A sibling of [th-tool](../th-tool): a command-line tool that runs SQL on any JDBC database and shows the result
in the console (a table with ANSI styles), as an HTML page (sorting, toggle filters) and as an SVG (pages or several
orderings in one picture).

**Published since 21.102** on Maven Central as `io.github.krm-demo:db-tool`, so JBang runs it without a checkout:

```bash
jbang db-tool@krm-demo/core-utils query --url jdbc:h2:mem: "select x as n, x*x as square from system_range(1, 5)"
jbang io.github.krm-demo:db-tool:RELEASE query --url jdbc:h2:mem: "select 1"     # the same, by its coordinates
```

Today it has one command, `query`. The plan and its steps were in [#301](https://github.com/krm-demo/core-utils/issues/301):

1. the module on `main` ([#303](https://github.com/krm-demo/core-utils/issues/303), done);
2. connect, run one query, print a console table ([#304](https://github.com/krm-demo/core-utils/issues/304), done);
3. HTML with sorting and toggle filters ([#305](https://github.com/krm-demo/core-utils/issues/305), done);
4. SVG with paging or several orderings, and where it shows: mail clients and messengers ([#306](https://github.com/krm-demo/core-utils/issues/306), done; the check in mail and messengers is open);
5. drivers and safety: read-only, a row limit, no password on the command line ([#307](https://github.com/krm-demo/core-utils/issues/307), done);
6. a recorded demo with a PostgreSQL ([#308](https://github.com/krm-demo/core-utils/issues/308), done: [examples/pg-stat-statements](examples/pg-stat-statements/README.md)).

A UI is an idea for later ([#302](https://github.com/krm-demo/core-utils/issues/302)).

![db-tool connects to PostgreSQL and lists the statements it ran most](examples/pg-stat-statements/demo.svg)

The demo as a page: [main/db-tool/demo](https://krm-demo.github.io/core-utils/main/db-tool/demo/index.html); one query
on H2 in every output (table, JSON, YAML, HTML, SVG, PNG, GIF), each next to its command, is among the
[demo tests](https://krm-demo.github.io/core-utils/main/db-tool/tests/index.html#demo).

The demo above, and how to reach a database on a cloud VM through SSH: [examples/pg-stat-statements](examples/pg-stat-statements/README.md).

## `db-tool query`

One statement, its result as a table in the console. Numbers are aligned to the right, and NULL is shown as
`NULL`. In a terminal the header is bold, numbers green, dates yellow and NULL dim; when the output goes to a pipe
or a file, it is plain (`--color always|never` decides otherwise, and `NO_COLOR` turns the colours off).

```text
$ db-tool query --url jdbc:h2:mem: "select x as n, x*x as square, dateadd(day, x, date '2026-12-30') as due,
      case when mod(x,2)=0 then 'even' end as kind from system_range(1, 5)"
┌───┬────────┬────────────┬──────┐
│ N │ SQUARE │ DUE        │ KIND │
├───┼────────┼────────────┼──────┤
│ 1 │      1 │ 2026-12-31 │ NULL │
│ 2 │      4 │ 2027-01-01 │ even │
│ 3 │      9 │ 2027-01-02 │ NULL │
│ 4 │     16 │ 2027-01-03 │ even │
│ 5 │     25 │ 2027-01-04 │ NULL │
└───┴────────┴────────────┴──────┘
(5 rows, 35 ms)
```

- `--format json` or `--format yaml`: the rows as a list of objects, coloured like `th-tool` dumps.
- `--format html`, or `-o result.html`: one page, described below. `-o` takes the format from the extension
  (`.html`, `.json`, `.yaml`, anything else is the table) and writes no colours.
- `--max-rows 1000` by default; the last line says when more rows were cut off.
- **It only reads, in three layers** (`--write` lifts all three):
  1. the first word of the statement has to be SELECT, WITH, VALUES, TABLE, SHOW, EXPLAIN or DESCRIBE;
  2. the connection is read-only;
  3. the statement runs in a transaction that is always rolled back.

  All three are needed: H2 ignores a read-only connection, and the driver of PostgreSQL applies it only inside a
  transaction, where `WITH d AS (DELETE ...) SELECT ...` would otherwise delete.
- **The password is never an option:** it comes from `$DB_TOOL_PASSWORD`, from the variable that `--password-env`
  names, from `--password-prompt` (typed, not shown), or for PostgreSQL from `~/.pgpass`. The URL and the user can
  come from `$DB_TOOL_URL` and `$DB_TOOL_USER`.
- `--timeout 30` seconds by default, 0 for none.
- `-` instead of the statement reads it from the standard input.
- Errors are one line and a hint, never a stack trace. The exit code is 0, 1 for an error, and 2 for wrong options.

## The HTML page

```bash
db-tool query --url jdbc:h2:mem: -o squares.html "select x as n, x*x as square, case when mod(x,2)=0 then 'even' end as kind from system_range(1, 7)"
```

One file, nothing to load, light and dark as the system is, and **no JavaScript**, like the reports of cu-reports.
So it opens from the disk, in a mail attachment, or behind a strict Content-Security-Policy.

- **Sorting:** the ▲ and ▼ in a header sort by that column. Numbers sort as numbers, dates as dates, and NULL comes
  last. The page holds one copy of the rows for each order, and CSS shows the one whose radio button is checked. So
  a big result (more than 200,000 cells in all the copies together) has no sorting, and the last line says so.
- **Toggle filters:** a column with 2 to 8 different values (NULL counts as one) gets a button for each value.
  A button turned off hides its rows in every order.

## Pictures: SVG, PNG, GIF

```bash
db-tool query --url jdbc:h2:mem: -o squares.svg --page-rows 5 --order-by SQUARE:desc --title "db-tool query" \
    "select x as n, x*x as square, case when mod(x,2)=0 then 'even' end as kind from system_range(1, 12)"
```

The console table, drawn as a terminal by core-utils (`CuAnsi`), in the colours of the console.

- **One page, one order:** a still SVG.
- **More rows than `--page-rows` (20 by default), or `--order-by COLUMN[:desc]` (repeatable):** each page of each
  order is a screen, and the SVG plays them one after another in a loop, `--seconds` (3) each. It moves with CSS
  only, so it plays in an `<img>` and in a README on GitHub too. All the screens have the same column widths.
- **Where the animation doesn't run,** the picture shows page 1 of the order of the query: it is the first screen
  and the last one too.
- `-o squares.png`: a PNG of the first screen. `-o squares.gif`: an animated GIF of the same screens, for the places
  that show no SVG.

Where these pictures show is not settled yet ([#306](https://github.com/krm-demo/core-utils/issues/306)):
caniemail.com lists SVG images as supported in Apple Mail, Outlook and Yahoo, while Gmail turns them into PNG,
and messengers mostly show an SVG as a file. Until a real test says more, send the GIF or the PNG there.

## Drivers

PostgreSQL and H2 are included; `jdbc:h2:mem:` needs no server. Any other database takes its driver jar from
Maven Central with `--driver-jar` (repeatable), and `db-tool query --help` lists the URLs:

```text
PostgreSQL  jdbc:postgresql://host:5432/database        included
H2          jdbc:h2:mem:  or  jdbc:h2:./file            included
MySQL       jdbc:mysql://host:3306/database             mysql-connector-j
MariaDB     jdbc:mariadb://host:3306/database           mariadb-java-client
SQL Server  jdbc:sqlserver://host:1433;databaseName=db  mssql-jdbc
Oracle      jdbc:oracle:thin:@//host:1521/service       ojdbc11
SQLite      jdbc:sqlite:file.db                         sqlite-jdbc
DuckDB      jdbc:duckdb:file.duckdb                     duckdb_jdbc
```

```bash
db-tool query --url jdbc:sqlite:notes.db --driver-jar sqlite-jdbc-3.55.0.0.jar "select * from notes"
```

## Build and run

On a corporate laptop behind an Artifactory: [docs/corporate-laptop.md, "A first look at db-tool"](../docs/corporate-laptop.md#a-first-look-at-db-tool).

```bash
./gradlew :db-tool:installDist
db-tool/build/install/db-tool/bin/db-tool query --url jdbc:h2:mem: "select 42 as answer"
```
