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

| Picture | What switches it | Try |
| --- | --- | --- |
| [tiers.svg](src/svg/tiers.svg) | `@media (min-width / max-width)`: four levels of detail | `<img>` follows the box; inline follows the window |
| [orient.svg](src/svg/orient.svg) | `@media (orientation)` and `(aspect-ratio)`; no root `viewBox`, nested `<svg>` layouts | make the box tall, square, flat |
| [cq.svg](src/svg/cq.svg) | `@container vpbox (width < 240px)` and so on | inline follows the box; `<img>` shows the fallback |
| [scale.svg](src/svg/scale.svg) | nothing: `viewBox` + `preserveAspectRatio`, `vector-effect: non-scaling-stroke` | `meet`, `slice`, `none` |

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

## The same technique elsewhere

The [stage diagrams](https://github.com/krm-demo/ai-plans-instr/blob/main/plans-exec/src/diagrams/stages/demo.html.th)
of ai-plans-instr put their files in as plain `<img src="….svg">`, three variants per pane. The pane is a container
(`container-type: size`); `@container (min-aspect-ratio: 1.367)` and the like, written into the page by th-tool from
the layout of the diagrams, show one variant, `object-fit: contain` scales it, and the splitters change only the
`flex-basis` of the panes. The Balances Equilibrium picture of plans-math is the kind of `tiers.svg`: one file,
nested `<svg>` tiers and `@media` inside, so it adapts as an `<img>`, as an `<object>` and opened by itself.
