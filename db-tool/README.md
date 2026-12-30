# db-tool

A sibling of [th-tool](../th-tool): a command-line tool that runs SQL on any JDBC database and shows the result
in the console (a table with ANSI styles), as an HTML page (sorting, toggle filters) and as an SVG (pages or several
orderings in one picture).

**Being built, not published.** Today it has one command, `query`. The plan and its steps are in
[#301](https://github.com/krm-demo/core-utils/issues/301):

1. the module on `main` ([#303](https://github.com/krm-demo/core-utils/issues/303), done);
2. connect, run one query, print a console table ([#304](https://github.com/krm-demo/core-utils/issues/304), done);
3. HTML with sorting and toggle filters ([#305](https://github.com/krm-demo/core-utils/issues/305), done);
4. SVG with paging or several orderings, and where it shows: mail clients and messengers ([#306](https://github.com/krm-demo/core-utils/issues/306));
5. drivers and safety: read-only, a row limit, no password on the command line ([#307](https://github.com/krm-demo/core-utils/issues/307));
6. a recorded demo with a remote PostgreSQL ([#308](https://github.com/krm-demo/core-utils/issues/308)).

A UI is an idea for later ([#302](https://github.com/krm-demo/core-utils/issues/302)).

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
- **Only statements that read are run:** the first word has to be SELECT, WITH, VALUES, TABLE, SHOW, EXPLAIN or
  DESCRIBE, and the connection is read-only. Some drivers, H2 among them, ignore a read-only connection, so db-tool
  checks the statement itself.
- **The password is never an option:** it comes from `$DB_TOOL_PASSWORD`, or from the variable that
  `--password-env` names. The URL and the user can come from `$DB_TOOL_URL` and `$DB_TOOL_USER`.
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

**Drivers:** only H2 is included so far, so `jdbc:h2:mem:` works without a server. PostgreSQL and other drivers
come with [#307](https://github.com/krm-demo/core-utils/issues/307).

## Build and run

```bash
./gradlew :db-tool:installDist
db-tool/build/install/db-tool/bin/db-tool query --url jdbc:h2:mem: "select 42 as answer"
```
