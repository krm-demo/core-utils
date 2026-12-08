package org.krmdemo.thtool;

import lombok.extern.slf4j.Slf4j;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Sub-command {@code process} of <b>{@code th-tool}</b> that transforms the input-templates
 * by {@link ThymeleafTool#templateEngine Thymeleaf-Engine} with {@link ThymeleafTool#varsCtx th-tool variables}
 */
@Command(name = "process",
    header = "Render template files to the standard output, a file or a directory",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Renders Thymeleaf templates: to the standard output, into a file, or into a directory.",
        "A template is any text file with Thymeleaf in it: [($${...})] for a value as it is, [[$${...}]] for",
        "a value escaped for HTML, and th:* attributes in HTML and XML (https://www.thymeleaf.org/).",
        "Fragments of other templates are found by their paths, relative to the current directory."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n"
)
@Slf4j
public class ThymeleafToolProc implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(paramLabel = "TEMPLATE", arity = "1..*",
        description = "the template files to render")
    List<File> inputTemplates;

    @Option(names = {"-o", "--output"}, paramLabel = "PATH",
        description = {
            "a file for one template; a directory for several, for an existing",
            "directory or for a PATH that ends with @|yellow /|@: there @|yellow page.html.th|@",
            "becomes @|yellow page.html|@ (default: the standard output); a @|yellow .png|@ file",
            "gets an SVG result drawn as a picture, a @|yellow .ico|@ file an icon (16, 32, 48 px)"
        })
    String output;

    @Option(names = "--clip",
        description = {"put the result on the clipboard instead of the standard output,",
            "ready to paste (Ctrl+V, Cmd+V) into an email, a messenger or an editor"})
    boolean clip;

    @Option(names = "--clip-as", paramLabel = "AS",
        converter = ThToolClipboard.As.Converter.class, completionCandidates = ThToolClipboard.As.Names.class,
        description = {
            "what the result goes on the clipboard as (implies @|yellow --clip|@):",
            "@|yellow auto|@ (default: by the name of the template; SVG goes as PNG too),",
            "@|yellow text|@, @|yellow html|@ (pastes as formatted content into an email),",
            "@|yellow svg|@, @|yellow png|@ (an SVG result drawn as a picture)"
        })
    ThToolClipboard.As clipAs;

    /** @return whether the result goes to the clipboard */
    private boolean toClipboard() {
        return clip || clipAs != null;
    }

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /**
     * Entry-point of Pico-Cli Command {@code process}
     *
     * @return zero if everything is processed successfully and non-zero otherwise
     */
    @Override
    public Integer call() {
        for (File template : inputTemplates) {
            if (!template.isFile()) {
                throw new ThToolException(template.isDirectory()
                        ? "'" + template + "' is a directory, not a template (for a directory: th-tool process-dir)"
                        : "no template '" + template + "'",
                    "a relative path starts at the current directory '" + new File("").getAbsolutePath() + "'");
            }
        }
        if (toClipboard() && output != null) {
            throw ThToolException.usage("--clip and --output cannot be used together",
                "the result goes either to the clipboard or into a file");
        } else if (toClipboard() && inputTemplates.size() > 1) {
            throw ThToolException.usage("--clip takes one template, not " + inputTemplates.size(),
                "render several templates into a directory: --output DIR/");
        }
        File outputLocation = output == null ? null : new File(output);
        boolean intoDir = outputLocation != null
            && (outputLocation.isDirectory() || output.endsWith("/") || output.endsWith(File.separator)
                || inputTemplates.size() > 1);
        if (intoDir && outputLocation.isFile()) {
            throw ThToolException.usage("--output " + outputLocation + " is a file, but "
                + (inputTemplates.size() > 1 ? "there are " + inputTemplates.size() + " templates" : "it ends with /"),
                "give a directory for several templates");
        }
        tt.initVars();
        tt.templateEngine.addTemplateResolver(fileResolver());
        for (File template : inputTemplates) {
            String content = process(tt, template);
            if (toClipboard()) {
                String note = ThToolClipboard.copy(content, clipAs, outputName(template));
                System.err.println(ThToolHelp.note(tt.ansi, note));
            } else if (outputLocation == null) {
                System.out.print(content);  // the only output to the standard output
            } else {
                Path target = intoDir ? outputLocation.toPath().resolve(outputName(template)) : outputLocation.toPath();
                ThymeleafTool.writeFile(target, content, tt.pngBackground);
                System.err.println(ThToolHelp.note(tt.ansi, "wrote " + target));
                log.info("- '{}' is rendered into '{}'", template, target);
            }
        }
        System.out.flush();
        return 0;
    }

    /**
     * @return a resolver of templates by their paths, so that templates can use fragments of other files
     */
    static FileTemplateResolver fileResolver() {
        FileTemplateResolver fileResolver = new FileTemplateResolver();
        fileResolver.setOrder(1);
        fileResolver.setCharacterEncoding("UTF-8");
        fileResolver.setCacheable(false); // <-- there's no need to cache things like that for CLI-application
        fileResolver.setCheckExistence(true);  // <-- very important for the chain of resolvers
        return fileResolver;
    }

    /**
     * @param tt           th-tool with its variables
     * @param templateFile a template
     * @return the rendered template
     * @throws ThToolException when the template is wrong (the line and a caret under the mistake)
     */
    static String process(ThymeleafTool tt, File templateFile) {
        log.info("- processing the template '{}'", templateFile);
        tt.varsCtx.getThToolHelper().setInputFile(templateFile);
        try {
            return tt.templateEngine.process(templateFile.getPath(), tt.varsCtx);
        } catch (RuntimeException ex) {
            throw tt.failure(ex, null);
        }
    }

    /**
     * @param template a template
     * @return its name without the extension {@code .th}: {@code page.html.th} becomes {@code page.html}
     */
    static String outputName(File template) {
        String name = template.getName();
        return name.endsWith(".th") && name.length() > 3 ? name.substring(0, name.length() - 3) : name;
    }
}
