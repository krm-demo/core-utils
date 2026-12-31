export declare const INSTALL_HINT: string;

export declare class PgToolError extends Error {
  constructor(message: string, exitCode?: number | null, stderr?: string);
  /** 1: an error while running (no connection); 2: a wrong command line; null: pg-tool did not run */
  exitCode: number | null;
  stderr: string;
}

export interface Connection {
  /** jdbc:postgresql://host:5432/database; default: DB_TOOL_URL */
  url?: string;
  /** default: DB_TOOL_USER */
  user?: string;
  /** given to pg-tool in its environment, never as an argument; default: DB_TOOL_PASSWORD or ~/.pgpass */
  password?: string;
  maxRows?: number;
  /** seconds the statement may run */
  timeout?: number;
}

export declare function findBinary(): string;
export declare function target(platform?: string, arch?: string): string | null;
export declare function run(args: string[], options?: { input?: string; password?: string; check?: boolean; timeout?: number }):
  { exitCode: number; stdout: string; stderr: string };
export declare function query(sql: string, options?: Connection & { write?: boolean }): Array<Record<string, unknown>>;
export declare function save(sql: string, output: string,
  options?: Connection & { title?: string; pageRows?: number; orderBy?: string[] }): string;
