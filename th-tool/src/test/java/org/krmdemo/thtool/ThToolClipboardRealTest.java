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
        // Windows wraps the body in <!--StartFragment--> ... <!--EndFragment--> (CF_HTML)
        String paragraph = HTML.substring(HTML.indexOf("<p>"), HTML.indexOf("</p>") + 4);
        assertThat(paste("html")).contains("<h1>th-tool</h1>").contains(paragraph);
        if (MAC || WINDOWS) {
            assertThat(paste("text")).isEqualTo(HTML);  // the source as plain text too
        }
    }

    @Test
    void png() throws Exception {
        if (!DISPLAY) {
            return;
        }
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"40\" height=\"30\"><rect x=\"5\" y=\"5\""
            + " width=\"30\" height=\"20\" fill=\"#d62728\"/><!-- " + System.nanoTime() + " --></svg>";
        String note = ThToolClipboard.copy(svg, As.AUTO, "card.svg");
        if (MAC || WINDOWS) {
            assertThat(note).startsWith("copied to the clipboard as a PNG image, an SVG image and plain text");
            assertThat(paste("text")).isEqualTo(svg);
        } else {
            assertThat(note).startsWith("copied to the clipboard as a PNG image");
        }
        byte[] png = pastePng();
        java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        assertThat(image).as("the clipboard holds a PNG").isNotNull();
        assertThat(image.getWidth()).isEqualTo(80);
        assertThat(image.getRGB(40, 30) & 0xFFFFFF).isEqualTo(0xd62728);
    }

    /** the PNG on the clipboard, read by the tools of the system */
    static byte[] pastePng() throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        if (MAC) {
            cmd.addAll(List.of("osascript", "-l", "JavaScript", "-e",
                "ObjC.import('AppKit'); var d = $.NSPasteboard.generalPasteboard.dataForType('public.png');"
                    + " d.isNil() ? '' : ObjC.unwrap(d.base64EncodedStringWithOptions(0))"));
        } else if (WINDOWS) {
            String script = "Add-Type -AssemblyName System.Windows.Forms; "
                + "$s = [System.Windows.Forms.Clipboard]::GetData('PNG'); "
                + "[Console]::Out.Write([Convert]::ToBase64String($s.ToArray()))";
            cmd.addAll(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-EncodedCommand",
                java.util.Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE))));
        } else if (System.getenv("WAYLAND_DISPLAY") != null) {
            cmd.addAll(List.of("sh", "-c", "wl-paste --type image/png | base64 -w0"));
        } else {
            cmd.addAll(List.of("sh", "-c", "xclip -o -selection clipboard -t image/png | base64 -w0"));
        }
        Process process = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] out = process.getInputStream().readAllBytes();
        assertThat(process.waitFor(30, TimeUnit.SECONDS)).as("%s finishes", cmd.get(0)).isTrue();
        assertThat(process.exitValue()).as("exit code of %s", cmd.get(0)).isZero();
        return java.util.Base64.getDecoder().decode(new String(out, StandardCharsets.US_ASCII).strip());
    }

    /** PowerShell: prints the format "HTML Format" of the clipboard, its bytes decoded as UTF-8 */
    static final String WIN32_HTML_READER = """
        Add-Type -Namespace W -Name Clip -MemberDefinition '
          [DllImport("user32.dll")] public static extern bool OpenClipboard(System.IntPtr owner);
          [DllImport("user32.dll")] public static extern bool CloseClipboard();
          [DllImport("user32.dll")] public static extern uint RegisterClipboardFormat(string name);
          [DllImport("user32.dll")] public static extern System.IntPtr GetClipboardData(uint format);
          [DllImport("kernel32.dll")] public static extern System.IntPtr GlobalLock(System.IntPtr mem);
          [DllImport("kernel32.dll")] public static extern bool GlobalUnlock(System.IntPtr mem);
          [DllImport("kernel32.dll")] public static extern System.UIntPtr GlobalSize(System.IntPtr mem);'
        if (-not [W.Clip]::OpenClipboard([IntPtr]::Zero)) { throw 'cannot open the clipboard' }
        try {
          $h = [W.Clip]::GetClipboardData([W.Clip]::RegisterClipboardFormat('HTML Format'))
          if ($h -eq [IntPtr]::Zero) { throw 'no HTML Format on the clipboard' }
          $p = [W.Clip]::GlobalLock($h)
          $bytes = New-Object byte[] ([W.Clip]::GlobalSize($h).ToUInt64())
          [Runtime.InteropServices.Marshal]::Copy($p, $bytes, 0, $bytes.Length)
          [void][W.Clip]::GlobalUnlock($h)
          [Console]::Out.Write([Text.Encoding]::UTF8.GetString($bytes).TrimEnd([char]0))
        } finally { [void][W.Clip]::CloseClipboard() }
        """;

    /** what the clipboard holds as text or as HTML, read by the tools of the system */
    static String paste(String kind) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        if (MAC) {
            cmd.addAll(List.of("osascript", "-l", "JavaScript", "-e",
                "ObjC.import('AppKit'); ObjC.unwrap($.NSPasteboard.generalPasteboard.stringForType('"
                    + (kind.equals("html") ? "public.html" : "public.utf8-plain-text") + "'))"));
        } else if (WINDOWS) {
            // HTML: the raw bytes of "HTML Format" (UTF-8 by its specification), read through Win32 as Word or a
            // browser reads them; Clipboard.GetText(Html) of .NET decodes them with the wrong code page
            String script = "[Console]::OutputEncoding = [Text.Encoding]::UTF8; " + (kind.equals("html")
                ? WIN32_HTML_READER
                : "Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.Clipboard]::GetText()");
            cmd.addAll(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-EncodedCommand",
                java.util.Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE))));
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
