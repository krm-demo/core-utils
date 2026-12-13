// The npm package th-tool: source only. Its tests run against th-tool on the JVM (the launcher of :th-tool:installDist),
// with the package installed as a user gets it: npm pack, then npm install of the tarball into build/npm-test (no
// dependencies, so no registry is needed). Nothing is published from here: the channel npm-native of
// krm-demo/th-tool-native takes this folder from a release tag, sets the version and adds the native binaries.
//
// Only in CI by default (settings.gradle.kts, cu.node): a corporate laptop may have no Node.js 18+.
// -Pcu.node=true adds it locally; -Pcu.node.cmd=<node> picks Node.js (npm is the one next to it, or on PATH).

plugins {
    base
}

description = "th-tool from Node.js: the npm package th-tool, tested against th-tool on the JVM"

val windows = System.getProperty("os.name").lowercase().startsWith("windows")
val node = providers.gradleProperty("cu.node.cmd").getOrElse("node")
val npm: List<String> = if (windows) listOf("cmd", "/c", "npm") else listOf("npm")
val thToolBin = project(":th-tool").layout.buildDirectory
    .file("install/th-tool/bin/" + if (windows) "th-tool.bat" else "th-tool").map { it.asFile.path }

/** 21.52.1 stays 21.52.1; 21.52-SNAPSHOT becomes the semantic version 21.52.0-dev (npm needs three numbers) */
val npmVersion = project.version.toString().replace(Regex("""^(\d+\.\d+)-SNAPSHOT$"""), "$1.0-dev")

// the package with the version of this build: package.json says 0.0.0-dev, npm-native sets its own
val nodePackage = tasks.register<Sync>("nodePackage") {
    description = "Copies the package into build/package, with the version of this build in package.json"
    group = "build"
    inputs.property("version", npmVersion)
    from(layout.projectDirectory) {
        include("package.json", "README.md", "lib/**", "bin/**")
    }
    into(layout.buildDirectory.dir("package"))
    val placeholder = "\"version\": \"0.0.0-dev\""
    val versioned = "\"version\": \"$npmVersion\""
    filesMatching("package.json") {
        filter { line -> line.replace(placeholder, versioned) }
    }
    val json = layout.buildDirectory.file("package/package.json").get().asFile
    doLast {
        check(json.readText().contains(versioned)) { "package.json must say $placeholder" }
    }
}

val nodePack = tasks.register<Exec>("nodePack") {
    description = "Packs the package (npm pack) into build/npm"
    group = "build"
    dependsOn(nodePackage)
    inputs.files(nodePackage)
    val out = layout.buildDirectory.dir("npm")
    outputs.dir(out)
    workingDir(layout.buildDirectory.dir("package"))
    doFirst { out.get().asFile.apply { deleteRecursively(); mkdirs() } }
    commandLine(npm + listOf("pack", "--silent", "--pack-destination", out.get().asFile.path))
}

// the package as a user gets it, in build/npm-test (TH_TOOL_NODE_PREFIX of the tests)
val prefix = layout.buildDirectory.dir("npm-test")
val nodeInstall = tasks.register<Exec>("nodeInstall") {
    description = "Installs the packed package into build/npm-test, as npm install does for a user"
    group = "verification"
    dependsOn(nodePack)
    inputs.files(nodePack)
    outputs.dir(prefix)
    val tarball = layout.buildDirectory.file("npm/th-tool-$npmVersion.tgz")
    val dir = prefix.get().asFile
    doFirst {
        dir.deleteRecursively()
        dir.mkdirs()
        dir.resolve("package.json").writeText("{ \"private\": true }\n")
    }
    workingDir(prefix)
    commandLine(npm + listOf("install", "--no-save", "--no-audit", "--no-fund", "--no-package-lock",
        tarball.get().asFile.path))
}

val nodeTest = tasks.register<Exec>("nodeTest") {
    description = "Runs the tests of the npm package (node --test) against th-tool on the JVM"
    group = "verification"
    dependsOn(nodeInstall, ":th-tool:installDist")
    val tests = fileTree("test") { include("*.js", "*.json") }
    inputs.files(tests)
    inputs.files(nodeInstall)
    val report = layout.buildDirectory.file("test-results/nodeTest/TEST-th-tool.xml")
    outputs.file(report)
    doFirst { report.get().asFile.parentFile.mkdirs() }
    commandLine(listOf(node, "--test",
        "--test-reporter=spec", "--test-reporter-destination=stdout",
        "--test-reporter=junit", "--test-reporter-destination=" + report.get().asFile.path) +
        fileTree("test") { include("*.test.js") }.files.map { it.path }.sorted())
    environment("TH_TOOL_BIN", thToolBin.get())
    environment("TH_TOOL_VERSION", project.version.toString())
    environment("TH_TOOL_NODE_PREFIX", prefix.get().asFile.path)
    outputs.upToDateWhen { false }  // it runs the launcher of :th-tool, whose inputs this task does not see
}

tasks.check { dependsOn(nodeTest) }
