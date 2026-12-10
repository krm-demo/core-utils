package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reconciliation of two values (objects, maps and lists, Jackson trees; from JSON, YAML, XML, whatever): what was
 * added, removed and changed, as a list of {@link Change changes} with their JsonPaths and as a diff of their JSON or
 * YAML dumps (plain text, ANSI colors, HTML).
 * <pre>{@code
 * CuReconcile rec = CuReconcile.of(before, after)
 *     .ignore("$..updatedAt")              // not compared, not shown
 *     .matchBy("$.users", "id")            // list items matched by a key, not by the position
 *     .unordered("$.tags");                // list items matched by their values, the order does not matter
 * rec.isEqual();                           // false
 * rec.changes();                           // [~ $.users[?(@.id == 7)].name: "Ann" -> "Anna", + $.tags[*]: "new"]
 * rec.yaml().print(System.out);            // the YAML of both, lines with "-" and "+", colored on a terminal
 * }</pre>
 * Numbers are equal by their values ({@code 1}, {@code 1.0}); a value of another type is a change.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class CuReconcile {

    /** what happened to a value */
    public enum Kind {
        /** only in the right (the "after") value */
        ADDED("+"),
        /** only in the left (the "before") value */
        REMOVED("-"),
        /** in both, not equal */
        CHANGED("~");

        /** the sign of the kind in a list of changes */
        public final String sign;

        Kind(String sign) {
            this.sign = sign;
        }
    }

    /**
     * A difference.
     *
     * @param kind   added, removed or changed
     * @param path   where, a JsonPath: {@code $.name}, {@code $.list[2]}, {@code $.users[?(@.id == 7)].name}, and
     *               {@code $.tags[*]} for an item of an unordered list
     * @param before the value before (left), {@code null} when added
     * @param after  the value after (right), {@code null} when removed
     */
    public record Change(Kind kind, String path, JsonNode before, JsonNode after) {
        @Override
        public String toString() {
            return switch (kind) {
                case ADDED -> "+ " + path + ": " + after;
                case REMOVED -> "- " + path + ": " + before;
                case CHANGED -> "~ " + path + ": " + before + " -> " + after;
            };
        }
    }

    private record MatchBy(String jsonPath, List<String> keys) {
    }

    private record Options(List<String> ignore, List<MatchBy> matchBy, List<String> unordered) {
        static final Options DEFAULT = new Options(List.of(), List.of(), List.of());
    }

    private final JsonNode left;
    private final JsonNode right;
    private final Options options;
    private Result result;

    private CuReconcile(JsonNode left, JsonNode right, Options options) {
        this.left = left;
        this.right = right;
        this.options = options;
    }

    /**
     * @param before the left value: any object, a map, a list, a {@link JsonNode}
     * @param after  the right value
     * @return the reconciliation of the two (computed when asked)
     */
    public static CuReconcile of(Object before, Object after) {
        return new CuReconcile(CuDump.toTree(before), CuDump.toTree(after), Options.DEFAULT);
    }

    /**
     * @param jsonPaths what not to compare and not to show, in both values, like {@code $..updatedAt}
     * @return the same reconciliation without these
     * @throws IllegalArgumentException when one is not a JsonPath
     */
    public CuReconcile ignore(String... jsonPaths) {
        List<String> all = new ArrayList<>(options.ignore());
        all.addAll(checked(jsonPaths));
        return new CuReconcile(left, right, new Options(List.copyOf(all), options.matchBy(), options.unordered()));
    }

    /**
     * @param jsonPath the lists, like {@code $.users} or {@code $..items}
     * @param keys     the names of the properties of the items that tell which item is which, like {@code id}
     * @return the same reconciliation, where the items of these lists are matched by the keys, not by the positions
     * @throws IllegalArgumentException when it is not a JsonPath, or no key is given
     */
    public CuReconcile matchBy(String jsonPath, String... keys) {
        if (keys.length == 0) {
            throw new IllegalArgumentException("matchBy " + jsonPath + ": no key, like matchBy(\"$.users\", \"id\")");
        }
        List<MatchBy> all = new ArrayList<>(options.matchBy());
        all.add(new MatchBy(checked(jsonPath).get(0), List.of(keys)));
        return new CuReconcile(left, right, new Options(options.ignore(), List.copyOf(all), options.unordered()));
    }

    /**
     * @param jsonPaths the lists, like {@code $.tags}, whose order does not matter: their items are matched by
     *                  their values
     * @return the same reconciliation with these
     * @throws IllegalArgumentException when one is not a JsonPath
     */
    public CuReconcile unordered(String... jsonPaths) {
        List<String> all = new ArrayList<>(options.unordered());
        all.addAll(checked(jsonPaths));
        return new CuReconcile(left, right, new Options(options.ignore(), options.matchBy(), List.copyOf(all)));
    }

    private static List<String> checked(String... jsonPaths) {
        JsonNode empty = JsonNodeFactory.instance.objectNode();
        for (String jsonPath : jsonPaths) {
            DumpTree.select(empty, Objects.requireNonNull(jsonPath, "jsonPath"));
        }
        return List.of(jsonPaths);
    }

    // ------------------------------------------- results -------------------------------------------

    /** @return whether the two values are equal (with the ignored parts left out) */
    public boolean isEqual() {
        return result().changes().isEmpty();
    }

    /** @return the differences, in the order of the values (the left first) */
    public List<Change> changes() {
        return result().changes();
    }

    /** @return how many were added, removed and changed: {@code 1 added, 0 removed, 2 changed} */
    public String summary() {
        Map<Kind, Long> counts = changes().stream().collect(Collectors.groupingBy(Change::kind, Collectors.counting()));
        return Arrays.stream(Kind.values())
            .map(kind -> counts.getOrDefault(kind, 0L) + " " + kind.name().toLowerCase(Locale.ROOT))
            .collect(Collectors.joining(", "));
    }

    /** @return the changes as a JSON array of {@code {"kind", "path", "before", "after"}} */
    public JsonNode changesTree() {
        ArrayNode out = JsonNodeFactory.instance.arrayNode();
        for (Change change : changes()) {
            ObjectNode item = out.addObject();
            item.put("kind", change.kind().name().toLowerCase(Locale.ROOT));
            item.put("path", change.path());
            if (change.before() != null) {
                item.set("before", change.before());
            }
            if (change.after() != null) {
                item.set("after", change.after());
            }
        }
        return out;
    }

    /** @return the diff of the YAML dumps of the two values */
    public Diff yaml() {
        return new Diff(CuDump.Syntax.YAML, DumpTheme.LIGHT, -1);
    }

    /** @return the diff of the JSON dumps of the two values */
    public Diff json() {
        return new Diff(CuDump.Syntax.JSON, DumpTheme.LIGHT, -1);
    }

    @Override
    public String toString() {
        return changes().stream().map(Change::toString).collect(Collectors.joining("\n"));
    }

    private Result result() {
        if (result == null) {
            result = new Comparison().run();
        }
        return result;
    }

    /**
     * @param changes the differences
     * @param left    the left tree without the ignored parts
     * @param right   the right tree without the ignored parts, its matched items and properties in the order of the
     *                left one (so that a diff of lines shows what changed)
     */
    private record Result(List<Change> changes, JsonNode left, JsonNode right) {
    }

    // ----------------------------------------- comparison ------------------------------------------

    private final class Comparison {
        final List<Change> changes = new ArrayList<>();
        JsonNode l;
        JsonNode r;
        Set<String> unorderedL;
        Set<String> unorderedR;
        Map<String, List<String>> matchL;
        Map<String, List<String>> matchR;

        Result run() {
            l = DumpTree.filter(left, List.of(), options.ignore()).root();
            r = DumpTree.filter(right, List.of(), options.ignore()).root();
            unorderedL = selectAll(l, options.unordered());
            unorderedR = selectAll(r, options.unordered());
            matchL = matchKeys(l);
            matchR = matchKeys(r);
            JsonNode aligned = compare("$", "", l, "", r);
            return new Result(List.copyOf(changes), l, aligned);
        }

        private Set<String> selectAll(JsonNode root, List<String> jsonPaths) {
            Set<String> all = new LinkedHashSet<>();
            jsonPaths.forEach(path -> all.addAll(DumpTree.select(root, path)));
            return all;
        }

        private Map<String, List<String>> matchKeys(JsonNode root) {
            Map<String, List<String>> keys = new HashMap<>();
            for (MatchBy matchBy : options.matchBy()) {
                DumpTree.select(root, matchBy.jsonPath()).forEach(pointer -> keys.putIfAbsent(pointer, matchBy.keys()));
            }
            return keys;
        }

        /** @return the right node, aligned to the left one */
        private JsonNode compare(String path, String atL, JsonNode nodeL, String atR, JsonNode nodeR) {
            if (nodeL.isObject() && nodeR.isObject()) {
                return compareObjects(path, atL, nodeL, atR, nodeR);
            }
            if (nodeL.isArray() && nodeR.isArray()) {
                List<String> keys = matchL.getOrDefault(atL, matchR.get(atR));
                if (keys != null) {
                    return compareByKeys(path, atL, nodeL, atR, nodeR, keys);
                }
                if (unorderedL.contains(atL) || unorderedR.contains(atR)) {
                    return compareUnordered(path, nodeL, nodeR);
                }
                return compareByIndex(path, atL, nodeL, atR, nodeR);
            }
            if (!same(nodeL, nodeR)) {
                changes.add(new Change(Kind.CHANGED, path, nodeL, nodeR));
                return nodeR;
            }
            return nodeL;       // equal: the same text in the diff (1 and 1.0)
        }

        private JsonNode compareObjects(String path, String atL, JsonNode nodeL, String atR, JsonNode nodeR) {
            Map<String, JsonNode> alignedByLeft = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> field : nodeL.properties()) {
                String name = field.getKey();
                String childPath = path + step(name);
                JsonNode valueR = nodeR.get(name);
                if (valueR == null) {
                    changes.add(new Change(Kind.REMOVED, childPath, field.getValue(), null));
                } else {
                    alignedByLeft.put(name, compare(childPath, Layout.pointer(atL, name), field.getValue(),
                        Layout.pointer(atR, name), valueR));
                }
            }
            // the properties only on the right: after the property before them on the right (or first)
            ObjectNode aligned = JsonNodeFactory.instance.objectNode();
            Map<String, List<String>> addedAfter = new LinkedHashMap<>();
            String previous = "";
            for (Map.Entry<String, JsonNode> field : nodeR.properties()) {
                String name = field.getKey();
                if (nodeL.has(name)) {
                    previous = name;
                } else {
                    changes.add(new Change(Kind.ADDED, path + step(name), null, field.getValue()));
                    addedAfter.computeIfAbsent(previous, k -> new ArrayList<>()).add(name);
                }
            }
            addedAfter.getOrDefault("", List.of()).forEach(name -> aligned.set(name, nodeR.get(name)));
            for (Map.Entry<String, JsonNode> field : alignedByLeft.entrySet()) {
                aligned.set(field.getKey(), field.getValue());
                addedAfter.getOrDefault(field.getKey(), List.of()).forEach(name -> aligned.set(name, nodeR.get(name)));
            }
            return aligned;
        }

        private JsonNode compareByIndex(String path, String atL, JsonNode nodeL, String atR, JsonNode nodeR) {
            ArrayNode aligned = JsonNodeFactory.instance.arrayNode();
            int common = Math.min(nodeL.size(), nodeR.size());
            for (int i = 0; i < common; i++) {
                aligned.add(compare(path + "[" + i + "]", atL + "/" + i, nodeL.get(i), atR + "/" + i, nodeR.get(i)));
            }
            for (int i = common; i < nodeL.size(); i++) {
                changes.add(new Change(Kind.REMOVED, path + "[" + i + "]", nodeL.get(i), null));
            }
            for (int i = common; i < nodeR.size(); i++) {
                changes.add(new Change(Kind.ADDED, path + "[" + i + "]", null, nodeR.get(i)));
                aligned.add(nodeR.get(i));
            }
            return aligned;
        }

        private JsonNode compareByKeys(String path, String atL, JsonNode nodeL, String atR, JsonNode nodeR,
                                       List<String> keys) {
            Map<String, Integer> rightByKey = new LinkedHashMap<>();
            for (int i = 0; i < nodeR.size(); i++) {
                String key = keyOf(nodeR.get(i), keys);
                if (key != null) {
                    rightByKey.putIfAbsent(key, i);
                }
            }
            boolean[] taken = new boolean[nodeR.size()];
            ArrayNode aligned = JsonNodeFactory.instance.arrayNode();
            for (int i = 0; i < nodeL.size(); i++) {
                JsonNode item = nodeL.get(i);
                String key = keyOf(item, keys);
                Integer j = key == null ? null : rightByKey.get(key);
                String itemPath = key == null ? path + "[" + i + "]" : path + filter(item, keys);
                if (j == null || taken[j]) {
                    changes.add(new Change(Kind.REMOVED, itemPath, item, null));
                } else {
                    taken[j] = true;
                    aligned.add(compare(itemPath, atL + "/" + i, item, atR + "/" + j, nodeR.get(j)));
                }
            }
            for (int j = 0; j < nodeR.size(); j++) {
                if (!taken[j]) {
                    JsonNode item = nodeR.get(j);
                    String itemPath = keyOf(item, keys) == null ? path + "[" + j + "]" : path + filter(item, keys);
                    changes.add(new Change(Kind.ADDED, itemPath, null, item));
                    aligned.add(item);
                }
            }
            return aligned;
        }

        private JsonNode compareUnordered(String path, JsonNode nodeL, JsonNode nodeR) {
            boolean[] taken = new boolean[nodeR.size()];
            ArrayNode aligned = JsonNodeFactory.instance.arrayNode();
            for (JsonNode item : nodeL) {
                int j = 0;
                while (j < nodeR.size() && (taken[j] || !same(item, nodeR.get(j)))) {
                    j++;
                }
                if (j == nodeR.size()) {
                    changes.add(new Change(Kind.REMOVED, path + "[*]", item, null));
                } else {
                    taken[j] = true;
                    aligned.add(item);
                }
            }
            for (int j = 0; j < nodeR.size(); j++) {
                if (!taken[j]) {
                    changes.add(new Change(Kind.ADDED, path + "[*]", null, nodeR.get(j)));
                    aligned.add(nodeR.get(j));
                }
            }
            return aligned;
        }
    }

    /** @return the values of the keys of an item, or {@code null} when it is not an object with all of them */
    private static String keyOf(JsonNode item, List<String> keys) {
        if (!item.isObject()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            JsonNode value = item.get(key);
            if (value == null || value.isContainerNode()) {
                return null;
            }
            sb.append(value.isNumber() ? value.decimalValue().stripTrailingZeros().toPlainString() : value.toString())
                .append('\u0000');
        }
        return sb.toString();
    }

    /** @return {@code [?(@.id == 7)]} or {@code [?(@.a == 'x' && @.b == 2)]} */
    private static String filter(JsonNode item, List<String> keys) {
        return keys.stream()
            .map(key -> "@" + step(key) + " == " + literal(item.get(key)))
            .collect(Collectors.joining(" && ", "[?(", ")]"));
    }

    private static String literal(JsonNode value) {
        if (value.isTextual()) {
            return "'" + value.asText().replace("\\", "\\\\").replace("'", "\\'") + "'";
        }
        return value.toString();
    }

    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$-]*");

    /** @return {@code .name} or {@code ['a name']} */
    private static String step(String name) {
        return PLAIN_NAME.matcher(name).matches() ? "." + name
            : "['" + name.replace("\\", "\\\\").replace("'", "\\'") + "']";
    }

    /** @return whether two values are equal, numbers by their values */
    static boolean same(JsonNode a, JsonNode b) {
        if (a.isNumber() && b.isNumber()) {
            BigDecimal x = a.decimalValue();
            BigDecimal y = b.decimalValue();
            return x.compareTo(y) == 0;
        }
        if (a.isContainerNode() && b.isContainerNode() && a.getNodeType() == b.getNodeType() && a.size() == b.size()) {
            if (a.isArray()) {
                for (int i = 0; i < a.size(); i++) {
                    if (!same(a.get(i), b.get(i))) {
                        return false;
                    }
                }
                return true;
            }
            for (Map.Entry<String, JsonNode> field : a.properties()) {
                JsonNode other = b.get(field.getKey());
                if (other == null || !same(field.getValue(), other)) {
                    return false;
                }
            }
            return true;
        }
        return a.equals(b);
    }

    // -------------------------------------------- diff ---------------------------------------------

    /** a line of a diff */
    public enum LineKind {
        /** in both */
        SAME("  "),
        /** only in the left value */
        REMOVED("- "),
        /** only in the right value */
        ADDED("+ "),
        /** unchanged lines left out (see {@link Diff#context}) */
        SKIPPED("  ");

        /** what the line starts with in text */
        public final String prefix;

        LineKind(String prefix) {
            this.prefix = prefix;
        }
    }

    /**
     * @param kind   same, removed, added or skipped
     * @param tokens the tokens of the dump on that line (for skipped lines: one token that says how many)
     */
    public record DiffLine(LineKind kind, List<DumpToken> tokens) {
        /** @return the text of the line, without its prefix */
        public String text() {
            return tokens.stream().map(DumpToken::text).collect(Collectors.joining());
        }
    }

    /**
     * The JSON or YAML dumps of the two values, line by line: lines only on the left start with {@code -}, lines only
     * on the right with {@code +}.
     */
    public final class Diff {
        private final CuDump.Syntax syntax;
        private final DumpTheme theme;
        private final int context;

        private Diff(CuDump.Syntax syntax, DumpTheme theme, int context) {
            this.syntax = syntax;
            this.theme = theme;
            this.context = context;
        }

        /**
         * @param theme the colors of the dump
         * @return the same diff with other colors
         */
        public Diff theme(DumpTheme theme) {
            return new Diff(syntax, Objects.requireNonNull(theme, "theme"), context);
        }

        /**
         * @param lines how many unchanged lines to show around a change; the others are left out ({@code -1}, the
         *              default: all)
         * @return the same diff with that context
         */
        public Diff context(int lines) {
            return new Diff(syntax, theme, lines);
        }

        /** @return the lines of the diff */
        public List<DiffLine> lines() {
            Result res = result();
            List<List<DumpToken>> linesL = CuDump.of(syntax, res.left()).readOnly(CuDump.ReadOnly.PLAIN).lines();
            List<List<DumpToken>> linesR = CuDump.of(syntax, res.right()).readOnly(CuDump.ReadOnly.PLAIN).lines();
            List<DiffLine> all = LineDiff.diff(linesL, linesR, syntax == CuDump.Syntax.JSON);
            return context < 0 ? all : collapsed(all, context);
        }

        /** @return the diff as plain text, lines start with {@code "  "}, {@code "- "} or {@code "+ "} */
        public String text() {
            return lines().stream().map(line -> line.kind().prefix + line.text()).collect(Collectors.joining("\n"));
        }

        /** @return the diff with ANSI colors: removed lines red, added ones green, the same ones in the theme */
        public String ansi() {
            StringBuilder sb = new StringBuilder();
            for (DiffLine line : lines()) {
                if (!sb.isEmpty()) {
                    sb.append('\n');
                }
                switch (line.kind()) {
                    case REMOVED, ADDED -> sb.append("\u001B[").append(line.kind() == LineKind.ADDED ? "32" : "31")
                        .append('m').append(line.kind().prefix).append(line.text()).append("\u001B[0m");
                    case SKIPPED -> sb.append("\u001B[2m").append(line.kind().prefix).append(line.text())
                        .append("\u001B[0m");
                    case SAME -> {
                        sb.append(line.kind().prefix);
                        for (DumpToken token : line.tokens()) {
                            String code = theme.ansiCodes(token);
                            sb.append(code == null ? token.text()
                                : "\u001B[" + code + "m" + token.text() + "\u001B[0m");
                        }
                    }
                }
            }
            return sb.toString();
        }

        /**
         * Prints the diff: with ANSI colors when the stream is the console of an interactive terminal, as plain
         * text otherwise.
         *
         * @param out where to print
         */
        public void print(PrintStream out) {
            out.println(CuDump.colored(out, Objects.nonNull(System.console()), System.getenv("NO_COLOR"))
                ? ansi() : text());
            out.flush();
        }

        /**
         * @return the diff as an HTML fragment: a {@code <pre class="cu-dump cu-reconcile">}, removed lines on a red
         * background, added ones on a green one
         */
        public String html() {
            boolean dark = theme == DumpTheme.DARK;
            String removedBg = dark ? "#4b1113" : "#ffebe9";
            String addedBg = dark ? "#0f3a1d" : "#dafbe1";
            StringBuilder sb = new StringBuilder();
            sb.append("<pre class=\"cu-dump cu-reconcile cu-dump-").append(syntax.name().toLowerCase(Locale.ROOT))
                .append("\" style=\"background:").append(theme.cssBackground())
                .append(";color:").append(theme.cssForeground())
                .append(";font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,&quot;Liberation Mono&quot;,monospace")
                .append(";font-size:14px;padding:0.75em 0;border-radius:6px\">");
            List<DiffLine> lines = lines();
            for (int i = 0; i < lines.size(); i++) {
                DiffLine line = lines.get(i);
                String bg = switch (line.kind()) {
                    case REMOVED -> removedBg;
                    case ADDED -> addedBg;
                    default -> null;
                };
                sb.append("<span class=\"cu-reconcile-").append(line.kind().name().toLowerCase(Locale.ROOT))
                    .append("\" style=\"display:inline-block;width:100%;box-sizing:border-box;padding:0 1em");
                if (bg != null) {
                    sb.append(";background:").append(bg);
                }
                if (line.kind() == LineKind.SKIPPED) {
                    sb.append(";opacity:0.6");
                }
                sb.append("\">").append(CuDump.Markup.escape(line.kind().prefix));
                for (DumpToken token : line.tokens()) {
                    String text = CuDump.Markup.escape(token.text());
                    String style = line.kind() == LineKind.SKIPPED ? "" : theme.cssStyle(token);
                    sb.append(style.isEmpty() ? text : "<span style=\"" + style + "\">" + text + "</span>");
                }
                sb.append("</span>");
                if (i < lines.size() - 1) {
                    sb.append('\n');
                }
            }
            return sb.append("</pre>").toString();
        }

        /**
         * @param title the title of the page
         * @return a complete HTML page with the summary and the diff
         */
        public String htmlPage(String title) {
            return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s</title>
                </head>
                <body>
                <p style="font-family:system-ui,sans-serif">%s</p>
                %s
                </body>
                </html>
                """.formatted(CuDump.Markup.escape(title), CuDump.Markup.escape(summary()), html());
        }

        @Override
        public String toString() {
            return text();
        }
    }

    private static List<DiffLine> collapsed(List<DiffLine> all, int context) {
        boolean[] keep = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).kind() != LineKind.SAME) {
                for (int k = Math.max(0, i - context); k <= Math.min(all.size() - 1, i + context); k++) {
                    keep[k] = true;
                }
            }
        }
        List<DiffLine> out = new ArrayList<>();
        int skipped = 0;
        for (int i = 0; i <= all.size(); i++) {
            if (i < all.size() && !keep[i]) {
                skipped++;
                continue;
            }
            if (skipped > 0) {
                String text = "... " + skipped + (skipped == 1 ? " line" : " lines") + " the same";
                out.add(new DiffLine(LineKind.SKIPPED, List.of(new DumpToken(DumpToken.Kind.PUNCT, text))));
                skipped = 0;
            }
            if (i < all.size()) {
                out.add(all.get(i));
            }
        }
        return out;
    }

    /** the shortest edit script of two lists of lines (Myers, 1986) */
    static final class LineDiff {
        private LineDiff() {
        }

        static List<DiffLine> diff(List<List<DumpToken>> a, List<List<DumpToken>> b, boolean ignoreTrailingComma) {
            String[] x = a.stream().map(line -> key(line, ignoreTrailingComma)).toArray(String[]::new);
            String[] y = b.stream().map(line -> key(line, ignoreTrailingComma)).toArray(String[]::new);
            int n = x.length;
            int m = y.length;
            int max = n + m;
            int[] v = new int[2 * max + 2];
            List<int[]> trace = new ArrayList<>();
            int dFound = -1;
            outer:
            for (int d = 0; d <= max; d++) {
                trace.add(v.clone());
                for (int k = -d; k <= d; k += 2) {
                    int i;
                    if (k == -d || (k != d && v[max + k - 1] < v[max + k + 1])) {
                        i = v[max + k + 1];
                    } else {
                        i = v[max + k - 1] + 1;
                    }
                    int j = i - k;
                    while (i < n && j < m && x[i].equals(y[j])) {
                        i++;
                        j++;
                    }
                    v[max + k] = i;
                    if (i >= n && j >= m) {
                        dFound = d;
                        break outer;
                    }
                }
            }
            List<DiffLine> out = new ArrayList<>();
            int i = n;
            int j = m;
            for (int d = dFound; d >= 0; d--) {
                int[] vd = trace.get(d);
                int k = i - j;
                int prevK;
                if (d == 0) {
                    prevK = 0;
                } else if (k == -d || (k != d && vd[max + k - 1] < vd[max + k + 1])) {
                    prevK = k + 1;
                } else {
                    prevK = k - 1;
                }
                int prevI = d == 0 ? 0 : vd[max + prevK];
                int prevJ = prevI - prevK;
                while (i > prevI && j > prevJ) {
                    out.add(new DiffLine(LineKind.SAME, b.get(--j)));
                    i--;
                }
                if (d > 0) {
                    if (i == prevI) {
                        out.add(new DiffLine(LineKind.ADDED, b.get(--j)));
                    } else {
                        out.add(new DiffLine(LineKind.REMOVED, a.get(--i)));
                    }
                }
            }
            java.util.Collections.reverse(out);
            return paired(out);
        }

        /**
         * In each run of removed and added lines, puts an added line right after the removed one with the same
         * property ({@code - name: Ann}, {@code + name: Anna}), keeping the order of each side.
         */
        static List<DiffLine> paired(List<DiffLine> lines) {
            List<DiffLine> out = new ArrayList<>();
            int i = 0;
            while (i < lines.size()) {
                if (lines.get(i).kind() == LineKind.SAME) {
                    out.add(lines.get(i++));
                    continue;
                }
                List<DiffLine> removed = new ArrayList<>();
                List<DiffLine> added = new ArrayList<>();
                while (i < lines.size() && lines.get(i).kind() != LineKind.SAME) {
                    (lines.get(i).kind() == LineKind.REMOVED ? removed : added).add(lines.get(i++));
                }
                int next = 0;
                for (DiffLine line : removed) {
                    String key = propertyOf(line.text());
                    int j = next;
                    while (key != null && j < added.size() && !key.equals(propertyOf(added.get(j).text()))) {
                        j++;
                    }
                    if (key != null && j < added.size()) {
                        out.addAll(added.subList(next, j));     // the added lines before the pair
                        out.add(line);
                        out.add(added.get(j));
                        next = j + 1;
                    } else {
                        out.add(line);
                    }
                }
                out.addAll(added.subList(next, added.size()));
            }
            return out;
        }

        /** @return the indentation and the name of the property on a line ({@code "  name"}), or {@code null} */
        private static String propertyOf(String text) {
            int colon = text.indexOf(':');
            return colon <= 0 ? null : text.substring(0, colon);
        }

        private static String key(List<DumpToken> line, boolean ignoreTrailingComma) {
            String text = line.stream().map(DumpToken::text).collect(Collectors.joining());
            return ignoreTrailingComma && text.endsWith(",") ? text.substring(0, text.length() - 1) : text;
        }
    }
}
