plugins {
    id("cu.library-conventions")
}

description = "JavaDoc taglets: {@cu.src} links to sources on GitHub, {@cu.tested} shows test results, {@cu.img} images, {@cu.latex} LaTeX formulas, {@cu.dot} Graphviz graphs"

dependencies {
    // core-utils draws {@cu.latex} formulas as SVG while javadoc runs (LaTeX, LaTeXSvg); the other taglets use only the JDK
    implementation(project(":core-utils"))
}
