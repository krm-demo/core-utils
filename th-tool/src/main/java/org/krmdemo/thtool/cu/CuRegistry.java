package org.krmdemo.thtool.cu;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.text.similarity.LevenshteinDistance;
import org.krmdemo.cu.CuIndex;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * All utility classes behind the template variable {@code cu}, collected from
 * <ul>
 *     <li>the index {@value CuIndex#RESOURCE} of every jar on the class path (written by the annotation
 *         processor from {@link org.krmdemo.cu.CuUtility @CuUtility}, or by hand), and</li>
 *     <li>classes added explicitly ({@link #add(String, ClassLoader)}, the {@code --cu} option of th-tool).</li>
 * </ul>
 * The first class to bring a method with a given signature wins; later identical signatures are skipped with a
 * warning (they stay reachable through their namespace, {@code cu.Other.method(...)}).
 * Overloads with different parameter types are all kept, and the template engine picks the best match.
 */
@Slf4j
public final class CuRegistry {

    private final Map<String, CuNamespace> namespaces = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, List<Method>> flat = new TreeMap<>();
    private final List<String> warnings = new ArrayList<>();

    /**
     * @param classLoader where to look for {@value CuIndex#RESOURCE} and the classes it lists
     * @return a registry with every indexed utility class
     */
    public static CuRegistry discover(ClassLoader classLoader) {
        CuRegistry registry = new CuRegistry();
        for (CuIndex.Entry entry : CuIndex.load(classLoader)) {
            try {
                registry.add(Class.forName(entry.className(), false, classLoader), entry.namespace(), entry.flat());
            } catch (ClassNotFoundException | LinkageError ex) {
                registry.warn("%s: class '%s' is not available (%s)", entry.origin(), entry.className(), ex);
            }
        }
        return registry;
    }

    /**
     * Adds a class given as text, the way the command line gives it:
     * {@code com.acme.TextUtils} (methods right on {@code cu} and in {@code cu.TextUtils}), or
     * {@code text=com.acme.TextUtils} (only in the namespace {@code cu.text}).
     *
     * @param spec        {@code <class>} or {@code <namespace>=<class>}
     * @param classLoader the class loader of the class
     * @return this registry
     */
    public CuRegistry add(String spec, ClassLoader classLoader) {
        int eq = spec.indexOf('=');
        String className = (eq < 0 ? spec : spec.substring(eq + 1)).strip();
        String name = eq < 0 ? CuIndex.simpleName(className) : spec.substring(0, eq).strip();
        if (!CuIndex.isName(name)) {
            throw new IllegalArgumentException("'" + name + "' is not a valid namespace name in --cu '" + spec + "'");
        }
        try {
            return add(Class.forName(className, false, classLoader), name, eq < 0);
        } catch (ClassNotFoundException ex) {
            throw new IllegalArgumentException("--cu '" + spec + "': class '" + className + "' is not on the class path", ex);
        }
    }

    /**
     * @param type      a utility class
     * @param name      its namespace in {@code cu}
     * @param flatToo   whether its methods are also right on {@code cu}
     * @return this registry
     */
    public synchronized CuRegistry add(Class<?> type, String name, boolean flatToo) {
        if (namespaces.values().stream().anyMatch(ns -> ns.type() == type)) {
            log.debug("cu: {} is registered already", type.getName());
            return this;
        }
        if (namespaces.containsKey(name)) {
            warn("cu.%s is %s already, so %s is not added", name, namespaces.get(name).type().getName(), type.getName());
            return this;
        }
        Map<String, List<Method>> methods = new TreeMap<>();
        Arrays.stream(type.getMethods())
            .filter(m -> Modifier.isStatic(m.getModifiers()) && !m.isSynthetic() && !m.isBridge())
            .sorted(Comparator.comparing(Method::getName).thenComparing(Method::getParameterCount)
                .thenComparing(CuRegistry::signature))
            .forEach(m -> methods.computeIfAbsent(m.getName(), k -> new ArrayList<>()).add(m));
        methods.replaceAll((k, v) -> List.copyOf(v));
        namespaces.put(name, new CuNamespace(name, type, flatToo, Collections.unmodifiableMap(methods)));
        if (flatToo) {
            methods.values().stream().flatMap(List::stream).forEach(this::addFlat);
        }
        log.debug("cu.{} = {} ({} methods, flat={})", name, type.getName(), methods.size(), flatToo);
        return this;
    }

    private void addFlat(Method method) {
        List<Method> overloads = flat.computeIfAbsent(method.getName(), k -> new ArrayList<>());
        for (Method existing : overloads) {
            if (Arrays.equals(existing.getParameterTypes(), method.getParameterTypes())) {
                warn("cu.%s comes from %s, so the same method of %s is only in its namespace",
                    signature(method), existing.getDeclaringClass().getSimpleName(),
                    method.getDeclaringClass().getSimpleName());
                return;
            }
        }
        overloads.add(method);
    }

    private void warn(String format, Object... args) {
        String message = String.format(format, args);
        warnings.add(message);
        log.warn(message);
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @param name a method name
     * @return the methods right on {@code cu} with that name (all overloads)
     */
    public List<Method> flatMethods(String name) {
        return flat.getOrDefault(name, Collections.emptyList());
    }

    /**
     * @param name a namespace name (case-insensitive)
     * @return the namespace, or {@code null}
     */
    public CuNamespace namespace(String name) {
        return namespaces.get(name);
    }

    /**
     * @return the namespaces by name
     */
    public Collection<CuNamespace> namespaces() {
        return Collections.unmodifiableCollection(namespaces.values());
    }

    /**
     * @return the names of the methods right on {@code cu}
     */
    public Set<String> flatNames() {
        return Collections.unmodifiableSet(flat.keySet());
    }

    /**
     * @return what was skipped while collecting (name clashes, missing classes)
     */
    public List<String> warnings() {
        return Collections.unmodifiableList(warnings);
    }

    /**
     * @param ownNames the names that {@code cu} has by itself (env, sys, rt, ...)
     * @return the full help: own names, every namespace and every flat method with its signature
     */
    public String help(Collection<String> ownNames) {
        StringBuilder sb = new StringBuilder();
        sb.append("cu: ").append(flat.values().stream().mapToInt(List::size).sum()).append(" functions from ")
            .append(namespaces.size()).append(" utility classes\n");
        sb.append("  built-in: ").append(String.join(", ", ownNames)).append('\n');
        sb.append("  namespaces: ").append(namespaces.values().stream().map(CuNamespace::name)
            .collect(Collectors.joining(", "))).append("\n\n");
        namespaces.values().forEach(ns -> sb.append(ns).append('\n'));
        warnings.forEach(w -> sb.append("! ").append(w).append('\n'));
        return sb.toString();
    }

    // --------------------------------------------------------------------------------------------

    /**
     * Calls a static method without arguments as a property: {@code cu.systemZoneOffset} or {@code cu.now}
     * for {@code getNow()}.
     */
    public static Object callNoArgs(Function<String, List<Method>> methods, String name) {
        String getter = name.isEmpty() ? name : "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (String candidate : List.of(name, getter)) {
            for (Method m : methods.apply(candidate)) {
                if (m.getParameterCount() == 0 && m.getReturnType() != void.class) {
                    try {
                        return m.invoke(null);
                    } catch (IllegalAccessException ex) {
                        throw new IllegalStateException("cannot call " + signature(m), ex);
                    } catch (InvocationTargetException ex) {
                        throw new IllegalStateException(signature(m) + " failed: " + ex.getCause(), ex.getCause());
                    }
                }
            }
        }
        return CuScope.NOT_FOUND;
    }

    /**
     * @param method a method
     * @return a readable signature, like {@code splitWordsList(String) : List<String>}
     */
    public static String signature(Method method) {
        return method.getName() + "(" + Arrays.stream(method.getGenericParameterTypes())
            .map(t -> shortType(t.getTypeName())).collect(Collectors.joining(", ")) + ") : "
            + shortType(method.getGenericReturnType().getTypeName());
    }

    private static String shortType(String typeName) {
        return typeName.replaceAll("(?:[a-z_][\\w]*\\.)+", "");
    }

    /**
     * @param wanted a name that was not found
     * @param names  the names that exist
     * @return up to three close names, for "did you mean ...?"
     */
    public static List<String> suggest(String wanted, Collection<String> names) {
        LevenshteinDistance distance = LevenshteinDistance.getDefaultInstance();
        Map<String, Integer> scored = new LinkedHashMap<>();
        String lower = wanted.toLowerCase();
        for (String name : names) {
            String candidate = name.toLowerCase();
            int d = distance.apply(lower, candidate);
            if (d <= Math.max(2, wanted.length() / 3) || candidate.contains(lower) || lower.contains(candidate)) {
                scored.put(name, d);
            }
        }
        return scored.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(3)
            .map(Map.Entry::getKey).toList();
    }
}
