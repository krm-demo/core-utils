# Smart sliding grid: rows that fit, bars for the rest, no JavaScript

[← examples](../../README.md) · [Demo on GitHub Pages](https://krm-demo.github.io/core-utils/main/smart-sliding-grid/) ·
[the full-window grid](https://krm-demo.github.io/core-utils/main/smart-sliding-grid/viewport.html)

A Thymeleaf fragment, [`smart-sliding-grid.html`](smart-sliding-grid.html), that renders a list of rows as a grid with:

- **a window of rows in full around one row**, the focus (`ssgFocus`: a selected country, say), as many as fit in
  the height of the grid and at most `ssgWindow` (20 by default). The window is symmetric around the focus and slides
  away from the ends of the list. With no focus, `ssgCollapse='tail'` keeps the first rows (a table) and `'head'`
  the last ones (a log, newest at the bottom);
- **the other rows are not drawn one by one**: above and below the window a *spring* takes the free space and draws
  a few lines, one line for 1, 2, 5, 10, 20, 50 or 100 hidden rows (at most 8 lines). The two springs share the
  space in proportion to the rows they hide, so their density differs;
- **a line above and a line below that count the hidden rows** (`↑ 22 more · 5 per line`); a click on either shows
  every row, a second one shows fewer;
- **at least `ssgMinRows` full rows** (7 by default): with less room the grid shows "Too small to show 7 rows · 60
  rows to display" instead, and a tap on it shows every row;
- **a limit on the rows in the page at all** (`ssgMaxRows`, 200 by default): beyond it the template cuts the tail
  (`ssgOverflow='cut-tail'`), the head (`'cut-head'`), or fails (`'error'`).

## Why no JavaScript is needed

The server knows the number of rows `n` and the focus `c`; the heights of a row, a summary line and a spring (at
least) are fixed in `em`. For `f` full rows the window starts at `s = clamp(c − ⌊(f − 1)/2⌋, 1, n − f + 1)`, and the
grid needs

```text
need(f) = f · rowH + (sumH + springH) · [s > 1] + (sumH + springH) · [s + f − 1 < n]        (em)
```

So everything about `f` full rows is known in advance: which rows, how many are hidden above and below, how many
lines each spring draws and what the summary lines say. The template writes one container query per
`f = ssgMinRows … min(n, ssgWindow)`, in growing order:

```css
@container ssg (height >= 31.750em) {   /* 15 full rows: 23 .. 37 */
  #countries > .ssg-toggle:not(:checked) ~ .ssg-body > .ssg-row:nth-child(n + 25):nth-child(-n + 39) { display: flex; }
  #countries > .ssg-toggle:not(:checked) ~ .ssg-body > .ssg-up { display: block; flex-grow: 22; --ssg-lines: 5; }
  #countries > .ssg-toggle:not(:checked) ~ .ssg-body > .ssg-above::before { content: "\2191  22 more · 5 per line"; }
  ...
}
```

Every rule whose window fits applies, and the last one wins (the cascade), so the grid shows the largest window that
fits; before the rules, every row is hidden and the grid says it is too small. A spring draws its lines with one
`repeating-linear-gradient` whose period is `calc(100% / var(--ssg-lines))`, so the lines spread over whatever height
the spring gets. The body of the grid is a size container (`container: ssg / size`): the browser picks the rules at
every resize, zoom and turn of a phone, and `em` in a container query is the font size of the container. The "show
every row" switch is a hidden checkbox and its `<label>`. Browsers: container queries and `dvh` (Chrome and Edge
108+, Safari 16+, Firefox 110+).

For a few rows that always fit, the grid is just a stack of rows.

## Use

Once per page, the shared style; then any number of grids, each with its own `ssgId`:

```html
<style th:replace="~{examples/th-tool/smart-sliding-grid/smart-sliding-grid.html :: smartSlidingGridStyle}"></style>
...
<section th:replace="~{examples/th-tool/smart-sliding-grid/smart-sliding-grid.html :: smartSlidingGrid(ssgId='runs',
           ssgColumns=${demo.columns}, ssgRows=${demo.rows}, ssgWindow=15, ssgHeight='100%')}"></section>
```

`ssgColumns` is a list of `{key, title, width?, align?}`, `ssgRows` a list of maps. Every parameter, with its
default, is described at the top of [`smart-sliding-grid.html`](smart-sliding-grid.html). The fragment uses only simple
expressions, so it runs in th-tool (OGNL) and in Spring's Thymeleaf (SpEL) alike.

## Debug it on its own

From the root of the repository (fragments are found relative to the current directory):

```bash
# both demo pages into a directory
th-tool --vars-dir examples/th-tool/smart-sliding-grid/vars \
        process-dir --input-dir examples/th-tool/smart-sliding-grid/src --output-dir build/examples/smart-sliding-grid

# one page to the standard output
th-tool --vars-dir examples/th-tool/smart-sliding-grid/vars process examples/th-tool/smart-sliding-grid/src/viewport.html

# without an installed th-tool
./gradlew -q :th-tool:run --args="--vars-dir examples/th-tool/smart-sliding-grid/vars process examples/th-tool/smart-sliding-grid/src/index.html"
```

The test [`SmartSlidingGridExampleTest`](../../../th-tool/src/test/java/org/krmdemo/thtool/SmartSlidingGridExampleTest.java)
renders the same pages and checks the thresholds, the window, the cut and the error:
`./gradlew :th-tool:test --tests '*SmartSlidingGrid*'`. The demo data is
[`vars/var-ssgDemo.json`](vars/var-ssgDemo.json).

## On a phone

The grid needs container queries and `dvh`: iOS 16+ (Safari and every iOS browser), Chrome on Android 108+.
`100dvh` follows the address bar as it shows and hides, so the full-window grid fits the visible screen; turning the
phone over re-picks the rows. A tap on a "more" line works like a click. Two things are missing on touch screens: the
tooltips of the bars (`title`), and the drag handle of the demo boxes, so the demo page also has size buttons
(radio buttons and `:has()`, no JavaScript). Checked in Chrome's phone emulation (390 × 844 and 844 × 390, touch);
a real iPhone (WebKit) is still to be tried.
