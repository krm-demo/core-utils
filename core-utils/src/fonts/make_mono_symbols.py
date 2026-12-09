"""
Makes core-utils/src/main/resources/org/krmdemo/core/plot/glyphs/dejavu-mono.glyphs: the second source of monospace
glyphs for terminal pictures (CuAnsi, SvgText.MonoGlyphs), for what LM Mono 10 has not: Greek, Cyrillic, arrows,
math, technical and geometric symbols, dingbats (check marks, stars), enclosed numbers.

The glyphs come from DejaVu Sans Mono (Bitstream Vera license with public domain changes: LICENSE-DejaVu.txt next to
the result), scaled so that their advance is the advance of LM Mono 10 (525 of 1000), in the line format of
latin-modern.glyphs with the set name "dv". Box drawing, blocks, shades, quadrants and braille are not taken: MonoCells
draws them so that they join up from cell to cell.

Run it again only to add characters (needs fontTools and DejaVuSansMono.ttf, e.g. from
https://github.com/dejavu-fonts/dejavu-fonts/releases or the Debian package fonts-dejavu-core):
    python3 core-utils/src/fonts/make_mono_symbols.py <path to DejaVuSansMono.ttf>
"""
import os
import sys

from fontTools.pens.basePen import BasePen
from fontTools.pens.boundsPen import BoundsPen
from fontTools.ttLib import TTFont

RANGES = [
    (0x0370, 0x03FF),  # Greek
    (0x0400, 0x04FF),  # Cyrillic
    (0x2000, 0x206F),  # general punctuation (what LM Mono has not)
    (0x2070, 0x209F),  # superscripts and subscripts
    (0x20A0, 0x20CF),  # currency
    (0x2100, 0x214F),  # letterlike symbols
    (0x2150, 0x218F),  # number forms
    (0x2190, 0x21FF),  # arrows
    (0x2200, 0x22FF),  # mathematical operators
    (0x2300, 0x23FF),  # miscellaneous technical
    (0x2460, 0x24FF),  # enclosed alphanumerics
    (0x25A0, 0x25FF),  # geometric shapes
    (0x2600, 0x26FF),  # miscellaneous symbols
    (0x2700, 0x27BF),  # dingbats
    (0x27C0, 0x27FF),  # math symbols, arrows
    (0x2900, 0x297F),  # supplemental arrows
    (0x2B00, 0x2BFF),  # miscellaneous symbols and arrows
]
TARGET_ADVANCE = 525


class Pen(BasePen):
    """the outline in 1/1000 of the font size, y down; quadratic curves stay quadratic"""

    def __init__(self, gs, k):
        super().__init__(gs)
        self.k = k
        self.out = []

    def p(self, pt):
        return '%d %d' % (round(pt[0] * self.k), -round(pt[1] * self.k))

    def _moveTo(self, pt):
        self.out.append('M' + self.p(pt))

    def _lineTo(self, pt):
        self.out.append('L' + self.p(pt))

    def _curveToOne(self, a, b, c):
        self.out.append('C' + self.p(a) + ' ' + self.p(b) + ' ' + self.p(c))

    def _qCurveToOne(self, a, b):
        self.out.append('Q' + self.p(a) + ' ' + self.p(b))

    def _closePath(self):
        self.out.append('Z')


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    font = TTFont(sys.argv[1])
    cmap = font.getBestCmap()
    gs = font.getGlyphSet()
    k = TARGET_ADVANCE / font['hmtx']['M'][0]   # every glyph of a monospace font has this advance
    lines = ['# DejaVu Sans Mono glyph outlines for terminal pictures, made by core-utils/src/fonts/make_mono_symbols.py']
    for lo, hi in RANGES:
        for cp in range(lo, hi + 1):
            name = cmap.get(cp)
            if name is None:
                continue
            pen = Pen(gs, k)
            gs[name].draw(pen)
            if not pen.out:
                continue
            bp = BoundsPen(gs)
            gs[name].draw(bp)
            x0, y0, x1, y1 = bp.bounds
            lines.append('dv %04X %d %d %d %d %d %s' % (cp, TARGET_ADVANCE, round(x0 * k), -round(y1 * k),
                                                         round(x1 * k), -round(y0 * k), ' '.join(pen.out)))
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                       '../main/resources/org/krmdemo/core/plot/glyphs/dejavu-mono.glyphs')
    with open(out, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')
    print('wrote %s: %d glyphs' % (os.path.normpath(out), len(lines) - 1))


if __name__ == '__main__':
    main()
