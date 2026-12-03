package org.krmdemo.thtool.cu;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

/**
 * Something in an expression that has utility methods: the variable {@code cu} itself, or one of its
 * namespaces ({@code cu.MoreStrings}). The template engine binding ({@link CuOgnl} for Thymeleaf's OGNL)
 * asks a scope for the methods and properties that its own class does not have.
 */
public interface CuScope {

    /** Returned by {@link #cuProperty(String)} when there is no such property. */
    Object NOT_FOUND = new Object() {
        @Override
        public String toString() {
            return "NOT_FOUND";
        }
    };

    /**
     * @param name a method name
     * @return the public static methods with that name (all overloads), empty when there is none
     */
    List<Method> cuMethods(String name);

    /**
     * @param name a property name used in an expression ({@code scope.name})
     * @return a namespace, or the result of a static method without arguments named {@code name} or
     * {@code getName}, or {@link #NOT_FOUND}
     */
    Object cuProperty(String name);

    /**
     * @return every name that can follow this scope in an expression (for suggestions in error messages)
     */
    Set<String> cuNames();

    /**
     * @return a short description of this scope for error messages, like {@code cu} or {@code cu.MoreStrings}
     */
    String cuPath();
}
