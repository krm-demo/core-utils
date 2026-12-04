package org.krmdemo.cu;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;

/**
 * The index of utility classes for the template variable {@code cu}: the resource {@value #RESOURCE}
 * in any jar or directory of the class path. {@link CuProcessor} writes it from {@link CU}
 * annotations; it can also be written by hand. One class per line:
 * <pre>
 * # class name                           namespace   mode
 * org.krmdemo.core.text.CuStrings      CuStrings flat
 * org.apache.commons.lang3.StringUtils   StringUtils nested
 * </pre>
 * The namespace and the mode are optional (the simple class name and {@code flat}).
 * This is the same idea as <a href="https://github.com/atteo/classindex">ClassIndex</a> and
 * {@link java.util.ServiceLoader}, but for classes with static methods only: nothing is instantiated,
 * no interface is needed, and the index has no run-time dependency besides the JDK.
 */
public final class CuIndex {

    /** The path of the index resource in a jar or a class directory. */
    public static final String RESOURCE = "META-INF/cu/utilities";

    /**
     * One line of the index.
     *
     * @param className the binary name of the class ({@code a.b.Outer$Inner} for a nested class)
     * @param namespace the name of the namespace in {@code cu}
     * @param flat      whether the methods are also available right on {@code cu}
     * @param origin    where the line comes from (for messages)
     */
    public record Entry(String className, String namespace, boolean flat, String origin) {

        /** @return the line of the index for this entry (without {@link #origin}) */
        public String toLine() {
            return className + " " + namespace + " " + (flat ? "flat" : "nested");
        }
    }

    private CuIndex() {
    }

    /**
     * Reads every {@value #RESOURCE} visible to the class loader, in class path order.
     *
     * @param classLoader the class loader to look in
     * @return all entries (an entry may appear more than once, when two jars list the same class)
     */
    public static List<Entry> load(ClassLoader classLoader) {
        Objects.requireNonNull(classLoader, "classLoader");
        List<Entry> entries = new ArrayList<>();
        try {
            for (URL url : Collections.list(resources(classLoader))) {
                try (InputStream in = url.openStream()) {
                    entries.addAll(parse(in, url.toString()));
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("cannot read " + RESOURCE, ex);
        }
        return entries;
    }

    private static Enumeration<URL> resources(ClassLoader classLoader) throws IOException {
        return classLoader.getResources(RESOURCE);
    }

    /**
     * @param in     the content of an index
     * @param origin where the content comes from (for messages)
     * @return the entries of the index, in their order
     * @throws IOException when the stream cannot be read
     */
    public static List<Entry> parse(InputStream in, String origin) throws IOException {
        List<Entry> entries = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        int lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            Entry entry = parseLine(line, origin + ":" + lineNumber);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return entries;
    }

    /**
     * @param line   one line of an index
     * @param origin where the line comes from (for messages)
     * @return the entry, or {@code null} for an empty line or a comment
     * @throws IllegalArgumentException when the line is malformed
     */
    public static Entry parseLine(String line, String origin) {
        int hash = line.indexOf('#');
        String content = (hash >= 0 ? line.substring(0, hash) : line).strip();
        if (content.isEmpty()) {
            return null;
        }
        String[] parts = content.split("\\s+");
        if (parts.length > 3) {
            throw new IllegalArgumentException(origin + ": expected '<class> [namespace] [flat|nested]', got '" + content + "'");
        }
        String className = parts[0];
        String namespace = parts.length > 1 ? parts[1] : namespaceOf(className);
        boolean flat = true;
        if (parts.length > 2) {
            switch (parts[2]) {
                case "flat" -> flat = true;
                case "nested" -> flat = false;
                default -> throw new IllegalArgumentException(
                    origin + ": the mode must be 'flat' or 'nested', got '" + parts[2] + "'");
            }
        }
        if (!isName(namespace)) {
            throw new IllegalArgumentException(origin + ": '" + namespace + "' is not a valid namespace name");
        }
        return new Entry(className, namespace, flat, origin);
    }

    /**
     * @param className a binary class name
     * @return the simple name ({@code Inner} for {@code a.b.Outer$Inner})
     */
    public static String simpleName(String className) {
        String name = className.substring(className.lastIndexOf('.') + 1);
        return name.substring(name.lastIndexOf('$') + 1);
    }

    /**
     * The default namespace of a class in {@code cu}: its simple name without the {@code Cu} prefix that
     * core-utils puts on its entry points ({@code CuStrings} is {@code cu.Strings}, {@code CuPlot} is
     * {@code cu.Plot}), so templates read the same as the domain they work on.
     *
     * @param className a binary class name
     * @return the namespace name
     */
    public static String namespaceOf(String className) {
        String name = simpleName(className);
        return name.length() > 2 && name.startsWith("Cu") && Character.isUpperCase(name.charAt(2)) ? name.substring(2) : name;
    }

    /**
     * @param name a candidate namespace name
     * @return whether it can be used as {@code cu.<name>} in an expression
     */
    public static boolean isName(String name) {
        if (name == null || name.isEmpty() || !Character.isJavaIdentifierStart(name.charAt(0))) {
            return false;
        }
        return name.chars().allMatch(Character::isJavaIdentifierPart);
    }
}
