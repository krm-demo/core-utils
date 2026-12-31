# pg-tool for Python

The Python package `krm-demo-pg-tool` (`import pg_tool`): [pg-tool](../pg-tool) from Python. SQL on PostgreSQL and the databases
that speak its protocol (CockroachDB, YugabyteDB, Aurora, AlloyDB, Neon, Supabase), the rows as dicts, the result as
an HTML page, an SVG, PNG or GIF.

```python
import os
import pg_tool as pg

url = "jdbc:postgresql://localhost:5432/app"
rows = pg.query("select datname, numbackends from pg_stat_database", url=url, user="app",
                password=os.environ["APP_PASSWORD"])           # [{'datname': 'app', 'numbackends': 3}, ...]
pg.save("select * from pg_stat_activity", "activity.html", url=url, user="app")   # .svg .png .gif .json .yaml .txt
pg.run("--version").stdout
```

- The password never goes on the command line: pg-tool gets it in its environment (`DB_TOOL_PASSWORD`), or reads
  `~/.pgpass`.
- pg-tool only reads unless `write=True`.
- Errors raise `pg_tool.PgToolError` with the exit code (1: while running, 2: a wrong command line) and the message.
- `python -m pg_tool ARGS` is `pg-tool ARGS`.

```bash
pip install krm-demo-pg-tool   # the package and the native binary of pg-tool for this system
```

The name on PyPI is `krm-demo-pg-tool` (`pg-tool` is too similar to the project `pgtool` there); the command
is `pg-tool` and the import `pg_tool`. The wheels on PyPI carry the native binary of [pg-tool-native](https://github.com/krm-demo/pg-tool-native) for Linux
x64 and arm64 (glibc 2.34+), macOS arm64 and x64, and Windows x64. pg-tool is found in `PG_TOOL_BIN` (the path of the
executable), in this Python environment, or on `PATH`. Any other database: db-tool (Java, JBang), the same commands
with any JDBC driver.

Source: [krm-demo/core-utils, pg-tool-python](https://github.com/krm-demo/core-utils/tree/main/pg-tool-python); the
wheels are built and published by pg-tool-native. Tests: `./gradlew -Pcu.python=true :pg-tool-python:pythonTest`.
