package org.krmdemo.thtool;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * One SVG picture of {@code th-tool example svg-viewport}: where it comes from and its markup, as it is.
 * <p>
 * {@link #load(List)} reads the arguments of the command line: a file, a directory (its {@code *.svg} files, by
 * name) or an {@code http://} or {@code https://} URL. A URL is fetched with the {@link java.net.ProxySelector} of
 * the JVM, so a proxy is given as usual: {@code -Dhttps.proxyHost=... -Dhttps.proxyPort=...}.
 *
 * @param id     the id of its section in the page: {@code svg-1}, {@code svg-2}...
 * @param name   the file name, like {@code logo.svg}
 * @param source the path or the URL as given on the command line (a file of a directory: the path of the file)
 * @param text   the markup, as it is (without a byte order mark)
 */
public record SvgSource(String id, String name, String source, String text) {

    /** how long a URL may take to connect, and to answer */
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(20);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(60);

    private static final Pattern SVG_TAG = Pattern.compile("<svg[\\s>]");

    /**
     * @param args the SVG arguments of the command line: files, directories, URLs
     * @return the pictures, in the order of the arguments (the files of a directory by name)
     * @throws ThToolException exit code 2 for a missing file or a directory without SVG files,
     *                         1 for a URL that cannot be read and for a file that is not an SVG
     */
    public static List<SvgSource> load(List<String> args) {
        List<String[]> named = new ArrayList<>();   // {name, source, text}
        for (String arg : args) {
            if (isUrl(arg)) {
                named.add(new String[]{nameOfUrl(arg), arg, fetch(arg)});
                continue;
            }
            Path path = Path.of(arg);
            if (Files.isDirectory(path)) {
                List<Path> files;
                try (Stream<Path> list = Files.list(path)) {
                    files = list.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".svg"))
                        .sorted().toList();
                } catch (IOException ex) {
                    throw new ThToolException("cannot list the directory " + arg + ": " + ex.getMessage());
                }
                if (files.isEmpty()) {
                    throw ThToolException.usage("the directory " + arg + " has no *.svg files",
                        "give SVG files, a directory with *.svg files in it, or http(s) URLs");
                }
                files.forEach(f -> named.add(new String[]{f.getFileName().toString(), f.toString(), read(f)}));
            } else if (Files.isRegularFile(path)) {
                named.add(new String[]{path.getFileName().toString(), arg, read(path)});
            } else {
                throw ThToolException.usage(arg + ": no such file or directory",
                    "a relative path starts at the current directory '" + Path.of("").toAbsolutePath()
                        + "'; a URL starts with http:// or https://");
            }
        }
        List<SvgSource> out = new ArrayList<>();
        for (String[] n : named) {
            String text = n[2].startsWith("\uFEFF") ? n[2].substring(1) : n[2];
            if (!SVG_TAG.matcher(text).find()) {
                throw new ThToolException(n[1] + ": not an SVG picture (no <svg> element in it)",
                    "give .svg files or URLs of them");
            }
            out.add(new SvgSource("svg-" + (out.size() + 1), n[0], n[1], text));
        }
        return out;
    }

    /**
     * @param arg an argument of the command line
     * @return whether it is an {@code http://} or {@code https://} URL
     */
    static boolean isUrl(String arg) {
        String lower = arg.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    /** the last part of the path of a URL, like {@code logo.svg}, or {@code picture.svg} when it has none */
    static String nameOfUrl(String url) {
        String path;
        try {
            path = URI.create(url).getPath();
        } catch (IllegalArgumentException ex) {
            path = null;
        }
        if (path == null || path.isEmpty() || path.endsWith("/")) {
            return "picture.svg";
        }
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ThToolException("cannot read " + file + ": " + ex.getMessage());
        }
    }

    private static String fetch(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ex) {
            throw ThToolException.usage("not a valid URL: " + url, ex.getMessage());
        }
        HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(CONNECT_TIMEOUT)
            .build();
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(READ_TIMEOUT)
            .header("Accept", "image/svg+xml, */*;q=0.5")
            .header("User-Agent", "th-tool")
            .GET().build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new ThToolException("cannot read " + url + ": " + (ex.getMessage() != null ? ex.getMessage() : ex.toString()),
                "behind a proxy, give it to Java: -Dhttps.proxyHost=HOST -Dhttps.proxyPort=PORT (JAVA_TOOL_OPTIONS)");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ThToolException("interrupted while reading " + url);
        }
        if (response.statusCode() != 200) {
            throw new ThToolException("cannot read " + url + ": HTTP " + response.statusCode(), null);
        }
        return response.body();
    }

    /**
     * @return the variables of the template: {@code id}, {@code name}, {@code source}, {@code text} and
     *         {@code url} (whether the source is a URL)
     */
    public java.util.Map<String, Object> toMap() {
        return java.util.Map.of("id", id, "name", name, "source", source, "text", text, "url", isUrl(source));
    }

    // ---- what the text format shows -------------------------------------------------------------------------

    /**
     * @param attr the name of an attribute
     * @return its value on the root {@code <svg>} element, or {@code null}
     */
    public String rootAttribute(String attr) {
        Matcher root = Pattern.compile("<svg\\b([^>]*)>").matcher(text);
        if (!root.find()) {
            return null;
        }
        Matcher m = Pattern.compile("(?:^|\\s)" + Pattern.quote(attr) + "\\s*=\\s*(\"([^\"]*)\"|'([^']*)')").matcher(root.group(1));
        return m.find() ? (m.group(2) != null ? m.group(2) : m.group(3)) : null;
    }

    /**
     * @param atRule {@code @media} or {@code @container}
     * @return how many times it is in the markup (in its {@code <style>} elements, that is)
     */
    public long count(String atRule) {
        return Pattern.compile(Pattern.quote(atRule) + "\\b").matcher(text).results().count();
    }
}
