# Security policy

[core-utils](README.md) › [Project](README.md#docs) › **Security** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)

## Supported versions

Only the **latest release** on Maven Central is supported:
[`io.github.krm-demo:core-utils`](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils) and the other
artifacts of this repository (th-tool, the Gradle and Maven plugins), all released together under one version.
A published version can never be changed, so a fix always comes as a new release.

## Reporting a vulnerability

Please report it **privately** with GitHub's
[Report a vulnerability](https://github.com/krm-demo/core-utils/security/advisories/new) (the Security tab of this
repository), not in a public issue. Say what is affected (artifact, version, class or command), how to reproduce it,
and what an attacker gains.

We answer in the advisory and fix it by releasing a new version; the advisory is published with the release and names
the first fixed version.

## Vulnerabilities in dependencies

The libraries we depend on (Jackson, Project Reactor, Apache Commons, ...) are watched by Dependabot through the
dependency graph of this repository. A fixed version of a dependency is merged when the build is green and goes out
with the next release. If a vulnerable dependency affects you before that, a newer version of it can be declared in
your own build: our POMs only ask for a minimal version, and every library carries its CycloneDX SBOM
(`<artifact>-<version>-cyclonedx.json`) that lists what it was built and tested with.
