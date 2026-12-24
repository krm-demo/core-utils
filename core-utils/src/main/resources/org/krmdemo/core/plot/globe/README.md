# The coastlines of CuGlobe

`land-110m.txt`: the 1:110m land of [Natural Earth](https://www.naturalearthdata.com) (public domain), from
`land-110m.json` of the npm package `world-atlas` 2.0.2, which has joined it at the antimeridian.

A line for each coast (126 lines), pairs of numbers: the steps of longitude and latitude from the point before, in 1/100
of a degree; the first pair is the first point. A coast has the land on its right, so a lake or an inland sea (the
Caspian Sea) runs the other way round. `CuGlobe` relies on that when it closes a coast along the horizon.
