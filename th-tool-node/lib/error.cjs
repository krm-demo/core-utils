"use strict";
// The one error of this package.

/**
 * th-tool failed, or there is no th-tool to run.
 *
 * - `exitCode`: the exit code of th-tool (1: an error while running, a template, a file or data; 2: a wrong
 *   command line), or `null` when th-tool did not run
 * - `stderr`: what th-tool wrote to its standard error: the message, with the line and a caret for a template
 * - `command`: the command line that was run, or `null`
 */
class ThToolError extends Error {
  /**
   * @param {string} message the message
   * @param {number|null} [exitCode] the exit code of th-tool
   * @param {string} [stderr] its standard error
   * @param {string[]|null} [command] the command line
   */
  constructor(message, exitCode = null, stderr = "", command = null) {
    super(message);
    this.name = "ThToolError";
    this.exitCode = exitCode;
    this.stderr = stderr;
    this.command = command;
  }
}

module.exports = { ThToolError };
