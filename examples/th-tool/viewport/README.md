# SVG and the viewport

**Live: https://krm-demo.github.io/core-utils/main/viewport/**

A page for learning what an SVG sees when it is shown at different sizes. Four small pictures, each in a box you can
resize by its edges (or by a preset size). Next to each box the page shows, measured live in the browser:

- the size of the box, and the size that the picture's rules actually see: the box for an `<img>`, the **window** for
  an inline `<svg>`;
- every `@media` and `@container` rule inside the picture, whether it matches now, **why** (`✓ width 360px ≥ 280px`)
  and what it does (`.t-m { display: inline; }`);
- a ruler with the breakpoints, where the picture is now and how far the next switch is;
- the scale from the `viewBox` to the screen (`meet`, `slice`, `none`);
- on top, the window itself: CSS pixels, device pixel ratio, zoom, orientation, light or dark, and the breakpoints of
  the page's own layout; at the bottom, every `@media` rule of the page, including those an inline SVG brings along.
- full screen buttons: in the bar for the whole page, in the corner of every box and every pane, and next to the title
  of every workspace. They use the Fullscreen API, which works from `file://` as well; where a browser cannot give an
  element the screen (an iPhone), the element covers the window, and Esc or the button again brings it back.

| Picture | What switches it | Try |
| --- | --- | --- |
| [tiers.svg](src/svg/tiers.svg) | `@media (min-width / max-width)`: four levels of detail | `<img>` follows the box; inline follows the window |
| [orient.svg](src/svg/orient.svg) | `@media (orientation)` and `(aspect-ratio)`; no root `viewBox`, nested `<svg>` layouts | make the box tall, square, flat |
| [cq.svg](src/svg/cq.svg) | `@container vpbox (width < 240px)` and so on | inline follows the box; `<img>` shows the fallback |
| [scale.svg](src/svg/scale.svg) | nothing: `viewBox` + `preserveAspectRatio`, `vector-effect: non-scaling-stroke` | `meet`, `slice`, `none` |
| [flow-h](src/svg/flow-h.svg), [flow-v](src/svg/flow-v.svg), [flow-detail](src/svg/flow-detail.svg) | the page: `@container` on each pane chooses the variant | drag the splitters between 3 and 4 panes |

## How an SVG gets into a page

| How | its `@media` see | CSS of the page reaches in | its CSS reaches the page |
| --- | --- | --- | --- |
| `<img src="x.svg">` | the image box | no | no |
| `<object data="x.svg">` | the object box | no | no |
| CSS `background: url(x.svg)` | the background tile | no | no |
| inline `<svg>…</svg>` | the window | yes | yes: write every rule under the id of the root |

An SVG shown as an image is a document of its own, so its `@media` rules measure the image. Pasted inline, it is a
part of the page: `@media` measures the window, and only `@container` can ask the box around it.

## How the page is made

[`vars/var-viewport.json`](vars/var-viewport.json) lists the pictures (file, title, start size, preset sizes, the
text). [`src/index.html`](src/index.html) is the template: one section per picture, and in each

```html
<template class="src"><th:block th:replace="~{${tth.sibling('svg/' + s.file)}}"/></template>
```

copies the SVG file, as it is, into an inert `<template>`. So the rendered page is **one self-contained HTML file**
with every picture inside; a small script in it shows a picture either as an `<img>` (a Blob URL of the same markup:
what `<img src="svg/tiers.svg">` does) or as an inline copy, and measures everything. The pictures are hand-written
SVG files in [`src/svg/`](src/svg): replace them, or add one to the JSON, to see your own.

```shell
th-tool --vars-dir examples/th-tool/viewport/vars \
        process-dir --input-dir examples/th-tool/viewport/src --output-dir examples/th-tool/viewport/rendered --clean-output
```

[`rendered/`](rendered) is committed, and `ProcessDirGoldenTest` fails when it differs from what the templates give
today (the command above renders it again). GitHub Pages gets a copy with the header of krm-demo.org
(`./gradlew :th-tool:headViewport`, published by [`main-pages.yml`](../../../.github/workflows/main-pages.yml) on
every push to `main`).

## Panes and splitters

The last part of the page has two workspaces, of three and of four panes, with splitters to drag between them. All
panes show one family of three pictures, [flow-h.svg](src/svg/flow-h.svg) (900 × 300),
[flow-v.svg](src/svg/flow-v.svg) (300 × 900) and [flow-detail.svg](src/svg/flow-detail.svg) (600 × 600), none of
them with a breakpoint inside. The page chooses, by CSS alone:

- every pane holds the three as `<img>`, and the pane is a size container (`container-type: size`);
- `@container (aspect-ratio < 1)` shows the vertical one, `@container (aspect-ratio >= 1)` the horizontal one (they
  show equally large at the geometric mean of their aspect ratios, 3 and 1/3), and
  `@container (min-width: 420px) and (min-height: 420px) and (0.6 <= aspect-ratio <= 1.6)` the detail, readable
  from scale 0.7; the later matching rule wins;
- `object-fit: contain` scales the one shown to the pane, never cut and never scrolled;
- a splitter is a few lines of script that set the `flex-basis` of the pane before it.

The caption of every pane gives its size, its aspect ratio, the variant and its scale; a table under each workspace
shows which rule matches in which pane, and why (in the tooltip).
