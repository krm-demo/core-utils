package org.krmdemo.thtool.helpers;

import org.krmdemo.core.time.CoreDateTimeUtils;
import org.krmdemo.core.time.DateTimeParts;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.ThymeleafToolCtx;

import org.krmdemo.cu.CuIndex;
import org.krmdemo.thtool.cu.CuNamespace;
import org.krmdemo.thtool.cu.CuOgnl;
import org.krmdemo.thtool.cu.CuRegistry;
import org.krmdemo.thtool.cu.CuRuntime;
import org.krmdemo.thtool.cu.CuScope;

import java.io.File;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * The template variable {@code cu}: <b>one name for every registered utility method</b>, plus the environment,
 * the system properties and the runtime. The rest of the variable names belong to the user.
 * <pre>{@code
 *   [(${ cu.splitWordsList('a b c') })]             any public static method of a registered utility class
 *   [(${ cu.Strings.splitWordsList('a b') })]   the same through its namespace (when two utilities clash)
 *   [(${ cu.capitalize('hello') })]                 any registered class, JDK and Apache Commons included
 *   [(${ cu.StringUtils.capitalize('hello') })]     the same, choosing the class explicitly
 *   [(${ cu.env.HOME })]  [(${ cu.env('BUILD_ID', 'local') })]    environment variables
 *   [(${ cu.sys['java.version'] })]                 system properties
 *   [(${ cu.rt.javaVersion })]  [(${ cu.rt.ci })]   runtime of the process (see CuRuntime)
 *   [(${ cu.now })]                                 the current instant
 *   [(${ cu.help })]                                every function with its signature
 * }</pre>
 * Utility classes are registered with {@link org.krmdemo.cu.CU @CU} (an annotation processor writes
 * them into {@value CuIndex#RESOURCE}), with a hand-written line in that index, or with {@code --cu <class>}
 * on the command line. See {@link CuRegistry} for the rules, and {@link CuOgnl} for how the calls reach them.
 */
public class CoreUtilsHelper implements CuScope {

    static {
        CuOgnl.install(CoreUtilsHelper.class);
    }

    /**
     * The name of <b>{@code th-tool}</b>-variable for helper-object {@link CoreUtilsHelper}
     */
    public static final String VAR_NAME__HELPER = "cu";

    private static final List<String> OWN_NAMES = List.of(
        "env", "env(name, default)", "sys", "sys(name, default)", "rt", "now", "help", "which(name)",
        "json(obj)", "yaml(obj)", "light", "dark", "dateTimeParts(isoInstant)");

    private final CuRegistry registry;

    /**
     * A helper with every utility class of the {@link Thread#getContextClassLoader() context class loader}.
     */
    public CoreUtilsHelper() {
        this(CuRegistry.discover(classLoader()));
    }

    /**
     * @param registry the utility classes to expose
     */
    public CoreUtilsHelper(CuRegistry registry) {
        this.registry = registry;
    }

    private static ClassLoader classLoader() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return loader != null ? loader : CoreUtilsHelper.class.getClassLoader();
    }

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

    /**
     * @return the utility classes behind this {@code cu} (to add more with {@link CuRegistry#add(String, ClassLoader)})
     */
    public CuRegistry registry() {
        return registry;
    }

    // ------------------------------------------------------------------------------- CuScope ----

    @Override
    public List<Method> cuMethods(String name) {
        return registry.methods(name);
    }

    @Override
    public Object cuProperty(String name) {
        CuNamespace namespace = registry.namespace(name);
        if (namespace != null) {
            return namespace;
        }
        return CuRegistry.callNoArgs(registry::methods, name);
    }

    @Override
    public Set<String> cuNames() {
        Set<String> names = new TreeSet<>(registry.names());
        OWN_NAMES.forEach(n -> names.add(n.replaceAll("\\(.*", "")));
        return names;
    }

    @Override
    public String cuPath() {
        return VAR_NAME__HELPER;
    }

    // ------------------------------------------------------------------ environment, runtime ----

    /**
     * @return the environment variables: {@code ${cu.env.HOME}}, {@code ${cu.env['GITHUB_SHA']}}
     */
    public Map<String, String> getEnv() {
        // on Windows the names do not depend on case (Path is PATH), as in System.getenv(name)
        TreeMap<String, String> env = File.separatorChar == '\\'
            ? new TreeMap<>(String.CASE_INSENSITIVE_ORDER) : new TreeMap<>();
        env.putAll(System.getenv());
        return env;
    }

    /**
     * @param name         the name of an environment variable
     * @param defaultValue the value when the variable is not set or blank
     * @return {@code ${cu.env('BUILD_ID', 'local')}}
     */
    public String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    /**
     * @return the system properties: {@code ${cu.sys['java.version']}}
     */
    public Map<String, String> getSys() {
        Map<String, String> props = new TreeMap<>();
        System.getProperties().forEach((k, v) -> props.put(String.valueOf(k), String.valueOf(v)));
        return props;
    }

    /**
     * @param name         the name of a system property
     * @param defaultValue the value when the property is not set
     * @return {@code ${cu.sys('site.target', 'gh-pages')}}
     */
    public String sys(String name, String defaultValue) {
        return System.getProperty(name, defaultValue);
    }

    /**
     * @return the runtime of th-tool: {@code ${cu.rt.javaVersion}}, {@code ${cu.rt.ci}}
     */
    public CuRuntime getRt() {
        return CuRuntime.current();
    }

    /**
     * @return the current instant: {@code ${cu.now}}
     */
    public Instant getNow() {
        return Instant.now();
    }

    /**
     * @param name a function or namespace name
     * @return where {@code cu.name(...)} resolves: {@code th-tool eval "cu.which('capitalize')"}
     */
    public String which(String name) {
        return registry.which(name);
    }

    /**
     * @return every function of {@code cu} with its signature: {@code th-tool eval cu.help}
     */
    public String getHelp() {
        return registry.help(OWN_NAMES);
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
     * @return {@link CuDump#json(Object)}
     */
    public CuDump json(Object value) {
        return CuDump.json(value);
    }

    /**
     * A YAML-dump to render in a template, like {@code [(${cu.yaml(data).html()})]}.
     *
     * @param value object to dump
     * @return {@link CuDump#yaml(Object)}
     */
    public CuDump yaml(Object value) {
        return CuDump.yaml(value);
    }

    /**
     * @return {@link DumpTheme#LIGHT}
     */
    public DumpTheme getLight() {
        return DumpTheme.LIGHT;
    }

    /**
     * @return {@link DumpTheme#DARK}
     */
    public DumpTheme getDark() {
        return DumpTheme.DARK;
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
