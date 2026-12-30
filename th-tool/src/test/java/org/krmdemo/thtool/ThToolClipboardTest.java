package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.krmdemo.thtool.ThToolClipboard.As;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link ThToolClipboard}: the kind of the content, the tool of each system, the format "HTML Format" of Windows
 * and the errors. Nothing touches the real clipboard: the commands are recorded by a fake runner.
 */
class ThToolClipboardTest {

    private final ThToolClipboard.Runner realRunner = ThToolClipboard.runner;
    private final Supplier<ThToolClipboard.Backend> realBackend = ThToolClipboard.backendOfThisSystem;

    /** a command that would run, with the files it would read */
    record Call(List<String> command, Map<String, String> env, String input, Map<String, String> files) {
    }

    final List<Call> calls = new ArrayList<>();

    @AfterEach
    void restore() {
        ThToolClipboard.runner = realRunner;
        ThToolClipboard.backendOfThisSystem = realBackend;
    }

    void record(ThToolClipboard.Backend backend) {
        ThToolClipboard.backendOfThisSystem = () -> backend;
        ThToolClipboard.runner = (command, env, input, dir) -> {
            Map<String, String> files = new java.util.TreeMap<>();
            for (Map.Entry<String, String> var : env.entrySet()) {
                if (var.getKey().startsWith("TH_TOOL_CLIP_")) {
                    files.put(var.getKey(), read(Path.of(var.getValue())));
                }
            }
            for (int i = 0; i < command.size(); i++) {
                if (command.get(i).startsWith(dir.toString())) {
                    files.put("arg" + i, read(Path.of(command.get(i))));
                }
            }
            calls.add(new Call(command, env, input == null ? null : read(input), files));
        };
    }

    /** a file as text, or {@code PNG <width>x<height>} for a PNG */
    static String read(Path file) throws java.io.IOException {
        byte[] bytes = Files.readAllBytes(file);
        if (bytes.length > 24 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(bytes);
            return "PNG " + b.getInt(16) + "x" + b.getInt(20);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    static final String SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"30\" height=\"20\">"
        + "<rect width=\"10\" height=\"10\" fill=\"red\"/></svg>";

    // ------------------------------------------- kind --------------------------------------------

    @Test
    void kindByTheNameThenByTheContent() {
        assertThat(ThToolClipboard.kindOf(As.AUTO, "page.html", "anything")).isEqualTo(As.HTML);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "plot.svg", "anything")).isEqualTo(As.SVG);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "json-html", "{")).isEqualTo(As.HTML);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "yaml-svg", "{")).isEqualTo(As.SVG);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "README.md", "<html>")).as("the name wins").isEqualTo(As.TEXT);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "text", "  <svg xmlns='...'>")).isEqualTo(As.SVG);
        assertThat(ThToolClipboard.kindOf(null, null, "<?xml version='1.0'?>\n<svg>")).isEqualTo(As.SVG);
        assertThat(ThToolClipboard.kindOf(null, "text", "<!DOCTYPE html><html>")).isEqualTo(As.HTML);
        assertThat(ThToolClipboard.kindOf(null, "json", "{\"a\": 1}")).isEqualTo(As.TEXT);
        assertThat(ThToolClipboard.kindOf(As.TEXT, "plot.svg", "<svg>")).as("asked for").isEqualTo(As.TEXT);
        assertThat(ThToolClipboard.kindOf(As.AUTO, "card.png", "<svg>")).isEqualTo(As.PNG);
    }

    @Test
    void namesOfTheKinds() {
        ThToolClipboard.As.Converter converter = new ThToolClipboard.As.Converter();
        assertThat(converter.convert("HTML")).isEqualTo(As.HTML);
        assertThat(converter.convert("png")).isEqualTo(As.PNG);
        assertThatThrownBy(() -> converter.convert("jpg"))
            .hasMessageContaining("'jpg' is not a kind of clipboard content")
            .hasMessageContaining("auto, text, html, svg, png");
    }

    // ------------------------------------------- systems --------------------------------------------

    @Test
    void theToolOfEachSystem() {
        assertThat(ThToolClipboard.backend("Windows 11", Map.of(), c -> false))
            .isEqualTo(new ThToolClipboard.Windows(false));
        assertThat(ThToolClipboard.backend("Mac OS X", Map.of(), c -> false)).isEqualTo(new ThToolClipboard.MacOs());
        assertThat(ThToolClipboard.backend("Linux", Map.of("WSL_DISTRO_NAME", "Ubuntu"), "powershell.exe"::equals))
            .isEqualTo(new ThToolClipboard.Windows(true));
        assertThat(ThToolClipboard.backend("Linux", Map.of("WAYLAND_DISPLAY", "wayland-0", "DISPLAY", ":0"), c -> true))
            .isEqualTo(new ThToolClipboard.Linux("wl-copy"));
        assertThat(ThToolClipboard.backend("Linux", Map.of("WAYLAND_DISPLAY", "wayland-0", "DISPLAY", ":0"),
            "xclip"::equals)).as("XWayland").isEqualTo(new ThToolClipboard.Linux("xclip"));
        assertThat(ThToolClipboard.backend("Linux", Map.of("DISPLAY", ":0"), c -> true))
            .isEqualTo(new ThToolClipboard.Linux("xclip"));
    }

    @Test
    void noClipboardOrNoTool() {
        assertThatThrownBy(() -> ThToolClipboard.backend("Linux", Map.of(), c -> true))
            .isInstanceOf(ThToolException.class)
            .hasMessageContaining("no clipboard here: no graphical session")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("--output FILE"));
        assertThatThrownBy(() -> ThToolClipboard.backend("Linux", Map.of("DISPLAY", ":0"), c -> false))
            .hasMessage("no clipboard tool: 'xclip' is not on the PATH")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("sudo apt install xclip"));
        assertThatThrownBy(() -> ThToolClipboard.backend("Linux", Map.of("WAYLAND_DISPLAY", "w"), c -> false))
            .hasMessage("no clipboard tool: 'wl-copy' is not on the PATH")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("wl-clipboard"));
    }

    @Test
    void tooLarge() {
        record(new ThToolClipboard.Linux("xclip"));
        String huge = "x".repeat(ThToolClipboard.MAX_BYTES + 1);
        assertThatThrownBy(() -> ThToolClipboard.copy(huge, As.TEXT, null))
            .hasMessageStartingWith("the result is too large for the clipboard: 16.0 MB")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("--output FILE"));
        assertThat(calls).isEmpty();
    }

    // ------------------------------------------- commands --------------------------------------------

    @Test
    void linuxKeepsOneFormat() {
        record(new ThToolClipboard.Linux("xclip"));
        assertThat(ThToolClipboard.copy("<p>Привет</p>", As.HTML, null))
            .isEqualTo("copied to the clipboard as HTML (--clip-as=text for its source) (19 bytes)");
        assertThat(calls.get(0).command()).containsExactly("xclip", "-selection", "clipboard", "-t", "text/html");
        assertThat(calls.get(0).input()).isEqualTo("<p>Привет</p>");

        record(new ThToolClipboard.Linux("wl-copy"));
        ThToolClipboard.copy("hello", As.TEXT, null);
        assertThat(calls.get(1).command()).containsExactly("wl-copy", "--type", "text/plain;charset=utf-8");
    }

    @Test
    void macOsTextAndHtml() {
        record(new ThToolClipboard.MacOs());
        assertThat(ThToolClipboard.copy("hello", As.AUTO, "note.txt"))
            .isEqualTo("copied to the clipboard as text (5 bytes)");
        assertThat(calls.get(0).command()).containsExactly("pbcopy");
        assertThat(calls.get(0).env()).containsEntry("LC_CTYPE", "UTF-8");

        assertThat(ThToolClipboard.copy("<svg/>", As.AUTO, null))
            .as("an SVG that cannot be drawn still goes as SVG, with the reason")
            .startsWith("copied to the clipboard as an SVG image and plain text")
            .endsWith("; no PNG: <svg>: the size is unknown (no width and height, no viewBox)");
        Call svg = calls.get(1);
        assertThat(svg.command().subList(0, 3)).containsExactly("osascript", "-l", "JavaScript");
        assertThat(svg.command()).contains("public.svg-image", "public.utf8-plain-text");
        assertThat(svg.files()).containsValue("<svg/>");
    }

    @Test
    void windowsHtmlAndText() {
        record(new ThToolClipboard.Windows(false));
        assertThat(ThToolClipboard.copy("<b>bold</b>", As.AUTO, "page.html"))
            .isEqualTo("copied to the clipboard as HTML and plain text (11 bytes)");
        Call call = calls.get(0);
        assertThat(call.command().subList(0, 4))
            .containsExactly("powershell.exe", "-NoProfile", "-NonInteractive", "-STA");
        String script = new String(Base64.getDecoder().decode(call.command().get(5)), StandardCharsets.UTF_16LE);
        assertThat(script).contains("SetDataObject($d, $true");
        assertThat(call.files()).containsEntry("TH_TOOL_CLIP_TEXT", "<b>bold</b>");
        assertThat(call.files().get("TH_TOOL_CLIP_HTML")).startsWith("Version:0.9\r\n")
            .contains("<!--StartFragment--><b>bold</b><!--EndFragment-->");
        assertThat(call.env()).doesNotContainKey("WSLENV");

        record(new ThToolClipboard.Windows(true));
        ThToolClipboard.copy("text", As.TEXT, null);
        assertThat(calls.get(1).env()).containsEntry("WSLENV", "TH_TOOL_CLIP_TEXT/p");
    }

    // ------------------------------------------- PNG --------------------------------------------

    @Test
    void macOsPngFirstThenSvgAndText() {
        record(new ThToolClipboard.MacOs());
        assertThat(ThToolClipboard.copy(SVG, As.AUTO, "card.svg"))
            .startsWith("copied to the clipboard as a PNG image, an SVG image and plain text (");
        List<String> cmd = calls.get(0).command();
        assertThat(cmd.subList(5, cmd.size()).stream().filter(a -> a.startsWith("public.")).toList())
            .containsExactly("public.png", "public.svg-image", "public.utf8-plain-text");
        assertThat(calls.get(0).files()).containsValues("PNG 60x40", SVG);

        assertThat(ThToolClipboard.copy(SVG, As.PNG, null)).startsWith("copied to the clipboard as a PNG image (");
        assertThat(calls.get(1).command()).contains("public.png").doesNotContain("public.svg-image");
        assertThat(ThToolClipboard.copy(SVG, As.SVG, null)).as("asked for SVG: no PNG")
            .startsWith("copied to the clipboard as an SVG image and plain text");
        assertThat(calls.get(2).command()).doesNotContain("public.png");
    }

    @Test
    void windowsPngNextToSvgAndText() {
        record(new ThToolClipboard.Windows(true));
        assertThat(ThToolClipboard.copy(SVG, As.AUTO, null))
            .startsWith("copied to the clipboard as a PNG image, an SVG image and plain text");
        Call call = calls.get(0);
        assertThat(call.files()).containsEntry("TH_TOOL_CLIP_PNG", "PNG 60x40").containsEntry("TH_TOOL_CLIP_SVG", SVG)
            .containsEntry("TH_TOOL_CLIP_TEXT", SVG);
        assertThat(call.env().get("WSLENV")).contains("TH_TOOL_CLIP_PNG/p");
        String script = new String(Base64.getDecoder().decode(call.command().get(5)), StandardCharsets.UTF_16LE);
        assertThat(script).contains("SetData('PNG'", "SetImage(");

        ThToolClipboard.copy(SVG, As.PNG, null);
        assertThat(calls.get(1).files()).containsOnlyKeys("TH_TOOL_CLIP_PNG");
    }

    @Test
    void linuxPngForAuto() {
        record(new ThToolClipboard.Linux("wl-copy"));
        assertThat(ThToolClipboard.copy(SVG, As.AUTO, "plot.svg")).startsWith("copied to the clipboard as a PNG image "
            + "(--clip-as=svg for the SVG, --clip-as=text for its source)");
        assertThat(calls.get(0).command()).containsExactly("wl-copy", "--type", "image/png");
        assertThat(calls.get(0).input()).isEqualTo("PNG 60x40");

        record(new ThToolClipboard.Linux("xclip"));
        ThToolClipboard.copy(SVG, As.SVG, null);
        assertThat(calls.get(1).command()).containsExactly("xclip", "-selection", "clipboard", "-t", "image/svg+xml");
        ThToolClipboard.copy(SVG, As.PNG, null);
        assertThat(calls.get(2).command()).containsExactly("xclip", "-selection", "clipboard", "-t", "image/png");
    }

    @Test
    void pngOfNoSvgIsAnError() {
        record(new ThToolClipboard.MacOs());
        assertThatThrownBy(() -> ThToolClipboard.copy("hello", As.PNG, null))
            .isInstanceOf(ThToolException.class)
            .hasMessage("--clip-as=png: the result is not SVG, so there is no picture to draw");
        assertThatThrownBy(() -> ThToolClipboard.copy("<svg width='5' height='5'><text>A</text></svg>", As.PNG, null))
            .hasMessageStartingWith("--clip-as=png: cannot draw the SVG as PNG: the SVG element <text>");
        assertThat(calls).isEmpty();
    }

    // ------------------------------------------- HTML Format --------------------------------------------

    @Test
    void htmlFormatOfWindows() {
        String page = "<!DOCTYPE html><html><head><title>t</title></head>"
            + "<body class=\"x\"><p>Привет, π</p></body></html>";
        byte[] cf = ThToolClipboard.cfHtml(page);
        String header = new String(cf, StandardCharsets.ISO_8859_1);
        int startHtml = number(header, "StartHTML");
        int endHtml = number(header, "EndHTML");
        int startFragment = number(header, "StartFragment");
        int endFragment = number(header, "EndFragment");
        assertThat(endHtml).isEqualTo(cf.length);
        assertThat(new String(Arrays.copyOfRange(cf, startHtml, endHtml), StandardCharsets.UTF_8))
            .startsWith("<!DOCTYPE html>").endsWith("</html>");
        assertThat(new String(Arrays.copyOfRange(cf, startFragment, endFragment), StandardCharsets.UTF_8))
            .as("the body, with its non-ASCII letters counted in bytes").isEqualTo("<p>Привет, π</p>");

        byte[] fragment = ThToolClipboard.cfHtml("<i>x</i>");
        String text = new String(fragment, StandardCharsets.UTF_8);
        assertThat(new String(Arrays.copyOfRange(fragment, number(text, "StartFragment"), number(text, "EndFragment")),
            StandardCharsets.UTF_8)).isEqualTo("<i>x</i>");
        assertThat(text).contains("<html><body><!--StartFragment-->");
    }

    private static int number(String header, String name) {
        return Integer.parseInt(header.replaceAll("(?s).*" + name + ":(\\d+).*", "$1"));
    }

    // ------------------------------------------- the real runner --------------------------------------------

    /** the java of this JVM: a command that is there on every system */
    static String java() {
        return ProcessHandle.current().info().command().orElseThrow();
    }

    /** the real runner, with a harmless command: what a tool that fails or is missing gives */
    @Test
    void theRealRunnerSaysWhatFailed(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        realRunner.run(List.of(java(), "-version"), Map.of("TH_TOOL_TEST", "1"), null, dir);
        Path input = Files.writeString(dir.resolve("in.txt"), "text");
        realRunner.run(List.of(java(), "-version"), Map.of(), input, dir);

        assertThatThrownBy(() -> realRunner.run(List.of(java(), "-XX:+ThisOptionDoesNotExist"), Map.of(), null, dir))
            .isInstanceOf(ThToolException.class)
            .hasMessageContaining("' failed with exit code 1: ").hasMessageContaining("ThisOptionDoesNotExist")
            .satisfies(ex -> assertThat(((ThToolException) ex).getMessage().lines().count()).isEqualTo(1));

        assertThatThrownBy(() -> realRunner.run(List.of("th-tool-no-such-clipboard-tool"), Map.of(), null, dir))
            .isInstanceOf(ThToolException.class)
            .hasMessageStartingWith("cannot copy to the clipboard: 'th-tool-no-such-clipboard-tool' does not start (")
            .satisfies(ex -> assertThat(((ThToolException) ex).getHint()).contains("--output FILE"));
    }

    /** a tool that cannot be run at all, and one that is not on the PATH */
    @Test
    void aToolThatCannotRun() {
        record(new ThToolClipboard.Linux("xclip"));
        ThToolClipboard.runner = (command, env, input, dir) -> {
            throw new java.io.IOException("no such file");
        };
        assertThatThrownBy(() -> ThToolClipboard.copy("text", As.TEXT, null))
            .isInstanceOf(ThToolException.class).hasMessage("cannot copy to the clipboard: no such file");
        assertThat(ThToolClipboard.onPath("th-tool-no-such-clipboard-tool")).isFalse();
        assertThat(new ThToolClipboard.MacOs().formats(As.HTML, false)).isEqualTo("as HTML and plain text");
    }
}
