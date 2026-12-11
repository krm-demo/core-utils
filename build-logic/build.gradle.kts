plugins {
    `kotlin-dsl`
}

// The CycloneDX SBOM (cu.sbom-conventions, src/sbom/kotlin) only in CI by default, like the plugin modules: its Gradle
// plugin org.cyclonedx.bom is on the Gradle Plugin Portal only (Maven Central stops at 1.4.0), which a corporate
// Artifactory that mirrors Maven Central does not have. -Pcu.sbom=true adds it locally, -Pcu.sbom=false leaves it out.
// Without it the libraries are built and published the same, only with no <artifact>-<version>-cyclonedx.json/.xml.
val onCi = providers.environmentVariable("CI").getOrElse("") == "true"
val withSbom = providers.gradleProperty("cu.sbom").getOrElse(onCi.toString()) != "false"

if (withSbom) {
    sourceSets.main { kotlin.srcDir("src/sbom/kotlin") }
    gradlePlugin {
        plugins {
            register("cuSbomConventions") {
                id = "cu.sbom-conventions"
                implementationClass = "CuSbomPlugin"
            }
        }
    }
}

dependencies {
    if (withSbom) {
        // Gradle plugins applied by the convention plugins, by their marker artifact
        // <id>:<id>.gradle.plugin:<version>; versions from gradle/libs.versions.toml, so Dependabot updates them
        implementation(libs.plugins.cyclonedx.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" })
        constraints {
            // org.cyclonedx.bom brings guava 33.7.1-jre (GHSA-xxph-c9ww-hj94): see "Build time only" in libs.versions.toml
            implementation(libs.guava)
        }
    }
}
