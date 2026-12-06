package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs any command line of th-tool: every example of {@code th-tool --help} works here.
 * <p>From the command line, the arguments as typed after {@code th-tool} in a shell:
 * <pre>
 * mvn io.github.krm-demo:th-tool-maven-plugin:run -Dth-tool.args="eval '1 + 2 * 3'"
 * </pre>
 * In a POM, one {@code <arg>} per argument (no quotes for a shell are needed):
 * <pre>
 * &lt;configuration&gt;
 *   &lt;args&gt;
 *     &lt;arg&gt;process&lt;/arg&gt;
 *     &lt;arg&gt;README.md.th&lt;/arg&gt;
 *     &lt;arg&gt;--output&lt;/arg&gt;
 *     &lt;arg&gt;README.md&lt;/arg&gt;
 *   &lt;/args&gt;
 * &lt;/configuration&gt;
 * </pre>
 */
@Mojo(name = "run", requiresProject = false, threadSafe = true)
public class RunMojo extends AbstractThToolMojo {

    /** the arguments of th-tool, one per element (wins over {@code th-tool.args}) */
    @Parameter
    protected List<String> args;

    /** the arguments of th-tool as one line, split like a shell does: {@code eval '1 + 2'} */
    @Parameter(property = "th-tool.args")
    protected String argsLine;

    @Override
    protected List<String> commandArgs() throws MojoExecutionException {
        if (args != null && !args.isEmpty()) {
            return args;
        }
        if (argsLine == null || argsLine.isBlank()) {
            throw new MojoExecutionException("no command line for th-tool: give -Dth-tool.args=\"eval '1 + 2'\" "
                + "or <args><arg>eval</arg><arg>1 + 2</arg></args>");
        }
        return split(argsLine);
    }

    /**
     * Splits a command line like a POSIX shell does, without running anything in it: words are separated by
     * white space; 'single quotes' keep everything, "double quotes" keep everything but \" and \\.
     *
     * @param line the command line
     * @return its words
     * @throws MojoExecutionException when a quote is not closed
     */
    static List<String> split(String line) throws MojoExecutionException {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean inWord = false;
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote == '\'') {
                if (c == '\'') {
                    quote = 0;
                } else {
                    word.append(c);
                }
            } else if (quote == '"') {
                if (c == '"') {
                    quote = 0;
                } else if (c == '\\' && i + 1 < line.length() && (line.charAt(i + 1) == '"' || line.charAt(i + 1) == '\\')) {
                    word.append(line.charAt(++i));
                } else {
                    word.append(c);
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
                inWord = true;
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    words.add(word.toString());
                    word.setLength(0);
                    inWord = false;
                }
            } else if (c == '\\' && i + 1 < line.length()) {
                word.append(line.charAt(++i));
                inWord = true;
            } else {
                word.append(c);
                inWord = true;
            }
        }
        if (quote != 0) {
            throw new MojoExecutionException("the quote " + quote + " is not closed in th-tool.args: " + line);
        }
        if (inWord) {
            words.add(word.toString());
        }
        return words;
    }
}
