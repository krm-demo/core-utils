package org.krmdemo.core.text;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A FIGlet font ({@code .flf}, "FIGLettering Font"), read as {@code figfont.txt} of FIGlet 2.2 describes it, and
 * text set in it the way {@code figlet} does: the letters come as close as the font allows (kerning), and touching
 * letters share a column where the smushing rules of the font say so.
 * <p>
 * Four fonts of FIGlet 2.2.5 come with core-utils ({@link #BUNDLED}, under the New BSD License, see
 * {@code LICENSE-FIGlet.txt} next to them); any other {@code .flf} file can be read with {@link #parse(String, String)}.
 * Colors are not a part of a font: see {@link CuBanner}.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class FigFont {

    /** the fonts that come with core-utils, the first one is the default */
    public static final List<String> BUNDLED = List.of("standard", "small", "slant", "big");

    /** the resource folder of the bundled fonts, next to this class */
    static final String FOLDER = "figlet/";

    // the horizontal layout bits of figfont.txt
    static final int SM_EQUAL = 1;
    static final int SM_LOWLINE = 2;
    static final int SM_HIERARCHY = 4;
    static final int SM_PAIR = 8;
    static final int SM_BIGX = 16;
    static final int SM_HARDBLANK = 32;
    static final int SM_KERN = 64;
    static final int SM_SMUSH = 128;

    /** the characters a font must have: ASCII 32-126, then the German Ä Ö Ü ä ö ü ß */
    private static final int[] REQUIRED = requiredCodes();

    private static final Map<String, FigFont> CACHE = new ConcurrentHashMap<>();

    private final String name;
    private final char hardblank;
    private final int height;
    private final int smushMode;
    private final Map<Integer, String[]> chars;

    private FigFont(String name, char hardblank, int height, int smushMode, Map<Integer, String[]> chars) {
        this.name = name;
        this.hardblank = hardblank;
        this.height = height;
        this.smushMode = smushMode;
        this.chars = chars;
    }

    /**
     * @param name one of {@link #BUNDLED} (case does not matter)
     * @return the font, read once
     * @throws IllegalArgumentException for an unknown name, with the names that exist
     */
    public static FigFont of(String name) {
        String key = name == null ? BUNDLED.getFirst() : name.strip().toLowerCase(java.util.Locale.ROOT);
        if (!BUNDLED.contains(key)) {
            throw new IllegalArgumentException("no FIGlet font '" + name + "'; the fonts are: " + String.join(", ", BUNDLED));
        }
        return CACHE.computeIfAbsent(key, FigFont::load);
    }

    private static FigFont load(String key) {
        try (InputStream in = FigFont.class.getResourceAsStream(FOLDER + key + ".flf")) {
            if (in == null) {
                throw new IllegalStateException(FOLDER + key + ".flf is not on the class path");
            }
            return parse(key, new String(in.readAllBytes(), StandardCharsets.ISO_8859_1));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * Reads a font from the text of an {@code .flf} file.
     *
     * @param name    the name of the font, for messages
     * @param content the whole file
     * @return the font
     * @throws IllegalArgumentException when the text is not a FIGlet font
     */
    public static FigFont parse(String name, String content) {
        String[] lines = content.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        String header = lines[0];
        if (!header.startsWith("flf2a") || header.length() < 6) {
            throw new IllegalArgumentException(name + ": not a FIGlet font (the first line must start with 'flf2a')");
        }
        char hardblank = header.charAt(5);
        String[] fields = header.substring(6).strip().split("\\s+");
        if (fields.length < 5) {
            throw new IllegalArgumentException(name + ": the header '" + header + "' has fewer than 6 fields");
        }
        int height;
        int oldLayout;
        int commentLines;
        Integer fullLayout = null;
        try {
            height = Integer.parseInt(fields[0]);
            oldLayout = Integer.parseInt(fields[3]);
            commentLines = Integer.parseInt(fields[4]);
            if (fields.length > 6) {
                fullLayout = Integer.parseInt(fields[6]);
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(name + ": the header '" + header + "' has a field that is not a number", ex);
        }
        if (height < 1) {
            throw new IllegalArgumentException(name + ": the height of the characters must be at least 1: " + height);
        }
        int smushMode = smushMode(oldLayout, fullLayout);
        Map<Integer, String[]> chars = new HashMap<>();
        int at = 1 + commentLines;
        for (int code : REQUIRED) {
            if (at + height > lines.length) {
                break;   // a font with fewer characters: figlet accepts it, so do we
            }
            chars.put(code, glyph(lines, at, height));
            at += height;
        }
        while (at + height < lines.length) {   // code-tagged characters: "196  LATIN CAPITAL LETTER A WITH DIAERESIS"
            String tag = lines[at].strip();
            if (tag.isEmpty()) {
                at++;
                continue;
            }
            Long code = codeOf(tag.split("\\s+")[0]);
            if (code != null && code >= 0 && code <= Character.MAX_CODE_POINT) {
                chars.put(code.intValue(), glyph(lines, at + 1, height));
            }
            at += 1 + height;
        }
        return new FigFont(name, hardblank, height, smushMode, Collections.unmodifiableMap(chars));
    }

    private static int smushMode(int oldLayout, Integer fullLayout) {
        if (fullLayout != null) {
            return fullLayout & 0xFF;   // the horizontal part; the vertical one is for lines of text, not used here
        }
        if (oldLayout < 0) {
            return 0;
        }
        return oldLayout == 0 ? SM_KERN : (oldLayout & 63) | SM_SMUSH;
    }

    private static Long codeOf(String text) {
        try {
            return Long.decode(text);   // 196, 0xC4, 0304
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** the lines of one character without their end marks: the last character of a line, once or twice */
    private static String[] glyph(String[] lines, int from, int height) {
        String[] rows = new String[height];
        for (int i = 0; i < height; i++) {
            String line = lines[from + i];
            int k = line.length() - 1;
            while (k >= 0 && Character.isWhitespace(line.charAt(k))) {
                k--;
            }
            if (k >= 0) {
                char end = line.charAt(k);
                while (k >= 0 && line.charAt(k) == end) {
                    k--;
                }
            }
            rows[i] = line.substring(0, k + 1);
        }
        return rows;
    }

    private static int[] requiredCodes() {
        int[] codes = new int[95 + 7];
        for (int c = 32; c <= 126; c++) {
            codes[c - 32] = c;
        }
        int[] german = {196, 214, 220, 228, 246, 252, 223};
        System.arraycopy(german, 0, codes, 95, german.length);
        return codes;
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @return the name of the font
     */
    public String name() {
        return name;
    }

    /**
     * @return the number of text lines of one character
     */
    public int height() {
        return height;
    }

    /**
     * @param codePoint a character
     * @return whether the font has it
     */
    public boolean has(int codePoint) {
        return chars.containsKey(codePoint);
    }

    /**
     * Sets one line of text: no line breaks, no wrapping. Characters that the font does not have are left out, as
     * {@code figlet} does; a tab is a space.
     *
     * @param text the text
     * @return {@link #height()} lines of the same length, hardblanks as spaces
     */
    public List<String> render(String text) {
        StringBuilder[] out = new StringBuilder[height];
        for (int r = 0; r < height; r++) {
            out[r] = new StringBuilder();
        }
        int previousWidth = 0;
        int[] codes = text.replace('\t', ' ').codePoints().toArray();
        for (int code : codes) {
            String[] glyph = chars.get(code);
            if (glyph == null) {
                continue;
            }
            int width = glyph[0].length();
            int amount = smushAmount(out, glyph, previousWidth, width);
            int length = out[0].length();
            for (int r = 0; r < height; r++) {
                String row = pad(glyph[r], width);
                for (int k = 0; k < amount; k++) {
                    int at = length - amount + k;
                    if (at >= 0) {
                        char smushed = smush(out[r].charAt(at), row.charAt(k), previousWidth, width);
                        out[r].setCharAt(at, smushed == 0 ? row.charAt(k) : smushed);
                    }
                }
                out[r].append(row, Math.min(amount, width), width);
            }
            previousWidth = width;
        }
        List<String> rows = new ArrayList<>(height);
        int width = Arrays.stream(out).mapToInt(StringBuilder::length).max().orElse(0);
        for (StringBuilder row : out) {
            rows.add(pad(row.toString().replace(hardblank, ' '), width));
        }
        return rows;
    }

    private static String pad(String row, int width) {
        return row.length() >= width ? row : row + " ".repeat(width - row.length());
    }

    /** how many columns the next character moves to the left: smushamt() of figlet.c */
    private int smushAmount(StringBuilder[] out, String[] glyph, int previousWidth, int width) {
        if ((smushMode & (SM_SMUSH | SM_KERN)) == 0) {
            return 0;
        }
        int max = width;
        for (int r = 0; r < height; r++) {
            StringBuilder line = out[r];
            int lineEnd = line.length();
            char ch1 = 0;
            for (; ; lineEnd--) {   // the last character of the line that is not a space
                ch1 = lineEnd < line.length() ? line.charAt(lineEnd) : 0;
                if (!(lineEnd > 0 && (ch1 == 0 || ch1 == ' '))) {
                    break;
                }
            }
            String row = glyph[r];
            int charStart = 0;
            while (charStart < row.length() && row.charAt(charStart) == ' ') {
                charStart++;
            }
            char ch2 = charStart < row.length() ? row.charAt(charStart) : 0;
            int amount = charStart + line.length() - 1 - lineEnd;
            if (ch1 == 0 || ch1 == ' ') {
                amount++;
            } else if (ch2 != 0 && smush(ch1, ch2, previousWidth, width) != 0) {
                amount++;
            }
            max = Math.min(max, amount);
        }
        return Math.max(0, max);
    }

    /** what two characters in the same place become, or 0 when they cannot share it: smushem() of figlet.c */
    char smush(char left, char right, int previousWidth, int width) {
        if (left == ' ') {
            return right;
        }
        if (right == ' ') {
            return left;
        }
        if (previousWidth < 2 || width < 2) {
            return 0;
        }
        if ((smushMode & SM_SMUSH) == 0) {
            return 0;   // kerning only
        }
        if ((smushMode & 63) == 0) {   // universal smushing: the later character wins, but not over a hardblank
            if (left == hardblank) {
                return right;
            }
            if (right == hardblank) {
                return left;
            }
            return right;
        }
        if ((smushMode & SM_HARDBLANK) != 0 && left == hardblank && right == hardblank) {
            return left;
        }
        if (left == hardblank || right == hardblank) {
            return 0;
        }
        if ((smushMode & SM_EQUAL) != 0 && left == right) {
            return left;
        }
        if ((smushMode & SM_LOWLINE) != 0) {
            if (left == '_' && in("|/\\[]{}()<>", right)) {
                return right;
            }
            if (right == '_' && in("|/\\[]{}()<>", left)) {
                return left;
            }
        }
        if ((smushMode & SM_HIERARCHY) != 0) {
            String[] classes = {"|", "/\\", "[]", "{}", "()", "<>"};
            for (int i = 0; i < classes.length; i++) {
                String higher = String.join("", Arrays.copyOfRange(classes, i + 1, classes.length));
                if (in(classes[i], left) && in(higher, right)) {
                    return right;
                }
                if (in(classes[i], right) && in(higher, left)) {
                    return left;
                }
            }
        }
        if ((smushMode & SM_PAIR) != 0) {
            String pair = "" + left + right;
            if (List.of("[]", "][", "{}", "}{", "()", ")(").contains(pair)) {
                return '|';
            }
        }
        if ((smushMode & SM_BIGX) != 0) {
            if (left == '/' && right == '\\') {
                return '|';
            }
            if (left == '\\' && right == '/') {
                return 'Y';
            }
            if (left == '>' && right == '<') {
                return 'X';
            }
        }
        return 0;
    }

    private static boolean in(String set, char c) {
        return set.indexOf(c) >= 0;
    }

    @Override
    public String toString() {
        return "FigFont[" + name + ", height " + height + ", " + chars.size() + " characters]";
    }
}
