package org.krmdemo.thtool;

/**
 * The one exception of th-tool: what the command line prints as an error is what the Java API throws.
 * <pre>
 * error: no file 'page.html.th'
 *   hint: the path is relative to the current directory '/home/ann/site'
 * </pre>
 * {@link #getMessage()} is the first line without {@code error:}, {@link #getHint()} the advice, and
 * {@link #report()} the whole text as the command line prints it (for a template: the line and a caret under the
 * mistake, see {@link ThToolErrors}). It is a {@link RuntimeException}: nothing of th-tool throws checked exceptions.
 */
public class ThToolException extends RuntimeException {

    /** the exit code of an error while running: a template, a file, data */
    public static final int EXIT_ERROR = 1;

    /** the exit code of a wrong command line: an unknown command or option, a wrong value */
    public static final int EXIT_USAGE = 2;

    private final String hint;
    private final int exitCode;
    private final String report;

    /**
     * @param message what is wrong, one line
     */
    public ThToolException(String message) {
        this(message, null);
    }

    /**
     * @param message what is wrong, one line
     * @param hint    how to fix it, or {@code null}
     */
    public ThToolException(String message, String hint) {
        this(message, hint, EXIT_ERROR, null, null);
    }

    /**
     * @param message  what is wrong, one line
     * @param hint     how to fix it, or {@code null}
     * @param exitCode {@link #EXIT_ERROR} or {@link #EXIT_USAGE}
     * @param cause    what was thrown underneath, or {@code null}
     * @param report   the whole report, or {@code null} for {@code error: message} and the hint
     */
    public ThToolException(String message, String hint, int exitCode, Throwable cause, String report) {
        super(message, cause);
        this.hint = hint;
        this.exitCode = exitCode;
        this.report = report != null ? report
            : "error: " + message + "\n" + (hint == null ? "" : "  hint: " + hint + "\n");
    }

    /**
     * @return how to fix it, or {@code null}
     */
    public String hint() {
        return hint;
    }

    /**
     * @param message what is wrong, one line
     * @param hint    how to fix it, or {@code null}
     * @return an error of the command line (exit code {@value #EXIT_USAGE})
     */
    public static ThToolException usage(String message, String hint) {
        return new ThToolException(message, hint, EXIT_USAGE, null, null);
    }

    /**
     * @return how to fix it, or {@code null}
     */
    public String getHint() {
        return hint;
    }

    /**
     * @return {@value #EXIT_ERROR} for an error while running, {@value #EXIT_USAGE} for a wrong command line
     */
    public int getExitCode() {
        return exitCode;
    }

    /**
     * @return the whole report as the command line prints it, ending with a new line
     */
    public String report() {
        return report;
    }
}
