package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.dump.TerminalSkin;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One colored sample in the window of every skin, light and dark: for {@code docs/th-tool.md} (pictures in
 * {@code docs/images/record}, written by {@code ./gradlew :th-tool:updateDocs}) and for the demo report (group 7).
 */
final class SkinPictures {

    static final Path IMAGES = Path.of("docs/images/record");

    static final String TITLE = "$ ./gradlew test";

    /** a test run: colors, bold, a progress bar of blocks, symbols */
    static final String SAMPLE = "\u001B[1m> Task :core-utils:test\u001B[0m\n"
        + "\u001B[32m✓\u001B[0m CuAnsiTest  \u001B[32m28 passed\u001B[0m\n"
        + "\u001B[31m✗\u001B[0m CuGifTest   \u001B[31m1 failed\u001B[0m → \u001B[33mCuGifTest.java:42\u001B[0m\n"
        + "\u001B[36m[████████████▌       ]\u001B[0m 62%\n";

    private SkinPictures() {
    }

    /**
     * @return {@code docs/images/record/SKIN.svg} and {@code SKIN-dark.svg} for every skin
     */
    static Map<Path, String> pictures() {
        Map<Path, String> pictures = new LinkedHashMap<>();
        for (TerminalSkin skin : TerminalSkin.values()) {
            CuAnsi ansi = CuAnsi.of(SAMPLE).terminal(TITLE).skin(skin);
            pictures.put(IMAGES.resolve(skin.id + ".svg"), ansi.svg());
            pictures.put(IMAGES.resolve(skin.id + "-dark.svg"), ansi.theme(DumpTheme.DARK).svg());
        }
        return pictures;
    }
}
