package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every box drawing, block and braille character that {@link MonoCells} draws: inside its cell, and the shapes that
 * make neighbours join up (one bar per light or heavy arm, two per double arm, the fill of blocks and shades).
 */
class MonoCellsTest {

    static final double SIZE = 10;
    static final double W = SvgText.MONO_ADVANCE * SIZE;

    /** a rectangle of the path: left, top, right, bottom */
    record Rect(double x0, double y0, double x1, double y1) {
        double area() {
            return Math.abs(x1 - x0) * Math.abs(y1 - y0);
        }
    }

    static final Pattern RECT = Pattern.compile("M(-?[\\d.]+) (-?[\\d.]+)H(-?[\\d.]+)V(-?[\\d.]+)H-?[\\d.]+Z");

    static List<Rect> rects(String d) {
        List<Rect> rects = new ArrayList<>();
        Matcher m = RECT.matcher(d);
        while (m.find()) {
            rects.add(new Rect(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)),
                Double.parseDouble(m.group(3)), Double.parseDouble(m.group(4))));
        }
        return rects;
    }

    @Test
    void everyCharacterOfTheRangesIsInsideItsCell() {
        int drawn = 0;
        for (int cp = 0x2500; cp <= 0x28FF; cp++) {
            String d = MonoCells.box(cp, W, SIZE);
            if (cp >= 0x25A0 && cp < 0x2800) {
                assertThat(d).as("U+%04X is not a cell character", cp).isNull();
                continue;
            }
            if (d == null || cp == 0x2800) {
                continue;   // no drawing of its own (diagonals, dashes of other weights), or the blank braille
            }
            drawn++;
            int code = cp;
            List<Rect> rects = rects(d);
            assertThat(rects).as("U+%04X", code).isNotEmpty().allSatisfy(r -> {
                assertThat(Math.min(r.x0(), r.x1())).as("U+%04X left", code).isGreaterThanOrEqualTo(-0.01);
                assertThat(Math.max(r.x0(), r.x1())).as("U+%04X right", code).isLessThanOrEqualTo(W + 0.01);
                assertThat(Math.min(r.y0(), r.y1())).as("U+%04X top", code).isGreaterThanOrEqualTo(-0.95 * SIZE - 0.01);
                assertThat(Math.max(r.y0(), r.y1())).as("U+%04X bottom", code).isLessThanOrEqualTo(0.35 * SIZE + 0.01);
            });
        }
        assertThat(drawn).as("box drawing with arms, 32 blocks, 255 braille patterns").isGreaterThan(330);
        assertThat(MonoCells.box('A', W, SIZE)).isNull();
    }

    @Test
    void armsJoinUp() {
        // light and heavy: one bar per arm; double: two bars per arm
        assertThat(rects(MonoCells.box(0x253C, W, SIZE))).as("┼").hasSize(4);
        assertThat(rects(MonoCells.box(0x254B, W, SIZE))).as("╋").hasSize(4);
        assertThat(rects(MonoCells.box(0x2550, W, SIZE))).as("═").hasSize(4);
        assertThat(rects(MonoCells.box(0x2551, W, SIZE))).as("║").hasSize(4);
        assertThat(rects(MonoCells.box(0x2574, W, SIZE))).as("╴ half").hasSize(1);
        // a light horizontal reaches both edges of the cell, so that ──── is one line
        Rect left = rects(MonoCells.box(0x2500, W, SIZE)).get(1);
        Rect right = rects(MonoCells.box(0x2500, W, SIZE)).get(0);
        assertThat(Math.min(left.x0(), left.x1())).isEqualTo(0);
        assertThat(Math.max(right.x0(), right.x1())).isCloseTo(W, org.assertj.core.data.Offset.offset(0.01));
        // a heavy arm is thicker than a light one
        double light = rects(MonoCells.box(0x2500, W, SIZE)).getFirst().y1() - rects(MonoCells.box(0x2500, W, SIZE)).getFirst().y0();
        double heavy = rects(MonoCells.box(0x2501, W, SIZE)).getFirst().y1() - rects(MonoCells.box(0x2501, W, SIZE)).getFirst().y0();
        assertThat(Math.abs(heavy)).isGreaterThan(Math.abs(light));
        // every corner, tee and half that has arms
        for (int cp : new int[] {0x2502, 0x2503, 0x250C, 0x250F, 0x2510, 0x2513, 0x2514, 0x2517, 0x2518, 0x251B, 0x251C,
            0x2523, 0x2524, 0x252B, 0x252C, 0x2533, 0x2534, 0x253B, 0x2575, 0x2576, 0x2577, 0x2578, 0x2579, 0x257A, 0x257B,
            0x2504, 0x2505, 0x2506, 0x2507, 0x2508, 0x2509, 0x250A, 0x250B, 0x254C, 0x254D, 0x254E, 0x254F,
            0x256D, 0x256E, 0x256F, 0x2570}) {
            int arms = rects(MonoCells.box(cp, W, SIZE)).size();
            assertThat(arms).as("U+%04X", cp).isBetween(1, 4);
        }
    }

    @Test
    void blocksFillTheirPartOfTheCell() {
        double cell = W * 1.3 * SIZE;
        assertThat(area(0x2588)).as("█ full").isCloseTo(cell, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2580)).as("▀ upper half").isCloseTo(cell / 2, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2584)).as("▄ lower half").isCloseTo(cell / 2, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x258C)).as("▌ left half").isCloseTo(cell / 2, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2590)).as("▐ right half").isCloseTo(cell / 2, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2594)).as("▔ upper 1/8").isCloseTo(cell / 8, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2595)).as("▕ right 1/8").isCloseTo(cell / 8, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2591)).as("░ light shade").isCloseTo(cell / 4, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2592)).as("▒ medium shade").isCloseTo(cell / 2, org.assertj.core.data.Offset.offset(0.1));
        assertThat(area(0x2593)).as("▓ dark shade").isCloseTo(cell * 3 / 4, org.assertj.core.data.Offset.offset(0.1));
        // quadrants: one, two or three of the four
        int[][] quadrants = {{0x2596, 1}, {0x2597, 1}, {0x2598, 1}, {0x259D, 1}, {0x259A, 2}, {0x259E, 2},
            {0x2599, 3}, {0x259B, 3}, {0x259C, 3}, {0x259F, 3}};
        for (int[] q : quadrants) {
            assertThat(area(q[0])).as("U+%04X", q[0]).isCloseTo(cell * q[1] / 4, org.assertj.core.data.Offset.offset(0.1));
        }
    }

    @Test
    void brailleDotsAreTheBitsOfThePattern() {
        assertThat(MonoCells.box(0x2800, W, SIZE)).as("blank braille").isEmpty();
        assertThat(rects(MonoCells.box(0x28FF, W, SIZE))).as("all eight dots").hasSize(8);
        assertThat(rects(MonoCells.box(0x2801, W, SIZE))).as("dot 1").hasSize(1);
        // dot 1 is upper left, dot 8 lower right
        Rect dot1 = rects(MonoCells.box(0x2801, W, SIZE)).getFirst();
        Rect dot8 = rects(MonoCells.box(0x2880, W, SIZE)).getFirst();
        assertThat(dot1.x0()).isLessThan(W / 2);
        assertThat(dot8.x0()).isGreaterThan(W / 2);
        assertThat(dot1.y0()).isLessThan(dot8.y0());
    }

    static double area(int cp) {
        return rects(MonoCells.box(cp, W, SIZE)).stream().mapToDouble(Rect::area).sum();
    }
}
