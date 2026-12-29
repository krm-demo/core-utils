/**
 * Where a page of the site lives in the other versions of core-utils, for the header of every generated page
 * (coverage, tests, JavaDoc, gallery, demo tests, viewport): the version it belongs to, and links to the same page in
 * the latest public release, the latest internal release, main, and the release catalog.
 *
 * The links use stable addresses, so the page of an old release never goes stale:
 *  - `latest/<path>` - the latest public release (the one on Maven Central), pages that redirect;
 *  - `latest-internal/<path>` - the latest internal release (built and tested, not promoted yet), the same way;
 *  - `main/<path>` - the build of the latest push to main;
 *  - `releases/index.html#v<version>` - the row of a release in the catalog.
 * A page that a release does not have (the build page) leads to the catalog's card of that release instead.
 *
 * Under the first line of the header, [row] links to the six pages of the same version (#270).
 */
object SiteLinks {

    /** the site on GitHub Pages */
    const val ROOT = "https://krm-demo.github.io/core-utils/"

    /** @return whether [version] is a release (`21.64.1`), not the build of main (`21.64-SNAPSHOT`) */
    fun isRelease(version: String): Boolean = !version.endsWith("-SNAPSHOT")

    /** @return the folder of [version] on the site: `https://.../21.64.1/` for a release, `https://.../main/` */
    fun home(version: String): String = ROOT + (if (isRelease(version)) version else "main") + "/"

    /** @return the level between the project and the page in the header: the version of a release, or `main` */
    fun parent(version: String): String = if (isRelease(version)) version else "main"

    /** @return where [parent] leads: the row of the release in the catalog, or the build page of main (absolute) */
    fun parentHref(version: String): String =
        if (isRelease(version)) ROOT + "releases/index.html#v" + version else ROOT + "main/index.html"

    /** the modules whose JavaDoc is on the site (cu.javadoc-conventions); the others link to that of core-utils */
    val JAVADOC_MODULES = setOf("core-utils", "th-tool")

    /** the six pages of every version, in the order of the row (#270); the id names the current one */
    val PAGES = listOf("gallery" to "Gallery", "demo" to "Demo tests", "tests" to "Tests", "coverage" to "Coverage",
        "javadoc" to "JavaDoc", "releases" to "Releases")

    /**
     * The row of the header, the same on every page: Gallery, Demo tests, Tests, Coverage, JavaDoc, Releases, all of
     * one version (the one the page belongs to), and tests, coverage and JavaDoc of one module. The current page is
     * marked and is not a link.
     *
     * @param version the version the page is built for: a release or main (`-SNAPSHOT`)
     * @param module  the module of the page (`th-tool`); `null` for a page of no module (the gallery): core-utils
     * @param current the id of this page in [PAGES], or `null` (a page that is none of them: the build of main)
     * @param up      the way from the page to the folder of its version (`../../`, `{@docRoot}/../`, or absolute)
     */
    fun row(version: String, module: String?, current: String?, up: String): String {
        val release = isRelease(version)
        val m = module ?: "core-utils"
        val of = if (release) version else "main"
        val docs = if (m in JAVADOC_MODULES) m else "core-utils"
        fun target(id: String): Pair<String, String> = when (id) {
            "gallery" -> up + "gallery/index.html" to "plots, formulas and SVG made by th-tool and core-utils, $of"
            "demo" -> up + "th-tool/demo/index.html" to "every picture of the tests next to its source, $of"
            "tests" -> up + m + (if (release) "/test-report/" else "/tests/") + "index.html" to "the tests of $m, $of"
            "coverage" -> up + "$m/coverage/index.html" to "the coverage of $m by its tests, $of"
            "javadoc" -> up + "$docs/index.html" to
                (if (docs == m) "the JavaDoc of $m, $of" else "$m has no JavaDoc on the site: the JavaDoc of core-utils, $of")
            else -> ROOT + "releases/index.html" + (if (release) "#v$version" else "") to
                "every public and internal release, with its pages"
        }
        return "<nav class=\"krm-head-row krm-pages\" aria-label=\"the pages of core-utils $of\">" +
            PAGES.joinToString("") { (id, label) ->
                if (id == current) "<span aria-current=\"page\">$label</span>"
                else target(id).let { (href, title) -> "<a href=\"$href\" title=\"$title\">$label</a>" }
            } + "</nav>"
    }

    /**
     * @param version     the version the page is built for
     * @param releasePath the page in a release folder, like `core-utils/coverage/index.html`; `null` when releases
     *                    do not have it
     * @param mainPath    the page in main, like `core-utils/coverage/index.html`
     * @return the links of the header (`<nav class="krm-versions">`), the version of this page marked
     */
    fun nav(version: String, releasePath: String?, mainPath: String): String {
        val release = isRelease(version)
        // latest/ and latest-internal/ are redirect pages: a #fragment does not survive them, so their links lead to
        // the page itself (the recordings: the gallery, not its section)
        val stable = releasePath?.substringBefore('#')
        fun link(label: String, href: String, title: String, current: Boolean = false) =
            "<a href=\"$href\" title=\"$title\"" + (if (current) " aria-current=\"page\"" else "") + ">$label</a>"
        return "<nav class=\"krm-versions\" aria-label=\"this page in other versions\">" +
            link("public", stable?.let { ROOT + "latest/" + it } ?: (ROOT + "releases/index.html#latest-public"),
                "this page in the latest public release (Maven Central)") +
            link("internal", stable?.let { ROOT + "latest-internal/" + it } ?: (ROOT + "releases/index.html#latest-internal"),
                "this page in the latest internal release (built and tested, not on Maven Central yet)") +
            link("main", ROOT + "main/" + mainPath, "this page in the build of the latest push to main", current = !release) +
            link("all releases", ROOT + "releases/index.html" + (if (release) "#v$version" else ""),
                "the release catalog: every public and internal release") +
            "</nav>"
    }
}
