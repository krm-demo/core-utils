package org.krmdemo.thtool.helpers;

import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ext.attributes.AttributesExtension;
import com.vladsch.flexmark.ext.gfm.strikethrough.StrikethroughExtension;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.html.AttributeProvider;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.html.IndependentAttributeProviderFactory;
import com.vladsch.flexmark.html.renderer.AttributablePart;
import com.vladsch.flexmark.html.renderer.LinkResolverContext;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.html.MutableAttributes;
import org.apache.commons.text.StringEscapeUtils;
import org.krmdemo.core.plot.LaTeX;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * <b>{@code th-tool}</b>-helper {@code md}: Markdown to HTML, for sites and documents built from Markdown sources.
 * <p>
 * Beyond CommonMark: GitHub tables, strikethrough, fenced code with a language class ({@code language-bash}),
 * attributes after an element in both {@code {.cls}} and kramdown / Python-Markdown {@code {: .cls}} form,
 * heading ids, and:
 * <ul>
 *     <li><b>numbered sections</b>: a heading that starts with a number ({@code ## 3. Title}, {@code ### 1.4 Title})
 *         gets the id {@code s3} / {@code s1-4}, the same in every language;</li>
 *     <li><b>math</b>: {@code $...$} and {@code $$...$$} are left untouched by Markdown (no emphasis, no backslash
 *         escapes inside) and come out as {@code <span class="math inline">} / {@code <div class="math display">}
 *         with the LaTeX source (HTML-escaped), ready for KaTeX or MathJax; or, from {@link #svg()}, drawn
 *         right away by core-utils ({@code LaTeX.inline()}): paths in the color of the text, no script, no
 *         fonts, nothing to load, so the page works from the disk and offline;</li>
 *     <li><b>links to Markdown pages</b> next to the document or above it ({@code other.md#s2},
 *         {@code ../docs/x.md}) become links to pages ({@code other.html#s2}); a link into a subfolder
 *         ({@code projects/x/summary.md}) is a file of its own and stays as it is, and so do absolute URLs;</li>
 *     <li><b>aligned table columns</b> get {@code style="text-align: right;"} (as Python-Markdown writes it, and
 *         CSS can select it), not the obsolete {@code align} attribute.</li>
 * </ul>
 * In a template: {@code [(${md.html(text)})]} or {@code [(${md.file('docs/article.md')})]}; with the formulas
 * drawn: {@code [(${md.svg().file('docs/article.md')})]}.
 */
public class MarkdownHelper {

    /**
     * The name of the variable in templates
     */
    public static final String VAR_NAME__HELPER = "md";

    static final Pattern CODE = Pattern.compile("```.*?```|`[^`\\n]+`", Pattern.DOTALL);
    static final Pattern MATH = Pattern.compile(
        "\\$\\$.+?\\$\\$|(?<![\\\\$])\\$(?![\\s$])[^$\\n]+?(?<!\\s)\\$", Pattern.DOTALL);
    static final Pattern KRAMDOWN_ATTRIBUTES = Pattern.compile("\\{:\\s*");
    static final Pattern SECTION = Pattern.compile("^(\\d+(?:\\.\\d+)*)\\.?\\s");
    static final Pattern MD_LINK = Pattern.compile("href=\"([\\w./-]+)\\.md(#[^\"]*)?\"");
    static final Pattern TABLE_ALIGN = Pattern.compile("(<t[hd]\\b[^>]*?) align=\"(left|right|center)\"");
    static final Pattern PLACEHOLDER = Pattern.compile("MDMATH(\\d+)X");

    private final Parser parser;
    private final HtmlRenderer renderer;
    private final boolean drawMath;

    /**
     * Context-registering method, see {@link CoreUtilsHelper#register(ThymeleafToolCtx)}.
     *
     * @param ttCtx <b>{@code th-tool}</b>-context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new MarkdownHelper());
    }

    /**
     * Creates the parser and the renderer (both are thread-safe and reused).
     */
    public MarkdownHelper() {
        this(false);
    }

    private MarkdownHelper(boolean drawMath) {
        this.drawMath = drawMath;
        MutableDataSet options = new MutableDataSet();
        options.set(Parser.EXTENSIONS, List.of(
            TablesExtension.create(), StrikethroughExtension.create(), AttributesExtension.create()));
        options.set(TablesExtension.CLASS_NAME, "");
        options.set(HtmlRenderer.GENERATE_HEADER_ID, true);
        options.set(HtmlRenderer.RENDER_HEADER_ID, true);
        options.set(HtmlRenderer.FENCED_CODE_LANGUAGE_CLASS_PREFIX, "language-");
        this.parser = Parser.builder(options).build();
        this.renderer = HtmlRenderer.builder(options).attributeProviderFactory(new SectionIds.Factory()).build();
    }

    /**
     * The same Markdown, with every formula drawn as an inline SVG ({@code LaTeX.inline()} of core-utils) instead of
     * left for KaTeX or MathJax: {@code md.svg().file('docs/article.md')}. The {@code <span class="math inline">} and
     * {@code <div class="math display">} around them stay, for the page's CSS (a display formula centered, say).
     * core-utils draws a subset of LaTeX: what it does not know is shown as written.
     *
     * @return a helper that draws the formulas
     */
    public MarkdownHelper svg() {
        return drawMath ? this : new MarkdownHelper(true);
    }

    /**
     * @param markdown Markdown text
     * @return the HTML of it
     */
    public String html(String markdown) {
        if (markdown == null) {
            return "";
        }
        List<String> formulas = new ArrayList<>();
        String protectedText = protectMath(markdown, formulas);
        protectedText = KRAMDOWN_ATTRIBUTES.matcher(protectedText).replaceAll("{");
        String html = renderer.render(parser.parse(protectedText));
        html = MD_LINK.matcher(html).replaceAll(m -> Matcher.quoteReplacement(intoSubfolder(m.group(1))
            ? m.group()
            : "href=\"" + m.group(1) + ".html" + (m.group(2) == null ? "" : m.group(2)) + "\""));
        html = TABLE_ALIGN.matcher(html).replaceAll("$1 style=\"text-align: $2;\"");
        return restoreMath(html, formulas, drawMath);
    }

    /**
     * @param path the path of a link to a Markdown file, without {@code .md}
     * @return whether it goes down into a folder ({@code projects/x/summary}), not to a page next to the document or
     *     above it ({@code other}, {@code ./other}, {@code ../docs/x})
     */
    static boolean intoSubfolder(String path) {
        String p = path;
        while (p.startsWith("./")) {
            p = p.substring(2);
        }
        return p.contains("/") && !p.startsWith("../");
    }

    /**
     * @param path path of a Markdown file (UTF-8)
     * @return the HTML of the file
     */
    public String file(String path) {
        try {
            return html(Files.readString(Path.of(path), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read Markdown file " + path, e);
        }
    }

    /**
     * Replaces every formula outside code with a placeholder that Markdown leaves alone.
     */
    static String protectMath(String text, List<String> formulas) {
        List<String> codes = new ArrayList<>();
        String noCode = CODE.matcher(text).replaceAll(m -> {
            codes.add(m.group());
            return "MDCODE" + (codes.size() - 1) + "X";
        });
        String noMath = MATH.matcher(noCode).replaceAll(m -> {
            formulas.add(m.group());
            return "MDMATH" + (formulas.size() - 1) + "X";
        });
        return Pattern.compile("MDCODE(\\d+)X").matcher(noMath)
            .replaceAll(m -> Matcher.quoteReplacement(codes.get(Integer.parseInt(m.group(1)))));
    }

    /**
     * Puts the formulas back, as elements with the escaped LaTeX source. A display formula alone in a paragraph
     * replaces that paragraph.
     */
    static String restoreMath(String html, List<String> formulas) {
        return restoreMath(html, formulas, false);
    }

    /**
     * The same, with the formulas drawn ({@code draw}) or as their escaped LaTeX source.
     */
    static String restoreMath(String html, List<String> formulas, boolean draw) {
        String blocks = Pattern.compile("<p>MDMATH(\\d+)X</p>").matcher(html).replaceAll(m -> {
            String f = formulas.get(Integer.parseInt(m.group(1)));
            return f.startsWith("$$") ? Matcher.quoteReplacement(math(f, draw)) : m.group();
        });
        return PLACEHOLDER.matcher(blocks)
            .replaceAll(m -> Matcher.quoteReplacement(math(formulas.get(Integer.parseInt(m.group(1))), draw)));
    }

    private static String math(String formula, boolean draw) {
        boolean display = formula.startsWith("$$");
        String latex = (display ? formula.substring(2, formula.length() - 2)
            : formula.substring(1, formula.length() - 1)).strip();
        String inner = draw ? LaTeX.of(latex).inline() : StringEscapeUtils.escapeHtml4(latex);
        return display
            ? "<div class=\"math display\">" + inner + "</div>"
            : "<span class=\"math inline\">" + inner + "</span>";
    }

    /**
     * Numbered headings get the ids {@code s3}, {@code s1-4}.
     */
    static final class SectionIds implements AttributeProvider {

        @Override
        public void setAttributes(Node node, AttributablePart part, MutableAttributes attributes) {
            if (node instanceof Heading heading) {
                Matcher m = SECTION.matcher(heading.getText().toString());
                if (m.find()) {
                    attributes.replaceValue("id", "s" + m.group(1).replace('.', '-'));
                }
            }
        }

        static final class Factory extends IndependentAttributeProviderFactory {
            @Override
            public AttributeProvider apply(LinkResolverContext context) {
                return new SectionIds();
            }
        }
    }
}
