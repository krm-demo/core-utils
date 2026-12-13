package org.krmdemo.thtool;

import lombok.extern.slf4j.Slf4j;
import org.krmdemo.core.plot.Png;
import org.krmdemo.core.plot.SvgRaster;
import picocli.CommandLine;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The result of th-tool on the system clipboard ({@code --clip}), ready for Ctrl+V (Cmd+V) in an email, a messenger
 * or an editor, with no file in between.
 * <p>
 * The clipboard can hold one content in several formats at once, and the application that pastes takes the one it
 * understands. So HTML goes there as HTML <em>and</em> as its source (plain text), and SVG as a PNG picture (drawn by
 * {@link SvgRaster}: email clients and messengers do not show SVG), an SVG image <em>and</em> its source. Linux tools
 * ({@code wl-copy}, {@code xclip}) keep one format only: there HTML goes as HTML and SVG as PNG;
 * {@code --clip-as=svg} gives the SVG and {@code --clip-as=text} the source.
 * <p>
 * The work is done by the tools of the system, so that the content stays on the clipboard after th-tool exits
 * (on Linux the clipboard belongs to a running process; {@code wl-copy} and {@code xclip} stay in the background):
 * <ul>
 *     <li>macOS: {@code pbcopy} for text, {@code osascript} (AppKit's {@code NSPasteboard}) for several formats;</li>
 *     <li>Windows and WSL: {@code powershell.exe} ({@code System.Windows.Forms.Clipboard});</li>
 *     <li>Linux: {@code wl-copy} (Wayland) or {@code xclip} (X11).</li>
 * </ul>
 * No AWT is used, so the same code works in a native binary. Without a clipboard (SSH, a container, CI) or its tool
 * the error says why and how to write a file instead.
 */
@Slf4j
public final class ThToolClipboard {

    private ThToolClipboard() {
    }

    /** the largest content th-tool puts on the clipboard: applications choke long before the systems do */
    public static final int MAX_BYTES = 16 * 1024 * 1024;

    /** what the content is put on the clipboard as ({@code --clip-as=AS}) */
    public enum As {
        /** HTML, SVG or text by the name of the output and by the content */
        AUTO,
        /** plain text (the source of HTML and SVG) */
        TEXT,
        /** HTML, which pastes as formatted content into an email; plus its source as plain text */
        HTML,
        /** an SVG image; plus its source as plain text */
        SVG,
        /** a PNG picture of an SVG result, only it */
        PNG;

        /** the name on the command line */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** the names, for the help and the completion */
        static class Names implements Iterable<String> {
            @Override
            public java.util.Iterator<String> iterator() {
                return Arrays.stream(values()).map(As::id).iterator();
            }
        }

        /** reads a value of {@code --clip} by its name */
        static class Converter implements CommandLine.ITypeConverter<As> {
            @Override
            public As convert(String value) {
                return Arrays.stream(values()).filter(as -> as.id().equalsIgnoreCase(value.strip())).findFirst()
                    .orElseThrow(() -> new CommandLine.TypeConversionException("'" + value
                        + "' is not a kind of clipboard content" + suggestion(value) + "; the kinds are: "
                        + Arrays.stream(values()).map(As::id).collect(Collectors.joining(", "))));
            }

            private static String suggestion(String value) {
                List<String> similar = org.krmdemo.thtool.cu.CuRegistry.suggest(value,
                    Arrays.stream(values()).map(As::id).toList());
                return similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)";
            }
        }
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @param as      what was asked for
     * @param name    the name of the output (a template without {@code .th}, a format), or {@code null}
     * @param content the content
     * @return what the content goes on the clipboard as: by the name ({@code .html}, {@code .svg}), else by its start;
     * the packages for Python and Node.js decide the kind of a result the same way ({@code _kind_of} in th-tool-python,
     * {@code kindOf} in th-tool-node): keep the three in step
     */
    static As kindOf(As as, String name, String content) {
        if (as != null && as != As.AUTO) {
            return as;
        }
        String lowerName = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".html") || lowerName.endsWith(".htm") || lowerName.endsWith("-html")) {
            return As.HTML;
        } else if (lowerName.endsWith(".png")) {
            return As.PNG;
        } else if (lowerName.endsWith(".svg") || lowerName.endsWith("-svg")) {
            return As.SVG;
        } else if (!lowerName.isEmpty() && lowerName.matches(".*\\.\\w+$")) {
            return As.TEXT;  // .md, .txt, .json, ... as they are
        }
        String start = content.stripLeading();
        start = start.substring(0, Math.min(start.length(), 512)).toLowerCase(Locale.ROOT);
        if (start.startsWith("<svg") || start.startsWith("<?xml") && start.contains("<svg")) {
            return As.SVG;
        } else if (start.startsWith("<!doctype html") || start.startsWith("<html")) {
            return As.HTML;
        }
        return As.TEXT;
    }

    /**
     * Puts the content on the clipboard.
     *
     * @param content the result of th-tool
     * @param as      what to put it as ({@code null} is {@link As#AUTO})
     * @param name    the name of the output (for {@link As#AUTO}), or {@code null}
     * @return a note for the standard error: what is on the clipboard now
     * @throws ThToolException when there is no clipboard, no tool for it, or the content is too large
     */
    public static String copy(String content, As as, String name) {
        As kind = kindOf(as, name, content);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) {
            throw new ThToolException("the result is too large for the clipboard: " + size(bytes.length)
                + " (at most " + size(MAX_BYTES) + ")", "write it into a file instead: --output FILE");
        }
        byte[] png = null;
        String noPng = "";
        if (kind == As.PNG) {
            png = png(content, "--clip-as=png");
        } else if (kind == As.SVG && (as == null || as == As.AUTO)) {
            try {
                png = SvgRaster.png(content);
            } catch (SvgRaster.UnsupportedSvgException ex) {
                noPng = "; no PNG: " + ex.getMessage();  // the SVG and its source still go
            }
        }
        if (png != null && png.length > MAX_BYTES) {
            throw new ThToolException("the PNG is too large for the clipboard: " + size(png.length)
                + " (at most " + size(MAX_BYTES) + ")", "write it into a file instead: --output FILE.png");
        }
        Backend backend = backendOfThisSystem.get();
        Path dir = null;
        try {
            dir = Files.createTempDirectory("th-tool-clip-");
            backend.copy(dir, content, kind, png);
        } catch (IOException ex) {
            throw new ThToolException("cannot copy to the clipboard: " + ex.getMessage(),
                "write the result into a file instead: --output FILE",
                ThToolException.EXIT_ERROR, new UncheckedIOException(ex), null);
        } finally {
            deleteQuietly(dir);
        }
        return "copied to the clipboard " + backend.formats(kind, png != null) + " ("
            + size(png != null && kind == As.PNG ? png.length : bytes.length) + ")" + noPng;
    }

    /**
     * @param content a result that should be SVG
     * @param what    the option that asks for a PNG, for the messages
     * @return the SVG drawn as PNG (2 pixels per unit)
     * @throws ThToolException when the result is not SVG or has something that cannot be drawn
     */
    public static byte[] png(String content, String what) {
        return png(content, what, SvgRaster.Background.WHITE);
    }

    /**
     * @param content    the result of a command
     * @param what       the option that asks for an icon, for the messages
     * @param background what the icon is drawn on
     * @return the SVG drawn as an {@code .ico} file with the sizes 16, 32 and 48 pixels (of its larger side)
     * @throws ThToolException when the result is not SVG or has something that cannot be drawn
     */
    public static byte[] ico(String content, String what, SvgRaster.Background background) {
        png(content, what, background);   // the same checks and messages
        SvgRaster.Image one = SvgRaster.rasterize(content, 1);
        double side = Math.max(one.width(), one.height());
        return Png.ico(java.util.stream.IntStream.of(16, 32, 48)
            .mapToObj(n -> SvgRaster.png(content, n / side, background)).toList());
    }

    /**
     * @param content    the result of a command
     * @param what       the option that asks for a PNG, for the messages
     * @param background what the picture is drawn on
     * @return the SVG drawn as PNG (2 pixels per unit)
     * @throws ThToolException when the result is not SVG or has something that cannot be drawn
     */
    public static byte[] png(String content, String what, SvgRaster.Background background) {
        String start = content.stripLeading();
        start = start.substring(0, Math.min(start.length(), 512)).toLowerCase(Locale.ROOT);
        if (!(start.startsWith("<svg") || start.startsWith("<?xml") && start.contains("<svg")
                || start.startsWith("<!--") && start.contains("<svg"))) {
            throw new ThToolException(what + ": the result is not SVG, so there is no picture to draw",
                "a PNG is drawn from an SVG result: a .svg template, --format yaml-svg, cu.latex(\"x^2\").svg()");
        }
        try {
            return SvgRaster.png(content, SvgRaster.DEFAULT_SCALE, background);
        } catch (IllegalArgumentException ex) {
            throw new ThToolException(what + ": cannot draw the SVG as PNG: " + ex.getMessage(),
                "keep it as SVG (--output FILE.svg, --clip-as=svg), or open it in a browser and take a screenshot");
        }
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @param osName    the system property {@code os.name}
     * @param env       the environment variables
     * @param onPath    whether a command is on the {@code PATH}
     * @return the way to the clipboard of this system
     * @throws ThToolException when there is no clipboard or no tool for it
     */
    static Backend backend(String osName, Map<String, String> env, Predicate<String> onPath) {
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.startsWith("windows")) {
            return new Windows(false);
        } else if (os.startsWith("mac") || os.contains("darwin")) {
            return new MacOs();
        } else if (env.containsKey("WSL_DISTRO_NAME") && onPath.test("powershell.exe")) {
            return new Windows(true);  // WSL: the clipboard of Windows, even without a Linux desktop
        }
        boolean wayland = notBlank(env.get("WAYLAND_DISPLAY"));
        boolean x11 = notBlank(env.get("DISPLAY"));
        if (wayland && onPath.test("wl-copy")) {
            return new Linux("wl-copy");
        } else if (x11 && onPath.test("xclip")) {
            return new Linux("xclip");
        } else if (!wayland && !x11) {
            throw new ThToolException("no clipboard here: no graphical session (DISPLAY and WAYLAND_DISPLAY are not "
                + "set), as over SSH, in a container or in CI",
                "write the result into a file instead: --output FILE");
        }
        String tool = wayland ? "wl-copy" : "xclip";
        String pkg = wayland ? "wl-clipboard" : "xclip";
        throw new ThToolException("no clipboard tool: '" + tool + "' is not on the PATH",
            "install it (sudo apt install " + pkg + ", sudo dnf install " + pkg
                + "), or write the result into a file: --output FILE");
    }

    /** the way to the clipboard of this system; replaced in tests */
    static java.util.function.Supplier<Backend> backendOfThisSystem =
        () -> backend(System.getProperty("os.name", ""), System.getenv(), ThToolClipboard::onPath);

    /** a way to the clipboard of one system */
    interface Backend {

        /**
         * @param kind what the content is
         * @param png  whether a PNG picture goes too
         * @return the formats this way puts it as, for the note: {@code "as HTML and plain text"}
         */
        String formats(As kind, boolean png);

        /**
         * @param dir     a temporary directory for the files of the content
         * @param content the content
         * @param kind    what the content is
         * @param png     the PNG picture of an SVG content, or {@code null}
         * @throws IOException when the files cannot be written
         */
        void copy(Path dir, String content, As kind, byte[] png) throws IOException;
    }

    /** {@code wl-copy} or {@code xclip}: one format, the tool stays in the background and serves it */
    record Linux(String tool) implements Backend {

        static String mime(As kind) {
            return switch (kind) {
                case HTML -> "text/html";
                case SVG -> "image/svg+xml";
                case PNG -> "image/png";
                default -> "text/plain;charset=utf-8";
            };
        }

        List<String> command(As kind) {
            return tool.equals("wl-copy")
                ? List.of("wl-copy", "--type", mime(kind))
                : List.of("xclip", "-selection", "clipboard", "-t", kind == As.TEXT ? "UTF8_STRING" : mime(kind));
        }

        @Override
        public String formats(As kind, boolean png) {
            if (png) {
                return kind == As.PNG ? "as a PNG image"
                    : "as a PNG image (--clip-as=svg for the SVG, --clip-as=text for its source)";
            }
            return switch (kind) {
                case HTML -> "as HTML (--clip-as=text for its source)";
                case SVG -> "as an SVG image (--clip-as=text for its source)";
                default -> "as text";
            };
        }

        @Override
        public void copy(Path dir, String content, As kind, byte[] png) throws IOException {
            if (png != null) {  // one format only: the picture
                run(command(As.PNG), Map.of(), write(dir.resolve("content.png"), png), dir);
                return;
            }
            Path input = write(dir.resolve("content"), content.getBytes(StandardCharsets.UTF_8));
            run(command(kind), Map.of(), input, dir);
        }
    }

    /** {@code pbcopy} for text, {@code osascript} with AppKit for HTML or SVG plus their source */
    record MacOs() implements Backend {

        /** JavaScript for Automation: the files of the arguments go on the pasteboard, each as its type */
        static final String JXA = """
            ObjC.import('AppKit');
            function run(argv) {
              var pb = $.NSPasteboard.generalPasteboard;
              pb.clearContents;
              for (var i = 0; i + 1 < argv.length; i += 2) {
                var data = $.NSData.dataWithContentsOfFile(argv[i + 1]);
                if (!pb.setDataForType(data, argv[i])) {
                  throw new Error('the pasteboard refused ' + argv[i]);
                }
              }
            }
            """;

        @Override
        public String formats(As kind, boolean png) {
            if (kind == As.PNG) {
                return "as a PNG image";
            }
            return switch (kind) {
                case HTML -> "as HTML and plain text";
                case SVG -> png ? "as a PNG image, an SVG image and plain text" : "as an SVG image and plain text";
                default -> "as text";
            };
        }

        @Override
        public void copy(Path dir, String content, As kind, byte[] png) throws IOException {
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            Path source = write(dir.resolve("content.txt"), bytes);
            if (kind == As.TEXT) {
                run(List.of("pbcopy"), Map.of("LANG", "en_US.UTF-8", "LC_CTYPE", "UTF-8"), source, dir);
                return;
            }
            List<String> cmd = new ArrayList<>(List.of("osascript", "-l", "JavaScript", "-e", JXA));
            if (png != null) {  // first: the pasting application takes the first type it understands
                cmd.add("public.png");
                cmd.add(write(dir.resolve("content.png"), png).toString());
            }
            if (kind != As.PNG) {
                cmd.add(kind == As.HTML ? "public.html" : "public.svg-image");
                cmd.add(source.toString());
                cmd.add("public.utf8-plain-text");
                cmd.add(source.toString());
            }
            run(cmd, Map.of(), null, dir);
        }
    }

    /** {@code powershell.exe} with {@code System.Windows.Forms}: several formats in one data object */
    record Windows(boolean wsl) implements Backend {

        static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -AssemblyName System.Windows.Forms
            $d = New-Object System.Windows.Forms.DataObject
            if ($env:TH_TOOL_CLIP_TEXT) {
              $text = [IO.File]::ReadAllText($env:TH_TOOL_CLIP_TEXT, [Text.Encoding]::UTF8)
              $d.SetData([System.Windows.Forms.DataFormats]::UnicodeText, $text)
            }
            if ($env:TH_TOOL_CLIP_PNG) {
              Add-Type -AssemblyName System.Drawing
              $png = [IO.File]::ReadAllBytes($env:TH_TOOL_CLIP_PNG)
              $d.SetData('PNG', (New-Object IO.MemoryStream(,$png)))
              $d.SetImage([System.Drawing.Image]::FromStream((New-Object IO.MemoryStream(,$png))))
            }
            if ($env:TH_TOOL_CLIP_HTML) {
              $d.SetData('HTML Format', (New-Object IO.MemoryStream(,[IO.File]::ReadAllBytes($env:TH_TOOL_CLIP_HTML))))
            }
            if ($env:TH_TOOL_CLIP_SVG) {
              $d.SetData('image/svg+xml', (New-Object IO.MemoryStream(,[IO.File]::ReadAllBytes($env:TH_TOOL_CLIP_SVG))))
            }
            [System.Windows.Forms.Clipboard]::SetDataObject($d, $true, 10, 100)
            """;

        List<String> command() {
            String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
            return List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-EncodedCommand", encoded);
        }

        @Override
        public String formats(As kind, boolean png) {
            if (kind == As.PNG) {
                return "as a PNG image";
            }
            return switch (kind) {
                case HTML -> "as HTML and plain text";
                case SVG -> png ? "as a PNG image, an SVG image and plain text" : "as an SVG image and plain text";
                default -> "as text";
            };
        }

        @Override
        public void copy(Path dir, String content, As kind, byte[] png) throws IOException {
            Map<String, String> env = new LinkedHashMap<>();
            if (kind != As.PNG) {
                env.put("TH_TOOL_CLIP_TEXT", write(dir.resolve("content.txt"),
                    content.getBytes(StandardCharsets.UTF_8)).toString());
            }
            if (png != null) {
                env.put("TH_TOOL_CLIP_PNG", write(dir.resolve("content.png"), png).toString());
            }
            if (kind == As.HTML) {
                env.put("TH_TOOL_CLIP_HTML", write(dir.resolve("content.cf-html"), cfHtml(content)).toString());
            } else if (kind == As.SVG) {
                env.put("TH_TOOL_CLIP_SVG", write(dir.resolve("content.svg"),
                    content.getBytes(StandardCharsets.UTF_8)).toString());
            }
            if (wsl) {  // the variables reach Windows, with their paths translated (/p)
                env.put("WSLENV", env.keySet().stream().map(k -> k + "/p").collect(Collectors.joining(":")));
            }
            run(command(), env, null, dir);
        }
    }

    // --------------------------------------------------------------------------------------------

    private static final Pattern BODY_OPEN = Pattern.compile("<body\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern BODY_CLOSE = Pattern.compile("</body\\s*>", Pattern.CASE_INSENSITIVE);

    /**
     * The format "HTML Format" of the Windows clipboard: a header with the byte offsets of the HTML and of the
     * fragment to paste (the body of a page), then the HTML in UTF-8.
     *
     * @param html a page or a fragment
     * @return the content in the format "HTML Format" (CF_HTML)
     */
    static byte[] cfHtml(String html) {
        String page;
        Matcher open = BODY_OPEN.matcher(html);
        Matcher close = BODY_CLOSE.matcher(html);
        if (open.find() && close.find(open.end())) {
            page = html.substring(0, open.end()) + "<!--StartFragment-->"
                + html.substring(open.end(), close.start()) + "<!--EndFragment-->" + html.substring(close.start());
        } else {
            page = "<html><body><!--StartFragment-->" + html + "<!--EndFragment--></body></html>";
        }
        String header = "Version:0.9\r\nStartHTML:%010d\r\nEndHTML:%010d\r\n"
            + "StartFragment:%010d\r\nEndFragment:%010d\r\n";
        int headerLength = String.format(header, 0, 0, 0, 0).length();
        byte[] body = page.getBytes(StandardCharsets.UTF_8);
        int startFragment = headerLength + utf8Length(page.substring(0, page.indexOf("<!--StartFragment-->")))
            + "<!--StartFragment-->".length();
        int endFragment = headerLength + utf8Length(page.substring(0, page.indexOf("<!--EndFragment-->")));
        byte[] head = String.format(header, headerLength, headerLength + body.length, startFragment, endFragment)
            .getBytes(StandardCharsets.US_ASCII);
        byte[] result = Arrays.copyOf(head, head.length + body.length);
        System.arraycopy(body, 0, result, head.length, body.length);
        return result;
    }

    private static int utf8Length(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }

    // --------------------------------------------------------------------------------------------

    /** runs a command of the system; replaced in tests */
    interface Runner {
        /**
         * @param command the command and its arguments
         * @param env     more environment variables
         * @param input   a file for the standard input, or {@code null}
         * @param dir     a temporary directory for the output of the command
         * @throws IOException when the command cannot be started
         */
        void run(List<String> command, Map<String, String> env, Path input, Path dir) throws IOException;
    }

    /** how commands run: the real one, or a fake one in tests */
    static Runner runner = ThToolClipboard::runCommand;

    private static void run(List<String> command, Map<String, String> env, Path input, Path dir) throws IOException {
        runner.run(command, env, input, dir);
    }

    /**
     * Runs a command, with its standard output thrown away and its errors in a file: {@code wl-copy} and
     * {@code xclip} keep running in the background, so their pipes would never close.
     */
    private static void runCommand(List<String> command, Map<String, String> env, Path input, Path dir)
            throws IOException {
        log.info("- clipboard: {}", command.get(0));
        File errors = dir.resolve("errors.txt").toFile();
        ProcessBuilder pb = new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(errors)
            .redirectInput(ProcessBuilder.Redirect.from(input == null ? emptyFile(dir) : input.toFile()));
        pb.environment().putAll(env);
        Process process;
        try {
            process = pb.start();
        } catch (IOException ex) {
            throw new ThToolException("cannot copy to the clipboard: '" + command.get(0) + "' does not start ("
                + ex.getMessage() + ")", "write the result into a file instead: --output FILE",
                ThToolException.EXIT_ERROR, new UncheckedIOException(ex), null);
        }
        try {
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new ThToolException("cannot copy to the clipboard: '" + command.get(0)
                    + "' does not finish in 30 seconds", "write the result into a file instead: --output FILE");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ThToolException("copying to the clipboard is interrupted");
        }
        if (process.exitValue() != 0) {
            String text = Files.readString(errors.toPath(), StandardCharsets.UTF_8).strip();
            throw new ThToolException("cannot copy to the clipboard: '" + command.get(0) + "' failed with exit code "
                + process.exitValue() + (text.isEmpty() ? "" : ": " + firstLines(text)),
                "write the result into a file instead: --output FILE");
        }
    }

    private static File emptyFile(Path dir) throws IOException {
        return write(dir.resolve("empty"), new byte[0]).toFile();
    }

    private static String firstLines(String text) {
        return text.lines().limit(3).collect(Collectors.joining(" / "));
    }

    private static Path write(Path file, byte[] bytes) throws IOException {
        return Files.write(file, bytes);
    }

    /**
     * @param command a command
     * @return whether it is a file in a directory of the {@code PATH} (with {@code .exe} on Windows)
     */
    static boolean onPath(String command) {
        String path = System.getenv("PATH");
        if (path == null) {
            return false;
        }
        for (String dir : path.split(File.pathSeparator)) {
            if (!dir.isBlank() && (Files.isExecutable(Path.of(dir, command))
                    || Files.isExecutable(Path.of(dir, command + ".exe")))) {
                return true;
            }
        }
        return false;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + (bytes == 1 ? " byte" : " bytes");
        }
        double kb = bytes / 1024.0;
        return kb < 1024 ? String.format(Locale.ROOT, "%.1f KB", kb) : String.format(Locale.ROOT, "%.1f MB", kb / 1024);
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (var files = Files.list(dir)) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
            Files.deleteIfExists(dir);
        } catch (IOException | UncheckedIOException ex) {
            log.debug("- cannot delete '{}': {}", dir, ex.toString());
        }
    }
}
