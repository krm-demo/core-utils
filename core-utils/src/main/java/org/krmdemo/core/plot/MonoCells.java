package org.krmdemo.core.plot;

/**
 * Characters of a terminal cell that need no font: box drawing ({@code ─ │ ┌ ┼ ━ ╭ ═}, U+2500...U+257F) and block
 * elements ({@code █ ▀ ▌ ▏ ░ ▒ ▓ ▖ ▟}, U+2580...U+259F) as lines and rectangles that fill the cell, so neighbours join
 * up the way they do in a terminal (progress bars of Gradle, tables, trees); and an empty box for any character that
 * has no glyph at all. The path data has its left baseline at (0, 0) like a glyph; a cell reaches from
 * {@code -0.95 * size} above the baseline to {@code 0.35 * size} below it, the line height of 1.3 that terminal
 * pictures use.
 */
final class MonoCells {

    private MonoCells() {
    }

    private static final double TOP = -0.95;
    private static final double BOTTOM = 0.35;

    /**
     * @param cp    a code point
     * @param w     the width of the cell
     * @param size  the font size
     * @return the path of a box drawing or block character, or {@code null} for any other character
     */
    static String box(int cp, double w, double size) {
        if (cp >= 0x2580 && cp <= 0x259F) {
            return block(cp, w, size);
        }
        if (cp >= 0x2800 && cp <= 0x28FF) {
            return braille(cp, w, size);
        }
        int[] arms = arms(cp);   // up, right, down, left: 0 none, 1 light, 2 heavy, 3 double
        if (arms == null) {
            return null;
        }
        double top = TOP * size;
        double bottom = BOTTOM * size;
        double cx = w / 2;
        double cy = (top + bottom) / 2;
        double light = Math.max(1, size * 0.08);
        StringBuilder d = new StringBuilder();
        double center = 0;
        for (int arm : arms) {
            center = Math.max(center, arm == 2 ? light * 2 : arm == 3 ? light * 3 : arm == 1 ? light : 0);
        }
        for (int i = 0; i < 4; i++) {
            int arm = arms[i];
            if (arm == 0) {
                continue;
            }
            double t = arm == 2 ? light * 2 : light;
            double[] offsets = arm == 3 ? new double[]{-light, light} : new double[]{0};
            for (double o : offsets) {
                switch (i) {
                    case 0 -> rect(d, cx + o - t / 2, top, cx + o + t / 2, cy + center / 2);
                    case 1 -> rect(d, cx - center / 2, cy + o - t / 2, w, cy + o + t / 2);
                    case 2 -> rect(d, cx + o - t / 2, cy - center / 2, cx + o + t / 2, bottom);
                    default -> rect(d, 0, cy + o - t / 2, cx + center / 2, cy + o + t / 2);
                }
            }
        }
        return d.toString();
    }

    /**
     * A braille pattern: up to eight square dots in two columns and four rows of the cell, so that braille plots
     * (drawille, plotext, btop) read as dots on a grid. Dots 1-2-3-7 are the left column, 4-5-6-8 the right one.
     */
    private static String braille(int cp, double w, double size) {
        int bits = cp - 0x2800;
        int[][] dots = {{0, 0}, {0, 1}, {0, 2}, {1, 0}, {1, 1}, {1, 2}, {0, 3}, {1, 3}};   // bit -> column, row
        double top = TOP * size;
        double rowHeight = (BOTTOM - TOP) * size / 4;
        double dot = Math.min(w / 2, rowHeight) * 0.55;
        StringBuilder d = new StringBuilder();
        for (int bit = 0; bit < 8; bit++) {
            if ((bits & (1 << bit)) != 0) {
                double cx = w * (dots[bit][0] == 0 ? 0.25 : 0.75);
                double cy = top + rowHeight * (dots[bit][1] + 0.5);
                rect(d, cx - dot / 2, cy - dot / 2, cx + dot / 2, cy + dot / 2);
            }
        }
        return d.toString();
    }

    /** up, right, down, left of a box drawing character, or {@code null} for one that is not drawn */
    private static int[] arms(int cp) {
        return switch (cp) {
            case 0x2500, 0x2504, 0x2508, 0x254C -> new int[]{0, 1, 0, 1};
            case 0x2501, 0x2505, 0x2509, 0x254D -> new int[]{0, 2, 0, 2};
            case 0x2502, 0x2506, 0x250A, 0x254E -> new int[]{1, 0, 1, 0};
            case 0x2503, 0x2507, 0x250B, 0x254F -> new int[]{2, 0, 2, 0};
            case 0x250C, 0x256D -> new int[]{0, 1, 1, 0};
            case 0x250F -> new int[]{0, 2, 2, 0};
            case 0x2510, 0x256E -> new int[]{0, 0, 1, 1};
            case 0x2513 -> new int[]{0, 0, 2, 2};
            case 0x2514, 0x2570 -> new int[]{1, 1, 0, 0};
            case 0x2517 -> new int[]{2, 2, 0, 0};
            case 0x2518, 0x256F -> new int[]{1, 0, 0, 1};
            case 0x251B -> new int[]{2, 0, 0, 2};
            case 0x251C -> new int[]{1, 1, 1, 0};
            case 0x2523 -> new int[]{2, 2, 2, 0};
            case 0x2524 -> new int[]{1, 0, 1, 1};
            case 0x252B -> new int[]{2, 0, 2, 2};
            case 0x252C -> new int[]{0, 1, 1, 1};
            case 0x2533 -> new int[]{0, 2, 2, 2};
            case 0x2534 -> new int[]{1, 1, 0, 1};
            case 0x253B -> new int[]{2, 2, 0, 2};
            case 0x253C -> new int[]{1, 1, 1, 1};
            case 0x254B -> new int[]{2, 2, 2, 2};
            case 0x2550 -> new int[]{0, 3, 0, 3};
            case 0x2551 -> new int[]{3, 0, 3, 0};
            case 0x2574 -> new int[]{0, 0, 0, 1};
            case 0x2575 -> new int[]{1, 0, 0, 0};
            case 0x2576 -> new int[]{0, 1, 0, 0};
            case 0x2577 -> new int[]{0, 0, 1, 0};
            case 0x2578 -> new int[]{0, 0, 0, 2};
            case 0x2579 -> new int[]{2, 0, 0, 0};
            case 0x257A -> new int[]{0, 2, 0, 0};
            case 0x257B -> new int[]{0, 0, 2, 0};
            default -> null;
        };
    }

    private static String block(int cp, double w, double size) {
        double top = TOP * size;
        double bottom = BOTTOM * size;
        double h = bottom - top;
        double midX = w / 2;
        double midY = top + h / 2;
        StringBuilder d = new StringBuilder();
        if (cp == 0x2580) {
            rect(d, 0, top, w, midY);
        } else if (cp >= 0x2581 && cp <= 0x2588) {
            rect(d, 0, bottom - h * (cp - 0x2580) / 8, w, bottom);           // lower 1/8 ... full block
        } else if (cp >= 0x2589 && cp <= 0x258F) {
            rect(d, 0, top, w * (0x2590 - cp) / 8, bottom);                  // left 7/8 ... 1/8
        } else if (cp == 0x2590) {
            rect(d, midX, top, w, bottom);
        } else if (cp >= 0x2591 && cp <= 0x2593) {
            shade(d, cp - 0x2590, w, top, h);
        } else if (cp == 0x2594) {
            rect(d, 0, top, w, top + h / 8);
        } else if (cp == 0x2595) {
            rect(d, w * 7 / 8, top, w, bottom);
        } else {
            // quadrants U+2596...U+259F: upper left, upper right, lower left, lower right
            int q = switch (cp) {
                case 0x2596 -> 0b0010;
                case 0x2597 -> 0b0001;
                case 0x2598 -> 0b1000;
                case 0x2599 -> 0b1011;
                case 0x259A -> 0b1001;
                case 0x259B -> 0b1110;
                case 0x259C -> 0b1101;
                case 0x259D -> 0b0100;
                case 0x259E -> 0b0110;
                default -> 0b0111;
            };
            if ((q & 0b1000) != 0) rect(d, 0, top, midX, midY);
            if ((q & 0b0100) != 0) rect(d, midX, top, w, midY);
            if ((q & 0b0010) != 0) rect(d, 0, midY, midX, bottom);
            if ((q & 0b0001) != 0) rect(d, midX, midY, w, bottom);
        }
        return d.toString();
    }

    /** light (1), medium (2) and dark (3) shade: a pattern of small squares covering 1/4, 1/2, 3/4 of the cell */
    private static void shade(StringBuilder d, int level, double w, double top, double h) {
        int nx = 4;
        int ny = 8;
        double sx = w / nx;
        double sy = h / ny;
        for (int j = 0; j < ny; j++) {
            for (int i = 0; i < nx; i++) {
                boolean light = (i + j) % 2 == 0 && j % 2 == 0;
                boolean on = switch (level) {
                    case 1 -> light;
                    case 2 -> (i + j) % 2 == 0;
                    default -> !light;
                };
                if (on) {
                    rect(d, i * sx, top + j * sy, (i + 1) * sx, top + (j + 1) * sy);
                }
            }
        }
    }

    /**
     * @param w    the width of the cell
     * @param size the font size
     * @return an empty box in the cell: the character is not in the fonts (a "tofu", as a terminal shows it)
     */
    static String missing(double w, double size) {
        double x0 = w * 0.12;
        double x1 = w * 0.88;
        double y0 = -0.72 * size;
        double y1 = 0;
        double t = size * 0.06;
        StringBuilder d = new StringBuilder();
        rect(d, x0, y0, x1, y1);
        // the inner rectangle the other way round: a hole by the nonzero rule
        d.append('M').append(LaTeXLayout.n(x0 + t)).append(' ').append(LaTeXLayout.n(y0 + t))
            .append('V').append(LaTeXLayout.n(y1 - t)).append('H').append(LaTeXLayout.n(x1 - t))
            .append('V').append(LaTeXLayout.n(y0 + t)).append('Z');
        return d.toString();
    }

    private static void rect(StringBuilder d, double x0, double y0, double x1, double y1) {
        d.append('M').append(LaTeXLayout.n(x0)).append(' ').append(LaTeXLayout.n(y0))
            .append('H').append(LaTeXLayout.n(x1)).append('V').append(LaTeXLayout.n(y1))
            .append('H').append(LaTeXLayout.n(x0)).append('Z');
    }
}
