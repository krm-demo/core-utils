// A library published to Maven repositories: sources and JavaDoc jars, signed POM with full metadata.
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
}

java {
    withSourcesJar()
    withJavadocJar()
}

tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "org.krmdemo." + when (project.name) {
                "core-utils" -> "core"
                "core-utils-javadoc" -> "javadoc"
                else -> project.name.replace("-", "")
            },
            "Implementation-Title" to project.name,
            "Implementation-Version" to project.version,
        )
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
        // Everything Maven Central shows on the page of an artifact, for every publication (the library and,
        // in core-utils-gradle-plugin, the plugin marker). The same addresses are in README.md, LICENSE,
        // the "About" of the GitHub repository and the release catalog.
        withType<MavenPublication>().configureEach {
            pom {
                name = provider { project.name }
                description = provider { project.description ?: project.name }
                url = "https://krm-demo.github.io/core-utils/"
                inceptionYear = "2025"
                organization {
                    name = "krm-demo"
                    url = "https://krm-demo.org"
                }
                licenses {
                    license {
                        name = "MIT License"
                        url = "https://opensource.org/license/mit"
                        distribution = "repo"
                    }
                }
                developers {
                    developer {
                        id = "krm-demo"
                        name = "krm-demo"
                        email = providers.gradleProperty("pom.developer.email")
                            .orElse("krm-demo@users.noreply.github.com")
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
// - -Psigning.gnupg.keyName=<id> (+ -Psigning.gnupg.passphrase): a key already imported into the local gpg.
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
