package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.xml.XmlMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;
import org.krmdemo.core.json.CuJson;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Data files of variables: JSON, YAML, XML and {@code .properties}, read into maps and lists that templates and
 * expressions use the same way, whatever the format.
 * <ul>
 *   <li>JSON and YAML: an object or an array; keys in file order, numbers and booleans keep their types.</li>
 *   <li>XML: the root element is an object; attributes and child elements are its properties, repeated elements
 *       become a list, the text of an element with attributes is the property {@code ""}; all values are strings
 *       (XML has no numbers).</li>
 *   <li>{@code .properties}: an object of strings, the keys as they are ({@code db.url} stays one key).</li>
 * </ul>
 */
public final class ThToolData {

    /** the formats, by the extensions of their files */
    public enum Format {
        JSON("JSON", "json"), YAML("YAML", "yaml", "yml"), XML("XML", "xml"), PROPERTIES(".properties", "properties");

        /** the name in messages */
        public final String title;
        final String[] extensions;

        Format(String title, String... extensions) {
            this.title = title;
            this.extensions = extensions;
        }

        /**
         * @param path a path of a file or a resource
         * @return the format by its extension, or {@code null}
         */
        static Format ofPath(String path) {
            String lower = path.toLowerCase(Locale.ROOT);
            return Arrays.stream(values())
                .filter(format -> Arrays.stream(format.extensions).anyMatch(ext -> lower.endsWith("." + ext)))
                .findFirst().orElse(null);
        }

        /** @return the extensions for messages: {@code .json, .yaml, .yml, .xml or .properties} */
        static String allExtensions() {
            String all = Arrays.stream(values()).flatMap(format -> Arrays.stream(format.extensions))
                .map(ext -> "." + ext).collect(Collectors.joining(", "));
            int last = all.lastIndexOf(", ");
            return all.substring(0, last) + " or" + all.substring(last + 1);
        }

        /** the alternation of the extensions for a regular expression */
        static final String REGEX = Arrays.stream(values()).flatMap(format -> Arrays.stream(format.extensions))
            .collect(Collectors.joining("|"));
    }

    private static final ObjectMapper YAML_MAPPER = new YAMLMapper();
    private static final ObjectMapper XML_MAPPER = new XmlMapper();

    private ThToolData() {
    }

    /**
     * @param content data from the standard input
     * @return its format: XML when it starts with {@code <}, else YAML (which reads JSON too)
     */
    static Format detect(String content) {
        return content.stripLeading().startsWith("<") ? Format.XML : Format.YAML;
    }

    /**
     * @param format the format
     * @param in     the data
     * @param source where the data come from, for messages ({@code --var-file person=person.yaml})
     * @return a map (an object) or a list (an array)
     * @throws ThToolException (exit code 1) when the data are not of that format, or not an object or an array
     */
    public static Object read(Format format, InputStream in, String source) {
        String content;
        try {
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ThToolException(source + ": cannot read: " + ex.getMessage(), "check the file and its rights");
        }
        return read(format, content, source);
    }

    /**
     * @param format  the format
     * @param content the data
     * @param source  where the data come from, for messages
     * @return a map (an object) or a list (an array)
     * @throws ThToolException (exit code 1) when the data are not of that format, or not an object or an array
     */
    static Object read(Format format, String content, String source) {
        return read(format, content, source, false);
    }

    private static Object read(Format format, String content, String source, boolean scalarIsNull) {
        if (format == Format.PROPERTIES) {
            Properties properties = new Properties();
            try {
                properties.load(new StringReader(content));
            } catch (IOException | IllegalArgumentException ex) {
                throw new ThToolException(source + ": not a .properties file: " + ex.getMessage(),
                    "a line is key=value");
            }
            Map<String, Object> map = new LinkedHashMap<>();
            properties.stringPropertyNames().stream().sorted().forEach(key -> map.put(key, properties.getProperty(key)));
            return map;
        }
        ObjectMapper mapper = switch (format) {
            case JSON -> CuJson.MAPPER;
            case YAML -> YAML_MAPPER;
            case XML -> XML_MAPPER;
            case PROPERTIES -> throw new IllegalStateException();
        };
        JsonNode tree;
        try {
            tree = mapper.readTree(content);
        } catch (JacksonException ex) {
            throw new ThToolException(source + ": not " + format.title + ": " + problem(ex),
                "check the file with " + (format == Format.XML ? "an " : "a ") + format.title + " validator");
        }
        if (tree == null || !tree.isContainer()) {
            if (scalarIsNull) {
                return null;
            }
            throw new ThToolException(source + ": the " + format.title + " is neither an object nor an array",
                "a variable is an object {...} or an array [...]");
        }
        return CuJson.MAPPER.convertValue(tree, Object.class);
    }

    /**
     * @param format the format
     * @param in     the data
     * @param source where the data come from, for messages
     * @return a map (an object) or a list (an array), or {@code null} for a single value (a directory of
     *         variables skips such a file)
     */
    static Object readOrNull(Format format, InputStream in, String source) {
        try {
            return read(format, new String(in.readAllBytes(), StandardCharsets.UTF_8), source, true);
        } catch (IOException ex) {
            throw new ThToolException(source + ": cannot read: " + ex.getMessage(), "check the file and its rights");
        }
    }

    /**
     * @param ex an error of a parser
     * @return what is wrong and where, on one line: the messages of snakeyaml-engine (YAML) span lines with the text,
     *         a caret and "in reader, line 2, column 1:", which the message of th-tool shows in another way
     */
    static String problem(JacksonException ex) {
        String message = String.valueOf(ex.getOriginalMessage());
        java.util.regex.Matcher at = java.util.regex.Pattern.compile("line (\\d+), column (\\d+)").matcher(message);
        String where = null;
        while (at.find()) {
            where = "line " + at.group(1) + ", column " + at.group(2);
        }
        if (where == null && ex.getLocation() != null) {
            where = "line " + ex.getLocation().getLineNr() + ", column " + ex.getLocation().getColumnNr();
        }
        String what = message.lines().map(String::strip)
            .filter(line -> !line.isEmpty() && !line.startsWith("in '") && !line.startsWith("in reader") && !line.startsWith("^")
                && !line.matches("[\\s^]*"))
            .map(line -> line.replaceAll(";?\\s*at \\[(Source|row,col).*$", ""))
            .filter(line -> !line.isEmpty())
            .collect(Collectors.joining("; "));
        return what + (where == null ? "" : " (" + where + ")");
    }
}
