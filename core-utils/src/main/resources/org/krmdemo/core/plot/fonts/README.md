# Fonts embedded in the SVG of core-utils

Subsets of [DejaVu Sans](https://dejavu-fonts.github.io/) (matplotlib's default font) and DejaVu Sans Mono:
Latin, Latin-1, Greek, and the math symbols that `LaTexSvg` writes. They are embedded in the SVG that
`CuPlot`, `LaTex` and `CuDump` make (as `@font-face` with a data URI), so a picture looks the same in every browser,
on GitHub and in SVG viewers, whatever fonts a machine has. The license is in `LICENSE-DejaVu.txt`
(free to use, embed and redistribute).

Made with [fontTools](https://github.com/fonttools/fonttools):

```shell
U="U+0020-007E,U+00A0-00FF,U+0391-03A9,U+03B1-03C9,U+03D1,U+03D5,U+03F5,U+2003,U+2009,U+2019,U+2026,U+2032,U+2033,U+2070-209C,U+2190-2193,U+21D2,U+2202,U+2208,U+220F,U+2211,U+2212,U+2213,U+2218,U+221A,U+221E,U+222B,U+2248,U+2260,U+2261,U+2264,U+2265,U+22EF,U+25CF"
for f in DejaVuSans DejaVuSans-Oblique DejaVuSans-Bold DejaVuSansMono; do
  pyftsubset /usr/share/fonts/truetype/dejavu/$f.ttf --unicodes="$U" --flavor=woff \
    --layout-features='kern,liga' --no-hinting --desubroutinize --output-file=$f.woff
done
```
