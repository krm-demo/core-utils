# pg-tool

[db-tool](../db-tool) with the PostgreSQL driver alone ([#322](https://github.com/krm-demo/core-utils/issues/322)): the
same command `query` and the same options, for PostgreSQL and the databases that speak its protocol: CockroachDB,
YugabyteDB, Amazon Aurora and RDS for PostgreSQL, AlloyDB, Neon, Supabase, Timescale, partly Redshift.

Why a second name: a native binary (GraalVM) holds only the drivers built into it and cannot load a `--driver-jar` at
run time. So the native build serves PostgreSQL, and db-tool on the JVM (JBang) stays the tool for any JDBC database.
Another URL or a `--driver-jar` gives an error that names db-tool:

```text
$ pg-tool query --url jdbc:h2:mem: "select 1"
pg-tool works with PostgreSQL (jdbc:postgresql://host:5432/database); for jdbc:h2:... use db-tool (Java, JBang), which takes any JDBC driver: jbang db-tool@krm-demo/core-utils query ...
```

On the JVM, from this checkout:

```bash
./gradlew :pg-tool:installDist
export DB_TOOL_URL=jdbc:postgresql://localhost:5432/app DB_TOOL_USER=app
read -rs DB_TOOL_PASSWORD && export DB_TOOL_PASSWORD
pg-tool/build/install/pg-tool/bin/pg-tool query "select datname, numbackends from pg_stat_database"
```

From Python and Node.js: [pg-tool-python](../pg-tool-python), [pg-tool-node](../pg-tool-node).

On a real PostgreSQL ([#334](https://github.com/krm-demo/core-utils/issues/334)): `PgToolPostgresTest` runs when
`CU_PG_URL` names a server, with `CU_PG_USER` and `CU_PG_PASSWORD`; it creates and drops the table `cu_pg_tool_test`.
CI runs it on PostgreSQL 17 (a `services` container in the full build, [#339](https://github.com/krm-demo/core-utils/issues/339)).
Locally a throwaway server is enough:

```bash
initdb -D /tmp/pg -U pgtest --pwprompt -A scram-sha-256 && pg_ctl -D /tmp/pg -o "-p 55432" -l /tmp/pg.log start
read -rs CU_PG_PASSWORD && export CU_PG_PASSWORD
CU_PG_URL=jdbc:postgresql://localhost:55432/postgres CU_PG_USER=pgtest ./gradlew :pg-tool:test
```

The types of PostgreSQL come out as their text (`jsonb`, `interval`, `inet` ...), arrays as lists, and `timestamptz`
in UTC with its offset (`2026-12-31T06:00Z`).

**Published since 21.103**: `io.github.krm-demo:pg-tool` on Maven Central, on the JVM with JBang:

```bash
jbang pg-tool@krm-demo/core-utils query --url jdbc:postgresql://localhost:5432/app --user app "select now()"
```

The native binaries are built from Maven Central by [pg-tool-native](https://github.com/krm-demo/pg-tool-native)
([#323](https://github.com/krm-demo/core-utils/issues/323)). For native-image: picocli-codegen writes the configuration of
the commands into the jar of db-tool; pgjdbc has no configuration in its jar, its metadata is in the GraalVM
Reachability Metadata repository, which the native build tools apply. A check with the GraalVM tracing agent belongs
to the native build.
