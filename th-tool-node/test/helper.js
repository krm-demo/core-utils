// The package as a user gets it: ./gradlew :th-tool-node:nodeTest packs it (npm pack) and installs the tarball into
// build/npm-test (TH_TOOL_NODE_PREFIX); the tests import it from there, not from the sources. th-tool itself is
// TH_TOOL_BIN: the launcher of ./gradlew :th-tool:installDist, th-tool on the JVM.
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";
import { pathToFileURL } from "node:url";

export const prefix = process.env.TH_TOOL_NODE_PREFIX;
if (!prefix || !process.env.TH_TOOL_BIN) {
  throw new Error("TH_TOOL_NODE_PREFIX or TH_TOOL_BIN is not set: run ./gradlew :th-tool-node:nodeTest -Pcu.node=true");
}

/** the installed package: node_modules/th-tool of the prefix */
export const packageDir = path.join(prefix, "node_modules", "th-tool");

/** the installed package, as `import * as th from "th-tool"` gives it */
export const th = await import(pathToFileURL(path.join(packageDir, "lib", "index.js")).href);

/** require() of a file of the installed package, like "./lib/binary.cjs" */
export const requireInPackage = createRequire(path.join(packageDir, "package.json"));

export const POSIX = process.platform !== "win32";

/** a new empty directory under the prefix, where `import "th-tool"` finds the installed package */
export function tempDir(name = "t") {
  const root = path.join(prefix, "tmp");
  fs.mkdirSync(root, { recursive: true });
  return fs.mkdtempSync(path.join(root, `${name}-`));
}

/** runs node with these arguments (and the environment, changed by `env`; undefined removes a variable) */
export function node(args, { cwd = prefix, env = {}, input } = {}) {
  const all = { ...process.env };
  for (const [key, value] of Object.entries(env)) {
    if (value === undefined) {
      delete all[key];
    } else {
      all[key] = value;
    }
  }
  return spawnSync(process.execPath, args, { cwd, env: all, input, encoding: "utf8" });
}
