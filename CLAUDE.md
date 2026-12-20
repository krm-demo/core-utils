# core-utils: notes for AI sessions

<!-- krm-demo-rules:begin. The same block is in every repository of krm-demo: change it in all of them at once. -->
## Rules for every AI session that commits here

These rules hold for every session: local, cloud or phone, in this repository or in any other repository of
krm-demo. Several sessions often work at the same time, sometimes in one repository. The full version is the
`krm-demo-workshop` skill on claude.ai.

**Tasks**
- Tasks arrive as GitHub issues labelled `claude-code`. A PR references its issue (`Part of #N` or `Closes #N`).
  Tick the checklist of the issue as you go, and comment on the issue when something blocks you.
- Close the issue when everything is merged and CI is green; afterwards look for new `claude-code` issues.

**Branches and pull requests**
- Work on a branch, never directly on the default branch. Commit as `krm-demo <krm-demo@users.noreply.github.com>`.
- `main` is protected (the ruleset "protect main"): changes only through a pull request, merged when its check
  `build` is green, only as a merge commit, no force-push, no deletion, no bypass for anyone. When a rule gets in
  the way, ask the owner; never weaken the ruleset to get through.
- Merge only green pull requests, only with `gh pr merge <N> --merge --delete-branch`. **Never squash or rebase**:
  the history stays as it is.
- **Merge only with the owner's approval**: the owner says so for that pull request (an approval covers that one PR,
  not the next), and only after the check `build` is green. Without an approval, open the PR, report it and wait.
- **Tell the owner when an approved PR is actually merged**, at once and in a separate message (a push notification
  where the session can send one): the PR, the merge commit, and that `main` is ready to pull. "Merges once CI passes"
  is not that message.
- Never force-push.
- No stale pull requests or branches: when the work ends, everything is merged (and released when that is due) or
  deleted. Do not leave a PR "for later".
- Parallel sessions: before you start, run `gh pr list`. Do not touch branches or PRs of another session. When the
  work overlaps, agree in a comment on the other PR who merges first; the second one merges the default branch
  into its own branch with a plain merge.
- Pass long PR and issue texts with `--body-file`, not on the command line.

**CI fast path**
- A pull request that changes only Markdown text that nothing reads (a typo or a wording fix in `README.md`, `docs/*.md`,
  `CLAUDE.md`, `TODO.md` ...) skips the build, the tests, JBang and the OS matrix: the check `build` passes in
  seconds. The job `changes` (`.github/workflows/changes.yml`, rules in `.github/ci-changes.sh`) decides; the summary
  of the run says which path was taken and why.
- Everything else takes the full pipeline, decided by the files, not by the author: code, build files, workflows and
  scripts, `site/`, `skills/`, `examples/th-tool/`, pictures, `llms.txt`, the generated docs (`th-tool/README.md`,
  `docs/jbang-installation.md`, `docs/th-tool-everywhere.md`, `docs/ansi-escape-sequences.md`), and in `README.md`
  any changed heading, HTML, picture, code fence or `jbang` line (the landing page /main/ and ThToolDocsTest read them).
- A new feature, or a change of a layout or a page, always goes through the full pipeline, even when its first commit
  touches only Markdown: put the code and its docs in one pull request, never a docs-only one ahead of the code.
- Keep the rules conservative: when a Markdown file becomes an input of a test, a template or a page, add it to the
  full path in `.github/ci-changes.sh` in the same pull request. Never widen the fast path to get a pull request through.
- Pushes to `main`, manual runs and the releases (`release-internal.yml`, `release-public.yml`) always run everything.
  Both paths check the relative links of the added Markdown lines.

**Development rules**
- Corporate laptops: the Artifactory there is unpredictable. Keep rare or optional tools out of the default build
  (left out locally, built in CI, like the plugins and the SBOMs: `cu.plugins`, `cu.sbom`), keep versions overridable (`cu.version.<name>`, `gradle/libs.versions.toml`),
  and keep the default build minimal and mainstream. `./gradlew build` and `scripts/site-local.sh` must keep working
  there ([docs/corporate-laptop.md](docs/corporate-laptop.md)).
- **Local builds take no options.** `./gradlew build`, `./gradlew publishToMavenLocal` and `scripts/site-local.sh`
  are light by default (no plugin modules, no fetch of docs.oracle.com); CI (`CI=true`) turns on the full build by
  itself (`cu.plugins`, `cu.sbom`, `cu.javadoc.jdkLink`). Use `./gradlew`, not an installed `gradle` (`GRADLE=gradle` is the
  opt-out for the scripts). Never tell the owner to add `-P` options or `--no-build-cache` for an ordinary local build;
  a new default goes into the build, not into the instructions.
- **Caches**: why a second run is faster, a build that reuses nothing, and a full reset are in
  [docs/build.md, "Clean builds and caches"](docs/build.md#clean-builds-and-caches). Point there instead of
  improvising; never suggest deleting the whole `~/.gradle/caches`.
- **The header stamp**: a generated page says when and where it was made with the compact two-line stamp
  `krm-aside krm-stamp` (`site/kit/v1/head.css`, the markup is in the comment above it): the date, linked to the
  GitHub Actions run, then `HH:MM UTC · <commit>`; a local build writes `· local` and no run link. Take the time once
  per page. New pages use it, not a one-line "generated …" text; check that nothing in the header runs over the
  wordmark at 320 px.
- The local site opens from the disk (`file://`), no server: links point at `.../index.html`, never at a folder, no
  `fetch` of local files, nothing that needs the network (the header kit is the copy in `site/kit/v1`).
- Diagrams in `*.md` files are committed SVG or PNG with their source next to them, never Mermaid or PlantUML blocks.
- Production code targets Java 21 (`minimalJavaRelease` in `build-logic`).
- The last section of the root `README.md` stays the commands that build and open the local site.
- Merge only after CI is green, only with `--merge`, never squash or rebase.
- core-utils is public and stands alone: never reference private repositories of krm-demo (no links, names or paths).

**Releases and publishing**
- **Ask the owner before anything that publishes**: Maven Central, the Gradle Plugin Portal, krm-demo.org (tags `v*`),
  or a release of this repository that others download. Previews are ordinary work; a merge into the default
  branch needs the owner's approval (above).
- After a public release (`release-public.yml`), main moves to the next line by a pull request: its summary gives
  the command (`version=21.46-SNAPSHOT` in `gradle.properties`, commit "Next line after the public release ...").
  The same pull request adds the row of the release on top of [docs/release-log.md](docs/release-log.md): start,
  time to every channel, what failed, what fixed it. When the release pipeline fails, read that log first.
- The native binaries of th-tool and their channels (th-tool-native, homebrew-native, scoop-native, linux-native) are
  updated by the GitHub App `krm-demo-release-bot`: do not run or edit their release workflows by hand.

**Safety**
- Never print secrets (tokens, keys, passwords): not in output, logs, commits or PRs.
- Do not publish the owner's email address or send it to external services.
- On the owner's machine, never run `jbang app install` or `jbang app setup`: they append PATH lines to `~/.zshrc`
  and `~/.bash_profile`.
- AWS: read-only commands only; ask the owner before changing IAM, S3, CloudFront, ACM or Route 53.
<!-- krm-demo-rules:end -->
