package org.krmdemo.core.json;

import org.krmdemo.core.io.CuResources;
import org.krmdemo.core.lang.ObjectProps;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeType;
import com.fasterxml.jackson.databind.type.TypeFactory;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.core.model.Angle;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.SequencedSet;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.krmdemo.core.collect.CuCollectors.toLinkedMap;

/**
 * A unit-test to verify the utility-class {@link CuJson}
 */
public class CuJsonTest {

    private static final String RESOURCE_PATH__SINGE_RECORD =
        "org/krmdemo/core/dump/testSingleRecord/testSingleRecord--expected.json";

    @Test
    void testSingleResource_JsonTree() {
        JsonNode jsonRoot = CuJson.jsonTreeFromResource(RESOURCE_PATH__SINGE_RECORD);
        assertThat(jsonRoot.getNodeType()).isEqualTo(JsonNodeType.OBJECT);
        assertThat(jsonRoot.get("degrees").asInt()).isEqualTo(40);
        assertThat(jsonRoot.get("radians").asDouble()).isEqualTo(0.6981317007977318);
        assertThat(jsonRoot.get("formulas-result-map").get("sin").asDouble())
            .isEqualTo(0.642787609687);

        JsonNode jsonRootFromString = CuJson.jsonTreeFromString(
            CuResources.resourceAsText(RESOURCE_PATH__SINGE_RECORD)
        );
        assertThat(jsonRootFromString).isEqualTo(jsonRoot);
    }

    @Test
    void testSingleResource_JsonObj() {
        Map<String, Object> jsonObj = CuJson.jsonObjFromResource(RESOURCE_PATH__SINGE_RECORD);
        assertThat(jsonObj).containsEntry("degrees", "40");
        assertThat(jsonObj).containsEntry("radians", "0.6981317007977318");
        @SuppressWarnings("unchecked") Map<String, Object> resultMap =
            (Map<String, Object>) jsonObj.get("formulas-result-map");
        assertThat(resultMap).containsEntry("sin", "0.642787609687");

        Map<String, Object> jsonObjFromString = CuJson.jsonObjFromString(
            CuResources.resourceAsText(RESOURCE_PATH__SINGE_RECORD)
        );
        assertThat(jsonObjFromString).isEqualTo(jsonObj);
    }

    @Test
    void testSingleResource_JsonValue_Class() {
        Angle angle =  CuJson.jsonValueFromResource(RESOURCE_PATH__SINGE_RECORD, Angle.class);
        assertThat(angle.degrees()).isEqualTo(40);
        assertThat(angle.radians()).isEqualTo(0.6981317007977318);
        assertThat(angle.formulasMap()).containsEntry("sin", 0.642787609687);
    }

    @Test
    void testSingleResource_JsonValue_TypeReference() {
        Angle angle = CuJson.jsonValueFromResource(RESOURCE_PATH__SINGE_RECORD, new TypeReference<>(){});
        assertThat(angle.degrees()).isEqualTo(40);
        assertThat(angle.radians()).isEqualTo(0.6981317007977318);
        assertThat(angle.formulasMap()).containsEntry("sin", 0.642787609687);
    }

    private static final String RESOURCE_PATH__ARRAY_OF_RECORDS =
        "org/krmdemo/core/dump/testArrayOfRecords/testArrayOfRecords--expected.json";

    @Test
    void testArrayResource_JsonTree() {
        JsonNode jsonArr = CuJson.jsonTreeFromResource(RESOURCE_PATH__ARRAY_OF_RECORDS);
        assertThat(jsonArr.getNodeType()).isEqualTo(JsonNodeType.ARRAY);
        assertThat(jsonArr.size()).isEqualTo(8);
        List<Integer> degrees = StreamSupport.stream(jsonArr.spliterator(), false)
            .map(childNode -> childNode.get("degrees").asInt())
            .toList();
        assertThat(degrees).containsExactly(180, 120, 90, 60, 45, 40, 30, 20);
    }

    @Test
    void testArrayResource_JsonArr() {
        List<Object> listObj = CuJson.jsonArrFromResource(RESOURCE_PATH__ARRAY_OF_RECORDS);
        assertThat(listObj).hasSize(8);
        List<Integer> degrees = listObj.stream()
            .map(Map.class::cast)
            .map(childMap -> childMap.get("degrees"))
            .map(elem -> Integer.valueOf("" + elem))
            .toList();
        assertThat(degrees).containsExactly(180, 120, 90, 60, 45, 40, 30, 20);
    }

    @Test
    void testArrayResource_JsonValue_TypeReference() {
        List<Angle> anglesList = CuJson.jsonValueFromResource(RESOURCE_PATH__ARRAY_OF_RECORDS, new TypeReference<>(){});
        assertThat(anglesList).hasSize(8);
        List<Integer> degrees = anglesList.stream().map(Angle::degrees).toList();
        assertThat(degrees).containsExactly(180, 120, 90, 60, 45, 40, 30, 20);
    }

    @Test
    void testArrayResource_JsonArr_Class() {
        List<Angle> anglesList = CuJson.jsonArrFromResource(RESOURCE_PATH__ARRAY_OF_RECORDS, Angle.class);
        assertThat(anglesList).hasSize(8);
        List<Integer> degrees = anglesList.stream().map(Angle::degrees).toList();
        assertThat(degrees).containsExactly(180, 120, 90, 60, 45, 40, 30, 20);
    }

    @Test
    void testArrayResource_JsonArr_JavaType() {
        JavaType listType = TypeFactory.defaultInstance().constructType(Angle.class);
        List<Angle> anglesList = CuJson.jsonArrFromResource(RESOURCE_PATH__ARRAY_OF_RECORDS, listType);
        assertThat(anglesList).hasSize(8);
        List<Integer> degrees = anglesList.stream().map(Angle::degrees).toList();
        assertThat(degrees).containsExactly(180, 120, 90, 60, 45, 40, 30, 20);
    }

    @Test
    void testStaticLoad_List_PropsA() {
        List<PropsA> listA = CuJson.jsonValueFromString(JSON_INPUT_01, new TypeReference<>(){});
        assertThat(DumpUtils.dumpAsJsonTxt(listA)).isEqualTo(JSON_OUTPUT_01);
        listA.forEach(item -> assertThat(item).isInstanceOf(PropsA.class));
    }

    @Test
    void testStaticLoad_List_PropsB() {
        List<PropsB> listB = CuJson.jsonValueFromString(JSON_INPUT_01, new TypeReference<>(){});
        assertThat(DumpUtils.dumpAsJsonTxt(listB)).isEqualTo(JSON_OUTPUT_01);
        listB.forEach(item -> assertThat(item).isInstanceOf(PropsB.class));
    }

    @Test
    void testStaticLoad_LinkedSet_PropsA() {
        SequencedSet<PropsA> linkedSetA = CuJson.jsonValueFromString(JSON_INPUT_01, new TypeReference<>(){});
        assertThat(DumpUtils.dumpAsJsonTxt(linkedSetA)).isEqualTo(JSON_OUTPUT_01);
        linkedSetA.forEach(item -> assertThat(item).isInstanceOf(PropsA.class));
    }

    @Test
    void testStaticLoad_LinkedSet_PropsB() {
        SequencedSet<PropsB> linkedSetB = CuJson.jsonValueFromString(JSON_INPUT_01, new TypeReference<>(){});
        assertThat(DumpUtils.dumpAsJsonTxt(linkedSetB)).isEqualTo(JSON_OUTPUT_01);
        linkedSetB.forEach(item -> assertThat(item).isInstanceOf(PropsB.class));
    }

    @SuppressWarnings("unused") // <-- used by field-name in @FieldSource
    final static List<Class<?>> ITEM_CLASSES = List.of(PropsA.class, PropsB.class);

    @ParameterizedTest
    @FieldSource("ITEM_CLASSES")
    void testDynamicLoad_List_byClass(Class<?> itemClass) {
        System.out.println("itemClass --> " + itemClass);
        JavaType listType = TypeFactory.defaultInstance().constructCollectionType(List.class, itemClass);
        List<?> listItems = CuJson.jsonValueFromString(JSON_INPUT_01, listType);
        assertThat(DumpUtils.dumpAsJsonTxt(listItems)).isEqualTo(JSON_OUTPUT_01);
        listItems.forEach(item -> assertThat(item).isInstanceOf(itemClass));
    }

    @ParameterizedTest
    @FieldSource("ITEM_CLASSES")
    void testDynamicLoad_LinkedSet_byClass(Class<?> itemClass) {
        JavaType linkedSetType = TypeFactory.defaultInstance().constructCollectionType(SequencedSet.class, itemClass);
        SequencedSet<?> listItems = CuJson.jsonValueFromString(JSON_INPUT_01, linkedSetType);
        assertThat(DumpUtils.dumpAsJsonTxt(listItems)).isEqualTo(JSON_OUTPUT_01);
        listItems.forEach(item -> assertThat(item).isInstanceOf(itemClass));
    }

    @Test
    void testFromStringArray() {
        assertThat(CuJson.jsonArrFromString("[1, \"two\", null]")).containsExactly(1, "two", null);
    }

    @Test
    void testMalformedStrings() {
        String malformed = "{ \"unterminated\": [1, 2";
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonTreeFromString(malformed))
            .withMessageStartingWith("could not read the JSON-Tree:").withCauseInstanceOf(JsonProcessingException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonValueFromString(malformed, new TypeReference<Map<String, Object>>(){}))
            .withMessageStartingWith("could not read by type-ref").withCauseInstanceOf(JsonProcessingException.class);
        JavaType mapType = TypeFactory.defaultInstance().constructMapType(Map.class, String.class, Object.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonValueFromString(malformed, mapType))
            .withMessageStartingWith("could not read by java-type").withCauseInstanceOf(JsonProcessingException.class);
    }

    @Test
    void testMalformedAndMissingResources() {
        String malformed = "json/malformed.json";
        JavaType mapType = TypeFactory.defaultInstance().constructMapType(Map.class, String.class, Object.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonTreeFromResource(malformed))
            .withMessage("could not load the JSON-Tree from JSON-resource by path 'json/malformed.json'");
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonValueFromResource(malformed, Angle.class))
            .withMessageStartingWith("could not load the value of class").withCauseInstanceOf(JsonProcessingException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonValueFromResource(malformed, new TypeReference<Angle>(){}))
            .withMessageStartingWith("could not load the value of type").withCauseInstanceOf(JsonProcessingException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonValueFromResource(malformed, mapType))
            .withMessageStartingWith("could not load the value of java-type").withCauseInstanceOf(JsonProcessingException.class);
        for (ThrowingCallable missing : List.<ThrowingCallable>of(
                () -> CuJson.jsonTreeFromResource("json/missing.json"),
                () -> CuJson.jsonValueFromResource("json/missing.json", Angle.class),
                () -> CuJson.jsonValueFromResource("json/missing.json", new TypeReference<Angle>(){}),
                () -> CuJson.jsonValueFromResource("json/missing.json", mapType))) {
            assertThatIllegalArgumentException().isThrownBy(missing)
                .withMessage("could not locate the JSON-resource by path 'json/missing.json'");
        }
    }

    @Test
    void testFiles(@TempDir Path tempDir) throws IOException {
        File object = Path.of("src/test/resources/json/object.json").toFile();
        assertThat(CuJson.jsonTreeFromFile(object).get("a").asInt()).isEqualTo(1);
        assertThat(CuJson.jsonObjFromFile(object)).containsEntry("a", 1).containsEntry("b", Arrays.asList(true, null));
        File array = Files.writeString(tempDir.resolve("array.json"), "[\"x\", 2]").toFile();
        assertThat(CuJson.jsonArrFromFile(array)).containsExactly("x", 2);

        File missing = tempDir.resolve("missing.json").toFile();
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonTreeFromFile(missing))
            .withMessage("could not load the JSON-Tree from JSON-file '%s'", missing).withCauseInstanceOf(IOException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> CuJson.jsonObjFromFile(missing))
            .withMessageStartingWith("could not load <").withMessageEndingWith("from JSON-file '%s'", missing);
    }

    @Test
    void testErrorsAsJson() {
        Exception cause = new IllegalStateException("the cause");
        CuJson.AnyError anyError = CuJson.errorFrom(new RuntimeException("wrapped", cause));
        assertThat(anyError.getExceptionClass()).isEqualTo("java.lang.RuntimeException");
        assertThat(anyError.getMessage()).isEqualTo("wrapped");
        assertThat(anyError.getStackTrace()).isNotEmpty().first().asString().contains("the cause");
        assertThat(anyError).hasToString("AnyError(exceptionClass=java.lang.RuntimeException, message=wrapped)");
        assertThatNullPointerException().isThrownBy(() -> CuJson.errorFrom((Exception) null)).withMessage("ex");

        JsonProcessingException parseEx = catchThrowableOfType(JsonProcessingException.class,
            () -> new ObjectMapper().readTree("{ oops }"));
        CuJson.JsonError jsonError = CuJson.errorFrom(parseEx);
        assertThat(jsonError.getOriginalMessage()).isEqualTo(parseEx.getOriginalMessage());
        assertThat(jsonError.getLocation()).contains("line: 1, column: 3");
        assertThat(jsonError.toString()).startsWith("JsonError(exceptionClass=com.fasterxml.jackson.core.JsonParseException")
            .contains("(originalMessage=" + parseEx.getOriginalMessage() + ", location=");
        CuJson.JsonError noLocation = CuJson.errorFrom(new JsonParseException((JsonParser) null, "no parser"));
        assertThat(noLocation.getLocation()).isEmpty();
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(CuJson.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.json.CuJson");
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @JsonPropertyOrder({"prop-one", "prop-two", "prop-three"})
    record PropsA(
        @JsonProperty("prop-one") String propOne,
        @JsonProperty("prop-two") int propTwo,
        @JsonProperty("prop-three") Double propThree
    ) {}

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @JsonPropertyOrder({"prop-one", "prop-two", "prop-three"})
    record PropsB(
        @JsonProperty("prop-one") String propOne,
        @JsonProperty("prop-two") BigInteger propTwo,
        @JsonProperty("prop-three") BigDecimal propThree
    ) {}

    final String JSON_INPUT_01 = """
        [
          { "prop-one": "item #1", "prop-two": 111, "prop-three": 123.456 },
          { "prop-one": "item #2", "prop-two": 222, "prop-three": 234.567 },
          { "prop-one": "item #3", "prop-two": 333, "prop-three": 345.678 },
          { "prop-one": "item #4", "prop-two": 444, "prop-three": 456.789 }
        ]""";

    final String JSON_OUTPUT_01 = """
        [
          {
            "prop-one": "item #1",
            "prop-two": 111,
            "prop-three": 123.456
          },
          {
            "prop-one": "item #2",
            "prop-two": 222,
            "prop-three": 234.567
          },
          {
            "prop-one": "item #3",
            "prop-two": 333,
            "prop-three": 345.678
          },
          {
            "prop-one": "item #4",
            "prop-two": 444,
            "prop-three": 456.789
          }
        ]""";

    // ------------------------------------------------------------------------------- jsonStreamFromFile

    record Trade(Instant ts, String symbol, int qty) {}

    @Test
    void jsonStreamFromFile_jsonLines(@TempDir Path dir) throws IOException {
        // @start region="json-stream-from-file"
        // JSON Lines: one value per line (a JSON array "[{...}, {...}]" is read the same way)
        Path file = Files.writeString(dir.resolve("trades.jsonl"), """
            {"ts":"2026-12-07T10:00:00Z","symbol":"AAPL","qty":10}
            {"ts":"2026-12-07T10:00:01.5Z","symbol":"MSFT","qty":5,"note":"unknown fields are ignored"}
            """);
        try (Stream<Trade> trades = CuJson.jsonStreamFromFile(file, Trade.class)) {
            assertThat(trades).containsExactly(
                new Trade(Instant.parse("2026-12-07T10:00:00Z"), "AAPL", 10),
                new Trade(Instant.parse("2026-12-07T10:00:01.5Z"), "MSFT", 5));
        }
        // @end
    }

    @Test
    void jsonStreamFromFile_jsonArray(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("trades.json"), """
            [
              {"ts":"2026-12-07T10:00:00Z","symbol":"AAPL","qty":10},
              {"ts":"2026-12-07T10:00:02Z","symbol":"IBM","qty":7}
            ]
            """);
        try (Stream<Trade> trades = CuJson.jsonStreamFromFile(file, Trade.class)) {
            assertThat(trades.map(Trade::symbol)).containsExactly("AAPL", "IBM");
        }
    }

    @Test
    void jsonStreamFromFile_isLazy(@TempDir Path dir) throws IOException {
        // the broken second line is never read
        Path file = Files.writeString(dir.resolve("broken.jsonl"), """
            {"ts":"2026-12-07T10:00:00Z","symbol":"AAPL","qty":10}
            {oops
            """);
        try (Stream<Trade> trades = CuJson.jsonStreamFromFile(file, Trade.class)) {
            assertThat(trades.limit(1).map(Trade::symbol)).containsExactly("AAPL");
        }
        try (Stream<Trade> trades = CuJson.jsonStreamFromFile(file, Trade.class)) {
            assertThatExceptionOfType(RuntimeException.class).isThrownBy(trades::toList);
        }
    }

    @Test
    void jsonStreamFromFile_missingFile(@TempDir Path dir) {
        assertThatExceptionOfType(UncheckedIOException.class)
            .isThrownBy(() -> CuJson.jsonStreamFromFile(dir.resolve("no-such.jsonl"), Trade.class))
            .withMessageContaining("no-such.jsonl");
    }
}
