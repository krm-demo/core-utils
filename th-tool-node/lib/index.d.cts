// The types of the package th-tool (th-tool from Node.js). index.d.ts (import) and index.d.cts (require) are the same
// text: the tests check that.

/** Options of {@link run} and {@link runSync}. */
export interface RunOptions {
  /** throw a {@link ThToolError} when th-tool exits with another code than 0 (default: true) */
  check?: boolean;
  /** the text for the standard input of th-tool (UTF-8), like for `--var-file data=-` */
  input?: string;
  /** the working directory; templates and files are found relative to it */
  cwd?: string;
  /** milliseconds to wait for th-tool; then it is stopped and the call fails */
  timeout?: number;
}

/** The finished process of {@link run}. */
export interface Completed {
  /** the command line: the executable and its arguments */
  command: string[];
  /** the exit code of th-tool */
  exitCode: number;
  /** its standard output */
  stdout: string;
  /** its standard error */
  stderr: string;
}

/** Variables of an expression or a template: each one an object or an array, sent to th-tool as JSON. */
export type Vars = Record<string, object>;

/** Options of {@link evaluate} and {@link evaluateSync}. */
export interface EvaluateOptions {
  /** any `--format` of `th-tool eval`: `text` (the default), `json`, `yaml`, `yaml-svg`, `json-html`, ... */
  format?: string;
  /** variables of the expression, each an object or an array */
  vars?: Vars;
  /** more options of `th-tool eval`, like `["--only", "$.name"]` */
  args?: string[];
  /** the working directory */
  cwd?: string;
}

/** Options of {@link processTemplate} and {@link processTemplateSync}. */
export interface ProcessOptions {
  /** a file or a directory to write into (`page.html.th` becomes `page.html`); without it the result is the text */
  output?: string;
  /** variables of the template, each an object or an array */
  vars?: Vars;
  /** more options of `th-tool process` */
  args?: string[];
  /** the working directory */
  cwd?: string;
}

/** What th-tool printed: the text, and what it is (an SVG picture, an HTML page or text). */
export class Result {
  constructor(text: string, exitCode?: number, stderr?: string, kind?: { name?: string; format?: string });
  /** the standard output of th-tool, without the last line break */
  readonly text: string;
  /** the exit code of th-tool */
  readonly exitCode: number;
  /** the standard error of th-tool (like `wrote page.html`) */
  readonly stderr: string;
  /** the `--format` of evaluate, or null */
  readonly format: string | null;
  /** svg, html or text */
  readonly kind: "svg" | "html" | "text";
  /** the text of `evaluate(..., { format: "json" })` as JavaScript data */
  json(): unknown;
  toString(): string;
}

/** th-tool failed, or there is no th-tool to run. */
export class ThToolError extends Error {
  constructor(message: string, exitCode?: number | null, stderr?: string, command?: string[] | null);
  /** the exit code (1: an error while running; 2: a wrong command line), or null when th-tool did not run */
  readonly exitCode: number | null;
  /** what th-tool wrote to its standard error */
  readonly stderr: string;
  /** the command line that was run, or null */
  readonly command: string[] | null;
}

/** Runs th-tool with these arguments, one each: `run(["eval", "1 + 2"])`. */
export function run(args: string[], options?: RunOptions): Promise<Completed>;
/** {@link run} without a Promise. */
export function runSync(args: string[], options?: RunOptions): Completed;
/** Evaluates an expression, like `th-tool eval`: the inside of `${...}` in a template. */
export function evaluate(expression: string, options?: EvaluateOptions): Promise<Result>;
/** {@link evaluate} without a Promise. */
export function evaluateSync(expression: string, options?: EvaluateOptions): Result;
/** Renders a template file, like `th-tool process`. */
export function processTemplate(template: string, options?: ProcessOptions): Promise<Result>;
/** {@link processTemplate} without a Promise. */
export function processTemplateSync(template: string, options?: ProcessOptions): Result;
/** The th-tool executable: `TH_TOOL_BIN`, the package `@krm-demo/th-tool-<platform>`, or `th-tool` on `PATH`. */
export function findBinary(): string;
/** svg, html or text: by the format or the template name, else by the start of the text. */
export function kindOf(name: string | null | undefined, text: string): "svg" | "html" | "text";
/** the version of this package */
export const version: string;
