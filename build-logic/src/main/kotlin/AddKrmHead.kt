import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Copies a folder of HTML pages that a tool wrote (the test report, the JaCoCo report) and puts the header of
 * krm-demo.org on top of every page: `[( core-utils / th-tool tests )]` (the header kit, `site/kit/v1/`).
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
        dst.walkTopDown().filter { it.isFile && it.extension == "html" }.forEach { file ->
            val up = "../".repeat(file.relativeTo(dst).invariantSeparatorsPath.count { it == '/' })
            file.writeText(withHead(file.readText(), up + "krm-kit/head.css",
                header(projectName.get(), projectHome.get(), page.get(), up + "index.html")))
        }
    }

    companion object {
        private val HEAD_END = Regex("</head>", RegexOption.IGNORE_CASE)
        private val BODY = Regex("<body\\b[^>]*>", RegexOption.IGNORE_CASE)

        /** the markup of the kit: brackets to krm-demo.org, the name to the project's home, the page to itself */
        fun header(project: String, home: String, page: String, pageHref: String): String =
            "<header class=\"krm-head\"><div class=\"krm-head-row\"><span class=\"krm-brand\">" +
                "<a class=\"krm-br\" href=\"https://krm-demo.org/\" aria-label=\"krm-demo.org\">[(</a>" +
                "<a class=\"krm-name\" href=\"${esc(home)}\">${esc(project)}</a>" +
                "<span class=\"krm-sep\" aria-hidden=\"true\">/</span>" +
                "<a class=\"krm-page\" href=\"${esc(pageHref)}\">${esc(page)}</a>" +
                "<a class=\"krm-br\" href=\"https://krm-demo.org/\" aria-hidden=\"true\" tabindex=\"-1\">)]</a>" +
                "</span></div></header>"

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

        private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
    }
}
