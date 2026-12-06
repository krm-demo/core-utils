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
                    files.put(var.getKey(), Files.readString(Path.of(var.getValue()), StandardCharsets.UTF_8));
                }
            }
            for (int i = 0; i < command.size(); i++) {
                if (command.get(i).startsWith(dir.toString())) {
                    files.put("arg" + i, Files.readString(Path.of(command.get(i)), StandardCharsets.UTF_8));
                }
            }
            calls.add(new Call(command, env, input == null ? null : Files.readString(input), files));
        };
    }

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
    }

    @Test
    void namesOfTheKinds() {
        ThToolClipboard.As.Converter converter = new ThToolClipboard.As.Converter();
        assertThat(converter.convert("HTML")).isEqualTo(As.HTML);
        assertThatThrownBy(() -> converter.convert("png"))
            .hasMessageContaining("'png' is not a kind of clipboard content")
            .hasMessageContaining("auto, text, html, svg");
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
            .startsWith("copied to the clipboard as an SVG image and plain text");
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
}
