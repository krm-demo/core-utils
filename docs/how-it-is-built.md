# How core-utils is built

[core-utils](../README.md) › [Project](../README.md#docs) › **How it is built** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[Structure, build, releases](structure.md) · [krm-demo.org](https://krm-demo.org)

core-utils and th-tool are written by AI coding agents ([Claude Code](https://claude.com/claude-code)) working for
the GitHub account **krm-demo**, which decides what is built and approves every release. This page describes how
that work is organised. Everything it mentions is public in this repository.

## Tasks are GitHub issues

Every task is a GitHub issue with the label
[`claude-code`](https://github.com/krm-demo/core-utils/issues?q=label%3Aclaude-code): the goal, a checklist and
what "done" means. A session that takes an issue works on a branch, opens a pull request that refers to the issue
(`Part of #N` or `Closes #N`), ticks the checklist as it goes and comments on the issue when something blocks it.
The issue is closed when everything is merged and CI is green.

- [open tasks](https://github.com/krm-demo/core-utils/issues?q=is%3Aopen+label%3Aclaude-code),
  [finished tasks](https://github.com/krm-demo/core-utils/issues?q=is%3Aclosed+label%3Aclaude-code)
- [merged pull requests](https://github.com/krm-demo/core-utils/pulls?q=is%3Apr+is%3Amerged): each describes
  what changed, how it was tested and what was checked by hand

## Several sessions at once

Sessions run on a laptop, in the cloud and from a phone, often at the same time, sometimes in this one repository.
They all follow the same rules, written in [CLAUDE.md](../CLAUDE.md) at the root of the repository and in
[th-tool/CLAUDE.md](../th-tool/CLAUDE.md) for the command line:

- work on a branch, never on `main`; merge with a merge commit, never squash or rebase, never force-push, so the
  history stays as it happened;
- do not touch the branches and pull requests of another session; when two overlap, agree in a comment who merges
  first;
- no stale pull requests or branches: at the end of the work everything is merged or deleted;
- never print secrets, and only "krm-demo" and "krm-demo.org" appear as names in public files.

## CI decides, the owner releases

- [build](https://github.com/krm-demo/core-utils/actions/workflows/build.yml): every pull request and every push
  builds all modules and runs their tests; the reports and coverage of `main` are on
  [GitHub Pages](https://krm-demo.github.io/core-utils/main/). A pull request that changes only Markdown text that
  nothing reads (a typo in a README) takes the CI fast path: `build` passes in seconds, without the build, the tests
  and the OS matrix (`CLAUDE.md`, "CI fast path").
- [os-matrix](https://github.com/krm-demo/core-utils/actions/workflows/os-matrix.yml): the examples of th-tool run
  through a real shell on Ubuntu, Red Hat, macOS and Windows; [what th-tool sees on each
  system](https://krm-demo.github.io/core-utils/os-matrix/).
- **`main` is protected** by a ruleset: changes only through a pull request whose `build` is green, merged as a merge
  commit (no squash, no rebase), no force-push, and no bypass for anyone, sessions or owner. Even the version bump after
  a release is a pull request.
- Pictures and documentation are generated and checked by tests: a README section that differs from the help, or a
  gallery picture that differs from its template, fails the build.
- **Releases are approved by the owner, each time.** An internal release is a tag and a GitHub release; a public
  release goes to Maven Central and the Gradle Plugin Portal. The
  [release catalog](https://krm-demo.github.io/core-utils/releases/) lists every release with its commits, documentation
  and test reports.

## Where the results go

| Channel | What |
|---|---|
| [Maven Central](https://central.sonatype.com/namespace/io.github.krm-demo) | `core-utils`, `th-tool`, `th-tool-maven-plugin` |
| [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.krm-demo.th-tool) | the Gradle plugin `io.github.krm-demo.th-tool` |
| [th-tool-native](https://github.com/krm-demo/th-tool-native) | native binaries of th-tool for five platforms, for Homebrew, Scoop, apt and dnf; updated by a GitHub App, `krm-demo-release-bot`, when a release appears on Maven Central |
| JBang | `jbang th-tool@krm-demo/core-utils` ([step by step](jbang-installation.md)) |
| GitHub Action | `krm-demo/core-utils/.github/actions/th-tool@main` ([every way to run th-tool](th-tool-everywhere.md)) |
| [The gallery](https://krm-demo.github.io/core-utils/main/gallery/) | plots and formulas made by th-tool from one JSON file |
| [krm-demo.org](https://krm-demo.org) | articles on math, benchmarks and AWS, written the same way |
