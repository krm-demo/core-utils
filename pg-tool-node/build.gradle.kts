// The npm package @krm-demo/pg-tool (#322): source only. Its tests run against pg-tool and db-tool on the JVM (the launchers of
// :pg-tool:installDist and :db-tool:installDist), with the package installed as a user gets it: npm pack, then npm
// install of the tarball into build/npm-test (no dependencies, no registry). Nothing is published from here (#323).
//
// Only in CI by default, like th-tool-node (settings.gradle.kts, cu.node): -Pcu.node=true adds it locally.

plugins {
    base
}

description = "pg-tool from Node.js: the npm package @krm-demo/pg-tool, tested against pg-tool on the JVM"

val windows = System.getProperty("os.name").lowercase().startsWith("windows")
val node = providers.gradleProperty("cu.node.cmd").getOrElse("node")
val npm: List<String> = if (windows) listOf("cmd", "/c", "npm") else listOf("npm")
fun launcher(tool: String) = project(":$tool").layout.buildDirectory
    .file("install/$tool/bin/" + if (windows) "$tool.bat" else tool).map { it.asFile.path }

/** 21.52.1 stays 21.52.1; 21.52-SNAPSHOT becomes the semantic version 21.52.0-dev (npm needs three numbers) */
val npmVersion = project.version.toString().replace(Regex("""^(\d+\.\d+)-SNAPSHOT$"""), "$1.0-dev")

// the package with the version of this build: package.json says 0.0.0-dev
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

// the package as a user gets it, in build/npm-test (PG_TOOL_NODE_PREFIX of the tests)
val prefix = layout.buildDirectory.dir("npm-test")
val nodeInstall = tasks.register<Exec>("nodeInstall") {
    description = "Installs the packed package into build/npm-test, as npm install does for a user"
    group = "verification"
    dependsOn(nodePack)
    inputs.files(nodePack)
    outputs.dir(prefix)
    val tarball = layout.buildDirectory.file("npm/krm-demo-pg-tool-$npmVersion.tgz")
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
    description = "Runs the tests of the npm package (node --test) against pg-tool and db-tool on the JVM"
    group = "verification"
    dependsOn(nodeInstall, ":pg-tool:installDist", ":db-tool:installDist")
    val tests = fileTree("test") { include("*.js", "*.json") }
    inputs.files(tests)
    inputs.files(nodeInstall)
    val report = layout.buildDirectory.file("test-results/nodeTest/TEST-pg-tool.xml")
    outputs.file(report)
    doFirst { report.get().asFile.parentFile.mkdirs() }
    commandLine(listOf(node, "--test",
        "--test-reporter=spec", "--test-reporter-destination=stdout",
        "--test-reporter=junit", "--test-reporter-destination=" + report.get().asFile.path) +
        fileTree("test") { include("*.test.js") }.files.map { it.path }.sorted())
    environment("PG_TOOL_BIN", launcher("pg-tool").get())
    environment("DB_TOOL_BIN", launcher("db-tool").get())
    environment("PG_TOOL_VERSION", project.version.toString())
    environment("PG_TOOL_NODE_PREFIX", prefix.get().asFile.path)
    outputs.upToDateWhen { false }  // it runs the launchers, whose inputs this task does not see
}

tasks.check { dependsOn(nodeTest) }
