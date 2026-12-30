package org.krmdemo.core.dump;

import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;
import tools.jackson.databind.util.NameTransformer;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.InvalidPathException;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.spi.json.Jackson3JsonNodeJsonProvider;
import com.jayway.jsonpath.spi.mapper.Jackson3MappingProvider;
import org.krmdemo.core.json.CuJson;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The tree of a dump and what is known about its nodes by their JSON Pointers: which properties are read-only
 * (Jackson writes them but cannot read them back), which nodes a JsonPath selects, what is left after a filter.
 */
final class DumpTree {

    /** a prefix that the marking mapper gives to the names of read-only properties; never seen outside */
    private static final String READ_ONLY_PREFIX = "\u0000read-only\u0000";

    private static final ObjectMapper MARKING = CuJson.MAPPER.rebuild().addModule(markingModule()).build();

    private static final Configuration JSON_PATH = Configuration.builder()
        .jsonProvider(new Jackson3JsonNodeJsonProvider(CuJson.MAPPER))
        .mappingProvider(new Jackson3MappingProvider(CuJson.MAPPER))
        .options(Option.AS_PATH_LIST, Option.SUPPRESS_EXCEPTIONS)
        .build();

    /** {@code ['name']} or {@code [0]} of a path that JsonPath gives back */
    private static final Pattern PATH_STEP = Pattern.compile("\\['((?:[^'\\\\]|\\\\.)*)'\\]|\\[(\\d+)\\]");

    private DumpTree() {
    }

    /**
     * @param root     a tree
     * @param readOnly the JSON Pointers of its read-only properties
     */
    record Marked(JsonNode root, Set<String> readOnly) {
    }

    /**
     * @param value any object, or a {@link JsonNode} (that has no read-only properties)
     * @return the tree of that object and the JSON Pointers of its read-only properties
     */
    static Marked of(Object value) {
        if (value instanceof JsonNode node) {
            return new Marked(node, Set.of());
        }
        JsonNode marked = MARKING.valueToTree(value);
        Set<String> readOnly = new LinkedHashSet<>();
        return new Marked(unmark(marked, "", readOnly), Set.copyOf(readOnly));
    }

    /**
     * @param root     a tree
     * @param jsonPath a JsonPath, like {@code $.tasks[*].name} or {@code $..[?(@.done == false)]}
     * @return the JSON Pointers of the nodes that it selects, in the order of JsonPath
     */
    static Set<String> select(JsonNode root, String jsonPath) {
        Object paths;
        try {
            paths = JsonPath.using(JSON_PATH).parse(root).read(JsonPath.compile(jsonPath));
        } catch (InvalidPathException | IndexOutOfBoundsException ex) {
            // the explanation of Jayway, but not an exception of its parser passed on as text (a path like "$[")
            String why = ex instanceof InvalidPathException ? ex.getMessage() : null;
            boolean internal = why == null || why.isBlank() || why.matches("(?s)[\\w.$]+(Exception|Error)\\b.*");
            throw new IllegalArgumentException("not a JsonPath: " + jsonPath + (internal ? "" : " (" + why + ")"), ex);
        }
        Set<String> pointers = new LinkedHashSet<>();
        if (paths instanceof JsonNode array) {          // the JsonNode provider gives the list as a JSON array
            array.forEach(path -> pointers.add(pointerOf(path.asString())));
        } else if (paths instanceof Collection<?> list) {
            list.forEach(path -> pointers.add(pointerOf(String.valueOf(path))));
        }
        return pointers;
    }

    /**
     * @param path a normalized path of JsonPath, like {@code $['tasks'][0]['name']}
     * @return its JSON Pointer, like {@code /tasks/0/name}
     */
    static String pointerOf(String path) {
        String pointer = "";
        Matcher step = PATH_STEP.matcher(path);
        while (step.find()) {
            String name = step.group(1) != null ? step.group(1).replaceAll("\\\\(.)", "$1") : step.group(2);
            pointer = Layout.pointer(pointer, name);
        }
        return pointer;
    }

    /**
     * @param kept     where each JSON Pointer of the tree before a filter went
     * @param pointers JSON Pointers of the tree before a filter
     * @return where they are after the filter (the removed ones are not there)
     */
    static Set<String> moved(Map<String, String> kept, Collection<String> pointers) {
        return pointers.stream().map(kept::get).filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * @param root   a tree
     * @param only   JsonPaths of what to keep (with their contents and the way to them); none: keep everything
     * @param except JsonPaths of what to leave out
     * @return the filtered tree, and where each JSON Pointer of the tree went (only the kept ones)
     */
    static Filtered filter(JsonNode root, List<String> only, List<String> except) {
        Set<String> keep = only.isEmpty() ? null : selectAll(root, only);
        Set<String> drop = selectAll(root, except);
        Map<String, String> moved = new HashMap<>();
        JsonNode filtered = copy(root, "", "", keep == null || keep.contains(""), keep, drop, moved);
        return new Filtered(filtered, moved);
    }

    /**
     * @param root  the filtered tree
     * @param moved where each JSON Pointer of the tree before the filter went
     */
    record Filtered(JsonNode root, Map<String, String> moved) {
    }

    private static Set<String> selectAll(JsonNode root, List<String> jsonPaths) {
        Set<String> all = new LinkedHashSet<>();
        jsonPaths.forEach(jsonPath -> all.addAll(select(root, jsonPath)));
        return all;
    }

    private static JsonNode copy(JsonNode node, String oldAt, String newAt, boolean whole,
                                 Set<String> keep, Set<String> drop, Map<String, String> moved) {
        moved.put(oldAt, newAt);
        if (node.isObject()) {
            ObjectNode out = JsonNodeFactory.instance.objectNode();
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                String childOld = Layout.pointer(oldAt, field.getKey());
                if (drop.contains(childOld)) {
                    continue;
                }
                boolean childWhole = whole || keep.contains(childOld);
                if (!childWhole && !leadsTo(childOld, keep)) {
                    continue;
                }
                out.set(field.getKey(), copy(field.getValue(), childOld, Layout.pointer(newAt, field.getKey()),
                    childWhole, keep, drop, moved));
            }
            return out;
        } else if (node.isArray()) {
            ArrayNode out = JsonNodeFactory.instance.arrayNode();
            for (int i = 0; i < node.size(); i++) {
                String childOld = oldAt + "/" + i;
                if (drop.contains(childOld)) {
                    continue;
                }
                boolean childWhole = whole || keep.contains(childOld);
                if (!childWhole && !leadsTo(childOld, keep)) {
                    continue;
                }
                out.add(copy(node.get(i), childOld, newAt + "/" + out.size(), childWhole, keep, drop, moved));
            }
            return out;
        }
        return node;
    }

    /** @return {@code true} when something kept is inside the node at that pointer */
    private static boolean leadsTo(String at, Set<String> keep) {
        String prefix = at + "/";
        return keep.stream().anyMatch(kept -> kept.startsWith(prefix));
    }

    private static JsonNode unmark(JsonNode node, String at, Set<String> readOnly) {
        if (node.isObject()) {
            ObjectNode out = JsonNodeFactory.instance.objectNode();
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                String name = field.getKey();
                if (name.startsWith(READ_ONLY_PREFIX)) {
                    name = name.substring(READ_ONLY_PREFIX.length());
                    readOnly.add(Layout.pointer(at, name));
                }
                out.set(name, unmark(field.getValue(), Layout.pointer(at, name), readOnly));
            }
            return out;
        } else if (node.isArray()) {
            ArrayNode out = JsonNodeFactory.instance.arrayNode();
            for (int i = 0; i < node.size(); i++) {
                out.add(unmark(node.get(i), at + "/" + i, readOnly));
            }
            return out;
        }
        return node;
    }

    private static SimpleModule markingModule() {
        NameTransformer prefixed = NameTransformer.simpleTransformer(READ_ONLY_PREFIX, "");
        SimpleModule module = new SimpleModule("DumpTree.marking");
        module.setSerializerModifier(new ValueSerializerModifier() {
            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config, BeanDescription.Supplier beanDesc,
                                                             List<BeanPropertyWriter> beanProperties) {
                Set<String> readOnly = CuJson.READ_ONLY.propertiesOf(beanDesc.getType());
                return readOnly.isEmpty() ? beanProperties : beanProperties.stream()
                    .map(writer -> readOnly.contains(writer.getName()) ? writer.rename(prefixed) : writer)
                    .collect(Collectors.toList());
            }
        });
        return module;
    }
}
