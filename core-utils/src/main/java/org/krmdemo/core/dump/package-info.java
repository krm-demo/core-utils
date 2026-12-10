/**
 * Dumps for documentation, logs and tests: what an object or a command shows, as plain text, text with ANSI colors,
 * HTML or an SVG picture.
 * <ul>
 *   <li>{@link org.krmdemo.core.dump.CuDump} - any object as JSON or YAML (through Jackson), with filters and
 *       highlights by JsonPath; {@link org.krmdemo.core.dump.DumpUtils} - shortcuts for the common cases;</li>
 *   <li>{@link org.krmdemo.core.dump.CuAnsi} - colored output of a command (ANSI escape sequences) as text, HTML,
 *       SVG in the window of a terminal ({@link org.krmdemo.core.dump.TerminalSkin}), PNG or an animated GIF
 *       ({@link org.krmdemo.core.dump.CuGif});</li>
 *   <li>{@link org.krmdemo.core.dump.CuRecorder} - the output of a command recorded as it comes (asciicast v2), to
 *       be played back in a page or in the terminal;</li>
 *   <li>{@link org.krmdemo.core.dump.CuReconcile} - what was added, removed and changed between two values, with
 *       JsonPaths and a colored diff;</li>
 *   <li>{@link org.krmdemo.core.dump.DumpTheme} and {@link org.krmdemo.core.dump.DumpToken} - the colors and the
 *       pieces of a dumped line; {@link org.krmdemo.core.dump.StringBuilderOut} - {@code System.out} in a test.</li>
 * </ul>
 * <p>More:
 * <a href="https://github.com/krm-demo/core-utils/blob/main/examples/README.md#any-object-as-colored-json-or-yaml">any
 * object as colored JSON or YAML</a>,
 * <a href="https://github.com/krm-demo/core-utils/blob/main/docs/ansi-escape-sequences.md">ANSI escape sequences
 * explained</a>,
 * <a href="https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md#recording-a-command-th-tool-record-and-th-tool-replay">recording
 * a command</a> with th-tool, <a href="https://github.com/krm-demo/core-utils/tree/main/examples/th-tool/record">three
 * real recordings</a>.</p>
 */
package org.krmdemo.core.dump;
