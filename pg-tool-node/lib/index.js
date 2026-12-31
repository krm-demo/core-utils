// pg-tool from Node.js (#322): SQL on PostgreSQL and the databases that speak its protocol. A thin layer over the
// command pg-tool, which does the work:
//
//   import * as pg from "@krm-demo/pg-tool";
//   const rows = pg.query("select datname from pg_database", { url: "jdbc:postgresql://localhost:5432/app",
//                         user: "app", password: process.env.APP_PASSWORD });      // [{ datname: "app" }, ...]
//   pg.save("select * from pg_stat_activity", "activity.html", { url });           // .svg .png .gif .json .yaml .txt
//   pg.run(["--version"]).stdout;
//
// The password never goes on the command line: pg-tool gets it in its environment (DB_TOOL_PASSWORD). pg-tool only
// reads unless write: true. Any other database: db-tool (Java, JBang), the same commands with any JDBC driver.
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";

const require = createRequire(import.meta.url);

const WINDOWS = process.platform === "win32";

export const INSTALL_HINT = `pg-tool is not installed (not in PG_TOOL_BIN, not as the package @krm-demo/pg-tool-<platform>, not on PATH).
The native binaries: linux-x64, linux-arm64 (glibc 2.34+), macos-arm64, macos-x64, windows-x64, from
  https://github.com/krm-demo/pg-tool-native
Point PG_TOOL_BIN at an executable of pg-tool, or use db-tool on the JVM (any JDBC database):
  jbang db-tool@krm-demo/core-utils query --url jdbc:postgresql://host:5432/database "select 1"`;

/** pg-tool failed, or there is no pg-tool to run */
export class PgToolError extends Error {
  /**
   * @param {string} message the first line of the message of pg-tool
   * @param {number|null} exitCode 1: an error while running (no connection); 2: a wrong command line; null: not run
   * @param {string} stderr what pg-tool wrote to its standard error: the message and a hint
   */
  constructor(message, exitCode = null, stderr = "") {
    super(message);
    this.name = "PgToolError";
    this.exitCode = exitCode;
    this.stderr = stderr;
  }
}

/**
 * @param {string} [platform] like process.platform
 * @param {string} [arch] like process.arch
 * @returns {string|null} the target of the package with the native binary: linux-x64, linux-arm64, macos-arm64,
 * macos-x64 or windows-x64; null for any other system
 */
export function target(platform = process.platform, arch = process.arch) {
  const os = { linux: "linux", darwin: "macos", win32: "windows" }[platform];
  const name = os && `${os}-${arch}`;
  return ["linux-x64", "linux-arm64", "macos-arm64", "macos-x64", "windows-x64"].includes(name) ? name : null;
}

/**
 * @returns {string} the pg-tool executable, the first of: PG_TOOL_BIN; the native binary of the package
 * `@krm-demo/pg-tool-<target>` (an optional dependency, installed for this system by pg-tool-native); pg-tool on PATH
 */
export function findBinary() {
  const env = (process.env.PG_TOOL_BIN || "").trim();
  if (env) {
    if (fs.existsSync(env) && fs.statSync(env).isFile()) return env;
    throw new PgToolError(`PG_TOOL_BIN is ${JSON.stringify(env)}, which is not a file: it is the path of pg-tool itself`);
  }
  const name = target();
  if (name) {
    try {
      return require.resolve(`@krm-demo/pg-tool-${name}/bin/pg-tool${WINDOWS ? ".exe" : ""}`);
    } catch {
      // not installed for this system: PATH next
    }
  }
  const names = WINDOWS ? ["pg-tool.exe", "pg-tool.cmd", "pg-tool.bat"] : ["pg-tool"];
  for (const dir of (process.env.PATH || "").split(path.delimiter).filter(Boolean)) {
    for (const name of names) {
      const file = path.join(dir, name);
      if (fs.existsSync(file) && fs.statSync(file).isFile()) return file;
    }
  }
  throw new PgToolError(INSTALL_HINT);
}

// cmd.exe runs a .cmd or .bat launcher: each argument in double quotes, special characters with a caret, twice
const META = /([()\][%!^"`<>&|;, *?])/g;
function cmdArgument(arg) {
  const quoted = `"${String(arg).replace(/(\\*)"/g, '$1$1\\"').replace(/(\\*)$/, "$1$1")}"`;
  return quoted.replace(META, "^$1").replace(META, "^$1");
}

function command(binary, args) {
  if (WINDOWS && /\.(cmd|bat)$/i.test(binary)) {
    const line = [binary.replace(META, "^$1"), ...args.map(cmdArgument)].join(" ");
    return { file: process.env.ComSpec || "cmd.exe", args: ["/d", "/s", "/c", `"${line}"`], options: { windowsVerbatimArguments: true } };
  }
  return { file: binary, args, options: {} };
}

/**
 * Runs pg-tool with these arguments, like `pg-tool ARGS` in a shell (without the quoting of a shell).
 *
 * @param {string[]} args the command line, one argument each
 * @param {{input?: string, password?: string, check?: boolean, timeout?: number}} [options] the standard input, the
 *   password (given in the environment), whether to throw on another exit code than 0 (default true), milliseconds
 * @returns {{exitCode: number, stdout: string, stderr: string}}
 */
export function run(args, options = {}) {
  const env = { ...process.env, NO_COLOR: process.env.NO_COLOR ?? "1" };
  if (options.password !== undefined) env.DB_TOOL_PASSWORD = options.password;
  const cmd = command(findBinary(), args.map(String));
  const done = spawnSync(cmd.file, cmd.args, { ...cmd.options, env, input: options.input, encoding: "utf8",
    timeout: options.timeout, maxBuffer: 256 * 1024 * 1024 });
  if (done.error) throw new PgToolError(`pg-tool could not be started: ${done.error.message}`);
  const result = { exitCode: done.status, stdout: done.stdout, stderr: done.stderr };
  if ((options.check ?? true) && done.status !== 0) {
    const first = done.stderr.trim().split(/\r?\n/)[0] || `pg-tool exited with ${done.status}`;
    throw new PgToolError(first, done.status, done.stderr);
  }
  return result;
}

function connection(o) {
  const opts = [];
  if (o.url) opts.push("--url", o.url);
  if (o.user) opts.push("--user", o.user);
  if (o.maxRows !== undefined) opts.push("--max-rows", String(o.maxRows));
  if (o.timeout !== undefined) opts.push("--timeout", String(o.timeout));
  if (o.write) opts.push("--write");
  return opts;
}

/**
 * Runs one statement and returns its rows as objects, column name -> value (numbers, strings, null).
 *
 * @param {string} sql the statement
 * @param {{url?: string, user?: string, password?: string, maxRows?: number, timeout?: number, write?: boolean}} [o]
 *   without url and user: DB_TOOL_URL and DB_TOOL_USER of the environment; timeout in seconds, of the statement
 * @returns {Array<Record<string, unknown>>}
 */
export function query(sql, o = {}) {
  const out = run(["query", ...connection(o), "--format", "json", "-"], { input: sql, password: o.password }).stdout;
  return out.trim() ? JSON.parse(out) : [];
}

/**
 * Runs one statement and writes its result to a file, the format from its extension: .html (sorting and filters),
 * .svg (pages, or several orderings), .png, .gif, .json, .yaml, .txt (a table).
 *
 * @param {string} sql the statement
 * @param {string} output the file
 * @param {{url?: string, user?: string, password?: string, title?: string, pageRows?: number, orderBy?: string[],
 *   maxRows?: number, timeout?: number}} [o]
 * @returns {string} the file
 */
export function save(sql, output, o = {}) {
  const opts = [...connection({ ...o, write: false }), "-o", output];
  if (o.title) opts.push("--title", o.title);
  if (o.pageRows !== undefined) opts.push("--page-rows", String(o.pageRows));
  for (const column of o.orderBy ?? []) opts.push("--order-by", column);
  run(["query", ...opts, "-"], { input: sql, password: o.password });
  return output;
}
