#!/usr/bin/env node
// The command th-tool of this package (npx th-tool ARGS): runs th-tool with the standard input, output and error of
// this process, and exits with its exit code.
import { spawnSync } from "node:child_process";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const binary = require("../lib/binary.cjs");

let exe;
try {
  exe = binary.findBinary();
} catch (error) {
  process.stderr.write(`error: ${error.message}\n`);
  process.exit(1);
}
const cmd = binary.command(exe, process.argv.slice(2));
const done = spawnSync(cmd.file, cmd.args, { ...cmd.options, stdio: "inherit" });
if (done.error) {
  process.stderr.write(`error: th-tool did not start: ${done.error.message}\n`);
  process.exit(1);
}
process.exit(done.status === null ? 1 : done.status);
