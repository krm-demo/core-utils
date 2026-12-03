///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.DumpTheme;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads a JSON file (or standard input) and shows it as JSON or YAML, in color, or saves it as SVG/HTML.
 * <pre>
 *   jbang dump@krm-demo/core-utils data.json                 # colored JSON in the terminal
 *   jbang dump@krm-demo/core-utils data.json --yaml          # as YAML
 *   jbang dump@krm-demo/core-utils data.json --save out.svg  # a picture of a terminal window
 *   curl -s https://api.github.com/repos/krm-demo/core-utils | jbang dump@krm-demo/core-utils - --yaml
 * </pre>
 */
public class DumpJson {
    public static void main(String... args) throws Exception {
        if (args.length == 0) {
            System.err.println("usage: dump <file.json | -> [--yaml] [--save <out.svg|out.html|out.txt>]");
            System.exit(2);
        }
        String input = args[0].equals("-") ? new String(System.in.readAllBytes()) : Files.readString(Path.of(args[0]));
        boolean yaml = false;
        String save = null;
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--yaml")) yaml = true;
            if (args[i].equals("--save") && i + 1 < args.length) save = args[++i];
        }
        Object tree = CuDump.MAPPER.readTree(input);
        CuDump dump = yaml ? CuDump.yaml(tree) : CuDump.json(tree);
        if (save != null) {
            dump.theme(DumpTheme.DARK).terminal("$ " + String.join(" ", args)).save(Path.of(save));
            System.out.println("saved " + save);
        } else {
            dump.print(System.out);
        }
    }
}
