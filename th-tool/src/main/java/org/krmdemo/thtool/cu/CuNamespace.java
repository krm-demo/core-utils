package org.krmdemo.thtool.cu;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * One utility class inside {@code cu}: {@code cu.MoreStrings.splitWordsList('a b')}.
 * <p>
 * On purpose this class has no public methods besides {@link #toString()} (which prints its help), so that the
 * names of the utility methods never collide with methods of the namespace object itself.
 */
public final class CuNamespace implements CuScope {

    private final String name;
    private final Class<?> type;
    private final boolean flat;
    private final Map<String, List<Method>> methods;

    CuNamespace(String name, Class<?> type, boolean flat, Map<String, List<Method>> methods) {
        this.name = name;
        this.type = type;
        this.flat = flat;
        this.methods = methods;
    }

    String name() {
        return name;
    }

    Class<?> type() {
        return type;
    }

    boolean flat() {
        return flat;
    }

    Map<String, List<Method>> methods() {
        return methods;
    }

    @Override
    public List<Method> cuMethods(String methodName) {
        return methods.getOrDefault(methodName, Collections.emptyList());
    }

    @Override
    public Object cuProperty(String propertyName) {
        return CuRegistry.callNoArgs(this::cuMethods, propertyName);
    }

    @Override
    public Set<String> cuNames() {
        return new TreeSet<>(methods.keySet());
    }

    @Override
    public String cuPath() {
        return "cu." + name;
    }

    /**
     * @return the help of this namespace: its class and every method with its signature
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(cuPath()).append(" = ").append(type.getName()).append(flat ? "" : "  (resolved after flat classes)")
            .append('\n');
        methods.values().forEach(overloads -> overloads.forEach(m ->
            sb.append("  ").append(CuRegistry.signature(m)).append('\n')));
        return sb.toString();
    }
}
