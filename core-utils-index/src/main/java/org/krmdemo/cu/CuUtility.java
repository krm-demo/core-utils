package org.krmdemo.cu;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a utility class whose public static methods become available in templates through
 * one variable, {@code cu}, with no class names in the template:
 * <pre>
 * &#64;CuUtility("text")                     // namespace: cu.text
 * public final class TextUtils {
 *     public static String slug(String title) { ... }
 * }
 * </pre>
 * and then in a Thymeleaf template of <b>th-tool</b>:
 * <pre>{@code
 *   [(${ cu.slug(page.title) })]           <- flat: every method is right on "cu"
 *   [(${ cu.text.slug(page.title) })]      <- through the namespace, when two utilities share a name
 * }</pre>
 * <p>
 * The annotation is read <b>at compile time only</b>: the annotation processor {@link CuUtilityProcessor}
 * (in the same jar) writes the class into the index {@value CuIndex#RESOURCE}, and the tool reads that index
 * at run time ({@link CuIndex#load(ClassLoader)}). So the annotation needs no run-time dependency, and the
 * tool never scans the class path. Gradle:
 * <pre>{@code
 *   compileOnly("io.github.krm-demo:core-utils-index:<version>")
 *   annotationProcessor("io.github.krm-demo:core-utils-index:<version>")
 * }</pre>
 * A class from a library you cannot annotate is registered with the command-line option
 * {@code --cu <class-name>} of <b>th-tool</b>, or with a line in your own {@value CuIndex#RESOURCE}.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface CuUtility {

    /**
     * @return the name of the namespace in {@code cu} ({@code cu.<name>.method(...)});
     * the simple name of the class when empty
     */
    String value() default "";

    /**
     * @return {@code true} (the default) to put every public static method right on {@code cu}
     * ({@code cu.method(...)}), {@code false} to keep them only inside the namespace
     */
    boolean flat() default true;
}
