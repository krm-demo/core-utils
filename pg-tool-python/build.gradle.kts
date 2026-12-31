// The Python package pg-tool (import pg_tool, #322): source only. Its tests run against pg-tool and db-tool on the JVM
// (the launchers of :pg-tool:installDist and :db-tool:installDist), in a virtual environment of build/venv with the
// package installed as a user gets it. Nothing is published from here (#323 decides where the native binaries come from).
//
// Only in CI by default, like th-tool-python (settings.gradle.kts, cu.python): -Pcu.python=true adds it locally.

plugins {
    base
}

description = "pg-tool from Python: the package pg-tool (import pg_tool), tested against pg-tool on the JVM"

val windows = System.getProperty("os.name").lowercase().startsWith("windows")
val python = providers.gradleProperty("cu.python.cmd").getOrElse(if (windows) "python" else "python3")
val venv = layout.buildDirectory.dir("venv")
val venvPython = venv.map { it.file(if (windows) "Scripts/python.exe" else "bin/python").asFile.path }
fun launcher(tool: String) = project(":$tool").layout.buildDirectory
    .file("install/$tool/bin/" + if (windows) "$tool.bat" else tool).map { it.asFile.path }

val version = project.version.toString()

val pythonVenv = tasks.register<Exec>("pythonVenv") {
    description = "Creates the virtual environment build/venv with the pinned test tools"
    group = "verification"
    inputs.file("requirements-test.txt")
    inputs.property("python", python)
    outputs.dir(venv)
    commandLine(python, "-m", "venv", "--clear", venv.get().asFile.path)
}

val pythonTools = tasks.register<Exec>("pythonTools") {
    description = "Installs the pinned test tools (requirements-test.txt) into build/venv"
    group = "verification"
    dependsOn(pythonVenv)
    inputs.file("requirements-test.txt")
    outputs.file(layout.buildDirectory.file("venv/.tools"))
    commandLine(venvPython.get(), "-m", "pip", "install", "--quiet", "--disable-pip-version-check",
        "-r", "requirements-test.txt")
    val marker = layout.buildDirectory.file("venv/.tools").get().asFile
    doLast { marker.writeText("requirements-test.txt installed\n") }
}

val pythonInstall = tasks.register<Exec>("pythonInstall") {
    description = "Installs this package into build/venv, with the version of this build"
    group = "verification"
    dependsOn(pythonTools)
    inputs.files("pyproject.toml", "setup.py", "README.md", fileTree("src"))
    inputs.property("version", version)
    outputs.file(layout.buildDirectory.file("venv/.installed"))
    commandLine(venvPython.get(), "-m", "pip", "install", "--quiet", "--disable-pip-version-check",
        "--force-reinstall", "--no-deps", ".")
    environment("PG_TOOL_VERSION", version)
    val marker = layout.buildDirectory.file("venv/.installed").get().asFile
    val installed = "pg-tool $version installed\n"
    doLast { marker.writeText(installed) }
}

val pythonTest = tasks.register<Exec>("pythonTest") {
    description = "Runs the tests of the Python package (pytest) against pg-tool and db-tool on the JVM"
    group = "verification"
    dependsOn(pythonInstall, ":pg-tool:installDist", ":db-tool:installDist")
    inputs.files(fileTree("tests"))
    inputs.files(pythonInstall)
    val report = layout.buildDirectory.file("test-results/pythonTest/TEST-pg_tool.xml")
    outputs.file(report)
    commandLine(venvPython.get(), "-m", "pytest", "-q", "-p", "no:cacheprovider", "--junitxml", report.get().asFile.path)
    environment("PG_TOOL_BIN", launcher("pg-tool").get())
    environment("DB_TOOL_BIN", launcher("db-tool").get())
    environment("PG_TOOL_VERSION", version)
    environment("PYTHONDONTWRITEBYTECODE", "1")
    outputs.upToDateWhen { false }  // it runs the launchers, whose inputs this task does not see
}

tasks.check { dependsOn(pythonTest) }
