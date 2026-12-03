package org.krmdemo.cu;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Registers utility classes for the template variable {@code cu}: their public static methods become callable
 * in templates with no class names, {@code cu.slug(page.title)}.
 * <p>
 * On your own (or our internal) utility class:
 * <pre>
 * &#64;CU                                    // cu.slug(...), and cu.TextUtils.slug(...)
 * public final class TextUtils {
 *     public static String slug(String title) { ... }
 * }
 * </pre>
 * External classes you cannot annotate, on any class or in {@code package-info.java}:
 * <pre>
 * &#64;CU(include = { com.google.common.base.Strings.class, org.jsoup.Jsoup.class })
 * package com.acme.site;
 * </pre>
 * <p>
 * Resolution: {@code cu.name(...)} finds a method in any registered class, the methods of
 * {@link #flat() flat} classes first; a namespace ({@code cu.TextUtils.slug(...)}) is needed only to pick one
 * class when two have the same method.
 * <p>
 * The annotation is read at compile time only: {@link CuProcessor} (in the same jar) writes the classes into the
 * index {@value CuIndex#RESOURCE}, which the tool reads at run time ({@link CuIndex#load(ClassLoader)}).
 * So there is no run-time dependency, and the class path is never scanned. Gradle:
 * <pre>
 *   compileOnly("io.github.krm-demo:core-utils-index:&lt;version&gt;")
 *   annotationProcessor("io.github.krm-demo:core-utils-index:&lt;version&gt;")
 * </pre>
 * Without annotations: the command-line option {@code --cu [name=]class} of th-tool, or a line in your own
 * {@value CuIndex#RESOURCE}.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.PACKAGE})
public @interface CU {

    /**
     * @return the namespace of the annotated class in {@code cu} ({@code cu.<name>.method(...)});
     * its simple name when empty
     */
    String value() default "";

    /**
     * @return {@code true} (the default): the methods of the annotated class come first when {@code cu.name(...)}
     * is resolved; {@code false}: after them (like the classes of {@link #include()})
     */
    boolean flat() default true;

    /**
     * @return external classes to register too, each as a namespace under its simple name; their methods are
     * resolved after those of flat classes
     */
    Class<?>[] include() default {};
}
