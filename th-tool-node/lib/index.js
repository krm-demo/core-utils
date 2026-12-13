// th-tool from Node.js, as an ES module (import * as th from "th-tool"): the same functions as require("th-tool")
// (index.cjs, which has the docs).
import th from "./index.cjs";

export const {
  run, runSync, evaluate, evaluateSync, processTemplate, processTemplateSync,
  Result, ThToolError, findBinary, version, kindOf,
} = th;
