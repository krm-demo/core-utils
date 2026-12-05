package org.krmdemo.thtool;

import picocli.CommandLine.Help.Ansi;

import java.io.Console;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Where the output of the command line goes, and how it is written there. The same on every system:
 * <ul>
 *     <li><b>colors</b> only on a terminal: never in a pipe or a file, even when {@code TERM} says
 *     {@code xterm} (Git Bash on Windows does); on Windows only where the terminal understands them
 *     (Picocli's check: Windows Terminal, ConEmu, ANSICON, ...);</li>
 *     <li><b>UTF-8</b> in pipes and files, whatever the locale: {@code th-tool eval ... > out.txt} gives the
 *     same bytes on Linux, macOS and Windows. A terminal gets its own encoding, unless it claims plain ASCII
 *     (no {@code LANG} in a container or a cron job): then UTF-8 too, which shows more than {@code ?}.</li>
 * </ul>
 * Only {@link ThymeleafTool#main} applies this: the Java API and the tests write to whatever {@link System#out}
 * they set.
 */
final class ThToolTerminal {

    private static final boolean WINDOWS = File.separatorChar == '\\';

    private ThToolTerminal() {
    }

    /**
     * @return {@code true} when the standard output is a terminal (not a pipe, not a file)
     */
    static boolean isTerminal() {
        Console console = System.console();
        if (console == null) {
            return false;
        }
        if (Runtime.version().feature() < 22) {
            return true;  // up to Java 21 there is a Console only when the input and the output are a terminal
        }
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console);
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    /**
     * @return {@code true} when colors would show as colors, not as {@code ^[[1;31m}
     */
    static boolean colorsShow() {
        return isTerminal() && (!WINDOWS || Ansi.AUTO.enabled());
    }

    /**
     * @param terminal whether the output is a terminal
     * @param system   the encoding that Java chose for it ({@code stdout.encoding})
     * @return the encoding th-tool writes with
     */
    static Charset outputCharset(boolean terminal, Charset system) {
        boolean asciiOnly = system.equals(StandardCharsets.US_ASCII);
        return terminal && !asciiOnly ? system : StandardCharsets.UTF_8;
    }

    /**
     * Sets {@link System#out} and {@link System#err} to the encoding of {@link #outputCharset}, and the system
     * properties {@code stdout.encoding} and {@code stderr.encoding} to it as well ({@code cu.sys} shows them).
     */
    static void setUp() {
        boolean terminal = isTerminal();
        Charset out = outputCharset(terminal, System.out.charset());
        if (!out.equals(System.out.charset())) {
            System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, out));
            System.setProperty("stdout.encoding", out.name());
        }
        Charset err = outputCharset(terminal, System.err.charset());
        if (!err.equals(System.err.charset())) {
            System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, err));
            System.setProperty("stderr.encoding", err.name());
        }
    }
}
