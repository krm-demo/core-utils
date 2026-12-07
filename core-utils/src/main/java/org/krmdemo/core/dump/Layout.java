package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lays a {@link JsonNode} tree out as lines of {@link DumpToken tokens} in JSON or YAML syntax.
 * Both syntaxes produce valid documents: strings are escaped (JSON) or quoted when needed (YAML),
 * numbers, booleans and {@code null} keep their types.
 */
enum Layout {

    /** Pretty-printed JSON with two spaces of indentation */
    JSON {
        @Override
        List<List<DumpToken>> lines(JsonNode root, Marks marks) {
            Lines out = new Lines(marks);
            json(root, out, 0, "");
            return out.done();
        }
    },

    /** Block-style YAML with two spaces of indentation */
    YAML {
        @Override
        List<List<DumpToken>> lines(JsonNode root, Marks marks) {
            Lines out = new Lines(marks);
            if (root.isContainerNode() && !root.isEmpty()) {
                yamlBlock(root, out, 0, "");
            } else {
                yamlScalar(root, out);
            }
            return out.done();
        }
    };

    abstract List<List<DumpToken>> lines(JsonNode root, Marks marks);

    /**
     * Which properties and values are marked, by their JSON Pointers ({@code /tasks/0/durationText}): the key of a
     * property is marked by the pointer of its value; a marked value marks everything in it.
     *
     * @param readOnlyKeys    the properties whose keys are read-only
     * @param readOnlyValues  the values that are read-only
     * @param highlightKeys   the properties whose keys are highlighted
     * @param highlightValues the values that are highlighted
     */
    record Marks(Set<String> readOnlyKeys, Set<String> readOnlyValues,
                 Set<String> highlightKeys, Set<String> highlightValues) {
        static final Marks NONE = new Marks(Set.of(), Set.of(), Set.of(), Set.of());
    }

    /**
     * @param parent the JSON Pointer of an object
     * @param name   the name of a property in it
     * @return the JSON Pointer of that property
     */
    static String pointer(String parent, String name) {
        return parent + "/" + name.replace("~", "~0").replace("/", "~1");
    }

    private static final String INDENT = "  ";

    // ---------------------------------------------- JSON ----------------------------------------------

    private static void json(JsonNode node, Lines out, int depth, String at) {
        boolean[] outer = out.enter(at);
        if (node.isObject()) {
            if (node.isEmpty()) {
                out.add(DumpToken.punct("{}"));
                out.leave(outer);
                return;
            }
            out.add(DumpToken.punct("{"));
            Iterator<Map.Entry<String, JsonNode>> it = node.properties().iterator();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> field = it.next();
                String fieldAt = pointer(at, field.getKey());
                out.newLine(depth + 1);
                out.key(fieldAt, DumpToken.punct("\""), new DumpToken(DumpToken.Kind.KEY, jsonEscape(field.getKey())),
                    DumpToken.punct("\":"));
                out.add(DumpToken.space(" "));
                json(field.getValue(), out, depth + 1, fieldAt);
                if (it.hasNext()) {
                    out.add(DumpToken.punct(","));
                }
            }
            out.newLine(depth);
            out.add(DumpToken.punct("}"));
        } else if (node.isArray()) {
            if (node.isEmpty()) {
                out.add(DumpToken.punct("[]"));
                out.leave(outer);
                return;
            }
            out.add(DumpToken.punct("["));
            for (int i = 0; i < node.size(); i++) {
                out.newLine(depth + 1);
                json(node.get(i), out, depth + 1, at + "/" + i);
                if (i < node.size() - 1) {
                    out.add(DumpToken.punct(","));
                }
            }
            out.newLine(depth);
            out.add(DumpToken.punct("]"));
        } else if (node.isNull() || node.isMissingNode()) {
            out.add(new DumpToken(DumpToken.Kind.NULL, "null"));
        } else if (node.isNumber()) {
            out.add(new DumpToken(DumpToken.Kind.NUMBER, node.asText()));
        } else if (node.isBoolean()) {
            out.add(new DumpToken(DumpToken.Kind.BOOLEAN, node.asText()));
        } else {
            out.add(DumpToken.punct("\""));
            out.add(new DumpToken(DumpToken.Kind.STRING, jsonEscape(node.asText())));
            out.add(DumpToken.punct("\""));
        }
        out.leave(outer);
    }

    /**
     * @param str a raw string
     * @return the content of a JSON string literal (without the surrounding quotes)
     */
    static String jsonEscape(String str) {
        StringBuilder sb = new StringBuilder(str.length() + 8);
        for (int i = 0; i < str.length(); i++) {
            char ch = str.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (ch < 0x20 || ch == ' ' || ch == ' ') {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------- YAML ----------------------------------------------

    /** a non-empty object or array, starting at the current position of the current line */
    private static void yamlBlock(JsonNode node, Lines out, int depth, String at) {
        boolean first = true;
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = node.properties().iterator();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> field = it.next();
                String fieldAt = pointer(at, field.getKey());
                if (!first) {
                    out.newLine(depth);
                }
                first = false;
                Lines keyOut = new Lines(Marks.NONE);
                yamlString(field.getKey(), DumpToken.Kind.KEY, keyOut);
                out.key(fieldAt, keyOut.done().getFirst().toArray(DumpToken[]::new));
                out.add(DumpToken.punct(":"));
                boolean[] outer = out.enter(fieldAt);
                yamlValue(field.getValue(), out, depth, fieldAt);
                out.leave(outer);
            }
        } else {
            int index = 0;
            for (JsonNode item : node) {
                String itemAt = at + "/" + index++;
                if (!first) {
                    out.newLine(depth);
                }
                first = false;
                boolean[] outer = out.enter(itemAt);
                out.add(DumpToken.punct("-"));
                if (item.isContainerNode() && !item.isEmpty()) {
                    out.add(DumpToken.space(" "));
                    yamlBlock(item, out, depth + 1, itemAt);
                } else {
                    out.add(DumpToken.space(" "));
                    yamlScalar(item, out);
                }
                out.leave(outer);
            }
        }
    }

    /** the value after "key:" */
    private static void yamlValue(JsonNode value, Lines out, int depth, String at) {
        if (value.isObject() && !value.isEmpty()) {
            out.newLine(depth + 1);
            yamlBlock(value, out, depth + 1, at);
        } else if (value.isArray() && !value.isEmpty()) {
            out.newLine(depth);
            yamlBlock(value, out, depth, at);
        } else {
            out.add(DumpToken.space(" "));
            yamlScalar(value, out);
        }
    }

    private static void yamlScalar(JsonNode node, Lines out) {
        if (node.isObject()) {
            out.add(DumpToken.punct("{}"));
        } else if (node.isArray()) {
            out.add(DumpToken.punct("[]"));
        } else if (node.isNull() || node.isMissingNode()) {
            out.add(new DumpToken(DumpToken.Kind.NULL, "null"));
        } else if (node.isNumber()) {
            out.add(new DumpToken(DumpToken.Kind.NUMBER, node.asText()));
        } else if (node.isBoolean()) {
            out.add(new DumpToken(DumpToken.Kind.BOOLEAN, node.asText()));
        } else {
            yamlString(node.asText(), DumpToken.Kind.STRING, out);
        }
    }

    private static void yamlString(String str, DumpToken.Kind kind, Lines out) {
        if (yamlNeedsQuotes(str)) {
            out.add(DumpToken.punct("\""));
            out.add(new DumpToken(kind, jsonEscape(str)));  // YAML double-quoted strings use the same escapes
            out.add(DumpToken.punct("\""));
        } else {
            out.add(new DumpToken(kind, str));
        }
    }

    private static final Pattern YAML_RESERVED = Pattern.compile(
        "(?i)true|false|yes|no|on|off|y|n|null|~|[-+]?(\\.inf|\\.nan)|" +
        "[-+]?(0x[0-9a-f_]+|0o[0-7_]+|0b[01_]+|[0-9][0-9_]*(\\.[0-9_]*)?([eE][-+]?[0-9]+)?|\\.[0-9_]+([eE][-+]?[0-9]+)?)|" +
        "\\d{4}-\\d\\d?-\\d\\d?.*");

    /**
     * @param str a raw string
     * @return {@code true} if a plain (unquoted) YAML scalar would be read back differently or not at all
     */
    static boolean yamlNeedsQuotes(String str) {
        if (str.isEmpty() || YAML_RESERVED.matcher(str).matches()) {
            return true;
        }
        if (Character.isWhitespace(str.charAt(0)) || Character.isWhitespace(str.charAt(str.length() - 1))) {
            return true;
        }
        if ("-?:,[]{}#&*!|>'\"%@`".indexOf(str.charAt(0)) >= 0) {
            return true;
        }
        if (str.contains(": ") || str.contains(" #") || str.endsWith(":")) {
            return true;
        }
        for (int i = 0; i < str.length(); i++) {
            char ch = str.charAt(i);
            if (ch < 0x20 || ch == 0x7f || ch == ' ' || ch == ' ' || ch == '﻿') {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------- line builder ------------------------------------------

    private static final class Lines {
        private final Marks marks;
        private final List<List<DumpToken>> lines = new ArrayList<>();
        private List<DumpToken> current = new ArrayList<>();
        private boolean readOnly;
        private boolean highlighted;

        Lines(Marks marks) {
            this.marks = marks;
        }

        void add(DumpToken token) {
            current.add(token.marked(readOnly, highlighted));
        }

        /** the tokens of the key of the property at that pointer, with the marks of that key */
        void key(String at, DumpToken... tokens) {
            boolean keyReadOnly = readOnly || marks.readOnlyKeys().contains(at);
            boolean keyHighlighted = highlighted || marks.highlightKeys().contains(at);
            for (DumpToken token : tokens) {
                current.add(token.marked(keyReadOnly, keyHighlighted));
            }
        }

        /** starts the value at that pointer: its marks and the marks around it; gives what to restore */
        boolean[] enter(String at) {
            boolean[] outer = {readOnly, highlighted};
            readOnly |= marks.readOnlyValues().contains(at);
            highlighted |= marks.highlightValues().contains(at);
            return outer;
        }

        void leave(boolean[] outer) {
            readOnly = outer[0];
            highlighted = outer[1];
        }

        void newLine(int depth) {
            lines.add(current);
            current = new ArrayList<>();
            if (depth > 0) {
                current.add(DumpToken.space(INDENT.repeat(depth)));
            }
        }

        List<List<DumpToken>> done() {
            lines.add(current);
            return lines.stream().map(List::copyOf).toList();
        }
    }
}
