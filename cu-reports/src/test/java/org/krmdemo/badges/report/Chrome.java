package org.krmdemo.badges.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Headless Chrome driven through the DevTools protocol, with the JDK only (its HTTP client and WebSocket): the
 * layout checks of the reports set the width of the window exactly (a phone too, which a desktop window cannot
 * be), measure the page with a script of the test (the page itself has none) and take pictures.
 * <p>
 * Where Chrome is: the environment variable {@code CU_CHROME}, else the usual places on macOS, Linux and Windows.
 */
final class Chrome implements AutoCloseable {

    private static final Pattern ID = Pattern.compile("^\\{\"id\":(\\d+)");

    private final Process process;
    private final Path profile;
    private final WebSocket socket;
    private final AtomicInteger ids = new AtomicInteger();
    private final Map<Integer, CompletableFuture<String>> waiting = new ConcurrentHashMap<>();

    /** @return Chrome or Chromium of this machine, if there is one */
    static Optional<Path> find() {
        List<Path> candidates = new ArrayList<>();
        Optional.ofNullable(System.getenv("CU_CHROME")).filter(s -> !s.isBlank()).map(Path::of).ifPresent(candidates::add);
        candidates.add(Path.of("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"));
        candidates.add(Path.of("/Applications/Chromium.app/Contents/MacOS/Chromium"));
        for (String dir : System.getenv().getOrDefault("PATH", "").split(java.io.File.pathSeparator)) {
            for (String name : List.of("google-chrome", "google-chrome-stable", "chromium", "chromium-browser", "chrome.exe")) {
                if (!dir.isBlank()) {
                    candidates.add(Path.of(dir, name));
                }
            }
        }
        for (String env : List.of("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")) {
            Optional.ofNullable(System.getenv(env))
                .ifPresent(d -> candidates.add(Path.of(d, "Google", "Chrome", "Application", "chrome.exe")));
        }
        return candidates.stream().filter(Files::isExecutable).filter(Files::isRegularFile).findFirst();
    }

    /**
     * @param chrome the program
     * @return a headless Chrome with a fresh profile, a single tab open
     */
    static Chrome start(Path chrome) {
        try {
            Path profile = Files.createTempDirectory("cu-chrome");
            List<String> cmd = new ArrayList<>(List.of(chrome.toString(), "--headless=new", "--disable-gpu",
                "--hide-scrollbars", "--no-first-run", "--no-default-browser-check", "--disable-extensions",
                "--remote-debugging-port=0", "--user-data-dir=" + profile, "--window-size=1280,800"));
            if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("linux")) {
                cmd.add("--no-sandbox"); // containers of CI run as root
            }
            cmd.add("about:blank");
            Process process = new ProcessBuilder(cmd).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            Path port = profile.resolve("DevToolsActivePort");
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            while (!Files.exists(port) || Files.readAllLines(port).isEmpty()) {
                if (System.nanoTime() > until || !process.isAlive()) {
                    process.destroyForcibly();
                    throw new IllegalStateException("Chrome did not start: " + chrome);
                }
                Thread.sleep(100);
            }
            String number = Files.readAllLines(port).getFirst().trim();
            HttpClient http = HttpClient.newHttpClient();
            String list = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + number + "/json/list")).build(),
                HttpResponse.BodyHandlers.ofString()).body();
            Matcher ws = Pattern.compile("\"type\":\\s*\"page\"[^}]*?\"webSocketDebuggerUrl\":\\s*\"([^\"]+)\"|"
                + "\"webSocketDebuggerUrl\":\\s*\"(ws://[^\"]+/page/[^\"]+)\"").matcher(list);
            if (!ws.find()) {
                process.destroyForcibly();
                throw new IllegalStateException("no tab in Chrome: " + list);
            }
            String url = ws.group(1) != null ? ws.group(1) : ws.group(2);
            return new Chrome(process, profile, http, url);
        } catch (IOException ioEx) {
            throw new UncheckedIOException(ioEx);
        } catch (InterruptedException intEx) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(intEx);
        }
    }

    private Chrome(Process process, Path profile, HttpClient http, String url) {
        this.process = process;
        this.profile = profile;
        this.socket = http.newWebSocketBuilder().buildAsync(URI.create(url), new WebSocket.Listener() {
            final StringBuilder part = new StringBuilder();

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                part.append(data);
                if (last) {
                    String msg = part.toString();
                    part.setLength(0);
                    Matcher m = ID.matcher(msg);
                    if (m.find()) {
                        Optional.ofNullable(waiting.remove(Integer.parseInt(m.group(1)))).ifPresent(f -> f.complete(msg));
                    }
                }
                ws.request(1);
                return null;
            }
        }).join();
    }

    /**
     * @param method like {@code Page.navigate}
     * @param params its parameters as JSON
     * @return the answer as JSON
     */
    String send(String method, String params) {
        int id = ids.incrementAndGet();
        CompletableFuture<String> answer = new CompletableFuture<>();
        waiting.put(id, answer);
        socket.sendText("{\"id\":" + id + ",\"method\":\"" + method + "\",\"params\":" + params + "}", true).join();
        String msg = answer.orTimeout(60, TimeUnit.SECONDS).join();
        if (msg.contains("\"error\":")) {
            throw new IllegalStateException(method + ": " + msg);
        }
        return msg;
    }

    /**
     * @param width  pixels
     * @param height pixels
     */
    void size(int width, int height) {
        send("Emulation.setDeviceMetricsOverride", "{\"width\":" + width + ",\"height\":" + height
            + ",\"deviceScaleFactor\":1,\"mobile\":false}");
    }

    /** @param url a page; waits until it is loaded and laid out */
    void open(String url) {
        send("Page.navigate", "{\"url\":" + json(url) + "}");
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (!eval("document.readyState").equals("complete")) {
            if (System.nanoTime() > until) {
                throw new IllegalStateException("not loaded: " + url);
            }
            sleep(50);
        }
        settle();
    }

    /** waits for two frames: what was changed is laid out */
    void settle() {
        send("Runtime.evaluate", "{\"expression\":\"new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)))\","
            + "\"awaitPromise\":true}");
    }

    /**
     * @param expression JavaScript of the test that gives a string
     * @return that string
     */
    String eval(String expression) {
        String msg = send("Runtime.evaluate", "{\"expression\":" + json("String(" + expression + ")")
            + ",\"returnByValue\":true,\"awaitPromise\":true}");
        Matcher m = Pattern.compile("\"value\":\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(msg);
        if (!m.find()) {
            throw new IllegalStateException("no value: " + msg);
        }
        return unjson(m.group(1));
    }

    /** @return a picture of the window, PNG */
    byte[] screenshot() {
        String msg = send("Page.captureScreenshot", "{\"format\":\"png\"}");
        Matcher m = Pattern.compile("\"data\":\"([^\"]+)\"").matcher(msg);
        if (!m.find()) {
            throw new IllegalStateException("no picture");
        }
        return Base64.getDecoder().decode(m.group(1));
    }

    @Override
    public void close() {
        try {
            socket.abort();
        } finally {
            process.destroy();
            try {
                if (!process.waitFor(10, TimeUnit.SECONDS)) {
                    process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
                }
            } catch (InterruptedException intEx) {
                Thread.currentThread().interrupt();
            }
            try (Stream<Path> files = Files.walk(profile)) {
                files.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            } catch (IOException | UncheckedIOException ignored) {
                // a profile left in the temporary directory does no harm
            }
        }
    }

    static String json(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    private static String unjson(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            switch (n) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                }
                default -> sb.append(n);
            }
        }
        return sb.toString();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(Duration.ofMillis(millis));
        } catch (InterruptedException intEx) {
            Thread.currentThread().interrupt();
        }
    }
}
