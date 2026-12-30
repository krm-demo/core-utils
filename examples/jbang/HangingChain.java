///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.plot.CuChain;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * A chain hanging over a gorge, drawn from its span, the levels of its ends and its length: one SVG, no JavaScript,
 * light and dark. It prints what can be read from it, and how a chain of straight links comes nearer to it.
 * <pre>
 *   jbang examples/jbang/HangingChain.java                          # span 100, the right end 20 higher, length 135
 *   jbang examples/jbang/HangingChain.java my.svg 80 -10 120        # your own: the file, the span, the rise, the length
 * </pre>
 * The curve is the catenary y = a·cosh(x/a), moved so that it goes through the ends; a is found from
 * 2a·sinh(d/(2a)) = sqrt(L² − v²). The marks: h is the sag (the most below the line between the ends), a goes from the
 * directrix up to the lowest point, s is the arc from the lowest point to the right end, and at the point where the
 * tangent is at 45° the arc from the lowest point is a. The dashed curve is the parabola of the same sag.
 */
public class HangingChain {

    public static void main(String... args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "hanging-chain.svg");
        double span = args.length > 1 ? Double.parseDouble(args[1]) : 100;
        double rise = args.length > 2 ? Double.parseDouble(args[2]) : 20;
        double length = args.length > 3 ? Double.parseDouble(args[3]) : 135;

        CuChain chain = CuChain.chain().span(span).rise(rise).length(length).look("chain").marks().parabola();
        Files.writeString(out, chain.svg());

        double[] lowest = chain.lowest();
        double[] angles = chain.angles();
        System.out.printf(Locale.ROOT, "a = %.3f, sag = %.3f, the lowest point (%.3f, %.3f)%s%n", chain.a(), chain.sag(),
            lowest[0], lowest[1], lowest[0] < 0 || lowest[0] > span ? ", outside the span" : "");
        System.out.printf(Locale.ROOT, "the angles at the ends %.2f° and %.2f°, the tensions %.3f and %.3f, H = %.3f%n",
            angles[0], angles[1], chain.tension(0), chain.tension(span), chain.horizontalTension());
        for (int n : List.of(2, 4, 8, 16, 32, 64)) {      // straight links: the slopes grow by w·l/H from link to link
            CuChain links = CuChain.chain().span(span).rise(rise).length(length).links(n);
            double worst = links.joints().stream()
                .mapToDouble(j -> Math.abs(j[1] - chain.y(Math.clamp(j[0], 0, span)))).max().orElse(0);
            System.out.printf(Locale.ROOT, "%2d links: H = %.3f, the joints at most %.3f from the catenary%n", n,
                links.linkTension(), worst);
        }
        System.out.println(out.toAbsolutePath());
    }
}
