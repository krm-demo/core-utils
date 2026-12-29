package org.krmdemo.thtool;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The examples of th-tool, written once: the help of every command shows them, the README and
 * {@code docs/jbang-installation.md} repeat them with their output, and the integration test runs each of them
 * in a real shell (bash), in an empty directory, and checks what it prints.
 * <p>
 * So every example must work as written: in bash and zsh, in an empty directory, on its own (it creates the files
 * it needs), with no files of this repository.
 * Expressions are in single quotes for the shell, and strings inside them in double quotes.
 */
public final class ThToolExamples {

    private ThToolExamples() {
    }

    /**
     * One example.
     *
     * @param command  the command line as typed in bash or zsh
     * @param comment  what it does, one short line
     * @param output   what it prints (a sample, where it depends on the machine)
     * @param check    a regular expression for the whole standard output of the test, or {@code null} for
     *                 {@code output} exactly
     * @param file     the file it writes, or {@code null}
     * @param commands where it is shown: {@code th-tool} (the main help) and the names of the commands
     */
    public record Example(String command, String comment, String output, String check, String file,
                          List<String> commands) {

        /**
         * @param commandName {@code th-tool} or the name of a command
         * @return whether the help of that command shows this example
         */
        public boolean isFor(String commandName) {
            return commands.contains(commandName);
        }

        /**
         * @param actual the standard output of the example, without the last line break
         * @return whether it is what the example promises
         */
        public boolean matches(String actual) {
            return check == null ? output.equals(actual) : Pattern.compile(check, Pattern.DOTALL).matcher(actual).matches();
        }

        /**
         * @return the shell commands that prepare the files of the example, before {@code && th-tool},
         * like {@code echo '...' > hello.txt}; empty when there are none
         */
        public String setup() {
            int i = joint();
            return i < 0 ? "" : command.substring(0, i);
        }

        /**
         * @return whether th-tool reads the output of the commands before it ({@code printf ... | th-tool record}):
         *         such an example runs in a shell only, not as the arguments of a Gradle task or a Maven goal
         */
        public boolean piped() {
            int i = joint();
            return i >= 0 && command.startsWith(PIPE_TH_TOOL, i);
        }

        /** {@code " && "} or {@code " | "}: what joins the setup and th-tool */
        public String joiner() {
            return piped() ? " | " : " && ";
        }

        /** where the setup ends: the last {@code " && th-tool "} or {@code " | th-tool "}, or -1 */
        private int joint() {
            return Math.max(command.lastIndexOf(AND_TH_TOOL), command.lastIndexOf(PIPE_TH_TOOL));
        }

        /**
         * @return the command line after {@code th-tool}, as typed in a shell: {@code eval '1 + 2 * 3'}
         */
        public String argsLine() {
            int i = joint();
            String thTool = i < 0 ? command : command.substring(command.indexOf(MAIN + " ", i));
            return thTool.substring(MAIN.length()).strip();
        }

        /**
         * @return the arguments that th-tool gets from the shell: {@code [eval, 1 + 2 * 3]}
         */
        public List<String> args() {
            return shellWords(argsLine());
        }
    }

    private static final String AND_TH_TOOL = " && " + "th-tool" + " ";
    private static final String PIPE_TH_TOOL = " | " + "th-tool" + " ";

    /**
     * Splits a command line into words like a POSIX shell does, without running anything in it: words are separated
     * by white space; {@code 'single quotes'} keep everything, {@code "double quotes"} keep everything but
     * {@code \"} and {@code \\}, and a backslash outside quotes keeps the next character.
     *
     * @param line a command line
     * @return its words
     * @throws IllegalArgumentException when a quote is not closed
     */
    public static List<String> shellWords(String line) {
        List<String> words = new java.util.ArrayList<>();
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
                } else if (c == '\\' && i + 1 < line.length() && "\"\\".indexOf(line.charAt(i + 1)) >= 0) {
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
            } else {
                word.append(c == '\\' && i + 1 < line.length() ? line.charAt(++i) : c);
                inWord = true;
            }
        }
        if (quote != 0) {
            throw new IllegalArgumentException("the quote " + quote + " is not closed: " + line);
        }
        if (inWord) {
            words.add(word.toString());
        }
        return words;
    }

    private static Example ex(String command, String comment, String output, String check, String file,
                              String... commands) {
        return new Example(command, comment, output, check, file, List.of(commands));
    }

    /** the name of the main command, as a key of {@link Example#commands()} */
    public static final String MAIN = "th-tool";

    /**
     * the key of the few examples that {@code th-tool --help} shows as command lines, without their output (the
     * others are in {@code --help-ex})
     */
    public static final String STARTER = "starter";

    /** every example, in the order of the help */
    public static final List<Example> ALL = List.of(
        ex("th-tool eval '1 + 2 * 3'",
            "a simple expression",
            "7", null, null, MAIN, "eval", STARTER),
        ex("th-tool eval '\"Hello, \" + cu.env(\"USER\", \"world\") + \".\"'",
            "text with an environment variable (\"world\" when USER is not set)",
            "Hello, ann.", "Hello, .+\\.", null, MAIN, "eval"),
        ex("th-tool eval cu.env.HOME",
            "an environment variable",
            "/home/ann", ".+", null, "eval"),
        ex("th-tool eval 'cu.env.PATH.split(cu.sys[\"path.separator\"])'",
            "the items of PATH, one per line",
            "/home/ann/.sdkman/candidates/jbang/current/bin\n/usr/local/bin\n/usr/bin\n/bin",
            ".+\n.+", null, MAIN, "eval"),
        ex("th-tool eval --format yaml 'cu.env.PATH.split(cu.sys[\"path.separator\"])'",
            "the items of PATH as a YAML sequence",
            "- /home/ann/.sdkman/candidates/jbang/current/bin\n- /usr/local/bin\n- /usr/bin\n- /bin",
            "- .+\n- .+", null, MAIN, "eval"),
        ex("th-tool eval --format json 'cu.env.PATH.split(cu.sys[\"path.separator\"])'",
            "the items of PATH as a JSON array",
            "[\n  \"/home/ann/.sdkman/candidates/jbang/current/bin\",\n  \"/usr/local/bin\",\n  \"/usr/bin\",\n  \"/bin\"\n]",
            "\\[\n  \".+\",\n.*\"\n\\]", null, "eval"),
        ex("th-tool eval --format yaml '#{\"home\": cu.env.HOME, \"user\": cu.env(\"USER\", \"nobody\"),"
                + " \"shell\": cu.env(\"SHELL\", \"none\")}'",
            "a few environment variables as YAML",
            "home: /home/ann\nuser: ann\nshell: /bin/bash", "home: .+\nuser: .+\nshell: .+", null, MAIN, "eval"),
        ex("th-tool eval --only '$[\"java.class.path\"]' --only '$[\"os.name\"]' cu.sys",
            "system properties as JSON: path lists of cu.sys and cu.env are arrays (--no-split-paths: strings)",
            "{\n  \"java.class.path\": [\n    \"/home/ann/.m2/repository/io/github/krm-demo/th-tool/21.48.1/th-tool-21.48.1.jar\"\n"
                + "  ],\n  \"os.name\": \"Linux\"\n}",
            "\\{\n  \"java.class.path\": \\[.*\\],\n  \"os.name\": \".+\"\n\\}", null, "eval"),
        ex("th-tool eval 'cu.sys[\"java.version\"] + \" on \" + cu.sys[\"os.name\"]'",
            "system properties of the JVM",
            "25.0.1 on Linux", "\\d+.* on .+", null, "eval"),
        ex("th-tool eval 'cu.latex(\"x^2 - 1\")'",
            "a LaTeX formula as plain text",
            "x² − 1", null, null, "eval"),
        ex("th-tool eval 'cu.latex(\"e^{i\\\\pi} + 1 = 0\")'",
            "a LaTeX formula as plain text (a LaTeX backslash is written twice)",
            "e^(iπ) + 1 = 0", null, null, MAIN, "eval"),
        ex("th-tool eval 'cu.latex(\"x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}\").twoLine()'",
            "a root with a real bar: a line of ‾ above (.ansi() lets the terminal draw it, .overline() the font)",
            "           ‾‾‾‾‾‾‾‾\nx = (−b ± √b² − 4ac)/2a", null, null, "eval"),
        ex("th-tool eval --format json '#{\"name\": \"Ann\", \"langs\": {\"Java\", \"Kotlin\"}}'",
            "a map and a list as JSON (colored on a terminal)",
            "{\n  \"name\": \"Ann\",\n  \"langs\": [\n    \"Java\",\n    \"Kotlin\"\n  ]\n}", null, null, MAIN, "eval"),
        ex("th-tool eval --format yaml cu.rt",
            "the runtime (Java, OS, host, CI) as YAML",
            "hostName: my-laptop\nuserName: ann\nosName: Linux (amd64)\njavaVersion: 25.0.1+8-LTS\n...",
            "hostName: .+\njavaVersion: .+", null, "eval"),
        ex("th-tool --color never eval --format yaml '#{\"name\": \"Ann\", \"age\": 7}'",
            "the same without colors (also when NO_COLOR is set, or the output is not a terminal)",
            "name: Ann\nage: 7", null, null, "eval"),
        ex("th-tool eval --format yaml-svg --output person.svg '#{\"name\": \"Ann\", \"age\": 7}'",
            "a YAML picture: SVG, the same in every browser and on GitHub",
            "", null, "person.svg", MAIN, "eval"),
        ex("th-tool eval --format json-html --output person.html '#{\"name\": \"Ann\", \"age\": 7}'",
            "colored JSON as an HTML page",
            "", null, "person.html", "eval"),
        ex("th-tool eval --format json --only '$.name' --only '$.langs[0]'"
                + " '#{\"name\": \"Ann\", \"age\": 7, \"langs\": {\"Java\", \"Kotlin\"}}'",
            "only what JsonPaths select (--except leaves it out)",
            "{\n  \"name\": \"Ann\",\n  \"langs\": [\n    \"Java\"\n  ]\n}", null, null, "eval"),
        ex("th-tool eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task'"
                + " '#{\"todo\": {#{\"task\": \"build\", \"done\": true}, #{\"task\": \"deploy\", \"done\": false}}}'",
            "a picture with what a JsonPath selects highlighted",
            "", null, "todo.svg", "eval"),
        ex("th-tool eval 'cu.which(\"capitalize\")'",
            "where a name of cu comes from",
            "cu.capitalize(...) picks by the arguments one of (earlier wins a tie):\n"
                + "  StringUtils.capitalize(String) : String\n  WordUtils.capitalize(String, char[]) : String\n...",
            "cu.capitalize\\(...\\) picks .*StringUtils.capitalize\\(String\\).*", null, "eval"),
        ex("th-tool eval cu.help",
            "everything that cu has, with signatures",
            "cu: 635 function names from 41 utility classes\n"
                + "  cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;\n...",
            "cu: \\d+ function names from \\d+ utility classes\n.*", null, MAIN, "eval"),
        ex("echo 'Hello, [(${cu.env(\"USER\", \"world\")})]!' > hello.txt && th-tool process hello.txt",
            "render a template to the standard output",
            "Hello, ann!", "Hello, .+!", null, MAIN, "process"),
        ex("echo '<h1>Hello, [(${cu.env(\"USER\", \"world\")})]!</h1>' > page.html.th"
                + " && th-tool process page.html.th --output page.html",
            "render a template into a file",
            "", null, "page.html", MAIN, "process", STARTER),
        ex("echo '{\"name\": \"Ann\"}' > person.json && th-tool --var-file person=person.json eval person.name",
            "a JSON file as the variable person",
            "Ann", null, null, MAIN, "eval", STARTER),
        ex("echo '{name: Ann, langs: [Java, Kotlin]}' > person.yaml && th-tool --var-file person=person.yaml eval 'person.langs[1]'",
            "a YAML file as the variable person",
            "Kotlin", null, null, "eval"),
        ex("echo '<person name=\"Ann\"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml"
                + " && th-tool --var-file person=person.xml eval 'person.name + \": \" + person.lang[1]'",
            "an XML file: attributes and elements are properties, repeated elements a list",
            "Ann: Kotlin", null, null, MAIN, "eval"),
        ex("echo '{\"name\": \"Ann\"}' > person.json && echo '<p>[(${person.name})]</p>' > card.html.th"
                + " && th-tool process --var-file person=person.json --output public/ card.html.th",
            "a template with a JSON variable, into a directory (without .th)",
            "", null, "public/card.html", "process"),
        ex("mkdir -p site && echo '<h1>[(${cu.env(\"USER\", \"world\")})]</h1>' > site/index.html"
                + " && th-tool process-dir --input-dir site --output-dir public",
            "render a directory of templates into another one",
            "rendered 1 and copied 0 files: site -> public", null, "public/index.html", "process-dir"),
        ex("echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{\"langs\": [\"Java\", \"Kotlin\"], \"name\": \"Anna\"}' > b.json"
                + " && th-tool diff a.yaml b.json",
            "reconcile two data files: YAML with JSON, as data (the order of the properties does not matter)",
            "- name: Ann\n+ name: Anna\n  langs:\n  - Java\n+ - Kotlin", null, null, MAIN, "diff"),
        ex("echo '[{id: 1, name: Ann}, {id: 2, name: Bob}]' > a.yaml && echo '[{id: 2, name: Bob}, {id: 1, name: Anna}]' > b.yaml"
                + " && th-tool diff --format changes --match-by '$=id' a.yaml b.yaml",
            "the changes with their JsonPaths, the items of the list matched by their id",
            "~ $[?(@.id == 1)].name: \"Ann\" -> \"Anna\"", null, null, "diff"),
        ex("printf 'This is a \\033[31mred fragment\\033[39m of text\\n' > out.txt && th-tool ansi out.txt",
            "colored output (ANSI escape sequences) without the colors",
            "This is a red fragment of text", null, null, "ansi"),
        ex("printf 'This is a \\033[31mred fragment\\033[39m of text\\n' > out.txt"
                + " && th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt",
            "colored output as a picture of a terminal window (SVG)",
            "", null, "out.svg", MAIN, "ansi"),
        ex("printf '\\033[1;32mPASS\\033[0m 12  \\033[1;31mFAIL\\033[0m 1  \\033[38;5;208mSKIP\\033[0m 2\\n' > tests.txt"
                + " && th-tool ansi --theme dark --output tests.html tests.txt",
            "colored output as an HTML page, on a dark background",
            "", null, "tests.html", "ansi"),
        ex("printf '{\"version\": 2}\\n[0.5, \"o\", \"$ make\\\\r\\\\n\"]\\n[1.5, \"o\", \"\\\\u001b[32mdone\\\\u001b[0m\\\\r\\\\n\"]\\n' > demo.cast"
                + " && th-tool ansi --title '$ make' --output demo.svg demo.cast",
            "a recording of asciinema (asciinema rec demo.cast) as an SVG that plays it back",
            "", null, "demo.svg", "ansi"),
        ex("printf '\\033[32mPASS\\033[0m 12\\n\\033[31mFAIL\\033[0m 1\\n' > tests.txt"
                + " && th-tool ansi --typed 0.5 --output tests.svg tests.txt",
            "colored output as an SVG whose lines appear one by one",
            "", null, "tests.svg", "ansi"),
        ex("printf '\\033[32mPASS\\033[0m 12\\n\\033[31mFAIL\\033[0m 1\\n' | th-tool record --here --name tests --no-tee",
            "record the output of a pipe: tests.cast, and its last screen as a picture of a terminal",
            "", null, "tests.svg", MAIN, "record"),
        ex("printf 'step 1\\nstep 2\\n\\033[1;32mdone\\033[0m\\n' | th-tool record --here --name steps --no-tee"
                + " --skin macos --title '$ ./steps.sh' -o steps.html",
            "a page that plays the recording back: pause, seek, speed, line by line",
            "", null, "steps.html", "record"),
        ex("printf '> Task :compile\\nok\\n> Task :test\\n\\033[32mPASS\\033[0m\\n' | th-tool record --here --name build"
                + " --no-tee --mark '^> Task :' -o build.gif",
            "an animated GIF for a mail or a chat; each line of a task is a marker (a chapter of the player)",
            "", null, "build.gif", "record"),
        ex("printf '{\"version\": 2}\\n[0.2, \"o\", \"one\\\\r\\\\n\"]\\n[0.4, \"o\", \"\\\\u001b[32mtwo\\\\u001b[0m\\\\r\\\\n\"]\\n' > demo.cast"
                + " && th-tool replay demo.cast --speed 2",
            "play a recording back in the terminal, twice as fast (a pipe gets it without colors)",
            "one\ntwo", null, null, MAIN, "replay"),
        ex("echo '{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"compare_data\","
                + "\"arguments\":{\"before\":\"a: 1\",\"after\":\"a: 2\"}}}' | th-tool mcp",
            "one call of the MCP server by hand, the way a chat app calls it: a JSON-RPC message per line",
            "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"content\":[{\"type\":\"text\","
                + "\"text\":\"0 added, 0 removed, 1 changed:\\n~ $.a: 1 -> 2\"}],\"isError\":false}}",
            null, null, "mcp"),
        ex("th-tool banner --font small th-tool",
            "a word in big letters of a FIGlet font (on a terminal in colors with --gradient)",
            " _   _       _            _\n"
                + "| |_| |_ ___| |_ ___  ___| |\n"
                + "|  _| ' \\___|  _/ _ \\/ _ \\ |\n"
                + " \\__|_||_|   \\__\\___/\\___/_|", null, null, MAIN, "banner"),
        ex("th-tool banner --style wordmark --theme dark --output core-utils.svg core-utils",
            "a ready style (classic, wordmark, neon, compact): a wordmark as a picture",
            "", null, "core-utils.svg", "banner"),
        ex("th-tool eval 'cu.banner(\"ok\", \"small\")'",
            "the same big letters in a template or an expression",
            "     _\n ___| |__\n/ _ \\ / /\n\\___/_\\_\\", null, null, "banner", "eval"),
        ex("th-tool example runtime-info --output runtime-info.html",
            "a built-in page: this JVM and its host",
            "", null, "runtime-info.html", MAIN, "example"),
        ex("echo '<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 40 20\"><circle cx=\"10\" cy=\"10\" r=\"8\"/></svg>' > dot.svg"
                + " && th-tool example svg-viewport dot.svg --output dot.html",
            "any SVG files, directories or http(s) URLs in one page: resizable boxes, the rules that match, panes",
            "", null, "dot.html", "example"),
        ex("th-tool --version",
            "the version of th-tool and of Java",
            "th-tool 21.31.0\nbuilt at 2026-12-04T10:00:00Z\nJava 25.0.1+8-LTS (Eclipse Adoptium)",
            "th-tool .+\nbuilt at .+\nJava .+", null)
    );

    /**
     * @param commandName {@code th-tool} or the name of a command
     * @return the examples that the help of that command shows
     */
    public static List<Example> of(String commandName) {
        return ALL.stream().filter(e -> e.isFor(commandName)).toList();
    }
}
