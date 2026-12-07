package org.krmdemo.thtool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeType;
import lombok.extern.slf4j.Slf4j;
import org.thymeleaf.context.AbstractContext;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;
import static org.krmdemo.core.json.CuJson.jsonArrFromFile;
import static org.krmdemo.core.json.CuJson.jsonArrFromResource;
import static org.krmdemo.core.json.CuJson.jsonObjFromFile;
import static org.krmdemo.core.json.CuJson.jsonObjFromResource;
import static org.krmdemo.core.json.CuJson.jsonTreeFromFile;
import static org.krmdemo.core.json.CuJson.jsonTreeFromResource;
import static org.krmdemo.core.io.CuProperties.propsMapFromFile;
import static org.krmdemo.core.io.CuProperties.propsMapResource;

/**
 * This class represents the context of {@link ThymeleafTool}, which holds the variables
 * that are available later in <a href="https://www.thymeleaf.org/">Thymeleaf</a>-templates.
 * <hr/>
 * The variables could be loaded in following way:<ul>
 *     <li>using {@link #processVarFilePair} from a file for individual variable</li>
 *     <li>using {@link #processVarResourcePair} from a classpath-resource for individual variable</li>
 *     <li>using {@link #processDirectory} from a directory of files for multiple variables</li>
 *     <li>using the inherited API like {@link #setVariable(String, Object)}</li>
 * </ul>
 */
@Slf4j
public class ThymeleafToolCtx extends AbstractContext {

    /**
     * The default directory for <b>{@code th-tool}</b> var-files.
     */
    public static final String DEFAULT_VARS_DIR = "site/th-vars";

    /**
     * The same as {@link #DEFAULT_VARS_DIR} but of type {@link File}
     */
    public static final File DEFAULT_VARS_DIR__AS_FILE = new File(DEFAULT_VARS_DIR);

    // --------------------------------------------------------------------------------------------

    /**
     * A built-in helper to access some variables in thread-safe way from other helpers.
     * <hr/>
     * It's available in th-templates by the name {@code tth}, but in most cases
     * it could be used in other helper to realize what exactly template is processing now.
     * In the future, it could also be used to improve and clarify handling the errors.
     */
    public class Helper {
        public static final String VAR_NAME__HELPER = "tth";
        private final ThreadLocal<File> inputDir = new ThreadLocal<>();
        private final ThreadLocal<File> inputFile = new ThreadLocal<>();

        private Helper() {
            //following line causes the warning "... possible 'this' escape before subclass ..."
            setVariable(VAR_NAME__HELPER, this);
        }

        public File getInputDir() {
            return this.inputDir.get();
        }

        public void setInputDir(File dir) {
            this.inputDir.set(dir);
        }

        public File getInputFile() {
            return this.inputFile.get();
        }

        public void setInputFile(File file) {
            this.inputFile.set(file);
        }

        /**
         * @param name a file name, like {@code euler.svg}
         * @return its path next to the input file, for a fragment: {@code ~{${tth.sibling('euler.svg')} :: euler}}
         */
        public String sibling(String name) {
            File file = getInputFile();
            File dir = file == null ? getInputDir() : file.getAbsoluteFile().getParentFile();
            return dir == null ? name : new File(dir, name).getPath();
        }

        /**
         * @return the language of the input file after its name, {@code euler.ru.svg} - "ru", or {@code null}
         * ({@code euler.svg}): one template, a file per language ({@code th:replace} of the template's fragment)
         */
        public String getInputLang() {
            File file = getInputFile();
            java.util.regex.Matcher m = file == null ? null
                : java.util.regex.Pattern.compile(".+\\.([a-z]{2})\\.[^.]+").matcher(file.getName());
            return m != null && m.matches() ? m.group(1) : null;
        }

        public boolean isInputFileAvailable() {
            return getInputFile() != null;
        }

        public String getThreadName() {
            return Thread.currentThread().getName();
        }

        @Override
        public String toString() {
            return dumpAsJsonTxt(this);
        }
    }

    private final Helper thToolHelper = new Helper();

    /**
     * @return the instance of thread-safe internal helper (the same as {@code [[${ tth }]]} in th-template)
     */
    public Helper getThToolHelper() {
        return thToolHelper;
    }

    // --------------------------------------------------------------------------------------------

    /**
     * The same as {@link #typedVar(String, Class, Object)}, but casting to {@link Map Map&lt;String,Object&gt;}
     * and returning {@link Collections#emptyMap() empty map}, if such variable does not exist.
     *
     * @param varName the name of <b>{@code th-tool}</b>-variable
     * @return the value of variable {@code varName} as {@link Map Map&lt;String,Object&gt;} or
     * {@link Collections#emptyMap() empty map} if such variable does not exist
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> propsVar(String varName) {
        return (Map<String, Object>)typedVar(varName, Map.class, Collections.emptyMap());
    }

    /**
     * The same as {@link #typedVar(String, Class)}, but returning {@code defaultValue}
     * if the variable withh name {@code varName} does not exist in this context.
     *
     * @param varName the name of <b>{@code th-tool}</b>-variable
     * @param varClass the class to cast the value of variable to
     * @param defaultValue the default value to return if variable does not exist
     * @return the value of variable {@code varName} of type {@code varClass}
     * @param <T> the type to cast the variable to
     */
    public <T> T typedVar(String varName, Class<T> varClass, T defaultValue) {
        T typedVarObj = typedVar(varName, varClass);
        return typedVarObj == null ? defaultValue : typedVarObj;
    }

    /**
     * Getting the value of <b>{@code th-tool}</b>-variable in this context with casting it to proper type
     *
     * @param varName the name of <b>{@code th-tool}</b>-variable
     * @param varClass the class to cast the value of variable to
     * @return the value of variable {@code varName} of type {@code varClass}
     * @param <T> the type to cast the variable to
     */
    @SuppressWarnings("unchecked")
    public <T> T typedVar(String varName, Class<T> varClass) {
        Object varObj = getVariable(varName);
        if (varObj == null) {
            return null;
        } else if (varClass.isAssignableFrom(varObj.getClass())){
            return (T)varObj;
        } else {
            throw new IllegalStateException(String.format(
                "Context variable '%s' of type '%s' is not an instance of class %s'",
                varName, varObj.getClass(), varClass
            ));
        }
    }

    /**
     * Creating the variable in <b>{@code th-tool}</b>-context, whose name corresponds to the left side
     * of assignment-expression and whose value corresponds to the content of the file,
     * whose path in the local file-system is on the right side of assignment-expression
     * of form {@code varName=path/to/file}.
     * <hr/>
     * The extension of file must be either {@code .json} or {@code .properties}
     * and the content of the file will be processed according to that extension.
     * Anything else is a {@link ThToolException}, with the same message as the command line prints.
     *
     * @param varFilePair assignment-expression of form {@code varName=path/to/file}
     * @see ThymeleafTool#varFilePairs
     */
    public void processVarFilePair(String varFilePair) {
        logInfo("- processing the var-file pair '%s' ", varFilePair);
        Matcher stdin = PATTERN__VAR_STDIN.matcher(varFilePair);
        if (stdin.matches()) {
            if (stdinTaken) {
                throw ThToolException.usage("--var-file " + varFilePair + ": the standard input is read only once",
                    "one --var-file NAME=- per command");
            }
            stdinTaken = true;
            String content;
            try {
                content = new String(System.in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException ex) {
                throw new ThToolException("--var-file " + varFilePair + ": cannot read the standard input: "
                    + ex.getMessage(), null);
            }
            setVariable(stdin.group("varName"), ThToolData.read(ThToolData.detect(content), content,
                "--var-file " + varFilePair));
            return;
        }
        Matcher matcher = matchPair("--var-file", varFilePair, PATTERN__VAR_FILE_PAIR, "data/person.json");
        String varName = matcher.group("varName");
        String varFilePath = matcher.group("filePath");
        File varFile = new File(varFilePath);
        if (!varFile.isFile()) {
            throw ThToolException.usage(String.format("--var-file %s: %s", varFilePair,
                    varFile.isDirectory() ? "'" + varFile + "' is a directory, not a file" : "no file '" + varFile + "'"),
                "a relative path starts at the current directory '" + new File("").getAbsolutePath() + "'");
        }
        ThToolData.Format format = ThToolData.Format.ofPath(varFilePath);
        if (format == ThToolData.Format.PROPERTIES) {
            putVarFileProperties(varName, varFile);
            return;
        }
        try (java.io.InputStream in = new java.io.FileInputStream(varFile)) {
            setVariable(varName, ThToolData.read(format, in, "--var-file " + varFilePair));
        } catch (java.io.IOException ex) {
            throw new ThToolException("--var-file " + varFilePair + ": cannot read: " + ex.getMessage(), null);
        }
    }

    /**
     * Creating the variable in <b>{@code th-tool}</b>-context, whose name corresponds to the left side
     * of assignment-expression and whose value corresponds to the content of the resource,
     * whose path in {@code CLASSPATH} is on the right side of assignment-expression
     * of form {@code varName=path/to/file}.
     * <hr/>
     * The extension of file must be either {@code .json} or {@code .properties}
     * and the content of the file will be processed according to that extension.
     * Anything else is a {@link ThToolException}, with the same message as the command line prints.
     *
     * @param varResPair assignment-expression of form {@code varName=path/to/file}
     * @see ThymeleafTool#varResPairs
     */
    public void processVarResourcePair(String varResPair) {
        logInfo("- processing the var-resource pair '%s' ", varResPair);
        Matcher matcher = matchPair("--var-res", varResPair, PATTERN__VAR_RES_PAIR, "META-INF/person.json");
        String varName = matcher.group("varName");
        String varResPath = matcher.group("resourcePath");
        if (Thread.currentThread().getContextClassLoader().getResource(varResPath) == null
                && ThymeleafToolCtx.class.getClassLoader().getResource(varResPath) == null) {
            throw ThToolException.usage(String.format("--var-res %s: no resource '%s' on the class path",
                varResPair, varResPath), "the path of a resource has no leading '/', like META-INF/person.json");
        }
        ThToolData.Format format = ThToolData.Format.ofPath(varResPath);
        if (format == ThToolData.Format.PROPERTIES) {
            putVarResourceProperties(varName, varResPath);
            return;
        }
        java.net.URL url = Thread.currentThread().getContextClassLoader().getResource(varResPath);
        if (url == null) {
            url = ThymeleafToolCtx.class.getClassLoader().getResource(varResPath);
        }
        try (java.io.InputStream in = url.openStream()) {
            Object value = ThToolData.readOrNull(format, in, "--var-res " + varResPair);
            if (value != null) {        // a single value is no variable (as before: no error)
                setVariable(varName, value);
            }
        } catch (java.io.IOException ex) {
            throw new ThToolException("--var-res " + varResPair + ": cannot read: " + ex.getMessage(), null);
        }
    }

    /**
     * @param option  the option, for the message
     * @param pair    its value: {@code name=path.json} or {@code name=path.properties}
     * @param pattern the pattern of the value
     * @param sample  a sample path, for the hint
     * @return the matcher of a value that is right
     * @throws ThToolException (exit code 2) that tells what exactly is wrong with the value
     */
    private static Matcher matchPair(String option, String pair, Pattern pattern, String sample) {
        Matcher matcher = pattern.matcher(pair);
        if (matcher.matches()) {
            return matcher;
        }
        String hint = "for example: " + option + " person=" + sample;
        int eq = pair.indexOf('=');
        if (eq < 0) {
            throw ThToolException.usage(String.format("%s %s: the name of the variable is missing", option, pair),
                "write NAME=PATH, " + hint);
        }
        String name = pair.substring(0, eq);
        String path = pair.substring(eq + 1);
        if (name.isBlank() || !name.matches("[^./\\\\<>!$=]+")) {
            throw ThToolException.usage(String.format("%s %s: '%s' is not a name of a variable", option, pair, name),
                "a name has no dots, slashes, '<', '>', '!', '$' or '=', " + hint);
        }
        if (ThToolData.Format.ofPath(path) == null) {
            throw ThToolException.usage(String.format("%s %s: '%s' is not a %s file",
                option, pair, path, ThToolData.Format.allExtensions()), hint);
        }
        throw ThToolException.usage(String.format("%s %s: the path '%s' has a character that is not allowed",
            option, pair, path), "a path has no '<', '>', '!', '$' or '=', " + hint);
    }

    /**
     * Process each file in the directory {@code varsDir} in a way that the name of each file
     * is used to retrieve the name of <b>{@code th-tool}</b>-variable. The prefix {@code var-}
     * and the extension {@code *.json} and {@code *.properties} are used as filter and other files
     * will be ignored. The substring that in the middle of prefix {@code var-} and the extension
     * will be the target variable name (e.g. the file with name {@code var-githubInputs.json}
     * will be deserialized as {@code JSON}-file via <a href="https://github.com/FasterXML/jackson">Jackson</a>
     * and the variable with the name {@code githubInputs} and the value of type {@code Map<String,Object>}
     * or {@code List} will be created in this context.
     *
     * @param varsDir the path of directory on local file-system to process
     * @see ThymeleafTool#varsDir
     */
    public void processDirectory(File varsDir) {
        File[] filesArr = Objects.requireNonNull(varsDir).listFiles();
        if (filesArr == null) {
            throw ThToolException.usage(String.format("--vars-dir %s: %s", varsDir,
                varsDir.exists() ? "not a directory" : "no such directory"),
                "a relative path starts at the current directory '" + new File("").getAbsolutePath() + "'");
        }
        int countJson = 0;
        int countProperties = 0;
        for (File varFile : filesArr) {
            Matcher matcher = PATTERN__VAR_FILE_NAME.matcher(varFile.getName());
            if (!matcher.matches()) {
                logInfo("- the var-file '%s' is skipped", varFile);
                continue;
            }
            String varName = matcher.group("varName");
            ThToolData.Format format = ThToolData.Format.ofPath(varFile.getName());
            if (format == ThToolData.Format.PROPERTIES) {
                logInfo("- the var-file '%s' is processing as properties-file", varFile);
                countProperties += putVarFileProperties(varName, varFile) ? 1 : 0;
            } else {
                logInfo("- the var-file '%s' is processing as %s", varFile, format.title);
                try (java.io.InputStream in = new java.io.FileInputStream(varFile)) {
                    Object value = ThToolData.readOrNull(format, in, "--vars-dir " + varsDir + ": " + varFile.getName());
                    if (value == null) {
                        logInfo("- the var-file '%s' is skipped: neither an object nor an array", varFile);
                    } else {
                        setVariable(varName, value);
                        countJson++;
                    }
                } catch (java.io.IOException ex) {
                    throw new ThToolException("--vars-dir " + varsDir + ": cannot read " + varFile.getName()
                        + ": " + ex.getMessage(), null);
                }
            }
        }
        if (countJson > 0) {
            logInfo("... %d '%s'-files were loaded as 'th-tool' variables from directory '%s' ...",
                countJson, EXT_JSON, varsDir
            );
        }
        if (countProperties > 0) {
            logInfo("... %d '%s'-files were loaded as 'th-tool' variables from directory '%s' ...",
                countProperties, EXT_PROPS, varsDir
            );
        }
        if (countJson + countProperties == 0) {
            logInfo("... no 'th-tool' variables were loaded from directory '%s' ...", varsDir);
        }
    }

    // --------------------------------------------------------------------------------------------

    private boolean putVarFileProperties(String varName, File propsFile) {
        Map<String, String> propsMap = propsMapFromFile(propsFile);
        if (propsMap.isEmpty()) {
            logDebug("(no properties were loaded)");
            return false;
        } else {
            setVariable(varName, propsMap);
            logDebug("(loaded as properties-file into variable '%s') --> %s",
                () -> varName, () -> dumpAsJsonTxt(propsMap));
            return true;
        }
    }

    private void putVarResourceProperties(String varName, String propsResPath) {
        Map<String, String> propsMap = propsMapResource(propsResPath);
        if (propsMap.isEmpty()) {
            logDebug("(no properties were loaded)");
        } else {
            setVariable(varName, propsMap);
            logDebug("(loaded as properties-resource into variable '%s') --> %s",
                () -> varName, () -> dumpAsJsonTxt(propsMap));
        }
    }

    // --------------------------------------------------------------------------------------------

    private final static String EXT_JSON = ".json";
    private final static String EXT_PROPS = ".properties";

    private final static Pattern PATTERN__VAR_FILE_NAME = Pattern.compile(
        "^var-(?<varName>[^./\\\\<>!$=]+)(?<fileExt>\\.(?:" + ThToolData.Format.REGEX + "))$",
        Pattern.CASE_INSENSITIVE
    );

    private final static Pattern PATTERN__VAR_STDIN = Pattern.compile("^(?<varName>[^./\\\\<>!$=]+)=-$");

    /** whether a --var-file NAME=- has read the standard input already */
    private boolean stdinTaken;

    private final static Pattern PATTERN__VAR_FILE_PAIR = Pattern.compile(
        "^(?<varName>[^./\\\\<>!$=]+)=(?<filePath>[^<>!$=]+(?<fileExt>\\.(?:" + ThToolData.Format.REGEX + ")))$",
        Pattern.CASE_INSENSITIVE
    );

    private final static Pattern PATTERN__VAR_RES_PAIR = Pattern.compile(
        "^(?<varName>[^./\\\\<>!$=]+)=(?<resourcePath>[^<>!$=]+(?<fileExt>\\.(?:" + ThToolData.Format.REGEX + ")))$",
        Pattern.CASE_INSENSITIVE
    );

    // --------------------------------------------------------------------------------------------

    private static void logInfo(String formatString, Object... formatArgs) {
        log.atInfo().log(() -> String.format(formatString, formatArgs));
    }

    private static void logDebug(String formatString, Supplier<?>... formatArgs) {
        log.atDebug().log(() -> String.format(formatString, Arrays.stream(formatArgs).map(Supplier::get).toArray()));
    }
}
