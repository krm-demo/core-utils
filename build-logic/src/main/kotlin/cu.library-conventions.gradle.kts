// A library published to Maven repositories: sources and JavaDoc jars, a CycloneDX SBOM, signed POM with full metadata.
//
//   ./gradlew publishAllPublicationsToStagingRepository    -> build/staging-deploy (signed, with checksums)
//   ./gradlew publishAllPublicationsToGitHubPackagesRepository
//
// The staging directory is what a release zips into the Maven Central bundle (see .github/workflows).

plugins {
    id("cu.java-conventions")
    `java-library`
    `maven-publish`
    signing
    id("org.cyclonedx.bom")
}

java {
    withSourcesJar()
    withJavadocJar()
}

// Apache-2.0: every jar (classes, sources, javadoc) carries the LICENSE and NOTICE of the repository
tasks.withType<Jar>().configureEach {
    from(listOf(rootDir.resolve("LICENSE"), rootDir.resolve("NOTICE"))) {
        into("META-INF")
    }
}

tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "org.krmdemo." + when (project.name) {
                "core-utils" -> "core"
                "core-utils-javadoc" -> "javadoc"
                "core-utils-index" -> "cu"
                else -> project.name.replace("-", "")
            },
            "Implementation-Title" to project.name,
            "Implementation-Version" to project.version,
        )
    }
}

// The CycloneDX SBOM of this library: what its users get at run time (runtimeClasspath = the POM's compile and runtime
// scopes), with versions, licenses and hashes. Published as <artifact>-<version>-cyclonedx.json and .xml, signed like
// the jar, so a scanner of a repository that mirrors Maven Central can read it.
val sbom = tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs = listOf("runtimeClasspath")
    failOnUnresolvedDependencies = true
}
// the plugin also registers the aggregate task "cyclonedxBom" on every project it is applied to: not needed here
tasks.named("cyclonedxBom") { enabled = false }

publishing {
    publications {
        // A Gradle plugin (java-gradle-plugin, applied before these conventions) has its own publications:
        // "pluginMaven" with the jar and a marker per plugin id. Everything else gets "maven".
        if (!pluginManager.hasPlugin("java-gradle-plugin")) {
            create<MavenPublication>("maven") {
                from(components["java"])
            }
        }
        // the SBOM goes into the library's own publication, never into the marker publications of a Gradle plugin
        matching { it.name == "maven" || it.name == "pluginMaven" }.withType<MavenPublication>().configureEach {
            artifact(sbom.flatMap { it.jsonOutput }) { classifier = "cyclonedx"; extension = "json"; builtBy(sbom) }
            artifact(sbom.flatMap { it.xmlOutput }) { classifier = "cyclonedx"; extension = "xml"; builtBy(sbom) }
        }
        withType<MavenPublication>().configureEach {
            // Everything Maven Central shows on the page of an artifact. The same addresses are in README.md,
            // LICENSE, the "About" of the GitHub repository and the release catalog.
            pom {
                name = project.name
                description = provider { project.description ?: project.name }
                url = "https://krm-demo.github.io/core-utils/"
                inceptionYear = "2025"
                organization {
                    name = "krm-demo"
                    url = "https://krm-demo.org"
                }
                licenses {
                    license {
                        name = "Apache License, Version 2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                        distribution = "repo"
                    }
                }
                developers {
                    developer {
                        id = "krm-demo"
                        name = "krm-demo"
                        // fixed on purpose: a published POM can never be changed, so no property may put a personal
                        // address here; only "krm-demo" and "krm-demo.org" are public names
                        email = "krm-demo@users.noreply.github.com"
                        url = "https://github.com/krm-demo"
                        organization = "krm-demo"
                        organizationUrl = "https://krm-demo.org"
                        roles.addAll("developer", "maintainer")
                    }
                }
                scm {
                    url = "https://github.com/krm-demo/core-utils"
                    connection = "scm:git:https://github.com/krm-demo/core-utils.git"
                    developerConnection = "scm:git:ssh://git@github.com/krm-demo/core-utils.git"
                    tag = provider { project.version.toString() }
                }
                issueManagement {
                    system = "GitHub Issues"
                    url = "https://github.com/krm-demo/core-utils/issues"
                }
                ciManagement {
                    system = "GitHub Actions"
                    url = "https://github.com/krm-demo/core-utils/actions"
                }
            }
        }
    }
    repositories {
        maven {
            // the tests of th-tool-maven-plugin run mvn against this repository (unsigned, nothing leaves the build)
            name = "testRepo"
            url = uri(rootProject.layout.buildDirectory.dir("test-repo"))
        }
        maven {
            name = "staging"
            url = uri(rootProject.layout.buildDirectory.dir("staging-deploy"))
        }
        maven {
            // credentials from ORG_GRADLE_PROJECT_GitHubPackagesUsername / ..._GitHubPackagesPassword
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/krm-demo/core-utils")
            credentials(PasswordCredentials::class)
        }
    }
}

// Signing (only when a key is given, so local builds and pull requests need no key):
// - GPG_SIGNING_KEY_ARMORED (+ GPG_PASSPHRASE): an ASCII-armored secret key, kept in memory;
// - -Psigning.gnupg.keyName=<id> (+ -Psigning.gnupg.passphrase) on the command line: a key in the local gpg.
//   (ORG_GRADLE_PROJECT_* variables don't reach providers.gradleProperty here; release-internal uses the armored key.)
val armoredKey = providers.environmentVariable("GPG_SIGNING_KEY_ARMORED")
val gpgKeyName = providers.gradleProperty("signing.gnupg.keyName")
val signingPassword = providers.environmentVariable("GPG_PASSPHRASE")
signing {
    isRequired = armoredKey.isPresent || gpgKeyName.isPresent
    if (armoredKey.isPresent) {
        useInMemoryPgpKeys(armoredKey.get(), signingPassword.orNull)
    } else if (gpgKeyName.isPresent) {
        useGpgCmd()
    }
    if (isRequired) {
        sign(publishing.publications)
    }
}
// com.gradle.plugin-publish signs its publications by itself: there too, only with a key given as above
val signWithKey = armoredKey.isPresent || gpgKeyName.isPresent
tasks.withType<Sign>().configureEach {
    val withKey = signWithKey   // a plain Boolean in the lambda: the configuration cache keeps no script object
    onlyIf("a signing key is given (GPG_SIGNING_KEY_ARMORED or -Psigning.gnupg.keyName)") { withKey }
}
