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
            pom {
                name = project.name
                description = provider { project.description ?: project.name }
                url = "https://github.com/krm-demo/core-utils"
                licenses {
                    license {
                        name = "MIT License"
                        url = "https://opensource.org/license/mit"
                    }
                }
                developers {
                    developer {
                        id = "krm-demo"
                        name = "Aleksey Kurmanov"
                        url = "https://github.com/krm-demo"
                    }
                }
                scm {
                    connection = "scm:git:https://github.com/krm-demo/core-utils.git"
                    developerConnection = "scm:git:ssh://git@github.com/krm-demo/core-utils.git"
                    url = "https://github.com/krm-demo/core-utils"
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

// Signing key and passphrase come from the environment (GitHub secrets); without them nothing is signed.
val signingKey = providers.environmentVariable("GPG_SIGNING_KEY")
val signingPassword = providers.environmentVariable("GPG_PASSPHRASE")
signing {
    isRequired = signingKey.isPresent
    if (signingKey.isPresent) {
        useInMemoryPgpKeys(signingKey.get(), signingPassword.orNull)
        sign(publishing.publications["maven"])
    }
}
