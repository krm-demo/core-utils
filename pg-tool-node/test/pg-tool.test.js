// The tests of the npm package pg-tool, installed as a user gets it (PG_TOOL_NODE_PREFIX, by nodeTest of
// build.gradle.kts), against the launchers of this build:
// - PG_TOOL_BIN: pg-tool on the JVM, for the version and what it refuses (no PostgreSQL in CI);
// - DB_TOOL_BIN: db-tool on the JVM, the same command line, for queries on H2 in memory.
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { test } from "node:test";
import { pathToFileURL } from "node:url";

const prefix = process.env.PG_TOOL_NODE_PREFIX;
const pg = await import(pathToFileURL(path.join(prefix, "node_modules", "@krm-demo", "pg-tool", "lib", "index.js")).href);
const H2 = "jdbc:h2:mem:";
const PG_TOOL = process.env.PG_TOOL_BIN;

/** runs f with PG_TOOL_BIN set to db-tool, which has the same command line and H2 inside */
function withDbTool(f) {
  process.env.PG_TOOL_BIN = process.env.DB_TOOL_BIN;
  try {
    return f();
  } finally {
    process.env.PG_TOOL_BIN = PG_TOOL;
  }
}

test("target of the package with the native binary", () => {
  assert.equal(pg.target("linux", "x64"), "linux-x64");
  assert.equal(pg.target("darwin", "arm64"), "macos-arm64");
  assert.equal(pg.target("win32", "x64"), "windows-x64");
  assert.equal(pg.target("win32", "arm64"), null);
  assert.equal(pg.target("freebsd", "x64"), null);
});

test("the binary of @krm-demo/pg-tool-<target>, installed next to the package", () => {
  const name = pg.target();
  if (!name) return;
  const dir = path.join(prefix, "node_modules", "@krm-demo", `pg-tool-${name}`);
  const file = path.join(dir, "bin", process.platform === "win32" ? "pg-tool.exe" : "pg-tool");
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(path.join(dir, "package.json"), JSON.stringify({ name: `@krm-demo/pg-tool-${name}`, version: "0.0.0" }));
  fs.writeFileSync(file, "");
  delete process.env.PG_TOOL_BIN;
  try {
    assert.equal(fs.realpathSync(pg.findBinary()), fs.realpathSync(file));
  } finally {
    process.env.PG_TOOL_BIN = PG_TOOL;
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test("version", () => {
  assert.ok(pg.run(["--version"]).stdout.startsWith("pg-tool " + process.env.PG_TOOL_VERSION));
});

test("another database names db-tool", () => {
  assert.throws(() => pg.query("select 1", { url: H2 }), (e) => e instanceof pg.PgToolError && e.exitCode === 2
    && e.message.startsWith("pg-tool works with PostgreSQL") && e.message.includes("use db-tool (Java, JBang)"));
});

test("no server gives a hint, and never the password", () => {
  assert.throws(() => pg.query("select 1", { url: "jdbc:postgresql://127.0.0.1:1/none", timeout: 5, password: "not-printed" }),
    (e) => e.exitCode === 1 && e.stderr.includes("hint: ") && !e.stderr.includes("not-printed"));
});

test("rows as objects", () => withDbTool(() => {
  assert.deepEqual(pg.query("select x as n, x * x as square, null as nothing from system_range(1, 2)", { url: H2 }),
    [{ N: 1, SQUARE: 1, NOTHING: null }, { N: 2, SQUARE: 4, NOTHING: null }]);
}));

test("read-only unless write", () => withDbTool(() => {
  assert.throws(() => pg.query("create table t (id int)", { url: H2 }), pg.PgToolError);
  assert.deepEqual(pg.query("create table t (id int)", { url: H2, write: true }), [{ updated: 0 }]);
}));

test("save as HTML, SVG and PNG", () => withDbTool(() => {
  const dir = fs.mkdtempSync(path.join(prefix, "save-"));
  const html = pg.save("select x as n from system_range(1, 25)", path.join(dir, "rows.html"), { url: H2 });
  assert.match(fs.readFileSync(html, "utf8"), /^<!DOCTYPE html>/);
  const svg = pg.save("select x as n from system_range(1, 25)", path.join(dir, "rows.svg"), { url: H2, title: "Rows", pageRows: 10 });
  assert.match(fs.readFileSync(svg, "utf8"), /<svg/);
  const png = pg.save("select 1 as one", path.join(dir, "one.png"), { url: H2 });
  assert.deepEqual([...fs.readFileSync(png).subarray(0, 4)], [0x89, 0x50, 0x4e, 0x47]);
}));

test("no binary", () => {
  process.env.PG_TOOL_BIN = prefix;
  try {
    assert.throws(() => pg.findBinary(), /not a file/);
  } finally {
    process.env.PG_TOOL_BIN = PG_TOOL;
  }
});
