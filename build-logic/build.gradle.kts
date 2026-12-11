plugins {
    `kotlin-dsl`
}

dependencies {
    // Gradle plugins applied by the convention plugins of src/main/kotlin, by their marker artifact
    // <id>:<id>.gradle.plugin:<version>; versions from gradle/libs.versions.toml, so Dependabot updates them
    implementation(libs.plugins.cyclonedx.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" })
    constraints {
        // org.cyclonedx.bom brings guava 33.7.1-jre (GHSA-xxph-c9ww-hj94): see "Build time only" in libs.versions.toml
        implementation(libs.guava)
    }
}
