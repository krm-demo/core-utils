#!/usr/bin/env node
// npx @krm-demo/pg-tool ARGS: pg-tool ARGS, with its output and exit code
import { spawnSync } from "node:child_process";
import { findBinary, PgToolError } from "../lib/index.js";

try {
  const done = spawnSync(findBinary(), process.argv.slice(2), { stdio: "inherit", shell: process.platform === "win32" });
  process.exit(done.status ?? 1);
} catch (e) {
  if (e instanceof PgToolError) {
    console.error(e.message);
    process.exit(1);
  }
  throw e;
}
