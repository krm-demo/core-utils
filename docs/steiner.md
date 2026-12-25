# The shortest network: how CuSteiner finds it

[← th-tool](th-tool.md) · [The gallery: tunnels through the Earth](https://krm-demo.github.io/core-utils/main/gallery/index.html#tunnels) ·
[The notebook](../examples/th-tool/notebooks/steiner-networks.ipynb)

Given a few points, join them by lines so that the total length is the smallest. The answer is a **Steiner tree**. It may have
points of its own, *junctions*, where exactly three lines meet at 120°. For n points there are at most n − 2 junctions.
In general the problem is NP-hard: the hard part is not the geometry but the number of ways to connect the points.

`CuSteiner` solves it for up to 10 points: on a plane and in space (`cu.steiner(points)`) and for straight tunnels through
the Earth (`cu.tunnels(places)`). It does not find networks on a surface; [below](#on-a-surface) is how that can be done.

## The algorithm

W. D. Smith, [How to find Steiner minimal trees in Euclidean d-space](https://doi.org/10.1007/BF01758756), Algorithmica, 1992.

1. **All the schemes, one point at a time.** Three points have one scheme: a star with one junction. The next point is joined
   to the middle of any line, and this makes a new junction. A scheme with k points has 2k − 3 lines, so n points
   have 1 · 3 · 5 · … · (2n − 5) = (2n − 5)!! schemes. Schemes with fewer junctions are the same ones with lines of length 0.
2. **The best places of the junctions in one scheme.** The length is a convex function of the junctions, so there is one
   minimum. Each step solves a system of linear equations, "every junction is the weighted mean of its three neighbours",
   with the weights 1 / distance (Weiszfeld's method for a whole tree).
3. **Dropping the hopeless ones.** A new point never makes the best network of a scheme shorter. So a scheme that is already
   longer than the best network found is dropped with everything that would grow from it. The search starts from the
   minimum spanning tree and takes the points that are far from each other first, so that long schemes show early.

It is a computation in floating-point numbers, not a proof.

## Time and memory

In the worst case the time is that of all the schemes, O((2n − 5)!! · n³ · steps): every new point multiplies it by 2n − 3 or so.
In practice most schemes are dropped. The search goes in depth and keeps only the schemes of the current branch, so the memory
in use is polynomial, O(n³) numbers: a few megabytes at most. It makes a lot of short-lived objects, though.

Random points in a square and in a cube, one thread, a cloud machine with 2 cores, a heap limited to 48 MB; 20 sets of points
for each n, 12 for n = 10:

| Points | Schemes | Plane, median | Plane, slowest | Space, median | Space, slowest |
|---:|---:|---:|---:|---:|---:|
| 5 | 15 | 0.2 ms | 1 ms | 0.2 ms | 1 ms |
| 6 | 105 | 0.7 ms | 3 ms | 0.7 ms | 3 ms |
| 7 | 945 | 1.4 ms | 6 ms | 4 ms | 16 ms |
| 8 | 10,395 | 4 ms | 22 ms | 14 ms | 117 ms |
| 9 | 135,135 | 6 ms | 70 ms | 73 ms | 295 ms |
| 10 | 2,027,025 | 39 ms | 202 ms | 186 ms | 1.9 s |

## What others can do

| Program | Where | How many points | Answer |
|---|---|---|---|
| [GeoSteiner](https://link.springer.com/article/10.1007/s12532-018-0135-8) (C) | the plane only | more than a thousand | exact |
| [DIKU-Steiner](https://github.com/DIKU-Steiner/MPC15) (C++) | space of any dimension | about 20 in the plane, 16 in five dimensions | exact |
| [SCIP-Jack](https://scipjack.zib.de/) (C, with Python) | graphs, not geometry | large graphs | exact |
| [NetworkX](https://networkx.org/documentation/stable/reference/algorithms/approximation.html) (Python) | graphs, not geometry | large graphs | approximate, at most twice as long |
| `CuSteiner` (Java, no dependencies) | plane, space, tunnels | 10 | numerical, with a picture |

The plane is much easier than space: there GeoSteiner builds the network from full pieces and puts them together by integer
programming. In three dimensions and more all the exact programs go through schemes like Smith's. So for many points in the
plane take GeoSteiner; `CuSteiner` is for a few points and a drawing.

## On a surface

Roads instead of tunnels: the lines must stay on a sphere, a cylinder, a torus or a polyhedron. The angles of 120° stay, but
the length is not a convex function of the junctions any more, so one scheme can have many local minima. A way that works on
any surface:

1. Cover the surface with a grid of N points and find the shortest ways between them along the surface.
2. Find the best network in this graph with k points to join by dynamic programming over the subsets of the points
   (Dreyfus and Wagner, 1971): the time is O(3ᵏ · N + 2ᵏ · N²), the memory O(2ᵏ · N) and N² distances.
3. Move the junctions to their exact places on the surface, make the grid denser around them and repeat.

An experiment on the sphere, ten cities and 2,800 points of the grid: less than a second for a round and some 50 MB, and the
second round already changed nothing. It is not a part of the library yet.

| Surface | What is special |
|---|---|
| Sphere | the shortest ways are arcs of great circles; between opposite points there are infinitely many |
| Cylinder | it unrolls into a strip of the plane; a road may go round either side, so each point has copies |
| Torus | a flat one unrolls like the cylinder, in two directions; for a doughnut the shortest ways are found numerically |
| Cube and other convex polyhedra | the faces unfold into the plane, in many ways. A junction is never in a corner: it needs three angles of 120°, 360° together, and around a corner of a cube there are only 270° |
| Any piecewise smooth surface | a mesh of triangles and the shortest ways along it |
