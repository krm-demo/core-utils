# TODO

What is open in core-utils; everything else is on `main`. Every release note says which license applies
(Apache 2.0 since 21.30.4, MIT up to 21.30.3).
Remove an item when it is done.

## 1. The JBang alias `replay`

Every module of core-utils is on Maven Central (the releases: [docs/release-log.md](docs/release-log.md)), `CuFlux` and
`CuMono` included, so the scripts that use them resolve `${cu.version:RELEASE}` to a version that has them. Add to
`jbang-catalog.json`:

```json
"replay": {
  "script-ref": "examples/jbang/TimedReplay.java",
  "description": "Replays recorded events (JSON Lines or a JSON array) at the moments they happened, or faster"
}
```

Next helpers to consider: load generators of
`CuFlux` (constant rate, Poisson arrivals, bursts), `CuFlux.record` (the opposite of a replay).
