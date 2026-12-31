# db-tool and a PostgreSQL: the statements it ran most

The recorded demo of db-tool ([#308](https://github.com/krm-demo/core-utils/issues/308)). It connects to a
PostgreSQL and asks the extension `pg_stat_statements` which statements ran most often, and for how long on
average. Then it writes the same result as an HTML page and as an SVG.

![db-tool connects to PostgreSQL and lists the statements it ran most](demo.svg)

What it made:

- [statements.html](statements.html): the page, with sorting and toggle filters, no JavaScript. Download it to
  open it in a browser.
- [statements.svg](statements.svg): two pages of 4 rows in the order of the query, then sorted by the mean time,
  played in a loop. Without animation it shows the first page.
- [demo.gif](demo.gif): the recording as a GIF, for mail and chats.
- [demo.sh](demo.sh): the script that typed and ran it, piped into `th-tool record`.

## A database on a cloud VM

Keep the port of the database closed and go through SSH, from EC2, Compute Engine or any other host:

```bash
ssh -N -L 55432:localhost:5432 <user>@<host> &
export DB_TOOL_URL=jdbc:postgresql://127.0.0.1:55432/<database> DB_TOOL_USER=<user>
read -rs DB_TOOL_PASSWORD && export DB_TOOL_PASSWORD   # or ~/.pgpass, or --password-prompt
db-tool query "select calls, round(mean_exec_time::numeric, 2) as mean_ms, rows, query
               from pg_stat_statements order by calls desc limit 8"
```

`pg_stat_statements` has to be loaded (`shared_preload_libraries = 'pg_stat_statements'`, a restart, then
`create extension pg_stat_statements`). It counts statements; it doesn't keep the time of the last run. What is
running right now is in `pg_stat_activity`:

```bash
db-tool query "select pid, state, clock_timestamp() - query_start as running, left(query, 60) as query
               from pg_stat_activity where state <> 'idle' order by query_start"
```

The recording was made on a throwaway local PostgreSQL 14 on port 55432, the same URL a tunnel gives. db-tool
only reads by default, so these queries change nothing.
