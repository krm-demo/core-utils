// Tests of the package th-tool against a real th-tool (TH_TOOL_BIN, th-tool on the JVM), as installed by npm.
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { describe, test } from "node:test";

import { POSIX, node, packageDir, prefix, requireInPackage, tempDir, th } from "./helper.js";

const binary = requireInPackage("./lib/binary.cjs");

// ---- run --------------------------------------------------------------------------------------------------------

describe("run", () => {
  test("gives the finished process", async () => {
    const done = await th.run(["--version"]);
    assert.equal(done.exitCode, 0);
    assert.match(done.stdout, /^th-tool /);
    assert.equal(done.command[0], th.findBinary());
  });

  test("passes the standard input", async () => {
    const done = await th.run(["--color", "never", "--var-file", "data=-", "eval", "data.city"],
      { input: '{"city": "Zürich"}' });
    assert.equal(done.stdout.trim(), "Zürich");
  });

  test("without check returns the exit code", async () => {
    const done = await th.run(["no-such-command"], { check: false });
    assert.equal(done.exitCode, 2);
    assert.match(done.stderr, /unknown command/);
  });

  test("in a directory", async () => {
    const dir = tempDir();
    fs.writeFileSync(path.join(dir, "hello.txt"), "[(${1 + 1})]");
    assert.equal((await th.run(["process", "hello.txt"], { cwd: dir })).stdout.trim(), "2");
  });

  test("runSync does the same without a Promise", () => {
    const done = th.runSync(["--color", "never", "--var-file", "data=-", "eval", "data.n * 2"], { input: '{"n": 21}' });
    assert.equal(done.stdout.trim(), "42");
    assert.equal(th.runSync(["evl"], { check: false }).exitCode, 2);
  });

  test("the arguments are an array", () => {
    assert.throws(() => th.runSync("--version"), /array of strings/);
  });

  // a replay that waits 30 s: on the JVM and as a native binary (which ends itself on SIGTERM, exit code 143)
  function slow() {
    const dir = tempDir("slow");
    fs.writeFileSync(path.join(dir, "slow.cast"), '{"version": 2}\n[30.0, "o", "late\\r\\n"]\n');
    return { args: ["replay", "slow.cast"], cwd: dir };
  }

  test("a timeout stops th-tool", async () => {
    const { args, cwd } = slow();
    const started = Date.now();
    await assert.rejects(th.run(args, { cwd, timeout: 2000 }), (error) => {
      assert.ok(error instanceof th.ThToolError);
      assert.equal(error.message, "th-tool was stopped after 2000 ms (the timeout)");
      return true;
    });
    assert.ok(Date.now() - started < 20000);
  });

  test("a timeout stops th-tool, without a Promise too", () => {
    const { args, cwd } = slow();
    assert.throws(() => th.runSync(args, { cwd, timeout: 2000 }),
      /^ThToolError: th-tool was stopped after 2000 ms \(the timeout\)$/);
  });
});

// ---- evaluate ---------------------------------------------------------------------------------------------------

describe("evaluate", () => {
  test("an expression", async () => {
    const result = await th.evaluate("1 + 2 * 3");
    assert.equal(String(result), "7");
    assert.equal(result.text, "7");
    assert.equal(result.exitCode, 0);
    assert.equal(result.kind, "text");
    assert.ok(result instanceof th.Result);
  });

  test("an expression that starts with a minus", () => {
    assert.equal(th.evaluateSync("-1 + 2").text, "1");
  });

  test("with nested variables and non-ASCII text", async () => {
    const person = { name: "Zoë", city: { name: "Zürich", zip: 8001 }, langs: ["Java", "Kotlin", "日本語"] };
    assert.equal((await th.evaluate("person.name + ' from ' + person.city.name", { vars: { person } })).text,
      "Zoë from Zürich");
    assert.equal(th.evaluateSync("person.langs[2] + ' ' + person.city.zip", { vars: { person } }).text, "日本語 8001");
  });

  test("with several variables of arrays and objects", () => {
    assert.equal(th.evaluateSync("a.size() + b.x", { vars: { a: [1, 2, 3], b: { x: 4 } } }).text, "7");
  });

  test("as JSON", async () => {
    const data = { name: "Ann", tags: ["a", "ü"], n: 7, ok: true, none: null };
    assert.deepEqual((await th.evaluate("data", { format: "json", vars: { data } })).json(), data);
  });

  test("as YAML", () => {
    assert.equal(th.evaluateSync("#{'name': 'Ann'}", { format: "yaml" }).text, "name: Ann");
  });

  test("json() only for the json format", () => {
    assert.throws(() => th.evaluateSync("1").json(), /format: "json"/);
  });

  test("with more options", () => {
    const result = th.evaluateSync("#{'name': 'Ann', 'age': 7}", { format: "json", args: ["--only", "$.name"] });
    assert.deepEqual(result.json(), { name: "Ann" });
  });

  test("the variable files are deleted", async () => {
    // a temporary directory of its own: other tests (th-tool-python in the same build) make th-tool-vars-* too
    const mine = tempDir("tmp");
    const saved = { TMPDIR: process.env.TMPDIR, TMP: process.env.TMP, TEMP: process.env.TEMP };
    Object.assign(process.env, { TMPDIR: mine, TMP: mine, TEMP: mine });
    try {
      assert.equal(os.tmpdir(), mine);
      await th.evaluate("p.x", { vars: { p: { x: 1 } } });
      await assert.rejects(th.evaluate("p.x +", { vars: { p: { x: 1 } } }), th.ThToolError);
      assert.throws(() => th.evaluateSync("p.x +", { vars: { p: { x: 1 } } }), th.ThToolError);
    } finally {
      for (const [key, value] of Object.entries(saved)) {
        if (value === undefined) delete process.env[key]; else process.env[key] = value;
      }
    }
    // th-tool itself may keep files there (th-tool-logs on Windows): only the variable files count
    assert.deepEqual(fs.readdirSync(mine).filter((name) => name.startsWith("th-tool-vars-")), []);
  });

  test("a variable is an object or an array", () => {
    assert.throws(() => th.evaluateSync("name", { vars: { name: "Ann" } }), /an object or an array/);
    assert.throws(() => th.evaluateSync("n", { vars: { n: null } }), /is null/);
    assert.throws(() => th.evaluateSync("d", { vars: { d: new Date() } }), /is a Date/);
  });

  test("a variable has a name of letters, digits and underscores", () => {
    assert.throws(() => th.evaluateSync("x", { vars: { "my-var": {} } }), /not a name of a variable/);
  });

  test("variables of dates, sets, maps and big integers go as JSON", () => {
    const d = { day: new Date("2026-12-12T00:00:00Z"), set: new Set([1, 2]), map: new Map([["k", "v"]]), big: 7n };
    const result = th.evaluateSync("d.day + ' ' + d.set[1] + ' ' + d.map.k + ' ' + d.big", { vars: { d } });
    assert.equal(result.text, "2026-12-12T00:00:00.000Z 2 v 7");
  });

  test("a function is not JSON data", () => {
    assert.throws(() => th.evaluateSync("d", { vars: { d: { f() {} } } }), /must be JSON data/);
  });
});

// ---- errors -----------------------------------------------------------------------------------------------------

describe("errors", () => {
  test("a wrong expression is an error with exit code 1", async () => {
    await assert.rejects(th.evaluate("1 +"), (error) => {
      assert.ok(error instanceof th.ThToolError);
      assert.ok(error instanceof Error);
      assert.equal(error.name, "ThToolError");
      assert.equal(error.exitCode, 1);
      assert.match(error.stderr, /syntax error/);
      assert.match(error.message, /syntax error/);
      assert.equal(error.command.at(-1), "1 +");
      return true;
    });
  });

  test("a wrong command line is an error with exit code 2", () => {
    assert.throws(() => th.runSync(["evl", "1"]), (error) => {
      assert.equal(error.exitCode, 2);
      assert.match(error.stderr, /did you mean/);
      return true;
    });
  });

  test("a missing template is an error", async () => {
    await assert.rejects(th.processTemplate("no-such-template.html.th", { cwd: tempDir() }), (error) => {
      assert.ok([1, 2].includes(error.exitCode));
      assert.match(error.stderr, /no-such-template\.html\.th/);
      return true;
    });
  });
});

// ---- processTemplate --------------------------------------------------------------------------------------------

describe("processTemplate", () => {
  test("to the result", async () => {
    const dir = tempDir();
    fs.writeFileSync(path.join(dir, "list.md.th"),
      "# [(${page.title})]\n<th:block th:each=\"x : ${items}\">- [(${x})]\n</th:block>");
    const result = await th.processTemplate("list.md.th", { cwd: dir, vars: { page: { title: "Größe" }, items: ["a", "b"] } });
    assert.equal(result.text, "# Größe\n- a\n- b");
    assert.equal(result.kind, "text");  // .md: text, as it is
  });

  test("into a file", () => {
    const dir = tempDir();
    fs.writeFileSync(path.join(dir, "page.html.th"), "<p>[(${p.name})]</p>");
    const result = th.processTemplateSync(path.join(dir, "page.html.th"),
      { output: path.join(dir, "out", "page.html"), vars: { p: { name: "Ann" } } });
    assert.equal(result.text, "");
    assert.match(result.stderr, /wrote/);
    assert.equal(fs.readFileSync(path.join(dir, "out", "page.html"), "utf8").trim(), "<p>Ann</p>");
  });

  test("an SVG template is a picture", async () => {
    const dir = tempDir();
    fs.writeFileSync(path.join(dir, "dot.svg.th"),
      '<svg xmlns="http://www.w3.org/2000/svg"><circle th:attr="r=${2 + 3}"/></svg>');
    const result = await th.processTemplate("dot.svg.th", { cwd: dir });
    assert.match(result.text, /r="5"/);
    assert.equal(result.kind, "svg");
  });
});

// ---- Result -----------------------------------------------------------------------------------------------------

describe("Result", () => {
  test("an SVG result is a picture, for Jupyter too", () => {
    const result = th.evaluateSync('cu.latex("x^2 - 1").svg()');
    assert.match(result.text, /^<svg/);
    assert.equal(result.kind, "svg");
    assert.deepEqual(result[Symbol.for("Jupyter.display")](), { "image/svg+xml": result.text });
  });

  test("an SVG format is a picture", () => {
    assert.equal(th.evaluateSync("#{'name': 'Ann'}", { format: "yaml-svg" }).kind, "svg");
  });

  test("an HTML format is a page", () => {
    const result = th.evaluateSync("#{'name': 'Ann'}", { format: "json-html" });
    assert.equal(result.kind, "html");
    assert.deepEqual(result[Symbol.for("Jupyter.display")](), { "text/html": result.text });
  });

  test("a text result is text", () => {
    const result = th.evaluateSync("'<b>not html</b>'");
    assert.equal(result.kind, "text");
    assert.deepEqual(result[Symbol.for("Jupyter.display")](), { "text/plain": "<b>not html</b>" });
  });

  test("no ANSI colors, except in the formats that draw them", () => {
    assert.doesNotMatch(th.evaluateSync("#{'a': 1}", { format: "yaml" }).text, /\x1b\[/);
    assert.doesNotMatch(th.runSync(["--color", "never", "eval", "1"]).stdout, /\x1b\[/);
  });

  const kinds = [
    ["yaml-svg", "", "svg"],
    ["json-html", "", "html"],
    ["page.html", "", "html"],
    ["page.htm", "", "html"],
    ["pic.svg", "", "svg"],
    ["notes.md", "<svg>", "text"],            // the name decides: .md is text
    [null, "  <svg xmlns=...>", "svg"],
    [null, '<?xml version="1.0"?>\n<svg>', "svg"],
    [null, "<!DOCTYPE html><html>", "html"],
    [null, "<html lang=en>", "html"],
    [null, "<p>a fragment</p>", "text"],
    ["text", "7", "text"],
    ["json", "{}", "text"],
  ];
  for (const [name, text, kind] of kinds) {
    test(`the kind of ${JSON.stringify(text)} named ${name}: ${kind}, as for --clip-as=auto`, () => {
      assert.equal(th.kindOf(name, text), kind);
    });
  }
});

// ---- the command th-tool of the package ----------------------------------------------------------------------------

describe("the command th-tool", () => {
  const bin = path.join(prefix, "node_modules", ".bin", POSIX ? "th-tool" : "th-tool.cmd");

  test("npm links it, and it runs th-tool", { skip: !POSIX && "the .cmd shim of npm needs a shell" }, () => {
    const done = node([bin, "--version"]);
    assert.equal(done.status, 0, done.stderr);
    assert.match(done.stdout, /^th-tool /);
  });

  test("exits with the code of th-tool", () => {
    const done = node([path.join(packageDir, "bin", "th-tool.js"), "evl", "1"]);
    assert.equal(done.status, 2);
    assert.match(done.stderr, /did you mean/);
  });

  test("passes the standard input", () => {
    const done = node([path.join(packageDir, "bin", "th-tool.js"), "--var-file", "d=-", "--color", "never", "eval", "d.x"],
      { input: '{"x": "Zürich"}' });
    assert.equal(done.stdout.trim(), "Zürich");
  });

  test("without th-tool", { skip: nativePackage() && "the native package of this system is installed (npm-native)" }, () => {
    const done = node([path.join(packageDir, "bin", "th-tool.js"), "--version"],
      { env: { TH_TOOL_BIN: undefined, PATH: tempDir("empty-path") } });
    assert.equal(done.status, 1);
    assert.match(done.stderr, /th-tool is not installed/);
  });
});

// ---- the package as npm installs it -------------------------------------------------------------------------------

describe("the package", () => {
  test("import and require give the same functions", () => {
    const names = "run,runSync,evaluate,evaluateSync,processTemplate,processTemplateSync,Result,ThToolError,findBinary,version,kindOf";
    const esm = node(["--input-type=module", "-e",
      'import * as th from "th-tool"; console.log(Object.keys(th).sort().join(","), th.evaluateSync("1 + 1").text)'],
    { cwd: tempDir() });
    const cjs = node(["-e",
      'const th = require("th-tool"); console.log(Object.keys(th).sort().join(","), th.evaluateSync("1 + 1").text)'],
    { cwd: tempDir() });
    const expected = `${names.split(",").sort().join(",")} 2\n`;
    assert.equal(esm.stdout, expected, esm.stderr);
    assert.equal(cjs.stdout, expected, cjs.stderr);
  });

  test("has its types, the same for import and require", () => {
    const dts = fs.readFileSync(path.join(packageDir, "lib", "index.d.ts"), "utf8");
    assert.equal(fs.readFileSync(path.join(packageDir, "lib", "index.d.cts"), "utf8"), dts);
    for (const name of ["run", "runSync", "evaluate", "evaluateSync", "processTemplate", "processTemplateSync",
      "findBinary", "kindOf"]) {
      assert.match(dts, new RegExp(`export function ${name}\\(`), name);
    }
    for (const name of ["Result", "ThToolError"]) {
      assert.match(dts, new RegExp(`export class ${name}`), name);
    }
  });

  test("has only what it needs", () => {
    const files = [];
    const walk = (dir) => fs.readdirSync(dir, { withFileTypes: true }).forEach((entry) => {
      const file = path.join(dir, entry.name);
      entry.isDirectory() ? walk(file) : files.push(path.relative(packageDir, file).split(path.sep).join("/"));
    });
    walk(packageDir);
    // npm-native adds the LICENSE and NOTICE of the release
    assert.deepEqual(files.filter((file) => !["LICENSE", "NOTICE"].includes(file)).sort(), ["README.md", "bin/th-tool.js", "lib/binary.cjs", "lib/error.cjs", "lib/index.cjs",
      "lib/index.d.cts", "lib/index.d.ts", "lib/index.js", "package.json"]);
  });

  test("its version is the one of the build", { skip: !process.env.TH_TOOL_VERSION && "TH_TOOL_VERSION is not set" }, () => {
    const expected = process.env.TH_TOOL_VERSION.replace(/^(\d+\.\d+)-SNAPSHOT$/, "$1.0-dev");
    assert.equal(th.version, expected);
    assert.equal(JSON.parse(fs.readFileSync(path.join(packageDir, "package.json"), "utf8")).version, expected);
  });
});

/** the package of the native binary for this system, when npm-native installed it along */
function nativePackage() {
  const target = binary.target();
  return target !== null && fs.existsSync(path.join(prefix, "node_modules", "@krm-demo", `th-tool-${target}`));
}

// ---- where the binary comes from --------------------------------------------------------------------------------

describe("findBinary", { skip: !POSIX && "fake binaries are shell scripts" }, () => {
  function fake(dir) {
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, "th-tool");
    fs.writeFileSync(file, "#!/bin/sh\necho fake\n", { mode: 0o755 });
    return file;
  }

  /**
   * a project with the installed th-tool and, when asked, the package of the native binary of this system; outside the
   * prefix, whose node_modules may have the real native package (npm-native)
   */
  function project({ platformPackage }) {
    const dir = fs.realpathSync(fs.mkdtempSync(path.join(os.tmpdir(), "th-tool-project-")));
    fs.cpSync(packageDir, path.join(dir, "node_modules", "th-tool"), { recursive: true });
    if (platformPackage) {
      return { dir, native: fake(path.join(dir, "node_modules", "@krm-demo", `th-tool-${binary.target()}`, "bin")) };
    }
    return { dir };
  }

  function find(dir, env) {
    const done = node(["-e", 'try { console.log(require("th-tool").findBinary()) } catch (e) { console.log(e.message) }'],
      { cwd: dir, env });
    assert.equal(done.status, 0, done.stderr);
    return done.stdout.trim();
  }

  test("TH_TOOL_BIN wins", () => {
    const { dir } = project({ platformPackage: true });
    const mine = fake(path.join(dir, "mine"));
    assert.equal(find(dir, { TH_TOOL_BIN: mine, PATH: path.dirname(fake(path.join(dir, "path"))) }), mine);
  });

  test("TH_TOOL_BIN that is not a file", () => {
    assert.match(find(prefix, { TH_TOOL_BIN: path.join(tempDir(), "missing") }), /TH_TOOL_BIN is '.*missing', which is not a file/);
  });

  test("TH_TOOL_BIN that is a folder", () => {
    const folder = tempDir();
    assert.match(find(prefix, { TH_TOOL_BIN: folder }),
      /TH_TOOL_BIN is '.*', which is a folder, not a file: here it is the path of th-tool itself/);
  });

  test("the package of the native binary before PATH", () => {
    const { dir, native } = project({ platformPackage: true });
    assert.equal(find(dir, { TH_TOOL_BIN: undefined, PATH: path.dirname(fake(path.join(dir, "path"))) }), native);
  });

  test("PATH when nothing else", () => {
    const { dir } = project({ platformPackage: false });
    const onPath = fake(path.join(dir, "path"));
    assert.equal(find(dir, { TH_TOOL_BIN: undefined, PATH: `${path.join(dir, "nothing")}:${path.dirname(onPath)}` }), onPath);
  });

  test("a file on PATH that cannot run is skipped", () => {
    const { dir } = project({ platformPackage: false });
    fs.chmodSync(fake(path.join(dir, "first")), 0o644);
    const second = fake(path.join(dir, "second"));
    assert.equal(find(dir, { TH_TOOL_BIN: undefined, PATH: `${path.join(dir, "first")}:${path.dirname(second)}` }), second);
  });

  test("none gives the ways to install", () => {
    const { dir } = project({ platformPackage: false });
    const message = find(dir, { TH_TOOL_BIN: undefined, PATH: path.join(dir, "empty-path") });
    for (const line of ["brew install krm-demo/native/th-tool", "scoop install krm-demo-native/th-tool", "linux-native",
      "jbang", "TH_TOOL_BIN", "@krm-demo/th-tool-<platform>"]) {
      assert.ok(message.includes(line), line);
    }
    assert.ok(message.startsWith(binary.INSTALL_HINT));
  });
});

describe("the target of the native package", () => {
  for (const [platform, arch, expected] of [
    ["linux", "x64", "linux-x64"], ["linux", "arm64", "linux-arm64"], ["darwin", "arm64", "macos-arm64"],
    ["darwin", "x64", "macos-x64"], ["win32", "x64", "windows-x64"], ["win32", "arm64", null], ["freebsd", "x64", null],
    ["linux", "ia32", null],
  ]) {
    test(`${platform} ${arch}: ${expected}`, () => assert.equal(binary.target(platform, arch), expected));
  }

  test("musl: the hint says glibc 2.34+ and JBang", () => {
    assert.match(binary.MUSL_HINT, /glibc 2\.34\+/);
    assert.match(binary.MUSL_HINT, /JBang/);
    assert.equal(typeof binary.isMusl(), "boolean");
  });
});

// ---- cmd.exe, for a .cmd or .bat launcher on Windows --------------------------------------------------------------

describe("the quoting of cmd.exe", () => {
  for (const [arg, expected] of [
    ["eval", '^^^"eval^^^"'],
    ["1 + 2", '^^^"1^^^ +^^^ 2^^^"'],
    ['say "hi"', '^^^"say^^^ \\^^^"hi\\^^^"^^^"'],
    ["a&b|c", '^^^"a^^^&b^^^|c^^^"'],
    ["100%", '^^^"100^^^%^^^"'],
    ["C:\\dir\\", '^^^"C:\\dir\\\\^^^"'],
  ]) {
    test(JSON.stringify(arg), () => assert.equal(binary.cmdArgument(arg), expected));
  }
});
