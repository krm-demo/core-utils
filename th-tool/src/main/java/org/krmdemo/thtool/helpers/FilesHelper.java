package org.krmdemo.thtool.helpers;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.krmdemo.thtool.ThymeleafToolCtx;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * <b>{@code th-tool}</b>-helper {@code files}: lists files by a glob and reads text and JSON files,
 * so one template can render many data files (all article profiles {@code docs/*.json}, for example).
 * <p>
 * Paths are relative to the working directory; the results are sorted by path.
 * <pre>
 *   &lt;li th:each="p : ${files.jsonAll('docs/*.json')}" th:text="${p.title.en.full}"&gt;&lt;/li&gt;
 * </pre>
 */
public class FilesHelper {

    /**
     * The name of the variable in templates
     */
    public static final String VAR_NAME__HELPER = "files";

    /**
     * The key under which {@link #jsonAll(String)} adds the file's path to each object
     */
    public static final String FILE_KEY = "_file";

    private static final ObjectMapper MAPPER = new JsonMapper();
    private static final TypeReference<LinkedHashMap<String, Object>> OBJECT = new TypeReference<>() {
    };

    private final Path base;

    /**
     * Context-registering method, see {@link CoreUtilsHelper#register(ThymeleafToolCtx)}.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new FilesHelper());
    }

    /**
     * Paths relative to the working directory.
     */
    public FilesHelper() {
        this(Path.of(""));
    }

    /**
     * @param base the directory that paths and globs are relative to
     */
    public FilesHelper(Path base) {
        this.base = base;
    }

    /**
     * @param glob a glob like {@code docs/*.json} or {@code docs/**}{@code /*.md}, relative to the base directory
     * @return the matching regular files, as relative paths with '/' separators, sorted
     */
    public List<String> list(String glob) {
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
        Path root = base.toAbsolutePath().normalize();
        try (Stream<Path> all = Files.walk(root)) {
            return all.filter(Files::isRegularFile)
                .map(root::relativize)
                .filter(matcher::matches)
                .map(p -> p.toString().replace('\\', '/'))
                .sorted()
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot list " + glob, e);
        }
    }

    /**
     * @param path a file path
     * @return {@code true} if it is an existing regular file
     */
    public boolean exists(String path) {
        return Files.isRegularFile(base.resolve(path));
    }

    /**
     * @param path a UTF-8 text file
     * @return its content
     */
    public String text(String path) {
        try {
            return Files.readString(base.resolve(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + path, e);
        }
    }

    /**
     * @param path a JSON file with an object
     * @return the object as nested maps and lists, keys in file order
     */
    public Map<String, Object> json(String path) {
        try {
            return MAPPER.readValue(base.resolve(path).toFile(), OBJECT);
        } catch (JacksonException e) {
            throw new UncheckedIOException("cannot read JSON " + path, new IOException(e.getOriginalMessage(), e));
        }
    }

    /**
     * @param path a YAML file with an object (or a list)
     * @return its content as nested maps and lists, keys in file order
     */
    public Object yaml(String path) {
        return data(path, org.krmdemo.thtool.ThToolData.Format.YAML);
    }

    /**
     * @param path an XML file
     * @return its root element as nested maps and lists: attributes and child elements are properties,
     *         repeated elements a list, values strings
     */
    public Object xml(String path) {
        return data(path, org.krmdemo.thtool.ThToolData.Format.XML);
    }

    private Object data(String path, org.krmdemo.thtool.ThToolData.Format format) {
        try (java.io.InputStream in = Files.newInputStream(base.resolve(path))) {
            return org.krmdemo.thtool.ThToolData.read(format, in,
                "files." + format.name().toLowerCase() + "(\"" + path + "\")");
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + format.title + " " + path, e);
        }
    }

    /**
     * @param glob a glob of JSON files, each with an object
     * @return the objects, in path order, each with its path under {@value #FILE_KEY}
     */
    public List<Map<String, Object>> jsonAll(String glob) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String path : list(glob)) {
            Map<String, Object> obj = json(path);
            obj.put(FILE_KEY, path);
            out.add(obj);
        }
        return out;
    }
}
