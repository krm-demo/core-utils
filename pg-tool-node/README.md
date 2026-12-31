# pg-tool for Node.js

The npm package `@krm-demo/pg-tool` (plain `pg-tool` on npm is someone else's): [pg-tool](../pg-tool) from Node.js. SQL on PostgreSQL and the databases that speak its
protocol (CockroachDB, YugabyteDB, Aurora, AlloyDB, Neon, Supabase), the rows as objects, the result as an HTML page,
an SVG, PNG or GIF.

```js
import * as pg from "@krm-demo/pg-tool";

const url = "jdbc:postgresql://localhost:5432/app";
const rows = pg.query("select datname, numbackends from pg_stat_database",
                      { url, user: "app", password: process.env.APP_PASSWORD });   // [{ datname: "app", ... }]
pg.save("select * from pg_stat_activity", "activity.html", { url, user: "app" });  // .svg .png .gif .json .yaml .txt
pg.run(["--version"]).stdout;
```

- The password never goes on the command line: pg-tool gets it in its environment (`DB_TOOL_PASSWORD`), or reads
  `~/.pgpass`.
- pg-tool only reads unless `write: true`.
- Errors throw `PgToolError` with the exit code (1: while running, 2: a wrong command line) and the message.
- `npx @krm-demo/pg-tool ARGS` is `pg-tool ARGS`; once installed, the command is `pg-tool`.

pg-tool is found in `PG_TOOL_BIN` (the path of the executable) or on `PATH`. Any other database: db-tool (Java,
JBang), the same commands with any JDBC driver.

**Not published yet** ([#322](https://github.com/krm-demo/core-utils/issues/322)): the native binaries of pg-tool come
first ([#323](https://github.com/krm-demo/core-utils/issues/323)). Tests: `./gradlew -Pcu.node=true :pg-tool-node:nodeTest`.
