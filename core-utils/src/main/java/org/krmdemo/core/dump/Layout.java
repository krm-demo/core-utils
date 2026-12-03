package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lays a {@link JsonNode} tree out as lines of {@link Token tokens} in JSON or YAML syntax.
 * Both syntaxes produce valid documents: strings are escaped (JSON) or quoted when needed (YAML),
 * numbers, booleans and {@code null} keep their types.
 */
enum Layout {

    /** Pretty-printed JSON with two spaces of indentation */
    JSON {
        @Override
        List<List<Token>> lines(JsonNode root) {
            Lines out = new Lines();
            json(root, out, 0);
            return out.done();
        }
    },

    /** Block-style YAML with two spaces of indentation */
    YAML {
        @Override
        List<List<Token>> lines(JsonNode root) {
            Lines out = new Lines();
            if (root.isContainerNode() && !root.isEmpty()) {
                yamlBlock(root, out, 0);
            } else {
                yamlScalar(root, out);
            }
            return out.done();
        }
    };

    abstract List<List<Token>> lines(JsonNode root);

    private static final String INDENT = "  ";

    // ---------------------------------------------- JSON ----------------------------------------------

    private static void json(JsonNode node, Lines out, int depth) {
        if (node.isObject()) {
            if (node.isEmpty()) {
                out.add(Token.punct("{}"));
                return;
            }
            out.add(Token.punct("{"));
            Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> field = it.next();
                out.newLine(depth + 1);
                out.add(Token.punct("\""));
                out.add(new Token(Token.Kind.KEY, jsonEscape(field.getKey())));
                out.add(Token.punct("\":"));
                out.add(Token.space(" "));
                json(field.getValue(), out, depth + 1);
                if (it.hasNext()) {
                    out.add(Token.punct(","));
                }
            }
            out.newLine(depth);
            out.add(Token.punct("}"));
        } else if (node.isArray()) {
            if (node.isEmpty()) {
                out.add(Token.punct("[]"));
                return;
            }
            out.add(Token.punct("["));
            for (int i = 0; i < node.size(); i++) {
                out.newLine(depth + 1);
                json(node.get(i), out, depth + 1);
                if (i < node.size() - 1) {
                    out.add(Token.punct(","));
                }
            }
            out.newLine(depth);
            out.add(Token.punct("]"));
        } else if (node.isNull() || node.isMissingNode()) {
            out.add(new Token(Token.Kind.NULL, "null"));
        } else if (node.isNumber()) {
            out.add(new Token(Token.Kind.NUMBER, node.asText()));
        } else if (node.isBoolean()) {
            out.add(new Token(Token.Kind.BOOLEAN, node.asText()));
        } else {
            out.add(Token.punct("\""));
            out.add(new Token(Token.Kind.STRING, jsonEscape(node.asText())));
            out.add(Token.punct("\""));
        }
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
    private static void yamlBlock(JsonNode node, Lines out, int depth) {
        boolean first = true;
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> field = it.next();
                if (!first) {
                    out.newLine(depth);
                }
                first = false;
                yamlString(field.getKey(), Token.Kind.KEY, out);
                out.add(Token.punct(":"));
                yamlValue(field.getValue(), out, depth);
            }
        } else {
            for (JsonNode item : node) {
                if (!first) {
                    out.newLine(depth);
                }
                first = false;
                out.add(Token.punct("-"));
                if (item.isContainerNode() && !item.isEmpty()) {
                    out.add(Token.space(" "));
                    yamlBlock(item, out, depth + 1);
                } else {
                    out.add(Token.space(" "));
                    yamlScalar(item, out);
                }
            }
        }
    }

    /** the value after "key:" */
    private static void yamlValue(JsonNode value, Lines out, int depth) {
        if (value.isObject() && !value.isEmpty()) {
            out.newLine(depth + 1);
            yamlBlock(value, out, depth + 1);
        } else if (value.isArray() && !value.isEmpty()) {
            out.newLine(depth);
            yamlBlock(value, out, depth);
        } else {
            out.add(Token.space(" "));
            yamlScalar(value, out);
        }
    }

    private static void yamlScalar(JsonNode node, Lines out) {
        if (node.isObject()) {
            out.add(Token.punct("{}"));
        } else if (node.isArray()) {
            out.add(Token.punct("[]"));
        } else if (node.isNull() || node.isMissingNode()) {
            out.add(new Token(Token.Kind.NULL, "null"));
        } else if (node.isNumber()) {
            out.add(new Token(Token.Kind.NUMBER, node.asText()));
        } else if (node.isBoolean()) {
            out.add(new Token(Token.Kind.BOOLEAN, node.asText()));
        } else {
            yamlString(node.asText(), Token.Kind.STRING, out);
        }
    }

    private static void yamlString(String str, Token.Kind kind, Lines out) {
        if (yamlNeedsQuotes(str)) {
            out.add(Token.punct("\""));
            out.add(new Token(kind, jsonEscape(str)));  // YAML double-quoted strings use the same escapes
            out.add(Token.punct("\""));
        } else {
            out.add(new Token(kind, str));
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
        private final List<List<Token>> lines = new ArrayList<>();
        private List<Token> current = new ArrayList<>();

        void add(Token token) {
            current.add(token);
        }

        void newLine(int depth) {
            lines.add(current);
            current = new ArrayList<>();
            if (depth > 0) {
                current.add(Token.space(INDENT.repeat(depth)));
            }
        }

        List<List<Token>> done() {
            lines.add(current);
            return lines.stream().map(List::copyOf).toList();
        }
    }
}
