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

```bash
npm install @krm-demo/pg-tool     # the package and the native binary of pg-tool for this system
```

The native binary comes in an optional dependency per system, `@krm-demo/pg-tool-<target>` (linux-x64, linux-arm64
with glibc 2.34+, macos-arm64, macos-x64, windows-x64), from [pg-tool-native](https://github.com/krm-demo/pg-tool-native).
pg-tool is found in `PG_TOOL_BIN` (the path of the executable), in that package, or on `PATH`. Any other database:
db-tool (Java, JBang), the same commands with any JDBC driver.

Source: [krm-demo/core-utils, pg-tool-node](https://github.com/krm-demo/core-utils/tree/main/pg-tool-node); the
packages are built and published by pg-tool-native. Tests: `./gradlew -Pcu.node=true :pg-tool-node:nodeTest`.
