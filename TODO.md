# TODO

What is open in core-utils, as of 4 Dec 2026. Everything else is merged on `main` (PRs up to #25, all green). Every release note says which license applies
(Apache 2.0 since 21.30.4, MIT up to 21.30.3).
Remove an item when it is done.

## 1. Delete the merged branches

All 24 branches besides `main` and `gh-pages` are merged, or superseded by a merged branch; nothing on them is
lost (`finalize` is the branch of the PR that last changed this file). Checked on 4 Dec: each one's last commit is the head of its merged PR, or the branch has nothing that `main`
lacks. `catalog-pages` (PR #4, closed) was superseded by `release-catalog-badges` (#5, merged).

```bash
git push origin --delete apache-license catalog-pages cu-names date-time-parts demo-tests deps-upgrade \
  docs-links docs/todo finalize katex latex-everywhere latex-inline-pad latex-taglet linked-map-with-nulls \
  plot-labels reengineer/gradle release-catalog-badges release-fixes svg-paths th-tool-cu-facade \
  th-tool-docs-site-helpers th-tool-markdown-files th-tool-optional-vars-dir th-tool-path-history
```

Also delete the test tags that are not versions (left by an old test of `VersionTag`):

```bash
git push origin --delete VersionTag.qualifier list my-first-tag my-second-tag my-thrird-tag
```

Then turn on **Settings → General → Automatically delete head branches** (it is off here; ai-plans-instr has it
on), so merged branches delete themselves.

## 2. A public release to Maven Central

The newest version on Maven Central is still `21.0.2` (Aug 2025). `21.30.1`–`21.30.3` are internal releases
(GitHub Packages only). So `core-utils-badges`, `core-utils-index`, `core-utils-javadoc` and the Gradle-built
`th-tool` are not on Maven Central yet, and:

- `jbang th-tool@krm-demo/core-utils` and the `th-tool` action resolve `RELEASE` from Maven Central, so they get
  the newest public release, not what is on `main` or in the internal releases. Check what they run today.
- krm-demo/ai-plans-instr compiles `core-utils-badges` from source at a pinned commit (`CORE_UTILS_REF` in its
  `build.yml`) until it can depend on it from Maven Central.

To decide: when to make the next internal release (`release-internal`) and promote it with `release-public`. The
secrets and the `maven-central` environment are listed in [docs/structure.md](docs/structure.md#versions-and-releases).
