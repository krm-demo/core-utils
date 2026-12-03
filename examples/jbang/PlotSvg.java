///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:th-tool:${cu.version:RELEASE}

import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * th-tool's Java API from a script: put your own parameters into the template context, render a template, save it.
 * <pre>
 *   jbang examples/jbang/PlotSvg.java                                   # the most beautiful parabola -> plot.svg
 *   jbang examples/jbang/PlotSvg.java "x^3 - 3x" cubic.svg dark          # any function, file and theme
 *   jbang -Dcu.version=21.30.4 examples/jbang/PlotSvg.java ...            # a fixed version of th-tool
 * </pre>
 * The template is one line: everything else (axes, ticks, intercepts and extrema, labels) is core-utils' CuPlot.
 */
public class PlotSvg {

    static final String TEMPLATE =
        "[(${cu.plot().title(title).function(f).theme(theme).markIntercepts().markExtrema().svg()})]";

    public static void main(String... args) throws Exception {
        String f = args.length > 0 ? args[0] : "x^2 - 2x - 3";
        Path out = Path.of(args.length > 1 ? args[1] : "plot.svg");
        String theme = args.length > 2 ? args[2] : "auto";

        ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -> {
            ctx.setVariable("f", f);                       // the parameters of the template
            ctx.setVariable("title", "y = " + f);
            ctx.setVariable("theme", theme);
        });
        Files.writeString(out, tt.processTemplateContent(TEMPLATE));
        System.out.println(out.toAbsolutePath());
    }
}
