package org.krmdemo.core.json;

import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.deser.DefaultDeserializationContext;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * The <i>read-only</i> properties of a type: Jackson writes them, but cannot read them back. Derived getters like
 * {@code getDurationText()} ({@code "1 min 23 sec"}) or {@code isEmpty()}, getters without a field, a setter or a
 * creator parameter behind them, {@code @JsonProperty(access = READ_ONLY)}.
 * <p>The answer is Jackson's own: the names that the deserializer of the type accepts
 * ({@link JsonDeserializer#getKnownPropertyNames()}), so record components, setters, {@code @JsonCreator}
 * parameters, fields (also behind a getter), builders ({@code @JsonDeserialize(builder = ...)}, Lombok's
 * {@code @Jacksonized}) and {@code @JsonIgnore} count as Jackson counts them. Nothing is read-only in a type with its
 * own deserializer (Jackson cannot know what it reads) or a {@code @JsonAnySetter} (it reads any name).</p>
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class JsonReadOnly {

    private final ObjectMapper mapper;
    private final Map<JavaType, Set<String>> cache = new ConcurrentHashMap<>();

    /**
     * @param mapper the mapper that writes and reads the values
     */
    public JsonReadOnly(ObjectMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper);
    }

    /**
     * @param type a type
     * @return the names (as in JSON) of the properties of that type that Jackson writes but cannot read back;
     *         empty for anything that is not a bean
     */
    public Set<String> propertiesOf(Class<?> type) {
        return propertiesOf(mapper.constructType(type));
    }

    /**
     * @param type a type
     * @return the names (as in JSON) of the properties of that type that Jackson writes but cannot read back;
     *         empty for anything that is not a bean
     */
    public Set<String> propertiesOf(JavaType type) {
        return cache.computeIfAbsent(type, this::find);
    }

    /**
     * @param type a type
     * @param name the name of a property in JSON
     * @return {@code true} when Jackson writes that property of that type but cannot read it back
     */
    public boolean isReadOnly(JavaType type, String name) {
        return propertiesOf(type).contains(name);
    }

    /**
     * @return a module that leaves the read-only properties out of everything a mapper with it writes
     */
    public SimpleModule withoutReadOnly() {
        SimpleModule module = new SimpleModule("JsonReadOnly.withoutReadOnly");
        module.setSerializerModifier(new BeanSerializerModifier() {
            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config, BeanDescription beanDesc,
                                                             List<BeanPropertyWriter> beanProperties) {
                Set<String> readOnly = propertiesOf(beanDesc.getType());
                return readOnly.isEmpty() ? beanProperties : beanProperties.stream()
                    .filter(writer -> !readOnly.contains(writer.getName()))
                    .collect(Collectors.toList());
            }
        });
        return module;
    }

    private Set<String> find(JavaType type) {
        if (type.isContainerType() || type.isPrimitive() || type.isEnumType()
            || type.getRawClass().getName().startsWith("java.")) {
            return Set.of();
        }
        try {
            DeserializationConfig config = mapper.getDeserializationConfig();
            BeanDescription description = config.introspect(type);
            if (description.findAnySetterAccessor() != null) {
                return Set.of();
            }
            DefaultDeserializationContext context =
                ((DefaultDeserializationContext) mapper.getDeserializationContext()).createDummyInstance(config);
            Collection<Object> known = context.findRootValueDeserializer(type).getKnownPropertyNames();
            if (known == null) {
                return Set.of();        // its own deserializer: what it reads is unknown
            }
            Set<String> readable = known.stream().map(String::valueOf).collect(Collectors.toSet());
            Set<String> readOnly = mapper.getSerializationConfig().introspect(type).findProperties().stream()
                .filter(BeanPropertyDefinition::couldSerialize)
                .map(BeanPropertyDefinition::getName)
                .filter(name -> !readable.contains(name))
                .collect(Collectors.toCollection(TreeSet::new));
            return Collections.unmodifiableSet(readOnly);
        } catch (Exception | LinkageError cannotTell) {
            return Set.of();            // no deserializer (an interface, no creator): nothing to compare with
        }
    }
}
