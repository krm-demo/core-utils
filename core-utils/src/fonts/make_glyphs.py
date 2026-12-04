#!/usr/bin/env python3
"""
Makes core-utils/src/main/resources/org/krmdemo/core/plot/glyphs/latin-modern.glyphs: the outlines of the glyphs that
LaTeXSvg draws, from the Latin Modern fonts (GUST Font License, LICENSE-LatinModern.txt next to the result) and the AMS
Computer Modern Cyrillic fonts (SIL Open Font License, LICENSE-AMS-Cyrillic.txt).

SVG output never refers to a font: every letter is a path, so a formula looks the same in every browser and viewer.
Run it again only to add characters (needs fontTools and the fonts, e.g. the Debian package fonts-lmodern):

    python3 core-utils/src/fonts/make_glyphs.py [<dir with latinmodern-math.otf and lmroman10-bold.otf>]

One line per glyph:  <set> <codepoint hex> <advance> <xMin> <yMin> <xMax> <yMax> <path>
  set:  rm - upright (Latin Modern Math; Cyrillic from AMS wncyr10), it - math italic (by its plain codepoint: 'it 0061' is U+1D44E),
        bf - bold (LM Roman 10 Bold, wncyb10), tt - monospace (LM Mono 10), rad - the radical sign in growing sizes (by size index), const - MATH constants
  units: 1/1000 em, y grows DOWN (as in SVG), the origin on the baseline; path: M L C Z with integer coordinates.
"""
import os
import sys
from fontTools.ttLib import TTFont
from fontTools.pens.basePen import BasePen
from fontTools.pens.boundsPen import BoundsPen
from fontTools.t1Lib import T1Font

FONT_DIRS = sys.argv[1:] or ['/usr/share/texmf/fonts/opentype/public/lm-math', '/usr/share/texmf/fonts/opentype/public/lm',
                             '/usr/share/texlive/texmf-dist/fonts/type1/public/amsfonts/cyrillic']

# Cyrillic from the AMS Computer Modern Cyrillic fonts (wncyr10, wncyb10: SIL Open Font License), which match Latin
# Modern; their glyph names are a transliteration (OT2 encoding)
CYRILLIC = {
    'A': 'А', 'B': 'Б', 'V': 'В', 'G': 'Г', 'D': 'Д', 'E': 'Е', 'Yo': 'Ё', 'Zhe': 'Ж', 'Z': 'З', 'I': 'И',
    'Ishort': 'Й', 'K': 'К', 'L': 'Л', 'M': 'М', 'N': 'Н', 'O': 'О', 'P': 'П', 'R': 'Р', 'S': 'С', 'T': 'Т',
    'U': 'У', 'F': 'Ф', 'H': 'Х', 'C': 'Ц', 'Q': 'Ч', 'W': 'Ш', 'X': 'Щ', 'Hard': 'Ъ', 'Y': 'Ы', 'Soft': 'Ь',
    'Ze': 'Э', 'Yu': 'Ю', 'Ya': 'Я', 'Iroman': 'І', 'Ye': 'Є', 'Dj': 'Ђ', 'Tsoft': 'Ћ', 'Nj': 'Њ', 'Lj': 'Љ',
    'Dzh': 'Џ', 'J': 'Ј', 'Zelo': 'Ѕ', 'Yatz': 'Ѣ', 'Fita': 'Ѳ', 'Izhitsa': 'Ѵ',
    'guillemotleft': '«', 'guillemotright': '»', 'number': '№',
}
CYRILLIC.update({k.lower(): v.lower() for k, v in list(CYRILLIC.items()) if k[0].isupper()})
OUT = os.path.join(os.path.dirname(__file__), '..', 'main', 'resources', 'org', 'krmdemo', 'core', 'plot', 'glyphs',
                   'latin-modern.glyphs')


def find(name):
    for d in FONT_DIRS:
        p = os.path.join(d, name)
        if os.path.exists(p):
            return p
    raise SystemExit(name + ' not found in ' + str(FONT_DIRS))


class Pen(BasePen):
    def __init__(self, gs):
        super().__init__(gs)
        self.out = []

    def p(self, pt):
        return '%d %d' % (round(pt[0]), -round(pt[1]))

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


def glyph_line(font, gname, key):
    gs = font.getGlyphSet()
    pen = Pen(gs)
    gs[gname].draw(pen)
    adv = font['hmtx'][gname][0]
    bp = BoundsPen(gs)
    gs[gname].draw(bp)
    x0, y0, x1, y1 = bp.bounds or (0, 0, 0, 0)
    return '%s %d %d %d %d %d %s' % (key, adv, round(x0), -round(y1), round(x1), -round(y0), ' '.join(pen.out))


def type1_lines(path, key):
    font = T1Font(path)
    font.parse()
    gs = font.getGlyphSet()
    lines = []
    for name, ch in sorted(CYRILLIC.items(), key=lambda e: e[1]):
        if name not in gs:
            continue
        pen = Pen(gs)
        gs[name].draw(pen)
        bp = BoundsPen(gs)
        gs[name].draw(bp)
        x0, y0, x1, y1 = bp.bounds or (0, 0, 0, 0)
        lines.append('%s %04X %d %d %d %d %d %s' % (key, ord(ch), round(gs[name].width), round(x0), -round(y1),
                                                   round(x1), -round(y0), ' '.join(pen.out)))
    return lines


def main():
    math = TTFont(find('latinmodern-math.otf'))
    bold = TTFont(find('lmroman10-bold.otf'))
    lines = []
    mc = math['MATH'].table.MathConstants
    for name in ['ScriptPercentScaleDown', 'ScriptScriptPercentScaleDown', 'AxisHeight', 'SuperscriptShiftUp',
                 'SubscriptShiftDown', 'FractionNumeratorShiftUp', 'FractionDenominatorShiftDown',
                 'FractionRuleThickness', 'FractionNumeratorGapMin', 'FractionDenominatorGapMin', 'RadicalVerticalGap',
                 'RadicalRuleThickness', 'RadicalExtraAscender', 'SpaceAfterScript']:
        v = getattr(mc, name)
        lines.append('const %s %d' % (name, getattr(v, 'Value', v)))

    upright = list(range(0x20, 0x7F)) + list(range(0xA0, 0x180)) + list(range(0x391, 0x3CA)) + [0x3D1, 0x3D5, 0x3F5] \
        + list(range(0x2010, 0x2045)) + list(range(0x2190, 0x21D6)) + list(range(0x2200, 0x2300))
    cmap = math.getBestCmap()
    for cp in upright:
        if cp in cmap:
            lines.append(glyph_line(math, cmap[cp], 'rm %04X' % cp))
    italic = {}
    for i in range(26):
        italic[0x41 + i] = 0x1D434 + i
        italic[0x61 + i] = 0x1D44E + i
    italic[0x68] = 0x210E
    for i in range(25):
        italic[0x391 + i] = 0x1D6E2 + i
        italic[0x3B1 + i] = 0x1D6FC + i
    italic.update({0x3D1: 0x1D717, 0x3D5: 0x1D719, 0x3F5: 0x1D716})
    for cp, mcp in sorted(italic.items()):
        if mcp in cmap:
            lines.append(glyph_line(math, cmap[mcp], 'it %04X' % cp))
    bcmap = bold.getBestCmap()
    for cp in list(range(0x20, 0x7F)) + list(range(0xA0, 0x180)) + list(range(0x2010, 0x2027)):
        if cp in bcmap:
            lines.append(glyph_line(bold, bcmap[cp], 'bf %04X' % cp))
    mono = TTFont(find('lmmono10-regular.otf'))
    mcmap = mono.getBestCmap()
    for cp in list(range(0x20, 0x7F)) + list(range(0xA0, 0x180)) + list(range(0x2010, 0x2027)) + [0x2212, 0x2192]:
        if cp in mcmap:
            lines.append(glyph_line(mono, mcmap[cp], 'tt %04X' % cp))
    lines += type1_lines(find('wncyr10.pfb'), 'rm')
    lines += type1_lines(find('wncyb10.pfb'), 'bf')
    radical = cmap[0x221A]
    variants = math['MATH'].table.MathVariants
    cov = variants.VertGlyphCoverage.glyphs
    vc = variants.VertGlyphConstruction[cov.index(radical)]
    for i, rec in enumerate(vc.MathGlyphVariantRecord):
        lines.append(glyph_line(math, rec.VariantGlyph, 'rad %d' % i))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, 'w') as f:
        f.write('# Latin Modern glyph outlines for LaTeXSvg, made by core-utils/src/fonts/make_glyphs.py\n')
        f.write('\n'.join(lines) + '\n')
    print(len(lines), 'lines,', os.path.getsize(OUT), 'bytes ->', os.path.normpath(OUT))


if __name__ == '__main__':
    main()
