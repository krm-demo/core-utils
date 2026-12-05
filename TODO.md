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

The newest version on Maven Central is `21.28.001` (Nov 2025), `core-utils` only. `core-utils-badges`,
`core-utils-index`, `core-utils-javadoc` and `th-tool` have never been published there; `21.30.1`–`21.30.4` are
internal releases (GitHub Packages and a GitHub pre-release with the bundle).

What stood in the way, and where it stands:

- **Signatures.** Up to `21.30.4` the bundles had no `.asc` files: the gnupg signing never saw its key name
  through `ORG_GRADLE_PROJECT_*`. `release-internal` now signs in memory with the armored key and fails when any
  jar, pom or module file is unsigned.
- **Maven Central secrets.** `MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a user token of
  central.sonatype.com) must be set, or the bundle is not validated and `release-public` cannot upload it.

Then: an internal release (validated by Central), and `release-public` (approved in the environment `maven-central`).
Until then `jbang th-tool@krm-demo/core-utils` and the `th-tool` action, which resolve `RELEASE` from Maven Central,
do not find th-tool; krm-demo/ai-plans-instr builds what it needs from source or reads GitHub Packages.
The secrets and the environment are listed in [docs/structure.md](docs/structure.md#versions-and-releases).

## 3. Smart sliding grid: from the example to the dashboard

[`examples/th-tool/smart-sliding-grid`](examples/th-tool/smart-sliding-grid/README.md) (PR #35 and the springs PR): a Thymeleaf fragment with
no JavaScript that shows a window of rows around a focus and a "spring" of grouped lines for the rest. Open:

- **Check it by hand** in Firefox and Safari (CI checks the rendered CSS, and the layout was checked in headless
  Chrome only): the demo is on GitHub Pages, `/main/smart-sliding-grid/`.
- **Integration into krm-demo/ai-plans-instr** (`plans-dashboard`, Spring + SpEL), by the session of that repo:
  copy the fragment or ship it in a jar as `templates/cu/smart-sliding-grid.html`; the dashboard's SSE updates replace
  whole rows, and the CSS needs the number of rows, so an event that adds or evicts a row must re-render the
  grid's `<style>` (or the server sends the grid with a fixed `n`, padded with empty rows).
- **A clearer error** for `ssgOverflow='error'`: today it is Thymeleaf's message of a failed `th:assert`.
