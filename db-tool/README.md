# db-tool

A sibling of [th-tool](../th-tool): a command-line tool that runs SQL on any JDBC database and shows the result
in the console (a table with ANSI styles), as an HTML page (sorting, toggle filters) and as an SVG (pages or several
orderings in one picture).

**Being built, not published.** Today it only answers `--help` and `--version`. The plan and its steps are in
[#301](https://github.com/krm-demo/core-utils/issues/301):

1. the module on `main` ([#303](https://github.com/krm-demo/core-utils/issues/303), this one);
2. connect, run one query, print a console table ([#304](https://github.com/krm-demo/core-utils/issues/304));
3. HTML with sorting and toggle filters ([#305](https://github.com/krm-demo/core-utils/issues/305));
4. SVG with paging or several orderings, and where it shows: mail clients and messengers ([#306](https://github.com/krm-demo/core-utils/issues/306));
5. drivers and safety: read-only, a row limit, no password on the command line ([#307](https://github.com/krm-demo/core-utils/issues/307));
6. a recorded demo with a remote PostgreSQL ([#308](https://github.com/krm-demo/core-utils/issues/308)).

A UI is an idea for later ([#302](https://github.com/krm-demo/core-utils/issues/302)).

## Build and run

```bash
./gradlew :db-tool:run --args=--help
```
