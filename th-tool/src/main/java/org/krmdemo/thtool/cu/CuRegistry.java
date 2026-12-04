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
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * All utility classes behind the template variable {@code cu}, collected from
 * <ul>
 *     <li>the index {@value CuIndex#RESOURCE} of every jar on the class path (written by the annotation
 *         processor from {@link org.krmdemo.cu.CU @CU}, or by hand), and</li>
 *     <li>classes added explicitly ({@link #add(String, ClassLoader)}, the {@code --cu} option of th-tool).</li>
 * </ul>
 * <b>How {@code cu.name(...)} is resolved</b> (the namespace is optional):
 * <ol>
 *     <li>methods of "flat" classes (your own and core-utils {@code @CU} classes) come first, in class path order,
 *         so the classes of your project (earlier on the class path) can override those of a library,</li>
 *     <li>then methods of "nested" classes (the JDK, Apache Commons, {@code @CU(include = ...)}),
 *         in the order of registration;</li>
 *     <li>among them the template engine picks the overload that fits the arguments best, like Java does;
 *         when two have exactly the same parameters, the earlier one wins
 *         ({@code cu.which('name')} shows the order, {@code cu.StringUtils.name(...)} forces a class).</li>
 * </ol>
 */
@Slf4j
public final class CuRegistry {

    private final List<CuNamespace> ordered = new ArrayList<>();
    private final Map<String, CuNamespace> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String, List<Method>> primary = new TreeMap<>();
    private final Map<String, List<Method>> fallback = new TreeMap<>();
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
     * {@code com.acme.TextUtils} (its methods come first) or {@code text=com.acme.TextUtils}
     * (a namespace {@code cu.text} whose methods are found after the flat ones).
     *
     * @param spec        {@code <class>} or {@code <namespace>=<class>}
     * @param classLoader the class loader of the class
     * @return this registry
     */
    public CuRegistry add(String spec, ClassLoader classLoader) {
        int eq = spec.indexOf('=');
        String className = (eq < 0 ? spec : spec.substring(eq + 1)).strip();
        String name = eq < 0 ? CuIndex.namespaceOf(className) : spec.substring(0, eq).strip();
        if (!CuIndex.isName(name)) {
            throw new IllegalArgumentException("--cu '" + spec + "': '" + name + "' is not a valid namespace name");
        }
        try {
            return add(Class.forName(className, false, classLoader), name, eq < 0);
        } catch (ClassNotFoundException ex) {
            throw new IllegalArgumentException("--cu '" + spec + "': class '" + className
                + "' is not on the class path (check the spelling, and that its jar is on the class path)", ex);
        }
    }

    /**
     * @param type  a utility class
     * @param name  its namespace in {@code cu}
     * @param flat  {@code true}: its methods come first; {@code false}: after the flat ones
     * @return this registry
     */
    public synchronized CuRegistry add(Class<?> type, String name, boolean flat) {
        CuNamespace existing = ordered.stream().filter(ns -> ns.type() == type).findFirst().orElse(null);
        if (existing != null) {
            if (!byName.containsKey(name)) {   // one more name for the same class: --cu fmt=java.time.format.DateTimeFormatter
                byName.put(name, new CuNamespace(name, type, existing.flat(), existing.methods()));
            }
            return this;
        }
        if (byName.containsKey(name)) {
            warn("cu.%s is %s already, so %s is not added", name, byName.get(name).type().getName(), type.getName());
            return this;
        }
        Map<String, List<Method>> methods = new TreeMap<>();
        Arrays.stream(type.getMethods())
            .filter(m -> Modifier.isStatic(m.getModifiers()) && !m.isSynthetic() && !m.isBridge())
            .sorted(Comparator.comparing(Method::getName).thenComparing(Method::getParameterCount)
                .thenComparing(CuRegistry::signature))
            .forEach(m -> methods.computeIfAbsent(m.getName(), k -> new ArrayList<>()).add(m));
        methods.replaceAll((k, v) -> List.copyOf(v));
        CuNamespace namespace = new CuNamespace(name, type, flat, Collections.unmodifiableMap(methods));
        ordered.add(namespace);
        byName.put(name, namespace);
        methods.values().stream().flatMap(List::stream).forEach(m -> addResolvable(m, flat));
        log.debug("cu.{} = {} ({} methods, flat={})", name, type.getName(), methods.size(), flat);
        return this;
    }

    private void addResolvable(Method method, boolean flat) {
        for (Method existing : methods(method.getName())) {
            if (Arrays.equals(existing.getParameterTypes(), method.getParameterTypes())) {
                if (flat) {
                    warn("cu.%s resolves to %s, so the one of %s is reachable only as cu.%s.%s(...)",
                        signature(method), existing.getDeclaringClass().getSimpleName(),
                        method.getDeclaringClass().getSimpleName(), method.getDeclaringClass().getSimpleName(),
                        method.getName());
                }
                return;
            }
        }
        (flat ? primary : fallback).computeIfAbsent(method.getName(), k -> new ArrayList<>()).add(method);
    }

    private void warn(String format, Object... args) {
        String message = String.format(format, args);
        warnings.add(message);
        log.warn(message);
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @param name a method name
     * @return every method {@code cu.name(...)} can resolve to, in priority order (flat first, then nested)
     */
    public List<Method> methods(String name) {
        List<Method> first = primary.getOrDefault(name, List.of());
        List<Method> second = fallback.getOrDefault(name, List.of());
        if (second.isEmpty()) {
            return first;
        }
        List<Method> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    /**
     * @param name a namespace name (case-insensitive)
     * @return the namespace, or {@code null}
     */
    public CuNamespace namespace(String name) {
        return byName.get(name);
    }

    /**
     * @return the namespaces in the order of registration
     */
    public List<CuNamespace> namespaces() {
        return Collections.unmodifiableList(ordered);
    }

    /**
     * @return the names of all methods that {@code cu.name(...)} resolves, and of all namespaces
     */
    public Set<String> names() {
        Set<String> names = new TreeSet<>(primary.keySet());
        names.addAll(fallback.keySet());
        names.addAll(byName.keySet());
        return names;
    }

    /**
     * @return what was skipped while collecting (name clashes, missing classes)
     */
    public List<String> warnings() {
        return Collections.unmodifiableList(warnings);
    }

    /**
     * @param name a method or namespace name
     * @return where {@code cu.name(...)} can go, in priority order, and the namespaces it shadows
     */
    public String which(String name) {
        List<Method> resolvable = methods(name);
        if (resolvable.isEmpty() && byName.containsKey(name)) {
            return "cu." + name + " is the namespace of " + byName.get(name).type().getName() + "\n";
        }
        if (resolvable.isEmpty()) {
            List<String> similar = suggest(name, names());
            return "cu." + name + " is not defined"
                + (similar.isEmpty() ? "" : " - did you mean " + String.join(" or ", similar) + "?") + "\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("cu.").append(name).append("(...) picks by the arguments one of (earlier wins a tie):\n");
        resolvable.forEach(m -> sb.append("  ").append(where(m)).append(signature(m)).append('\n'));
        List<String> others = ordered.stream()
            .filter(ns -> ns.cuMethods(name).stream().anyMatch(m -> !resolvable.contains(m)))
            .map(ns -> ns.cuPath() + "." + name + "(...)").toList();
        if (!others.isEmpty()) {
            sb.append("shadowed, reachable through the namespace: ").append(String.join(", ", others)).append('\n');
        }
        return sb.toString();
    }

    /**
     * @param ownNames the names that {@code cu} has by itself (env, sys, rt, ...)
     * @return the full help: own names, every namespace and every method with its signature
     */
    public String help(Collection<String> ownNames) {
        StringBuilder sb = new StringBuilder();
        sb.append("cu: ").append(primary.size() + fallback.size()).append(" function names from ")
            .append(ordered.size()).append(" utility classes\n")
            .append("  cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;\n")
            .append("  cu.which('name') shows where a name resolves\n");
        sb.append("  built-in: ").append(String.join(", ", ownNames)).append('\n');
        sb.append("  namespaces: ").append(ordered.stream().map(CuNamespace::name)
            .collect(Collectors.joining(", "))).append("\n\n");
        ordered.forEach(ns -> sb.append(ns).append('\n'));
        warnings.forEach(w -> sb.append("! ").append(w).append('\n'));
        return sb.toString();
    }

    // --------------------------------------------------------------------------------------------

    /**
     * Calls a static method without arguments as a property: {@code cu.systemZoneOffset}, or {@code cu.answer}
     * for {@code getAnswer()}.
     *
     * @param methods where to look for methods by name
     * @param name    the property name
     * @return the result, or {@link CuScope#NOT_FOUND}
     */
    public static Object callNoArgs(Function<String, List<Method>> methods, String name) {
        String getter = name.isEmpty() ? name : "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (String candidate : List.of(name, getter)) {
            for (Method m : methods.apply(candidate)) {
                if (m.getParameterCount() == 0 && m.getReturnType() != void.class) {
                    try {
                        return m.invoke(null);
                    } catch (IllegalAccessException ex) {
                        throw CuException.failed(m, ex);
                    } catch (InvocationTargetException ex) {
                        throw CuException.failed(m, ex.getCause());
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

    /**
     * @param method a method
     * @return its class as a prefix, like {@code StringUtils.}
     */
    public static String where(Method method) {
        return method.getDeclaringClass().getSimpleName() + ".";
    }

    private static String shortType(String typeName) {
        return typeName.replaceAll("(?:[a-z_][\\w]*\\.)+", "");
    }

    /**
     * @param wanted a name that was not found
     * @param names  the names that exist
     * @return up to three close names, best first, for "did you mean ...?"
     */
    public static List<String> suggest(String wanted, Collection<String> names) {
        if (wanted == null || wanted.isEmpty()) {
            return List.of();
        }
        LevenshteinDistance distance = LevenshteinDistance.getDefaultInstance();
        Map<String, Integer> close = new LinkedHashMap<>();
        Map<String, Integer> containing = new LinkedHashMap<>();
        String lower = wanted.toLowerCase();
        for (String name : names) {
            String candidate = name.toLowerCase();
            int d = distance.apply(lower, candidate);
            if (d <= Math.max(2, wanted.length() / 3)) {
                close.put(name, d);
            } else if (lower.length() >= 4 && (candidate.contains(lower) || lower.contains(candidate))) {
                containing.put(name, d);
            }
        }
        // only the nearest ones: a clear best match is not buried among weaker ones
        Map<String, Integer> scored = close.isEmpty() ? containing : close;
        int best = scored.values().stream().min(Integer::compare).orElse(0);
        return scored.entrySet().stream().filter(e -> e.getValue() <= best + 1)
            .sorted(Map.Entry.comparingByValue()).limit(3)
            .map(Map.Entry::getKey).toList();
    }
}
