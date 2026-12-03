plugins {
    id("cu.library-conventions")
}

description = "JavaDoc taglets {@cu.src}, {@cu.tested}, {@cu.img}, {@cu.tex}, {@cu.dot}: " +
    "links to GitHub sources and test results, images, LaTeX formulas and Graphviz graphs right in JavaDoc"

// no dependencies: the taglets run inside the javadoc tool and use only the JDK
