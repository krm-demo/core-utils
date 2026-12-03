package org.krmdemo.core.lang;

import org.krmdemo.cu.CuUtility;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Utility-class to work with properties of any Java-object (some extension to JDK's reflection)
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CuUtility
public class ObjectProps {

    /**
     * Comparing on equality of the same property of two objects of the same type.
     *
     * @param objOne the first object
     * @param objTwo the second object
     * @param getterFunc the reference to getter-method
     * @return {@code true} if the properties are equal or both are eventually {@code null} (and otherwise - {@code false})
     * @param <T> the type of both objects
     * @param <V> the type of properties (that is inferred once the method reference is provided)
     */
    public static <T, V> boolean equalProps(T objOne, T objTwo, Function<T, V> getterFunc) {
        V propOne = objOne == null ? null : getterFunc.apply(objOne);
        V propTwo = objTwo == null ? null : getterFunc.apply(objTwo);
        return Objects.equals(propOne, propTwo);
    }

    /**
     * The same as {@link #propValue(Object, String...)}, but cast the final value to string,
     * or transform that value using standard {@link String#valueOf(Object)}
     * (which is the same as invoking {@link Object#toString()} on that object)
     *
     * @param parent the root value to start the property-chain
     * @param propNameChain the chain of nested property-names
     * @return the value of the last property in that property-chain as {@link String}
     */
    public static String propValueStr(Object parent, String... propNameChain) {
        Object propValueObj = propValue(parent, propNameChain);
        return propValueObj == null ? null : String.valueOf(propValueObj);
    }

    /**
     * Getting the value of nested properties of <b>{@code th-tool}</b>-variable by providing the chain of property-names,
     * which is quite the same as Thymeleaf-Engine does when processing the expression
     * of form {@code ${varName.propName.nestedPropName...}}. At the moment only nested objects
     * of type {@link Map Map&lt;String,Object&gt;} are supported.
     *
     * @param parent the root value to start the property-chain
     * @param propNameChain the chain of nested property-names
     * @return the value of the last property in that property-chain
     */
    @SuppressWarnings("rawtypes")
    public static Object propValue(Object parent, String... propNameChain) {
        Object value = parent;
        for (int propNameIndex = 0; propNameIndex < propNameChain.length; propNameIndex++) {
            String propName = propNameChain[propNameIndex];
            if (value instanceof Map parentMap) {
                value = parentMap.get(propName);
            } else {
                // all values except the last one are expected to be maps
                throw new IllegalArgumentException(String.format(
                    "Could not resolve the property-chain '%s' - the tail '%s' is unresolved " +
                        "(the value of '%s' is expected to be a Map, but %s).",
                    propChainStr(propNameChain),
                    propChainTailStr(propNameIndex, propNameChain),
                    propChainHeadStr(propNameIndex, propNameChain),
                    wrongValueDescription(value)
                ));
            }
        }
        return value;
    }

    private static String wrongValueDescription(Object value) {
        return value == null ? "it's null" : String.format("it's of type <<%s>>", value.getClass());
    }

    private static String propChainStr(String... propChain) {
        return propChainStr(0, propChain.length, propChain);
    }

    private static String propChainHeadStr(int propIndex, String... propChain) {
        return propChainStr(0, propIndex, propChain);
    }

    private static String propChainTailStr(int propIndex, String... propChain) {
        return propChainStr(propIndex, propChain.length, propChain);
    }

    private static String propChainStr(int indexFrom, int indexTo, String... propChain) {
        return Arrays.stream(propChain, indexFrom, indexTo).collect(Collectors.joining("."));
    }

    // --------------------------------------------------------------------------------------------

    /**
     * A helper method that allows to instantiate any class with empty-constructor
     * without necessity to handle multiple checked exceptions
     *
     * @param classToCreate a class to create an instance of
     * @return the instance of class {@code classToCreate}
     * @param <T> the type of class to create an instance of
     * @throws IllegalArgumentException if instantiation is impossible by JDK's or JVM's reasons
     */
    public static <T> T newInstance(Class<T> classToCreate) {
        try {
            Constructor<T> defaultConstructor = classToCreate.getDeclaredConstructor();
            defaultConstructor.setAccessible(true);
            return defaultConstructor.newInstance();
        } catch (NoSuchMethodException | SecurityException | InvocationTargetException
                | InstantiationException | IllegalAccessException ex) {
            if (ex.getCause() instanceof RuntimeException runtimeCauseEx) {
                throw runtimeCauseEx;
            }
            throw new IllegalArgumentException("Cannot instantiate a class " + classToCreate.getName(), ex);
        }
    }

    // --------------------------------------------------------------------------------------------

    private ObjectProps() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
