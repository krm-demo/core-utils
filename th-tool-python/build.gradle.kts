// The Python package th-tool (import th_tool): source only. Its tests run against th-tool on the JVM (the launcher of
// :th-tool:installDist), in a virtual environment of build/venv with the package installed as a user gets it
// (pip install, not the sources on a path). Nothing is published from here: the channel pypi-native of
// krm-demo/th-tool-native takes this folder from a release tag and adds the native binaries.
//
// Only in CI by default (settings.gradle.kts, cu.python): a corporate laptop may have no Python 3.9+ or no PyPI.
// -Pcu.python=true adds it locally; -Pcu.python.cmd=<python> picks the interpreter (default: python3, on Windows python).

plugins {
    base
}

description = "th-tool from Python: the package th-tool (import th_tool), tested against th-tool on the JVM"

val windows = System.getProperty("os.name").lowercase().startsWith("windows")
val python = providers.gradleProperty("cu.python.cmd").getOrElse(if (windows) "python" else "python3")
val venv = layout.buildDirectory.dir("venv")
val venvPython = venv.map { it.file(if (windows) "Scripts/python.exe" else "bin/python").asFile.path }
val thToolBin = project(":th-tool").layout.buildDirectory
    .file("install/th-tool/bin/" + if (windows) "th-tool.bat" else "th-tool").map { it.asFile.path }

val version = project.version.toString()

// the environment with pytest: made again when requirements-test.txt changes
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

// the package as a user gets it (pip install, not the sources on a path), with the version of this build
val pythonInstall = tasks.register<Exec>("pythonInstall") {
    description = "Installs this package into build/venv, with the version of this build"
    group = "verification"
    dependsOn(pythonTools)
    inputs.files("pyproject.toml", "setup.py", "README.md", fileTree("src"))
    inputs.property("version", version)
    outputs.file(layout.buildDirectory.file("venv/.installed"))
    commandLine(venvPython.get(), "-m", "pip", "install", "--quiet", "--disable-pip-version-check",
        "--force-reinstall", "--no-deps", ".")
    environment("TH_TOOL_VERSION", version)
    val marker = layout.buildDirectory.file("venv/.installed").get().asFile
    val installed = "th-tool $version installed\n"
    doLast { marker.writeText(installed) }
}

val pythonTest = tasks.register<Exec>("pythonTest") {
    description = "Runs the tests of the Python package (pytest) against th-tool on the JVM"
    group = "verification"
    dependsOn(pythonInstall, ":th-tool:installDist")
    inputs.files(fileTree("tests"))
    inputs.files(pythonInstall)
    val report = layout.buildDirectory.file("test-results/pythonTest/TEST-th_tool.xml")
    outputs.file(report)
    commandLine(venvPython.get(), "-m", "pytest", "-q", "-p", "no:cacheprovider", "--junitxml", report.get().asFile.path)
    environment("TH_TOOL_BIN", thToolBin.get())
    environment("TH_TOOL_VERSION", version)
    environment("PYTHONDONTWRITEBYTECODE", "1")   // no __pycache__ next to the sources
    outputs.upToDateWhen { false }  // it runs the launcher of :th-tool, whose inputs this task does not see
}

// The notebooks of examples/th-tool/notebooks: run with nbclient against th-tool on the JVM, every output compared
// with the saved one (tests/notebook.py); updateNotebook saves the new outputs after an intended change of th-tool.
val notebooks = rootProject.layout.projectDirectory.dir("examples/th-tool/notebooks")
val notebookNames = listOf("th-tool-gallery.ipynb", "steiner-networks.ipynb")

fun Exec.runNotebook(mode: String) {
    dependsOn(pythonInstall, ":th-tool:installDist")
    commandLine(listOf(venvPython.get(), "tests/notebook.py", mode) + notebookNames.map { notebooks.file(it).asFile.path })
    environment("TH_TOOL_BIN", thToolBin.get())
    environment("PYTHONDONTWRITEBYTECODE", "1")
}

val notebookTest = tasks.register<Exec>("notebookTest") {
    description = "Runs the notebooks of examples/th-tool/notebooks and compares every output with the saved one"
    group = "verification"
    runNotebook("check")
    inputs.files(notebooks, "tests/notebook.py")
    outputs.upToDateWhen { false }  // like pythonTest: the launcher of :th-tool is not an input
}

tasks.register<Exec>("updateNotebook") {
    description = "Runs the notebooks of examples/th-tool/notebooks and saves their outputs"
    group = "documentation"
    runNotebook("update")
}

tasks.check { dependsOn(pythonTest, notebookTest) }
