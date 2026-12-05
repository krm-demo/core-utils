package org.krmdemo.thtool;

import ognl.ExpressionSyntaxException;
import ognl.MethodFailedException;
import ognl.NoSuchPropertyException;
import org.krmdemo.thtool.cu.CuException;
import org.krmdemo.thtool.cu.CuRegistry;
import org.thymeleaf.exceptions.TemplateInputException;
import org.thymeleaf.exceptions.TemplateProcessingException;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns any failure of a template into a short report a template author can act on at once, like a compiler:
 * <pre>
 * error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
 *    12 |   &lt;p&gt;[(${cu.splitWordList(page.title)})]&lt;/p&gt;
 *       |            ^^^^^^^^^^^^^
 * </pre>
 * Compact by default. With {@code --debug} (or {@code TH_TOOL_DEBUG=1}) the report adds the whole chain of
 * causes and the stack trace. The same report is used for HTML, XML/SVG, Markdown and text templates: the source
 * line is shown as written, with tabs expanded and control characters (like the ESC of ANSI colors) made visible,
 * so the caret always points at the right character.
 */
public final class ThToolErrors {

    /** Environment variable that turns on {@code --debug}. */
    public static final String ENV_DEBUG = "TH_TOOL_DEBUG";

    private static final Pattern EXPRESSION = Pattern.compile("expression(?: sequence)?: \"(.*?)\"(?: \\(template:|$)",
        Pattern.DOTALL);
    private static final Pattern TEMPLATE_SUFFIX = Pattern.compile("\\s*\\(template: .*\\)\\s*$", Pattern.DOTALL);
    private static final Pattern NULL_SOURCE = Pattern.compile("source is null for (getProperty|callMethod)\\(null, \"(\\w+)\"\\)");
    private static final Pattern NO_SUCH_METHOD = Pattern.compile("^([\\w.$]+)\\.(\\w+)\\((.*)\\)$");
    private static final Pattern NO_SUCH_PROPERTY = Pattern.compile("([\\w.$]+)\\.(\\w+)\\s*$");
    private static final int MAX_LINE = 110;
    /** a single backslash before a letter inside a quoted string: '\pi' must be written '\\pi' in OGNL */
    private static final Pattern LATEX_IN_STRING = Pattern.compile("'[^']*?(?<!\\\\)(\\\\[a-zA-Z]+)");

    private ThToolErrors() {
    }

    /**
     * @return whether {@value #ENV_DEBUG} asks for verbose reports
     */
    public static boolean debugFromEnv() {
        String value = System.getenv(ENV_DEBUG);
        return value != null && !value.isBlank() && !"0".equals(value) && !"false".equalsIgnoreCase(value);
    }

    /**
     * @param failure   what was thrown while processing a template
     * @param variables the names of the template variables (to tell a misspelled variable from a null one)
     * @param debug     {@code true} to add the chain of causes and the stack trace
     * @return the report, ending with a new line
     */
    public static String report(Throwable failure, Collection<String> variables, boolean debug) {
        return exception(failure, variables, debug, null).report();
    }

    /**
     * @param failure    what was thrown while processing a template or evaluating an expression
     * @param variables  the names of the template variables (to tell a misspelled variable from a null one)
     * @param debug      {@code true} to add the chain of causes and the stack trace to the report
     * @param expression the expression that was evaluated (shown with a caret when there is no template), or {@code null}
     * @return the same error for the Java API as the command line prints: {@link ThToolException#report()}
     */
    public static ThToolException exception(Throwable failure, Collection<String> variables, boolean debug,
                                            String expression) {
        if (failure instanceof ThToolException tte) {
            return tte;
        }
        List<Throwable> chain = chain(failure);
        Diagnosis d = diagnose(chain, variables);
        if (expression != null) {
            // th-tool eval: the expression is shown, not the template that wraps it
            d.file = null;
            d.inline = expression;
            d.line = null;
            d.col = null;
            if (d.message.startsWith("syntax error in ")) {
                d.message = "syntax error in '" + expression + "'";
                d.hint = balanceHint(expression);
            }
        }
        StringBuilder message = new StringBuilder();
        if (d.file != null) {
            message.append(d.file);
            if (d.line != null) {
                message.append(':').append(d.line).append(':').append(d.col);
            }
            message.append(": ");
        }
        message.append(d.message);
        StringBuilder sb = new StringBuilder("error: ").append(message).append('\n');
        appendSource(sb, d);
        if (d.hint != null) {
            sb.append("  hint: ").append(d.hint).append('\n');
        }
        if (debug) {
            sb.append("  details (most specific last):\n");
            chain.forEach(t -> sb.append("    ").append(t.getClass().getName()).append(": ")
                .append(String.valueOf(t.getMessage()).replace("\n", "\n      ")).append('\n'));
            StringWriter trace = new StringWriter();
            failure.printStackTrace(new PrintWriter(trace));
            sb.append("  stack trace:\n    ").append(trace.toString().strip().replace("\n", "\n    ")).append('\n');
        } else {
            sb.append("  (--debug or ").append(ENV_DEBUG).append("=1 for details)\n");
        }
        return new ThToolException(message.toString(), d.hint, ThToolException.EXIT_ERROR, failure, sb.toString());
    }

    // --------------------------------------------------------------------------------------------

    private static final class Diagnosis {
        String file;
        String inline;      // the content of a template that is not a file (th-tool eval)
        Integer line;
        Integer col;
        String expression;
        String message;
        String token;
        String hint;
    }

    private static List<Throwable> chain(Throwable failure) {
        List<Throwable> chain = new ArrayList<>();
        Map<Throwable, Boolean> seen = new IdentityHashMap<>();
        for (Throwable t = failure; t != null && seen.put(t, true) == null; t = t.getCause()) {
            chain.add(t);
        }
        return chain;
    }

    private static Diagnosis diagnose(List<Throwable> chain, Collection<String> variables) {
        Diagnosis d = new Diagnosis();
        for (Throwable t : chain) {
            if (t instanceof TemplateProcessingException tpe) {
                if (d.line == null && tpe.hasTemplateName() && tpe.hasLineAndCol()) {
                    location(d, tpe.getTemplateName());
                    d.line = tpe.getLine();
                    d.col = tpe.getCol();
                } else if (d.file == null && d.inline == null && tpe.hasTemplateName()) {
                    location(d, tpe.getTemplateName());
                }
                Matcher m = EXPRESSION.matcher(String.valueOf(tpe.getMessage()));
                if (d.expression == null && m.find()) {
                    d.expression = m.group(1);
                }
            }
        }
        Throwable last = chain.get(chain.size() - 1);
        CuException cu = find(chain, CuException.class);
        NoSuchPropertyException noProperty = chain.stream()
            .filter(t -> t instanceof NoSuchPropertyException).map(NoSuchPropertyException.class::cast)
            .filter(e -> e.getName() != null).findFirst().orElse(find(chain, NoSuchPropertyException.class));
        ExpressionSyntaxException syntax = find(chain, ExpressionSyntaxException.class);
        MethodFailedException methodFailed = find(chain, MethodFailedException.class);
        Matcher nullSource = chain.stream().map(t -> NULL_SOURCE.matcher(String.valueOf(t.getMessage())))
            .filter(Matcher::find).findFirst().orElse(null);
        String messages = String.join("\n", chain.stream().map(t -> String.valueOf(t.getMessage())).toList());

        if (cu != null) {
            d.message = cu.getMessage();
            d.token = cu.token();
        } else if (syntax != null || messages.contains("Could not parse as expression")) {
            d.message = "syntax error in " + (d.expression == null ? "the expression" : "'" + d.expression + "'");
            d.hint = balanceHint(d.expression);
            Matcher latex = LATEX_IN_STRING.matcher(d.expression == null ? "" : d.expression);
            if (latex.find()) {
                d.token = latex.group(1);
                d.hint = "LaTeX in an expression string needs a double backslash: '\\\\" + latex.group(1).substring(1)
                    + "' (or keep the LaTeX in a JSON file: cu.latex(data.formula))";
            }
        } else if (nullSource != null) {
            nullValue(d, nullSource.group(1).equals("callMethod"), nullSource.group(2), variables);
        } else if (noProperty != null) {
            Object target = noProperty.getTarget();
            String name = noProperty.getName() == null ? null : String.valueOf(noProperty.getName());
            Class<?> type = target instanceof Class<?> c ? c : target == null ? null : target.getClass();
            Matcher m = NO_SUCH_PROPERTY.matcher(String.valueOf(noProperty.getMessage()));
            if ((name == null || type == null) && m.find()) {
                name = name != null ? name : m.group(2);
                type = type != null ? type : classOrNull(m.group(1));
            }
            type = type == null ? Object.class : type;
            List<String> similar = CuRegistry.suggest(name, propertyNames(type));
            d.message = type.getSimpleName() + " has no property '" + name + "'"
                + (similar.isEmpty() ? "" : " - did you mean '" + String.join("' or '", similar) + "'?");
            d.token = name;
        } else if (methodFailed != null && methodFailed.getReason() instanceof NoSuchMethodException nsm) {
            noSuchMethod(d, nsm.getMessage());
        } else if (methodFailed != null && methodFailed.getReason() != null) {
            Throwable reason = methodFailed.getReason();
            d.message = "a method in the expression failed with " + reason.getClass().getSimpleName()
                + (reason.getMessage() == null ? "" : ": " + reason.getMessage());
        } else if (messages.contains("is forbidden")) {
            d.message = TEMPLATE_SUFFIX.matcher(String.valueOf(firstWith(chain, "is forbidden").getMessage())).replaceAll("");
            d.hint = "Thymeleaf blocks static calls on JDK and some library classes; call them through cu, "
                + "like cu.Arrays.asList(...), or register the class: --cu name=some.Class";
        } else if (find(chain, TemplateInputException.class) != null && messages.contains("Error resolving template")) {
            d.message = TEMPLATE_SUFFIX.matcher(String.valueOf(find(chain, TemplateInputException.class).getMessage()))
                .replaceAll("");
            d.hint = "check the path of the template or fragment; paths are relative to the current directory";
        } else {
            d.message = TEMPLATE_SUFFIX.matcher(last.getClass().getSimpleName()
                + (last.getMessage() == null ? "" : ": " + last.getMessage())).replaceAll("");
        }
        return d;
    }

    private static void location(Diagnosis d, String templateName) {
        if (templateName.length() < 1000 && !templateName.contains("\n") && Files.isRegularFile(Path.of(templateName))) {
            // relative to the current directory, as people type it (Thymeleaf's file resolver makes it absolute)
            Path path = Path.of(templateName);
            Path cwd = Path.of("").toAbsolutePath();
            d.file = path.isAbsolute() && path.startsWith(cwd) ? cwd.relativize(path).toString() : templateName;
        } else {
            d.inline = templateName;
        }
    }

    private static void nullValue(Diagnosis d, boolean call, String member, Collection<String> variables) {
        String access = call ? member + "(...)" : member;
        String root = null;
        String path = null;
        if (d.expression != null) {
            Matcher m = Pattern.compile("((?<![\\w.$#])[A-Za-z_]\\w*(?:\\s*\\.\\s*\\w+(?:\\([^()]*\\))?)*?)\\s*\\.\\s*"
                + Pattern.quote(member) + "\\b").matcher(d.expression);
            if (m.find()) {
                path = m.group(1).replaceAll("\\s+", "");
                root = path.replaceAll("[.(].*", "");
            }
        }
        if (root != null && !path.contains(".") && !variables.contains(root)) {
            List<String> similar = CuRegistry.suggest(root, variables);
            d.message = "unknown variable '" + root + "'"
                + (similar.isEmpty() ? "" : " - did you mean '" + String.join("' or '", similar) + "'?");
            d.token = root;
            d.hint = similar.isEmpty() ? "variables: " + String.join(", ", new TreeSet<>(variables)) : null;
        } else {
            d.message = (path == null ? "a value" : "'" + path + "'") + " is null, so ." + access + " cannot be used";
            d.token = member;
            d.hint = "check the data, or guard it: th:if=\"${" + (path == null ? "x" : path) + " != null}\"";
        }
    }

    private static void noSuchMethod(Diagnosis d, String message) {
        Matcher m = NO_SUCH_METHOD.matcher(String.valueOf(message));
        if (!m.find()) {
            d.message = "no such method: " + message;
            return;
        }
        String className = m.group(1);
        String name = m.group(2);
        String args = m.group(3).replaceAll("(?:[a-z_][\\w]*\\.)+", "");
        d.token = name;
        Set<String> names = new TreeSet<>();
        List<String> overloads = new ArrayList<>();
        try {
            Class<?> type = Class.forName(className, false, Thread.currentThread().getContextClassLoader());
            for (Method method : type.getMethods()) {
                names.add(method.getName());
                if (method.getName().equals(name)) {
                    overloads.add(CuRegistry.signature(method));
                }
            }
        } catch (ClassNotFoundException | LinkageError ex) {
            // only the name is known
        }
        String simple = className.substring(className.lastIndexOf('.') + 1);
        if (!overloads.isEmpty()) {
            d.message = simple + "." + name + "(" + args + ") matches no method; there are: " + String.join(", ", overloads);
        } else {
            List<String> similar = CuRegistry.suggest(name, names);
            d.message = simple + " has no method '" + name + "'"
                + (similar.isEmpty() ? "" : " - did you mean '" + String.join("' or '", similar) + "'?");
        }
    }

    private static Class<?> classOrNull(String className) {
        try {
            return Class.forName(className, false, Thread.currentThread().getContextClassLoader());
        } catch (ClassNotFoundException | LinkageError ex) {
            return null;
        }
    }

    private static Set<String> propertyNames(Class<?> type) {
        Set<String> names = new TreeSet<>();
        try {
            for (PropertyDescriptor pd : Introspector.getBeanInfo(type).getPropertyDescriptors()) {
                names.add(pd.getName());
            }
        } catch (IntrospectionException ex) {
            // no bean properties
        }
        Arrays.stream(type.getFields()).forEach(f -> names.add(f.getName()));
        Arrays.stream(type.getMethods()).filter(m -> m.getParameterCount() == 0)
            .forEach(m -> names.add(m.getName()));
        return names;
    }

    private static String balanceHint(String expression) {
        if (expression == null) {
            return null;
        }
        int round = 0;
        int square = 0;
        int curly = 0;
        boolean quote = false;
        for (char c : expression.toCharArray()) {
            if (c == '\'') {
                quote = !quote;
            } else if (!quote) {
                switch (c) {
                    case '(' -> round++;
                    case ')' -> round--;
                    case '[' -> square++;
                    case ']' -> square--;
                    case '{' -> curly++;
                    case '}' -> curly--;
                    default -> { }
                }
            }
        }
        List<String> problems = new ArrayList<>();
        if (quote) {
            problems.add("a ' quote is not closed");
        }
        if (round != 0) {
            problems.add(round > 0 ? round + " '(' not closed" : -round + " ')' too many");
        }
        if (square != 0) {
            problems.add(square > 0 ? square + " '[' not closed" : -square + " ']' too many");
        }
        if (curly != 0) {
            problems.add(curly > 0 ? curly + " '{' not closed" : -curly + " '}' too many");
        }
        return problems.isEmpty() ? "check operators and quotes; strings are in \"...\" or '...'"
            : String.join(", ", problems);
    }

    // --------------------------------------------------------------------------------------------

    private static void appendSource(StringBuilder sb, Diagnosis d) {
        String source = null;
        if (d.file != null && d.line != null) {
            try (var lines = Files.lines(Path.of(d.file))) {
                source = lines.skip(d.line - 1L).findFirst().orElse(null);
            } catch (IOException | RuntimeException ex) {
                source = null;
            }
        } else if (d.inline != null) {
            String[] lines = d.inline.split("\n", -1);
            int index = d.line == null ? 0 : Math.min(Math.max(d.line - 1, 0), lines.length - 1);
            source = lines[index];
        }
        if (source == null) {
            if (d.expression != null) {
                sb.append("    in ${").append(visible(d.expression)).append("}\n");
            }
            return;
        }
        int from = d.col == null ? 0 : Math.max(0, d.col - 1);
        String expanded = visible(source);
        int start = -1;
        int length = 1;
        if (d.token != null) {
            String visibleBefore = visible(source.substring(0, Math.min(from, source.length())));
            start = expanded.indexOf(d.token, visibleBefore.length());
            if (start < 0) {
                start = expanded.indexOf(d.token);
            }
            length = d.token.length();
        }
        if (start < 0) {
            start = visible(source.substring(0, Math.min(from, source.length()))).length();
            length = 1;
        }
        int offset = 0;
        if (expanded.length() > MAX_LINE) {
            offset = Math.max(0, Math.min(start - MAX_LINE / 3, expanded.length() - MAX_LINE));
            expanded = (offset > 0 ? "..." : "") + expanded.substring(offset, Math.min(expanded.length(), offset + MAX_LINE))
                + (offset + MAX_LINE < expanded.length() ? "..." : "");
            start = start - offset + (offset > 0 ? 3 : 0);
        }
        String number = d.line == null ? "" : String.valueOf(d.line);
        String gutter = " ".repeat(Math.max(4, number.length() + 2));
        sb.append(gutter, 0, gutter.length() - number.length()).append(number).append(" | ").append(expanded).append('\n');
        sb.append(gutter).append(" | ").append(" ".repeat(Math.max(0, start))).append("^".repeat(Math.max(1, length)))
            .append('\n');
    }

    /**
     * @param text a line of a template
     * @return the line with tabs expanded and control characters visible ({@code \e} for ESC)
     */
    static String visible(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '\t') {
                sb.append("    ");
            } else if (c == '\u001B') {
                sb.append("\\e");
            } else if (c == '\r') {
                // dropped: Windows line ends
            } else if (Character.isISOControl(c)) {
                sb.append(String.format("\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static <T extends Throwable> T find(List<Throwable> chain, Class<T> type) {
        for (Throwable t : chain) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
        }
        return null;
    }

    private static Throwable firstWith(List<Throwable> chain, String text) {
        return chain.stream().filter(t -> String.valueOf(t.getMessage()).contains(text)).findFirst()
            .orElse(chain.get(chain.size() - 1));
    }
}
