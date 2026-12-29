import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Copies a folder of HTML pages that a tool wrote (the test report, the JaCoCo report) and puts the header of
 * krm-demo.org on top of every page: `[( core-utils / main / th-tool tests )]` (the header kit, `site/kit/v1/`), a
 * breadcrumb: the name leads to the site map, the parent (optional) one level up, the page to its start.
 *
 * The page does not repeat its header under it (the rule of the kit): what the wordmark cannot hold (the version, the
 * commit) goes into `krm-aside` at the right end of the header, and a copy of a page whose first heading is its name
 * (the gallery) can drop that heading.
 *
 * The folder stays self-contained: `head.css` and its fonts are copied into `krm-kit/` of it and linked by a relative
 * path, no script, nothing from another origin. So it looks the same on GitHub Pages, in a Jenkins artifact or opened
 * from the disk.
 */
abstract class AddKrmHead : DefaultTask() {

    /** the pages as the tool wrote them */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val from: DirectoryProperty

    /** the header kit: `head.css` and `fonts/` */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kit: DirectoryProperty

    /** the project in the header: `core-utils` */
    @get:Input
    abstract val projectName: Property<String>

    /** where the project's name leads */
    @get:Input
    abstract val projectHome: Property<String>

    /** the page in the header: `th-tool tests` */
    @get:Input
    abstract val page: Property<String>

    /** where the page in the header leads, relative to the folder: `index.html` (the default) */
    @get:Input
    @get:Optional
    abstract val pageHref: Property<String>

    /** the level between the project and the page: `main` (the build of main); empty: none */
    @get:Input
    @get:Optional
    abstract val parent: Property<String>

    /** where [parent] leads, relative to the folder (`../index.html`) or absolute (`https://...`) */
    @get:Input
    @get:Optional
    abstract val parentHref: Property<String>

    /** the right end of the header (`krm-aside`): the version, the commit; empty: none */
    @get:Input
    @get:Optional
    abstract val aside: Property<String>

    /** the links to the same page in the other versions ([SiteLinks.nav]), before [aside]; empty: none */
    @get:Input
    @get:Optional
    abstract val versions: Property<String>

    /**
     * the second line of the header ([SiteLinks.row]): its `{up}` becomes the way from each page to the folder of its
     * version, that is [rowUp] after the way to the top of this folder; empty: none
     */
    @get:Input
    @get:Optional
    abstract val row: Property<String>

    /** the way from the top of this folder to the folder of its version: `../../` for `main/core-utils/tests/` */
    @get:Input
    @get:Optional
    abstract val rowUp: Property<String>

    /**
     * links to files that the copy does not publish (a regular expression of their relative path, like
     * `(^|/)test-results/`: the attachments of tests outside the report's folder): they become `data-unpublished`,
     * plain text instead of a link that leads nowhere on the site; empty: every link stays
     */
    @get:Input
    @get:Optional
    abstract val unpublished: Property<String>

    /** whether the first `<h1>` of a page goes: it would repeat the header */
    @get:Input
    @get:Optional
    abstract val dropFirstHeading: Property<Boolean>

    /** headings (`<h1>`) with exactly this text go: the header says it already (JaCoCo's `th-tool` on its start page) */
    @get:Input
    @get:Optional
    abstract val repeatedHeadings: org.gradle.api.provider.SetProperty<String>

    /** a `<meta name="description">` for the `index.html` at the top that has none (what a search engine shows) */
    @get:Input
    @get:Optional
    abstract val metaDescription: Property<String>

    /** the copy with the header */
    @get:OutputDirectory
    abstract val into: DirectoryProperty

    @TaskAction
    fun copy() {
        val src = from.get().asFile
        val dst = into.get().asFile
        dst.deleteRecursively()
        src.copyRecursively(dst)
        kit.get().asFile.let { k ->
            k.resolve("head.css").copyTo(dst.resolve("krm-kit/head.css"), overwrite = true)
            k.resolve("fonts").copyRecursively(dst.resolve("krm-kit/fonts"), overwrite = true)
        }
        val asideText = aside.getOrElse("")
        val drop = dropFirstHeading.getOrElse(false)
        val repeated = repeatedHeadings.getOrElse(emptySet())
        val meta = metaDescription.getOrElse("")
        val target = pageHref.getOrElse("index.html")
        val parentName = parent.getOrElse("")
        val parentTarget = parentHref.getOrElse("../index.html")
        val rowHtml = row.getOrElse("")
        val toVersion = rowUp.getOrElse("")
        val unlinked = unpublished.getOrElse("").let { if (it.isEmpty()) null else Regex(it) }
        dst.walkTopDown().filter { it.isFile && it.extension == "html" }.forEach { file ->
            val up = "../".repeat(file.relativeTo(dst).invariantSeparatorsPath.count { it == '/' })
            val text = file.readText().let { if (drop) H1.replaceFirst(it, "") else it }.let { page ->
                if (unlinked == null) page
                else LINK.replace(page) { m ->
                    val value = m.groupValues[2]
                    if (!value.contains(':') && unlinked.containsMatchIn(value)) "data-unpublished=\"$value\"" else m.value
                }
            }.let { page ->
                if (repeated.isEmpty()) page
                else H1.replace(page) { h -> if (plain(h.value) in repeated) "" else h.value }
            }
            val described = if (meta.isEmpty() || file != dst.resolve("index.html") || text.contains("name=\"description\"")) text
                else HEAD_END.find(text)?.let { h ->
                    text.substring(0, h.range.first) + "<meta name=\"description\" content=\"${esc(meta)}\">\n" + text.substring(h.range.first)
                } ?: text
            file.writeText(withHead(described, up + "krm-kit/head.css",
                header(projectName.get(), projectHome.get(), page.get(), up + target,
                    versions.getOrElse("") + (if (asideText.isEmpty()) "" else "<span class=\"krm-aside\">${esc(asideText)}</span>"),
                    parentName, if (parentName.isEmpty()) "" else if (parentTarget.startsWith("https://")) parentTarget else up + parentTarget,
                    rowHtml.replace("{up}", up + toVersion))))
        }
    }

    companion object {
        private val HEAD_END = Regex("</head>", RegexOption.IGNORE_CASE)
        private val BODY = Regex("<body\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val LINK = Regex("\\b(href|src)=\"([^\"]*)\"")
        private val H1 = Regex("\\s*<h1\\b[^>]*>.*?</h1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        /**
         * the markup of the kit: brackets to krm-demo.org, the name to the project's home, the page to itself, and
         * after them `asideHtml` (a `krm-aside`, or empty); `rowHtml` (a second `krm-head-row`, or empty) under them
         */
        fun header(project: String, home: String, page: String, pageHref: String, asideHtml: String = "",
                   parent: String = "", parentHref: String = "", rowHtml: String = ""): String =
            "<header class=\"krm-head\"><div class=\"krm-head-row\"><span class=\"krm-brand\">" +
                "<a class=\"krm-br\" href=\"https://krm-demo.org/\" aria-label=\"krm-demo.org\">[(</a>" +
                "<a class=\"krm-name\" href=\"${esc(home)}\">${esc(project)}</a>" +
                "<span class=\"krm-sep\" aria-hidden=\"true\">/</span>" +
                (if (parent.isEmpty()) "" else "<a class=\"krm-page krm-up\" href=\"${esc(parentHref)}\">${esc(parent)}</a>" +
                    "<span class=\"krm-sep\" aria-hidden=\"true\">/</span>") +
                "<a class=\"krm-page\" href=\"${esc(pageHref)}\">${esc(page)}</a>" +
                "<a class=\"krm-br\" href=\"https://krm-demo.org/\" aria-hidden=\"true\" tabindex=\"-1\">)]</a>" +
                "</span>" + asideHtml + "</div>" + rowHtml + "</header>"

        /** the page with the stylesheet in its head and the header first in its body; a page with one already, as it is */
        fun withHead(html: String, cssHref: String, header: String): String {
            if (html.contains("class=\"krm-head\"")) {
                return html
            }
            val body = BODY.find(html) ?: return html
            val withHeader = html.substring(0, body.range.last + 1) + header + html.substring(body.range.last + 1)
            val link = "<link rel=\"stylesheet\" href=\"${esc(cssHref)}\">"
            val head = HEAD_END.find(withHeader)
            return if (head != null) withHeader.substring(0, head.range.first) + link + withHeader.substring(head.range.first)
            else withHeader.substring(0, body.range.first) + link + withHeader.substring(body.range.first)
        }

        private fun plain(h1: String) = h1.replace(Regex("<[^>]+>"), "").trim()

        private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
    }
}
