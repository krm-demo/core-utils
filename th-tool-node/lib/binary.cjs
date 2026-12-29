"use strict";
// Finds the th-tool executable that this package runs, and starts it (a .cmd or .bat launcher on Windows needs cmd.exe).

const fs = require("node:fs");
const path = require("node:path");

const { ThToolError } = require("./error.cjs");

const WINDOWS = process.platform === "win32";

/** what to do when there is no th-tool at all */
const INSTALL_HINT = `th-tool is not installed (not in TH_TOOL_BIN, not as the package @krm-demo/th-tool-<platform>, not on PATH).
Install it in one of these ways (https://github.com/krm-demo/core-utils/tree/main/th-tool#install):
  macOS, Linux:  brew install krm-demo/native/th-tool
  Windows:       scoop bucket add krm-demo-native https://github.com/krm-demo/scoop-native
                 scoop install krm-demo-native/th-tool
  Linux:         apt or dnf from https://github.com/krm-demo/linux-native
  on the JVM:    jbang app install th-tool@krm-demo/core-utils   (needs JBang: https://www.jbang.dev/)
or point TH_TOOL_BIN at an executable of th-tool.`;

/** on a Linux without glibc (Alpine): the native binaries need glibc 2.34+ */
const MUSL_HINT = `This Linux has no glibc (musl, like Alpine): the native binaries of th-tool need glibc 2.34+.
Run th-tool on the JVM instead (JBang, above) and point TH_TOOL_BIN at it.`;

/**
 * @param {string} [platform] like process.platform
 * @param {string} [arch] like process.arch
 * @returns {string|null} the target of the package with the native binary: linux-x64, linux-arm64, macos-arm64,
 * macos-x64 or windows-x64; null for any other system
 */
function target(platform = process.platform, arch = process.arch) {
  const os = { linux: "linux", darwin: "macos", win32: "windows" }[platform];
  const known = ["linux-x64", "linux-arm64", "macos-arm64", "macos-x64", "windows-x64"];
  const name = os && `${os}-${arch}`;
  return known.includes(name) ? name : null;
}

/** @returns {boolean} a Linux whose Node.js runs without glibc (musl, like Alpine) */
function isMusl() {
  if (process.platform !== "linux") {
    return false;
  }
  try {
    const header = process.report.getReport().header;
    return !header.glibcVersionRuntime;
  } catch {
    return false;
  }
}

/**
 * The th-tool executable; the first one of these wins:
 *
 * 1. the environment variable `TH_TOOL_BIN`;
 * 2. the native binary of the package `@krm-demo/th-tool-<target>` (an optional dependency, installed for this system);
 * 3. `th-tool` on `PATH` (Homebrew, Scoop, apt, dnf, a JBang app);
 *
 * otherwise a {@link ThToolError} with the ways to install it.
 *
 * @returns {string} the path of the executable
 */
function findBinary() {
  const env = (process.env.TH_TOOL_BIN || "").trim();
  if (env) {
    if (isFile(env)) {
      return env;
    }
    if (isDirectory(env)) {
      throw new ThToolError(folderMessage(env));
    }
    throw new ThToolError(`TH_TOOL_BIN is '${env}', which is not a file`);
  }
  const found = inPackage() || onPath();
  if (found) {
    return found;
  }
  throw new ThToolError(isMusl() ? `${INSTALL_HINT}\n${MUSL_HINT}` : INSTALL_HINT);
}

function inPackage() {
  const name = target();
  if (!name) {
    return null;
  }
  try {
    return require.resolve(`@krm-demo/th-tool-${name}/bin/th-tool${WINDOWS ? ".exe" : ""}`);
  } catch {
    return null;
  }
}

function onPath() {
  const names = WINDOWS ? ["th-tool.exe", "th-tool.cmd", "th-tool.bat"] : ["th-tool"];
  for (const dir of (process.env.PATH || "").split(path.delimiter)) {
    if (!dir) {
      continue;
    }
    for (const name of names) {
      const file = path.join(dir, name);
      if (isFile(file) && (WINDOWS || isExecutable(file))) {
        return file;
      }
    }
  }
  return null;
}

/** TH_TOOL_BIN names a folder: right for install.sh of th-tool-native, wrong here */
function folderMessage(folder) {
  const program = path.join(folder, WINDOWS ? "th-tool.exe" : "th-tool");
  return `TH_TOOL_BIN is '${folder}', which is a folder, not a file: here it is the path of th-tool itself, `
    + `like '${program}' (for install.sh of th-tool-native the same name is the folder to install into)`;
}

function isDirectory(file) {
  try {
    return fs.statSync(file).isDirectory();
  } catch {
    return false;
  }
}

function isFile(file) {
  try {
    return fs.statSync(file).isFile();
  } catch {
    return false;
  }
}

function isExecutable(file) {
  try {
    fs.accessSync(file, fs.constants.X_OK);
    return true;
  } catch {
    return false;
  }
}

// ---- starting it ------------------------------------------------------------------------------------------------

// The quoting of cmd.exe, as the package cross-spawn does it: each argument in double quotes, and every special
// character with a caret, twice for a launcher (.cmd, .bat) that passes its arguments on with %*.
const META = /([()\][%!^"`<>&|;, *?])/g;

/**
 * @param {string} arg an argument
 * @returns {string} it for the command line of `cmd.exe /d /s /c "..."`, which runs a .cmd or .bat launcher
 */
function cmdArgument(arg) {
  let quoted = String(arg)
    .replace(/(\\*)"/g, '$1$1\\"')   // backslashes before a quote doubled, the quote escaped
    .replace(/(\\*)$/, "$1$1");     // backslashes at the end doubled: the closing quote stays a quote
  quoted = `"${quoted}"`;
  return quoted.replace(META, "^$1").replace(META, "^$1");
}

/**
 * @param {string} binary the executable
 * @param {string[]} args its arguments
 * @returns {{file: string, args: string[], options: object}} what child_process needs to start it with exactly
 * these arguments: the binary itself, or cmd.exe for a .cmd or .bat launcher on Windows
 */
function command(binary, args) {
  if (WINDOWS && /\.(cmd|bat)$/i.test(binary)) {
    const line = [binary.replace(META, "^$1"), ...args.map(cmdArgument)].join(" ");
    return {
      file: process.env.ComSpec || "cmd.exe",
      args: ["/d", "/s", "/c", `"${line}"`],
      options: { windowsVerbatimArguments: true },
    };
  }
  return { file: binary, args, options: {} };
}

module.exports = { findBinary, target, isMusl, command, cmdArgument, INSTALL_HINT, MUSL_HINT };
