plugins {
    id("cu.library-conventions")
}

description = "JavaDoc taglets: {@cu.src} links to sources on GitHub, {@cu.tested} shows test results, {@cu.img} images, {@cu.latex} LaTeX formulas, {@cu.dot} Graphviz graphs"

// no dependencies: the taglets run inside the javadoc tool and use only the JDK
