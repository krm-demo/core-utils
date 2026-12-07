package org.krmdemo.core.json;

import org.krmdemo.cu.CU;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.PrettyPrinter;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.type.TypeFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.krmdemo.core.time.CoreDateTimeUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.apache.commons.lang3.StringUtils.isBlank;

/**
 * Utility class to serialize / de-serialize JSON-Objects and JSON-Arrays
 * using <a href="https://github.com/FasterXML/jackson">Jackson Library</a>
 * <hr/>
 * TODO: git rid of this class or move it to proper place !!!
 *
 * @see <a href="https://github.com/FasterXML/jackson-docs">
 *     Jackson Library Documentation
 * </a>
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public class CuJson {

    @JsonInclude(Include.NON_EMPTY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AnyError {
        private final String exceptionClass;
        private final String message;
        private final List<String> stackTrace;
        public AnyError(Exception ex) {
            java.util.Objects.requireNonNull(ex, "ex");
            this.exceptionClass = ex.getClass().getName();
            this.message = ex.getMessage();
            this.stackTrace = ExceptionUtils.getRootCauseStackTraceList(ex);
        }
        public String getExceptionClass() { return exceptionClass; }
        public String getMessage() { return message; }
        public List<String> getStackTrace() { return stackTrace; }
        @Override public String toString() {
            return getClass().getSimpleName() + "(exceptionClass=" + exceptionClass + ", message=" + message + ")";
        }
    }

    @JsonInclude(Include.NON_EMPTY)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class JsonError extends AnyError {
        private final String originalMessage;
        private final String location;
        public JsonError(JsonProcessingException jsonEx) {
            super(jsonEx);
            this.originalMessage = jsonEx.getOriginalMessage();
            this.location = jsonEx.getLocation() == null ? "" : jsonEx.getLocation().toString();
        }
        public String getOriginalMessage() { return originalMessage; }
        public String getLocation() { return location; }
        @Override public String toString() {
            return super.toString() + "(originalMessage=" + originalMessage + ", location=" + location + ")";
        }
    }

    public static AnyError errorFrom(Exception ex) { return new AnyError(ex); }
    public static JsonError errorFrom(JsonProcessingException jsonEx) { return new JsonError(jsonEx); }

    /**
     * The one mapper of core-utils, for writing and for reading: {@code java.time} values and
     * {@link org.krmdemo.core.time.DateTimeParts} as ISO strings, empty beans allowed, unknown properties ignored.
     * {@link org.krmdemo.core.dump.CuDump} turns objects into trees with it, so what is dumped reads back here.
     */
    public static final ObjectMapper MAPPER = JsonMapper.builder()
        .addModule(new JavaTimeModule())
        .addModule(CoreDateTimeUtils.jacksonModuleDateTimeParts())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build();

    /** the read-only properties of the types, as {@link #MAPPER} writes and reads them */
    public static final JsonReadOnly READ_ONLY = new JsonReadOnly(MAPPER);

    private static final ObjectMapper MAPPER_TO_STORE = MAPPER.copy().registerModule(READ_ONLY.withoutReadOnly());

    /**
     * JSON to store or to send: one line without spaces, and without the read-only properties (what Jackson writes
     * but cannot read back, see {@link JsonReadOnly}), so {@code jsonValueFromString(jsonString(x), X.class)}
     * gives {@code x} back.
     *
     * @param value any object (or a {@link JsonNode})
     * @return compact JSON of that object
     */
    public static String jsonString(Object value) {
        try {
            return MAPPER_TO_STORE.writeValueAsString(value);
        } catch (JsonProcessingException jsonEx) {
            throw new IllegalArgumentException(String.format(
                "could not write a value of %s as JSON", value == null ? null : value.getClass()), jsonEx);
        }
    }

    /**
     * @param jsonContent JSON text
     * @param valueClass the class of the value
     * @param <T> the type of the value
     * @return the value read from that JSON
     */
    public static <T> T jsonValueFromString(String jsonContent, Class<T> valueClass) {
        return jsonValueFromString(jsonContent, MAPPER.constructType(valueClass));
    }

    public static JsonNode jsonTreeFromString(String jsonContent) {
        try {
            return MAPPER.readTree(jsonContent);
        } catch (JsonProcessingException jsonEx) {
            throw new IllegalArgumentException(String.format(
                "could not read the JSON-Tree:%n---%n'%s'%n---%n", jsonContent), jsonEx);
        }
    }

    public static <T> T jsonValueFromString(String jsonContent, TypeReference<T> typeRef) {
        try {
            return MAPPER.readValue(jsonContent, typeRef);
        } catch (JsonProcessingException jsonEx) {
            throw new IllegalArgumentException(String.format(
                "could not read by type-ref <%s>:%n---%n'%s'%n---%n", typeRef, jsonContent), jsonEx);
        }
    }

    public static <T> T jsonValueFromString(String jsonContent, JavaType javaType) {
        try {
            return MAPPER.readValue(jsonContent, javaType);
        } catch (JsonProcessingException jsonEx) {
            throw new IllegalArgumentException(String.format(
                "could not read by java-type <%s>:%n---%n'%s'%n---%n", javaType, jsonContent), jsonEx);
        }
    }

    public static Map<String, Object> jsonObjFromString(String jsonContent) {
        // automatic casting to "java.util.Map" looks like a magic
        return jsonValueFromString(jsonContent, new TypeReference<>(){});
    }

    public static List<Object> jsonArrFromString(String jsonContent) {
        // automatic casting to "java.util.List" looks like a magic
        return jsonValueFromString(jsonContent, new TypeReference<>(){});
    }

    public static JsonNode jsonTreeFromResource(String resourcePath) {
        try (InputStream resourceStream = resourceStream(resourcePath)) {
            return MAPPER.readTree(resourceStream);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(String.format(
                "could not load the JSON-Tree from JSON-resource by path '%s'", resourcePath), ioEx);
        }
    }

    /**
     * Loading the JSON-Value (object, array or primitive) from resource with the path {@code resourcePath}
     * where passed {@code classValue} represents the class to instantiate.
     *
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @param classValue the class to instantiate
     * @return de-serialized java-object of class {@code classValue}
     * @param <T> the type of returning object
     */
    public static <T> T jsonValueFromResource(String resourcePath, Class<T> classValue) {
        try (InputStream resourceStream = resourceStream(resourcePath)) {
            return MAPPER.readValue(resourceStream, classValue);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(String.format(
                "could not load the value of class <%s> from resource by path '%s'",
                classValue, resourcePath), ioEx);
        }
    }

    /**
     * Loading the JSON-Value (object, array or primitive) from resource with the path {@code resourcePath}
     * where passed {@code typeRef} holds the information of the class to instantiate.
     *
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @param typeRef a Jackson's type-reference that holds the information of class @link Class} to instantiate
     * @return de-serialized java-object of class that is resolved by {@code typeRef}
     * @param <T> the type of returning object
     */
    public static <T> T jsonValueFromResource(String resourcePath, TypeReference<T> typeRef) {
        try (InputStream resourceStream = resourceStream(resourcePath)) {
            return MAPPER.readValue(resourceStream, typeRef);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(String.format(
                "could not load the value of type <%s> from resource by path '%s'",
                typeRef, resourcePath), ioEx);
        }
    }

    /**
     * Loading the JSON-Value (object, array or primitive) from resource with the path {@code resourcePath}
     * where the type of returning object is determined by passed java-type {@code itemType}.
     * <hr/>
     * This method is similar to {@link #jsonValueFromResource(String, Class)}
     * or {@link #jsonValueFromResource(String, TypeReference)}, but it's mostly for dynamic cases,
     * where the reference to concrete {@link Class} is not available.
     *
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @param javaType a Jackson's java-type to resolve the class of returning object
     * @return de-serialized java-object of class that is resolved by {@code javaType}
     * @param <T> the type of returning object
     */
    public static <T> T jsonValueFromResource(String resourcePath, JavaType javaType) {
        try (InputStream resourceStream = resourceStream(resourcePath)) {
            return MAPPER.readValue(resourceStream, javaType);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(String.format(
                "could not load the value of java-type <%s> from resource by path '%s'",
                javaType, resourcePath), ioEx);
        }
    }

    /**
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @return de-serialized JSON-Object as {@link Map Map&lt;String,Object&gt;}
     */
    public static Map<String, Object> jsonObjFromResource(String resourcePath) {
        // automatic casting to "java.util.Map" looks like a magic
        return jsonValueFromResource(resourcePath, new TypeReference<>(){});
    }

    /**
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @return de-serialized JSON-Array as {@link List}
     */
    public static List<Object> jsonArrFromResource(String resourcePath) {
        // automatic casting to "java.util.List" looks like a magic
        return jsonValueFromResource(resourcePath, new TypeReference<>(){});
    }

    /**
     * Loading the JSON-Array from resource with path {@code resourcePath} as {@code List<T>},
     * where the type of elements is determined by passed {@code itemClass}.
     *
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @param itemClass the class of elements in returning list
     * @return de-serialized JSON-Array as {@link List List&lt;T&gt;}
     * @param <T> type of elements in returning list
     */
    public static <T> List<T> jsonArrFromResource(String resourcePath, Class<T> itemClass) {
        JavaType listType = TypeFactory.defaultInstance().constructCollectionType(List.class, itemClass);
        return jsonValueFromResource(resourcePath, listType);
    }

    /**
     * Loading the JSON-Array from resource with path {@code resourcePath} as {@code List<T>},
     * where the type of elements is determined by passed java-type {@code itemType}.
     * <hr/>
     * This method is similar to {@link #jsonArrFromResource(String, Class)}
     * but it's mostly for dynamic cases, where the reference to concrete {@link Class} is not available.
     *
     * @param resourcePath the path to JSON-resource within the current class-path (no leading slash !!!)
     * @param itemType a Jackson's java-type to resolve the class of elements in the returning list
     * @return de-serialized JSON-Array as {@link List List&lt;T&gt;}
     * @param <T> type of elements in returning list
     */
    public static <T> List<T> jsonArrFromResource(String resourcePath, JavaType itemType) {
        JavaType listType = TypeFactory.defaultInstance().constructCollectionType(List.class, itemType);
        return jsonValueFromResource(resourcePath, listType);
    }

    /**
     * @param jsonFile a file that contains JSON-value
     * @return the root node of de-serialized JSON-Tree
     */
    public static JsonNode jsonTreeFromFile(File jsonFile) {
        try (FileInputStream resourceStream = new FileInputStream(jsonFile)) {
            return MAPPER.readTree(resourceStream);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(
                String.format("could not load the JSON-Tree from JSON-file '%s'", jsonFile), ioEx);
        }
    }

    /**
     * @param jsonFile a file that contains JSON-value
     * @param typeRef a type-reference to cast the de-serialized object to
     * @return de-serialized JSON-vlaue of type <code>T</code>
     * @param <T> the type to de-serialize the JSON-value to
     */
    public static <T> T jsonValueFromFile(File jsonFile, TypeReference<T> typeRef) {
        try (FileInputStream resourceStream = new FileInputStream(jsonFile)) {
            return MAPPER.readValue(resourceStream, typeRef);
        } catch (IOException ioEx) {
            throw new IllegalArgumentException(
                String.format("could not load <%s> from JSON-file '%s'", typeRef, jsonFile), ioEx);
        }
    }

    /**
     * @param jsonFile a file that contains JSON-Object
     * @return de-serialized JSON-Object as {@link Map}
     */
    public static Map<String, Object> jsonObjFromFile(File jsonFile) {
        // automatic casting to "java.util.Map" looks like a magic
        return jsonValueFromFile(jsonFile, new TypeReference<>(){});
    }

    /**
     * @param jsonFile a file that contains JSON-Array
     * @return de-serialized JSON-Object as {@link List}
     */
    public static List<Object> jsonArrFromFile(File jsonFile) {
        // automatic casting to "java.util.List" looks like a magic
        return jsonValueFromFile(jsonFile, new TypeReference<>(){});
    }

    /**
     * Reads a file of many JSON values lazily, one value at a time, without loading the whole file:
     * either a JSON array ({@code [{...}, {...}]}) or JSON Lines, also known as NDJSON
     * (one value per line, no surrounding array). The format is recognized by Jackson.
     * <p>
     * The file stays open while the stream is read, so close the stream, best with try-with-resources.
     * {@link org.krmdemo.core.reactive.CuFlux#fluxOf(java.nio.file.Path, Class)} is the same as a {@code Flux}.
     * {@snippet class=org.krmdemo.core.json.CuJsonTest region=json-stream-from-file}
     * <p>Tests: {@cu.tested}</p>
     *
     * @param jsonFile  the file to read
     * @param itemClass the type of each value (unknown JSON fields are ignored, {@code java.time} values work)
     * @param <T>       the type of each value
     * @return a lazy, ordered stream of the values, which closes the file when it is closed
     * @throws UncheckedIOException if the file cannot be opened; a malformed value fails while the stream is read
     */
    public static <T> Stream<T> jsonStreamFromFile(Path jsonFile, Class<T> itemClass) {
        try {
            MappingIterator<T> it = MAPPER.readerFor(itemClass).readValues(jsonFile.toFile());
            return StreamSupport.stream(Spliterators.spliteratorUnknownSize(it, Spliterator.ORDERED), false)
                .onClose(() -> {
                    try {
                        it.close();
                    } catch (IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                });
        } catch (IOException ex) {
            throw new UncheckedIOException("could not read JSON values from " + jsonFile, ex);
        }
    }

    private static InputStream resourceStream(String resourcePath) {
        InputStream resourceStream = Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath);
        if (resourceStream == null) {
            throw new IllegalArgumentException(String.format("could not locate the JSON-resource by path '%s'", resourcePath));
        }
        return resourceStream;
    }

    private CuJson() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
