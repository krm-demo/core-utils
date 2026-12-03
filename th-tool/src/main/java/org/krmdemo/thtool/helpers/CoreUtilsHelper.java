package org.krmdemo.thtool.helpers;

import org.krmdemo.core.time.CoreDateTimeUtils;
import org.krmdemo.core.time.DateTimeParts;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.core.dump.Dump;
import org.krmdemo.core.dump.Theme;
import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * This class represents a <b>{@code th-tool}</b>-helper that is a delegate to utility-classes of <b>core-utils</b>-library.
 * The properties of this helper are available from <b>{@code th-tool}</b>-templates by name {@code cu}.
 * <hr/>
 * TODO: think about automatic registration and delegation either via <a href="https://asm.ow2.io/">ASM</a>-library<br/>
 * TODO: or via automatic interface generation using annotation-processor like <a href="https://projectlombok.org/">Lombok</a> does.
 * <hr/>
 * TODO: think of using the custom Thymeleaf-Dialect instead of registering the variable in Thymeleaf-Context
 *
 * @see <a href="https://github.com/adityasolge93/G3CodeGenerator">
 *     (GitHub) G3CodeGenerator
 * </a>
 * @see <a href="https://www.baeldung.com/java-annotation-processing-builder">
 *     (Baeldung) Java Annotation Processing and <i>Creating a Builder</i>
 * </a>
 * @see <a href="https://github.com/thymeleaf/thymeleaf-extras-java8time/tree/3.0-master">
 *     (GitHub) Thymeleaf - Module for Java 8 Time API <br/><small>an example of the custom Thymeleaf-Dialect</small>
 * </a>
 */
public class CoreUtilsHelper {

    /**
     * The name of <b>{@code th-tool}</b>-variable for helper-object {@link CoreUtilsHelper}
     */
    public static final String VAR_NAME__HELPER = "cu";

    /**
     * A factory-method that returns an instance of {@link CoreUtilsHelper}
     * that was previously registered with {@link #register(ThymeleafToolCtx)}.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to wrap
     * @return an instance of {@link CoreUtilsHelper} for access from other helpers
     */
    public static CoreUtilsHelper fromCtx(ThymeleafToolCtx ttCtx) {
        CoreUtilsHelper helper = ttCtx.typedVar(VAR_NAME__HELPER, CoreUtilsHelper.class);
        if (helper == null) {
            register(ttCtx);
            helper = ttCtx.typedVar(VAR_NAME__HELPER, CoreUtilsHelper.class);
        }
        return helper;
    }

    /**
     * Context-registering method of functional type {@link Consumer Consumer&lt;ThymeleafToolCtx&gt;}.
     * Should be used when initializing the instance of {@link ThymeleafTool},
     * which allows to decouple the dependencies between <b>{@code th-tool}</b> and helper-objects.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new CoreUtilsHelper());
    }

    // --------------------------------------------------------------------------------------------

    /**
     * Delegates to {@link DumpUtils#dumpAsJsonTxt(Object)}
     *
     * @param objToDump object to dump with default highlighting
     * @return JSON-representation of an object in text-format as {@link String}
     */
    public String dumpAsJsonTxt(Object objToDump) {
        return DumpUtils.dumpAsJsonTxt(objToDump);
    }

    /**
     * Delegates to {@link DumpUtils#dumpAsYamlTxt(Object)}
     *
     * @param objToDump object to dump
     * @return YAML-representation of an object in text-format as {@link String}
     */
    public String dumpAsYamlTxt(Object objToDump) {
        return DumpUtils.dumpAsYamlTxt(objToDump);
    }

    /**
     * A JSON-dump to render in a template, like {@code [(${cu.json(data).html()})]}
     * or {@code [(${cu.json(data).theme(cu.dark).terminal('$ cat data.json').svg()})]}.
     *
     * @param value object to dump
     * @return {@link Dump#json(Object)}
     */
    public Dump json(Object value) {
        return Dump.json(value);
    }

    /**
     * A YAML-dump to render in a template, like {@code [(${cu.yaml(data).html()})]}.
     *
     * @param value object to dump
     * @return {@link Dump#yaml(Object)}
     */
    public Dump yaml(Object value) {
        return Dump.yaml(value);
    }

    /**
     * @return {@link Theme#LIGHT}
     */
    public Theme getLight() {
        return Theme.LIGHT;
    }

    /**
     * @return {@link Theme#DARK}
     */
    public Theme getDark() {
        return Theme.DARK;
    }

    /**
     * Transform the string-representation of {@link Instant}
     * in {@link DateTimeFormatter#ISO_INSTANT ISO_INSTANT}-format
     * into {@link DateTimeParts}
     *
     * @param instantStr string-representation of {@link Instant} in format like {@code 2007-12-03T10:15:30.00Z}.
     * @return the instance of {@link DateTimeParts}
     *
     * @see Instant#parse(CharSequence)
     */
    public DateTimeParts dateTimeParts(String instantStr) {
        return CoreDateTimeUtils.parseIsoInstant(instantStr);
    }
}
