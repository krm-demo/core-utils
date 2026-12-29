# Release log

Every public release of core-utils and how it travelled to every channel: what failed and which change fixed it.
When the pipeline fails, look here first: the same failure may have happened before.

- **Start:** the start of the internal release (`release-internal.yml`), New York time, UTC in brackets.
- **Every channel:** time from the start until the last channel served the version.
- The full timeline of each release is in the summary of its `release-public` run (job `timeline`).
- New rows go on top, one per public release, added with the pull request that moves `main` to the next line.

| Version | Start | Every channel | What went wrong | Fixed by |
|---|---|---|---|---|
| 21.61.1 | Tue 29 Dec 2026, 01:12 EST (06:12 UTC) | +0 h 49 min | Nothing in the release itself: every job passed on its first try, and the timeline found every channel, PyPI and npm included, when the run ended (+0 h 49 min). It carries the reports of [#252](https://github.com/krm-demo/core-utils/issues/252). | - |
| 21.60.2 | Mon 28 Dec 2026, 22:16 EST (03:16 UTC) | PyPI not yet; the rest +0 h 39 min | Maven Central, the Gradle Plugin Portal, native, Homebrew, Scoop, apt, dnf and npm all served it by +0 h 39 min. PyPI did not: the macOS test of `pypi-native` got no runner and was cancelled, so its publish was skipped; its schedule publishes it later ([#251](https://github.com/krm-demo/core-utils/issues/251)). | - |
| 21.60.1 | Mon 28 Dec 2026, 08:08 EST (13:08 UTC) | Homebrew never; PyPI about +13 h | Native try 1 took 46 min. Then the macOS tests of `homebrew-native`, `pypi-native` and `npm-native` got no runner and were cancelled, so none of the three published within the 70 minutes of the wait; npm and PyPI published from their schedules later, Homebrew went straight to 21.60.2. `main` was not moved to the next line after it, so the next release was 21.60.2 ([#244](https://github.com/krm-demo/core-utils/issues/244)). | - |
| 21.59.1 | Sun 27 Dec 2026, 20:09 EST (01:09 UTC) | +1 h 05 min | Nothing in the release itself: every job passed on its first try. The macOS tests of the merge commit got no runner and were cancelled by the watchdog after 10 minutes; they had passed in [#240](https://github.com/krm-demo/core-utils/pull/240). The release waited for the CI of the merge commit until +0 h 15 min. | - |
| 21.58.1 | Fri 25 Dec 2026, 17:39 EST (22:39 UTC) | +1 h 07 min | Nothing in the release itself: every job passed on its first try. Before it, the Ubuntu tests of [#235](https://github.com/krm-demo/core-utils/pull/235) failed when Maven Central answered 429 to JBang (`jackson-bom`), and one rerun passed. First release of `cu-reports`; `core-utils-badges` 21.58.1 is a jar without classes that depends on it. | - |
| 21.57.2 | Thu 24 Dec 2026, 22:56 EST (03:56 UTC) | +1 h 03 min | Nothing in the release itself. Before it: `main` was red on macOS and Red Hat, since the coverage report was missing in builds with `-x test`, and `api.adoptium.net` went offline (security incident), so `setup-java` could not download Temurin. The version stayed on the line 21.57 because the pull request with the next line was not made after 21.57.1. | [#229](https://github.com/krm-demo/core-utils/pull/229), Amazon Corretto in CI ([#230](https://github.com/krm-demo/core-utils/pull/230)) |
| 21.57.1 | Fri 18 Dec 2026, 13:05 EST (18:05 UTC) | +2 h 42 min | Native try 1: downloads from Maven Central failed (+0 h 44 min). Try 2: Central did not serve the th-tool jar within the 45 minutes of the gate (+2 h 00 min). Try 3 passed (+2 h 19 min); nothing by hand. | the retries of th-tool-native ([#10](https://github.com/krm-demo/th-tool-native/pull/10)) |
| 21.56.1 | Fri 18 Dec 2026, 10:19 EST (15:19 UTC) | never: replaced by 21.57.1 | The macOS arm64 native build got no runner (+0 h 33 min); the retry was skipped because it looked at the build result, not at the release; the conductor waited until it was cancelled (+1 h 38 min, [#220](https://github.com/krm-demo/core-utils/issues/220)). Also: th-tool failed on Java 21 ([#217](https://github.com/krm-demo/core-utils/issues/217)). | retry on the outcome ([th-tool-native#12](https://github.com/krm-demo/th-tool-native/pull/12)); the conductor stops when th-tool-native gives up ([#222](https://github.com/krm-demo/core-utils/pull/222)); Java 21 ([#218](https://github.com/krm-demo/core-utils/pull/218)) |
| 21.55.1 | Thu 17 Dec 2026, 13:30 EST (18:30 UTC) | +0 h 59 min | First release by the conductor. The Homebrew test on macOS arm64 got no runner and was cancelled (+0 h 49 min); the hourly schedule of homebrew-native rescued it (+0 h 59 min). The next-line merge at +0 h 40 min took macOS runners during the channels. | open in [#208](https://github.com/krm-demo/core-utils/issues/208): retries for the channels, the next-line PR after the channels |
| 21.54.2 | Thu 17 Dec 2026, 01:42 EST (06:42 UTC) | +11 h 31 min | Each step started the next one. Native: the build missed the POM on Maven Central 9 s after the publish, and nothing tried again until a late cron (pause of 1 h 14 min). apt/dnf: gpg failed, waited 4 h 48 min for a late cron. PyPI and npm were off; npm published by hand after its trusted publishers had expired. | retries ([th-tool-native#10](https://github.com/krm-demo/th-tool-native/pull/10), [linux-native#6](https://github.com/krm-demo/linux-native/pull/6)); the conductor ([#209](https://github.com/krm-demo/core-utils/pull/209), [th-tool-native#11](https://github.com/krm-demo/th-tool-native/pull/11)); npm ([npm-native#3](https://github.com/krm-demo/npm-native/pull/3)) |

## Lessons that hold

- Wait on the **outcome** (is the release public, does the channel serve the version), never on the result of a run:
  GitHub reports a job without a runner as "cancelled", and conditions on results miss it.
- Maven Central and the npm and PyPI registries say "published" before they serve every file: retry until they do.
- macOS arm64 runners are scarce and shared by every repository of the account: start nothing else that needs them
  while a release runs.
- A step that gives up opens an issue (label `claude-code`); nothing may fail silently or wait for a schedule.
