plugins {
    java   // no sources: the GraalVM plugin needs it for its "main" binary
    alias(libs.plugins.graalvm.native)
}

// the released version of th-tool: -Pth-tool.release=21.37.1
val release = providers.gradleProperty("th-tool.release")
    .orElse(provider { throw GradleException("which release? -Pth-tool.release=<version>") })

val centralJars = configurations.create("centralJars") {
    isCanBeConsumed = false
}
dependencies {
    centralJars(release.map { "io.github.krm-demo:th-tool:$it" })
}

// the jars of the binary, to compare th-tool-<version>.jar with the jar attached to its GitHub release
tasks.register<Sync>("centralJarsCopy") {
    description = "Copies th-tool <th-tool.release> and its dependencies from Maven Central into build/central-jars"
    from(centralJars)
    into(layout.buildDirectory.dir("central-jars"))
}

// where the binary was made: the last line of th-tool --version (ThymeleafTool.Version)
val nativeBuildInfo = tasks.register<WriteProperties>("nativeBuildInfo") {
    description = "Writes META-INF/th-tool/native-build.properties into the native binary"
    destinationFile = layout.buildDirectory.file("native-build-info/META-INF/th-tool/native-build.properties")
    property("native.source", release.map { "io.github.krm-demo:th-tool:$it (Maven Central)" })
    property("native.url", providers.environmentVariable("GITHUB_SERVER_URL")
        .zip(providers.environmentVariable("GITHUB_REPOSITORY")) { server, repo -> "$server/$repo" }
        .zip(providers.environmentVariable("GITHUB_RUN_ID")) { repoUrl, runId -> "$repoUrl/actions/runs/$runId" }
        .orElse("(local build)"))
}

graalvmNative {
    toolchainDetection = false
    binaries.named("main") {
        imageName = "th-tool"
        mainClass = "org.krmdemo.thtool.ThymeleafTool"
        sharedLibrary = false
        // the binary runs on every CPU of its architecture, not only on CPUs like the one of the build
        buildArgs.add("-march=compatibility")
        // the reflection and resources of th-tool come with its jar (META-INF/native-image)
        classpath(centralJars)
        classpath(files(layout.buildDirectory.dir("native-build-info")).builtBy(nativeBuildInfo))
    }
}
