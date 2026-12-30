# A hanging chain and bridges: CuChain

`CuChain` (Java package `org.krmdemo.core.plot`, Maven `io.github.krm-demo:core-utils`, Java 21+) draws a hanging chain,
a suspension bridge or a cable-stayed bridge from its parameters as one SVG. The letters are paths, there is no
JavaScript, the colors follow light and dark, and it is readable at 360 pixels wide. In th-tool templates and
expressions the same methods are `cu.chain()`, `cu.suspension()`, `cu.cableStayed()` and `cu.chainOf(...)`.

![A chain over a gorge with the marks a, s, h and 45 degrees](../examples/jbang/hanging-chain.svg)

The left end is at (0, 0) and the right end at (`span`, `rise`): the tops of the posts or the towers. Give one of the
length, the sag (the most below the straight line between the ends) or the parameter `a`; without them the sag is a
quarter of the span (a tenth for a suspension bridge).

| Method | The curve | The weight is along |
|---|---|---|
| `cu.chain()` | the catenary `y = a·cosh(x/a)`, `a` from `2a·sinh(d/(2a)) = sqrt(L² − v²)` | the chain |
| `cu.suspension()` | a parabola, `H = w·d²/(8·sag)` | the deck |
| `cu.cableStayed()` | none: straight stays from the towers to the deck, a fan or a harp | |

## cu.chain(): a chain, a rope, a footbridge, a cable car

```bash
th-tool eval --output chain.svg "cu.chain().span(100).rise(20).length(135).svg()"
```

```bash
th-tool eval --output chain.svg "cu.chain().span(100).length(140).look('chain').scene('none').marks().parabola().svg()"
th-tool eval --output footbridge.svg "cu.chain().sag(12).look('footbridge').scene('river').sway().svg()"
th-tool eval --output cable-car.svg "cu.chain().rise(-25).sag(18).scene('valley').cabins(2).svg()"
th-tool eval "cu.chain().span(100).length(130).a()"      # 38.84089774702326
```

In Java:

```java
import org.krmdemo.core.plot.CuChain;

CuChain chain = CuChain.chain().span(100).rise(20).length(135).look("chain").marks();
String svg = chain.svg();
double a = chain.a();                 // 36.913
double sag = chain.sag();             // 39.853
double[] lowest = chain.lowest();     // {44.491, -30.219}; it may lie outside the span
double[] angles = chain.angles();     // at the ends, degrees, positive downwards into the span
double tension = chain.tension(0);    // w·a·cosh at the left end: 67.132
```

- `.look(...)`: `rope` (the default), `chain` (links), `footbridge` (planks and a handrail), `bridge` (a deck).
- `.scene(...)`: `gorge` (the default), `river`, `valley` (a cable car, `.cabins(n)`), `none` (only the ends, for a figure).
- `.links(8)`: 8 straight links instead of the smooth curve; the tangent of the slope grows by `w·l/H` from link to link
  (`.joints()`, `.linkTension()`).
- `.marks()`: `h` (the sag), `a`, `s` (the arc from the lowest point) and the point where the tangent is at 45°.
- `.parabola()`: the parabola of the same sag beside it, dashed. `.sway()`: a gentle sway, still with reduced motion.
- `.weight(w)` scales the tensions; `.size(width, height)` the pixels, 640 x 360 by default.
- The cabins and the planks are drawn but weigh nothing.
- A length not longer than the distance between the ends is refused: `length(90): the ends are 100 apart, so the chain
  must be longer than that`.

## cu.suspension(): a suspension bridge

```bash
th-tool eval --output suspension.svg "cu.suspension().span(100).sag(11).svg()"
th-tool eval --output suspension.svg "cu.suspension().rise(15).sag(14).scene('gorge').svg()"
```

```java
import org.krmdemo.core.plot.CuChain;

CuChain bridge = CuChain.suspension().span(200).sag(20).weight(5);
String svg = bridge.svg();
double h = bridge.horizontalTension();   // w·d²/(8·sag) = 1250
```

## cu.cableStayed(): a cable-stayed bridge

```bash
th-tool eval --output stayed.svg "cu.cableStayed().svg()"
th-tool eval --output harp.svg "cu.cableStayed().stays('harp', 7).scene('valley').svg()"
```

```java
import org.krmdemo.core.plot.CuChain;

String fan = CuChain.cableStayed().stays("fan", 6).svg();
String harp = CuChain.cableStayed().stays("harp", 7).scene("valley").svg();
```

A cable-stayed bridge has no hanging cable: `a()`, `length()` and `sag()` throw `IllegalStateException`.

## cu.chainOf(...): from JSON

The same keys in a JSON file (a variable of th-tool) or a `Map` in Java: `kind` (`chain`, `suspension`, `stayed`),
`span`, `rise`, `length`, `sag`, `a`, `weight`, `links`, `cabins`, `look`, `scene`, `stays`, `stayCount`, `marks`,
`parabola`, `sway`, `size` (`[width, height]`).

```bash
echo '{"kind": "suspension", "span": 100, "sag": 11, "scene": "river"}' > bridge.json
th-tool --var-file bridge=bridge.json eval --output bridge.svg "cu.chainOf(bridge).svg()"
```

In a template: `[(${cu.chainOf(chain.pictures.rope).svg()})]`, as in the gallery
(`examples/th-tool/gallery/vars/var-chain.json`).

```java
import org.krmdemo.core.plot.CuChain;
import java.util.Map;

String svg = CuChain.chainOf(Map.of("kind", "chain", "span", 100, "length", 130, "scene", "valley", "cabins", 2)).svg();
```

## From an AI agent

- An agent that runs commands: one `th-tool eval --output chain.svg "cu.chain()....svg()"`, as above.
- A desktop chat app with `th-tool mcp`: the tool `draw_chain` takes the JSON of `cu.chainOf`, returns a PNG and the
  readings, and the SVG with `"svg": true` (or saved under `--output-dir`). "Draw a chain of length 130 hanging between
  two posts 100 apart" is enough: the app calls `draw_chain` with `{"chain": {"span": 100, "length": 130}}`.
  The settings: [th-tool README, MCP](../th-tool/README.md#mcp-for-desktop-chat-apps).

More: the gallery section [Chains](https://krm-demo.github.io/core-utils/main/gallery/index.html#chains), the example
[`HangingChain.java`](../examples/jbang/HangingChain.java) (`jbang examples/jbang/HangingChain.java`), and the demo tests,
group 15.
