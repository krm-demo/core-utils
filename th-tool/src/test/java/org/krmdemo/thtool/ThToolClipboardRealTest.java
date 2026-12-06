package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.krmdemo.thtool.ThToolClipboard.As;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link ThToolClipboard} on the <b>real</b> clipboard of this system: puts text and HTML there and reads them back
 * with the tools of the system. Where there is no clipboard (a container without a display), checks the error.
 * <p>
 * It replaces what is on the clipboard, so it runs only with {@code TH_TOOL_CLIP_REAL=1}: the workflow
 * {@code os-matrix} sets it on Ubuntu (Xvfb and xclip), Red Hat (no display), macOS and Windows.
 */
@EnabledIfEnvironmentVariable(named = "TH_TOOL_CLIP_REAL", matches = "1")
class ThToolClipboardRealTest {

    static final String TEXT = "th-tool --clip: Привет, Ёлка ✓ " + System.nanoTime();
    static final String HTML = "<!DOCTYPE html><html><body><h1>th-tool</h1><p>Ёлка ✓ " + System.nanoTime()
        + "</p></body></html>";

    static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    static final boolean WINDOWS = OS.startsWith("windows");
    static final boolean MAC = OS.startsWith("mac");
    static final boolean DISPLAY = WINDOWS || MAC || System.getenv("DISPLAY") != null
        || System.getenv("WAYLAND_DISPLAY") != null;

    @Test
    void text() throws Exception {
        if (!DISPLAY) {
            assertThatThrownBy(() -> ThToolClipboard.copy(TEXT, As.TEXT, null))
                .isInstanceOf(ThToolException.class)
                .hasMessageStartingWith("no clipboard here: no graphical session");
            return;
        }
        assertThat(ThToolClipboard.copy(TEXT, As.TEXT, null)).startsWith("copied to the clipboard as text");
        assertThat(paste("text")).isEqualTo(TEXT);
    }

    @Test
    void html() throws Exception {
        if (!DISPLAY) {
            return;
        }
        String note = ThToolClipboard.copy(HTML, As.AUTO, "card.html");
        assertThat(note).startsWith("copied to the clipboard as HTML");
        assertThat(paste("html")).contains("<h1>th-tool</h1>").contains(HTML.substring(HTML.indexOf("Ёлка")));
        if (MAC || WINDOWS) {
            assertThat(paste("text")).isEqualTo(HTML);  // the source as plain text too
        }
    }

    /** what the clipboard holds as text or as HTML, read by the tools of the system */
    static String paste(String kind) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        if (MAC) {
            cmd.addAll(List.of("osascript", "-l", "JavaScript", "-e",
                "ObjC.import('AppKit'); ObjC.unwrap($.NSPasteboard.generalPasteboard.stringForType('"
                    + (kind.equals("html") ? "public.html" : "public.utf8-plain-text") + "'))"));
        } else if (WINDOWS) {
            String script = "[Console]::OutputEncoding = [Text.Encoding]::UTF8; Add-Type -AssemblyName "
                + "System.Windows.Forms; " + (kind.equals("html")
                ? "[System.Windows.Forms.Clipboard]::GetText([System.Windows.Forms.TextDataFormat]::Html)"
                : "[System.Windows.Forms.Clipboard]::GetText()");
            cmd.addAll(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", script));
        } else if (System.getenv("WAYLAND_DISPLAY") != null) {
            cmd.addAll(List.of("wl-paste", "--no-newline", "--type", kind.equals("html") ? "text/html" : "text/plain"));
        } else {
            cmd.addAll(List.of("xclip", "-o", "-selection", "clipboard", "-t",
                kind.equals("html") ? "text/html" : "UTF8_STRING"));
        }
        Process process = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] out = process.getInputStream().readAllBytes();
        assertThat(process.waitFor(30, TimeUnit.SECONDS)).as("%s finishes", cmd.get(0)).isTrue();
        assertThat(process.exitValue()).as("exit code of %s", cmd.get(0)).isZero();
        String text = new String(out, StandardCharsets.UTF_8);
        return WINDOWS || MAC ? text.stripTrailing() : text;  // powershell and osascript add a line end
    }
}
