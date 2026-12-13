"use strict";
/**
 * th-tool from Node.js: Thymeleaf templates and expressions, plots, formulas and colored JSON or YAML.
 *
 * A thin layer over the command `th-tool`, which does the work; anything not covered here is {@link run} with the
 * command line of th-tool (`th-tool --help`):
 *
 * ```js
 * import { evaluate, processTemplate, run } from "th-tool";
 * (await evaluate("1 + 2 * 3")).text;                                  // '7'
 * (await evaluate("person.name", { vars: { person: { name: "Ann" } } })).text;   // 'Ann'
 * (await evaluate('cu.latex("x^2 - 1").svg()')).text;                  // an SVG picture of the formula
 * await processTemplate("page.html.th", { output: "page.html", vars: { items: [1, 2, 3] } });
 * (await run(["--version"])).stdout;
 * ```
 *
 * - `evaluate`: an expression, like `th-tool eval`, gives a {@link Result} (`eval` is a reserved word in strict mode);
 * - `processTemplate`: a template file, like `th-tool process`, gives a {@link Result};
 * - `run`: any command line of th-tool, gives the finished process;
 * - `evaluateSync`, `processTemplateSync`, `runSync`: the same, without a Promise;
 * - `findBinary`: the th-tool that runs.
 *
 * When th-tool fails, they throw (or reject with) a {@link ThToolError} with its exit code and its message. The
 * command `th-tool` of this package (`npx th-tool ARGS`) is th-tool itself.
 *
 * Every example of th-tool, also in JavaScript: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md
 */

const childProcess = require("node:child_process");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

const binary = require("./binary.cjs");
const { ThToolError } = require("./error.cjs");

/** the version of this package (package.json) */
const version = JSON.parse(fs.readFileSync(path.join(__dirname, "..", "package.json"), "utf8")).version;

const NAME = /^[A-Za-z_][A-Za-z0-9_]*$/;

// ---- run --------------------------------------------------------------------------------------------------------

/**
 * Runs th-tool with these arguments, like `th-tool ARGS` in a shell (without the quoting of a shell).
 *
 * @param {string[]} args the command line of th-tool, one argument each: `["eval", "--format", "yaml", "cu.rt"]`
 * @param {object} [options]
 * @param {boolean} [options.check=true] throw a {@link ThToolError} when th-tool exits with another code than 0
 * @param {string} [options.input] the text for the standard input of th-tool (UTF-8), like for `--var-file data=-`
 * @param {string} [options.cwd] the working directory; templates and files are found relative to it
 * @param {number} [options.timeout] milliseconds to wait for th-tool; then it is stopped and the call fails
 * @returns {Promise<Completed>} the finished process, with `stdout` and `stderr` as text
 */
function run(args, options = {}) {
  const started = start(args, options);
  return new Promise((resolve, reject) => {
    const { timeout, ...spawnOptions } = started.options;
    const child = childProcess.spawn(started.file, started.args, spawnOptions);
    // the timeout by hand: the native binary ends itself on SIGTERM (exit code 143), with no signal to see
    let timedOut = false;
    const timer = timeout > 0 ? setTimeout(() => { timedOut = true; child.kill(); }, timeout) : null;
    const stdout = [];
    const stderr = [];
    child.stdout.on("data", (chunk) => stdout.push(chunk));
    child.stderr.on("data", (chunk) => stderr.push(chunk));
    child.on("error", (error) => {
      clearTimeout(timer);
      reject(notStarted(error, started.command));
    });
    child.on("close", (code, signal) => {
      clearTimeout(timer);
      const done = completed(started.command, code, signal, Buffer.concat(stdout), Buffer.concat(stderr));
      done.timedOut = timedOut;
      settle(done, options, resolve, reject);
    });
    child.stdin.on("error", () => {});  // th-tool may exit before it reads everything
    child.stdin.end(options.input === undefined ? undefined : Buffer.from(String(options.input), "utf8"));
  });
}

/**
 * {@link run} without a Promise.
 *
 * @param {string[]} args the command line of th-tool
 * @param {object} [options] as for {@link run}
 * @returns {Completed} the finished process
 */
function runSync(args, options = {}) {
  const started = start(args, options);
  const done = childProcess.spawnSync(started.file, started.args, {
    ...started.options,
    input: options.input === undefined ? "" : Buffer.from(String(options.input), "utf8"),
    maxBuffer: 1024 * 1024 * 1024,
  });
  const timedOut = Boolean(done.error && done.error.code === "ETIMEDOUT");
  if (done.error && !timedOut) {
    throw notStarted(done.error, started.command);
  }
  const result = completed(started.command, done.status, done.signal, done.stdout || Buffer.alloc(0),
    done.stderr || Buffer.alloc(0));
  result.timedOut = timedOut;
  let value;
  settle(result, options, (ok) => { value = ok; }, (error) => { throw error; });
  return value;
}

/**
 * @typedef {object} Completed
 * @property {string[]} command the command line: the executable and its arguments
 * @property {number} exitCode the exit code of th-tool
 * @property {string} stdout its standard output
 * @property {string} stderr its standard error
 */

function start(args, options) {
  if (!Array.isArray(args)) {
    throw new TypeError(`the arguments of th-tool are an array of strings, like ["eval", "1 + 2"], not ${typeof args}`);
  }
  const exe = binary.findBinary();
  const strings = args.map(String);
  const cmd = binary.command(exe, strings);
  return {
    command: [exe, ...strings],
    file: cmd.file,
    args: cmd.args,
    options: { ...cmd.options, cwd: options.cwd, timeout: options.timeout, windowsHide: true },
  };
}

function completed(command, code, signal, stdout, stderr) {
  return {
    command,
    exitCode: code === null ? (signal ? 128 : 1) : code,
    signal: signal || null,
    stdout: stdout.toString("utf8"),
    stderr: stderr.toString("utf8"),
  };
}

function settle(done, options, resolve, reject) {
  const timedOut = done.timedOut;
  delete done.timedOut;
  if (timedOut) {
    reject(new ThToolError(`th-tool was stopped after ${options.timeout} ms (the timeout)`,
      done.exitCode, done.stderr, done.command));
  } else if (done.signal) {
    reject(new ThToolError(`th-tool was stopped (${done.signal})`, done.exitCode, done.stderr, done.command));
  } else if (options.check !== false && done.exitCode !== 0) {
    reject(failure(done));
  } else {
    delete done.signal;
    resolve(done);
  }
}

function failure(done) {
  const message = done.stderr.trim() || `th-tool exited with the code ${done.exitCode}`;
  return new ThToolError(message, done.exitCode, done.stderr, done.command);
}

function notStarted(error, command) {
  return new ThToolError(`th-tool did not start: ${error.message}`, null, "", command);
}

// ---- evaluate and processTemplate ---------------------------------------------------------------------------------

/**
 * Evaluates an expression, like `th-tool eval`: the inside of `${...}` in a template.
 *
 * @param {string} expression an expression of Thymeleaf (OGNL), like `'cu.latex("x^2").svg()'` or `"person.name"`
 * @param {object} [options]
 * @param {string} [options.format] any `--format` of `th-tool eval`: `text` (the default), `json`, `yaml`,
 * `yaml-svg`, `json-html`, ...
 * @param {Object<string, object>} [options.vars] variables of the expression, each an object or an array (as in
 * th-tool, a variable is an object or an array); it goes to th-tool as JSON
 * @param {string[]} [options.args] more options of `th-tool eval`, like `["--only", "$.name"]`
 * @param {string} [options.cwd] the working directory
 * @returns {Promise<Result>} the result; a {@link ThToolError} when th-tool fails (a typo in the expression: exit code 1)
 */
async function evaluate(expression, options = {}) {
  const vars = new Vars(options.vars);
  try {
    const done = await run(evalArgs(expression, options, vars.args()), { cwd: options.cwd });
    return new Result(done.stdout, done.exitCode, done.stderr, { name: options.format, format: options.format });
  } finally {
    vars.close();
  }
}

/**
 * {@link evaluate} without a Promise.
 *
 * @param {string} expression an expression of Thymeleaf
 * @param {object} [options] as for {@link evaluate}
 * @returns {Result} the result
 */
function evaluateSync(expression, options = {}) {
  const vars = new Vars(options.vars);
  try {
    const done = runSync(evalArgs(expression, options, vars.args()), { cwd: options.cwd });
    return new Result(done.stdout, done.exitCode, done.stderr, { name: options.format, format: options.format });
  } finally {
    vars.close();
  }
}

function evalArgs(expression, options, varArgs) {
  const format = options.format === undefined || options.format === null ? [] : ["--format", options.format];
  return [...color(options.format), ...varArgs, "eval", ...format, ...(options.args || []), "--", expression];
}

/**
 * Renders a template file, like `th-tool process`.
 *
 * @param {string} template the template: any text file with `[(${...})]` or `th:*` attributes in it, like
 * `page.html.th` (relative to `cwd`)
 * @param {object} [options]
 * @param {string} [options.output] a file or a directory to write into (`page.html.th` becomes `page.html`); without
 * it the result is the {@link Result#text}
 * @param {Object<string, object>} [options.vars] variables of the template, as for {@link evaluate}
 * @param {string[]} [options.args] more options of `th-tool process`
 * @param {string} [options.cwd] the working directory
 * @returns {Promise<Result>} the result (its text is empty when `output` is given)
 */
async function processTemplate(template, options = {}) {
  const vars = new Vars(options.vars);
  try {
    const done = await run(processArgs(template, options, vars.args()), { cwd: options.cwd });
    return new Result(done.stdout, done.exitCode, done.stderr, { name: templateName(template) });
  } finally {
    vars.close();
  }
}

/**
 * {@link processTemplate} without a Promise.
 *
 * @param {string} template the template
 * @param {object} [options] as for {@link processTemplate}
 * @returns {Result} the result
 */
function processTemplateSync(template, options = {}) {
  const vars = new Vars(options.vars);
  try {
    const done = runSync(processArgs(template, options, vars.args()), { cwd: options.cwd });
    return new Result(done.stdout, done.exitCode, done.stderr, { name: templateName(template) });
  } finally {
    vars.close();
  }
}

function processArgs(template, options, varArgs) {
  const output = options.output === undefined || options.output === null ? [] : ["--output", String(options.output)];
  return [...color(null), ...varArgs, "process", ...output, ...(options.args || []), "--", String(template)];
}

function templateName(template) {
  const name = path.basename(String(template));
  return name.endsWith(".th") ? name.slice(0, -3) : name;
}

/** no ANSI colors in a result, except for the formats that draw them (an SVG, an HTML page) */
function color(format) {
  return format && /-(svg|html)$/.test(format) ? [] : ["--color", "never"];
}

// ---- Result -----------------------------------------------------------------------------------------------------

/**
 * What th-tool printed: the text, and what it is (an SVG picture, an HTML page or text).
 *
 * `String(result)` is the text; `result.json()` parses the text of `format: "json"`. A notebook of Deno shows it as a
 * picture or a page (`Symbol.for("Jupyter.display")`).
 */
class Result {
  /**
   * @param {string} text the standard output of th-tool
   * @param {number} [exitCode] its exit code
   * @param {string} [stderr] its standard error
   * @param {{name?: string, format?: string}} [kind] the format of `eval` or the name of the template, which decide
   * the kind before the text does
   */
  constructor(text, exitCode = 0, stderr = "", { name, format } = {}) {
    /** the standard output of th-tool, without the last line break */
    this.text = text.endsWith("\r\n") ? text.slice(0, -2) : text.endsWith("\n") ? text.slice(0, -1) : text;
    /** the exit code of th-tool */
    this.exitCode = exitCode;
    /** the standard error of th-tool (like `wrote page.html`) */
    this.stderr = stderr;
    /** the `--format` of evaluate, or null */
    this.format = format === undefined ? null : format;
    /** svg, html or text */
    this.kind = kindOf(name, this.text);
  }

  /** @returns {*} the text of `evaluate(..., { format: "json" })` as JavaScript data */
  json() {
    if (this.format !== "json") {
      throw new Error(`json() needs format: "json", not ${JSON.stringify(this.format)}`);
    }
    return JSON.parse(this.text);
  }

  toString() {
    return this.text;
  }

  /** @returns {Object<string, string>} the MIME bundle for Jupyter: a picture, a page or text */
  [Symbol.for("Jupyter.display")]() {
    const mime = { svg: "image/svg+xml", html: "text/html" }[this.kind] || "text/plain";
    return { [mime]: this.text };
  }
}

/**
 * svg, html or text: by the name (a format like yaml-svg, a file like page.html), else by the start of the text.
 *
 * Keep in step with ThToolClipboard.kindOf (th-tool) and _kind_of (th-tool-python), which decide the same.
 *
 * @param {string|null|undefined} name the format of eval or the name of the template
 * @param {string} text what th-tool printed
 * @returns {"svg"|"html"|"text"} the kind
 */
function kindOf(name, text) {
  const lower = (name || "").toLowerCase();
  if (/(\.html|\.htm|-html)$/.test(lower)) {
    return "html";
  }
  if (/(\.svg|-svg)$/.test(lower)) {
    return "svg";
  }
  if (lower && /\.\w+$/.test(lower)) {
    return "text";  // .md, .txt, .json, ... as they are
  }
  const start = text.trimStart().slice(0, 512).toLowerCase();
  if (start.startsWith("<svg") || (start.startsWith("<?xml") && start.includes("<svg"))) {
    return "svg";
  }
  if (start.startsWith("<!doctype html") || start.startsWith("<html")) {
    return "html";
  }
  return "text";
}

// ---- variables --------------------------------------------------------------------------------------------------

/** the variables as JSON files in a temporary directory, deleted afterwards: `--var-file name=path` each */
class Vars {
  constructor(values) {
    this.values = values || {};
    this.dir = null;
    if (typeof this.values !== "object" || Array.isArray(this.values)) {
      throw new TypeError("vars is an object of variables, like { person: { name: \"Ann\" } }");
    }
    for (const [name, value] of Object.entries(this.values)) {
      if (!NAME.test(name)) {
        throw new TypeError(`'${name}' is not a name of a variable: letters, digits and _, like person or data_2`);
      }
      if (value === null || typeof value !== "object" || value instanceof Date) {
        const type = value === null ? "null" : value instanceof Date ? "a Date" : typeof value;
        throw new TypeError(`the variable '${name}' is ${type}: a variable of th-tool is an object or an array, `
          + `like vars: { ${name}: { value: ... } }`);
      }
    }
  }

  args() {
    const entries = Object.entries(this.values);
    if (entries.length === 0) {
      return [];
    }
    this.dir = fs.mkdtempSync(path.join(os.tmpdir(), "th-tool-vars-"));
    const result = [];
    for (const [name, value] of entries) {
      const file = path.join(this.dir, `var-${name}.json`);
      fs.writeFileSync(file, JSON.stringify(value, jsonValue), "utf8");
      result.push("--var-file", `${name}=${file}`);
    }
    return result;
  }

  close() {
    if (this.dir) {
      fs.rmSync(this.dir, { recursive: true, force: true });
      this.dir = null;
    }
  }
}

function jsonValue(key, value) {
  if (value instanceof Set) {
    return [...value];
  }
  if (value instanceof Map) {
    return Object.fromEntries(value);
  }
  if (typeof value === "bigint") {
    return Number.isSafeInteger(Number(value)) ? Number(value) : value.toString();
  }
  if (typeof value === "function" || typeof value === "symbol") {
    throw new TypeError(`a variable of th-tool must be JSON data (objects, arrays, strings, numbers, booleans, null), `
      + `not a ${typeof value}${key ? ` (at '${key}')` : ""}`);
  }
  return value;
}

module.exports = {
  run,
  runSync,
  evaluate,
  evaluateSync,
  processTemplate,
  processTemplateSync,
  Result,
  ThToolError,
  findBinary: binary.findBinary,
  version,
  kindOf,
};
