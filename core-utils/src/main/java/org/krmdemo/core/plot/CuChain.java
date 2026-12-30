package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A hanging chain or a bridge, drawn from its parameters as one SVG with no fonts and no JavaScript, light and dark,
 * readable at 360 pixels: for an article about the catenary and about suspension and cable-stayed bridges.
 *
 * {@snippet :
 * CuChain.chain().span(100).length(130).svg();                 // a rope over a gorge: y = a·cosh(x/a)
 * CuChain.chain().span(100).rise(30).sag(25).svg();             // the right end 30 higher, 25 below the chord at most
 * CuChain.chain().span(100).length(150).links(8).svg();         // eight straight links: the slopes grow by w·l/H
 * CuChain.chain().look("footbridge").scene("river").sway().svg(); // planks, a handrail, a gentle sway
 * CuChain.chain().scene("valley").cabins(2).svg();              // a cable car; the cabins weigh nothing
 * CuChain.chain().scene("none").marks().parabola().svg();       // a, s, h, the 45° point, and the parabola beside
 * CuChain.suspension().span(100).sag(11).svg();                 // a parabola: the weight is along the deck
 * CuChain.cableStayed().stays("harp", 7).svg();                 // straight cables from the towers to the deck
 * CuChain.chain().length(130).a();                              // the readings: a(), length(), sag(), lowest(), angles(), tension(x)
 * }
 * In templates: {@code cu.chain().span(100).length(130).svg()}, or {@code cu.chainOf(data.bridge)} for a description
 * in JSON (see {@link #chainOf(Map)}).
 * <p>
 * The ends: the left one is at (0, 0), the right one at ({@code span}, {@code rise}), the heights upwards. They are the
 * tops of the posts or the towers. One of the length, the sag (the greatest vertical distance below the straight line
 * between the ends) and the parameter {@code a} gives the curve; the sag is a quarter of the span when none is given
 * (a tenth for a suspension bridge).
 * <ul>
 *     <li>{@link #chain()}: the weight is along the length, the curve is the catenary {@code y = a·cosh(x/a)} (moved),
 *         {@code a = H/w}; from the length it is {@code 2a·sinh(d/(2a)) = sqrt(L² − v²)};</li>
 *     <li>{@link #suspension()}: the weight is along the deck (a heavy deck, a light cable), the curve is a parabola,
 *         {@code H = w·d²/(8·sag)};</li>
 *     <li>{@link #cableStayed()}: no hanging cable: straight stays from the towers to the deck, as a fan or a harp.</li>
 * </ul>
 * The cabins of a cable car ({@code scene("valley")}) and the planks of a footbridge are drawn, but weigh nothing:
 * the curve is that of the rope alone.
 * <p>{@cu.img examples/jbang/hanging-chain.svg a chain over a gorge with the marks a, s, h and 45 degrees}</p>
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuChain {

    /** the kinds: {@link #chain()}, {@link #suspension()}, {@link #cableStayed()} */
    public static final List<String> KINDS = List.of("chain", "suspension", "stayed");
    /** the names for {@link #look(String)} */
    public static final List<String> LOOKS = List.of("rope", "chain", "footbridge", "bridge");
    /** the names for {@link #scene(String)} */
    public static final List<String> SCENES = List.of("gorge", "river", "valley", "none");
    /** the patterns of {@link #stays(String, int)}, the first one is the default */
    public static final List<String> STAYS = List.of("fan", "harp");

    /** the width of the viewBox; its height follows the proportions of {@link #size(int, int)} */
    private static final double BOX = 640;
    /** the size of a label in units of the viewBox: 12 pixels in a picture 360 pixels wide */
    private static final double LABEL = 22;
    /** the room around the picture for the labels, in units of the viewBox */
    private static final double ROOM = 30;
    /** how much a swaying chain comes nearer to the line between its ends */
    private static final double SWAY = 0.9;

    private enum Given { LENGTH, SAG, PARAMETER }

    private final String kind;
    private double span = 100;
    private double rise;
    /** null: the default sag */
    private Given given;
    private double value;
    private double weight = 1;
    private int links;
    private String look;
    private String scene;
    private int cabins = -1;
    private String stays = STAYS.getFirst();
    private int stayCount = 6;
    private boolean marks;
    private boolean parabola;
    private boolean sway;
    private int width = 640;
    private int height = 360;

    private CuChain(String kind) {
        this.kind = kind;
    }

    /**
     * @return a rope over a gorge: the weight along its length, so a catenary; a span of 100, level ends, the sag a
     *         quarter of the span
     */
    public static CuChain chain() {
        return new CuChain("chain");
    }

    /**
     * @return a suspension bridge over a river: the weight along the deck, so a parabola; the sag a tenth of the span
     */
    public static CuChain suspension() {
        return new CuChain("suspension");
    }

    /**
     * @return a cable-stayed bridge over a river: straight stays from the two towers to the deck, a fan of 6 on every
     *         side; the towers are at the ends
     */
    public static CuChain cableStayed() {
        return new CuChain("stayed");
    }

    /**
     * A chain or a bridge from a description, as a JSON file gives it; every key may be left out:
     * <pre>
     * {"kind": "chain", "span": 100, "rise": 20, "length": 130, "look": "chain", "scene": "gorge", "size": [640, 360]}
     * {"kind": "suspension", "sag": 11, "scene": "river"}
     * {"kind": "stayed", "stays": "harp", "stayCount": 7}
     * </pre>
     * {@code "kind"} is one of {@link #KINDS} ({@code "chain"} by default). Only one of {@code "length"}, {@code "sag"}
     * and {@code "a"} is given. {@code "weight"}, {@code "links"}, {@code "cabins"}, {@code "look"} and {@code "scene"}
     * are those of the methods of the same names; {@code "marks"}, {@code "parabola"} and {@code "sway"} are
     * {@code true} or {@code false}.
     *
     * @param spec the description
     * @return the chain or the bridge
     */
    public static CuChain chainOf(Map<String, ?> spec) {
        Object k = spec.get("kind");
        CuChain chain = switch (k == null ? "chain" : String.valueOf(k)) {
            case "chain" -> chain();
            case "suspension" -> suspension();
            case "stayed" -> cableStayed();
            default -> throw new IllegalArgumentException("\"kind\" is one of " + KINDS + ", not '" + k + "'");
        };
        for (Map.Entry<String, ?> e : spec.entrySet()) {
            Object v = e.getValue();
            String key = e.getKey();
            switch (key) {
                case "kind" -> {
                }
                case "span" -> chain.span(num(v, key));
                case "rise" -> chain.rise(num(v, key));
                case "length" -> chain.length(num(v, key));
                case "sag" -> chain.sag(num(v, key));
                case "a" -> chain.parameter(num(v, key));
                case "weight" -> chain.weight(num(v, key));
                case "links" -> chain.links((int) num(v, key));
                case "cabins" -> chain.cabins((int) num(v, key));
                case "look" -> chain.look(String.valueOf(v));
                case "scene" -> chain.scene(String.valueOf(v));
                case "stays" -> chain.stays(String.valueOf(v), chain.stayCount);
                case "stayCount" -> chain.stays(chain.stays, (int) num(v, key));
                case "marks" -> {
                    if (bool(v, key)) {
                        chain.marks();
                    }
                }
                case "parabola" -> {
                    if (bool(v, key)) {
                        chain.parabola();
                    }
                }
                case "sway" -> {
                    if (bool(v, key)) {
                        chain.sway();
                    }
                }
                case "size" -> {
                    if (!(v instanceof List<?> s) || s.size() != 2) {
                        throw new IllegalArgumentException("\"size\" must be [width, height], not " + v);
                    }
                    chain.size((int) num(s.get(0), "size[0]"), (int) num(s.get(1), "size[1]"));
                }
                default -> throw new IllegalArgumentException("unknown key \"" + key + "\" of a chain: "
                    + "kind, span, rise, length, sag, a, weight, links, cabins, look, scene, stays, stayCount, marks, "
                    + "parabola, sway, size");
            }
        }
        return chain;
    }

    private static double num(Object value, String what) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException("\"" + what + "\" must be a number, not '" + value + "'");
    }

    private static boolean bool(Object value, String what) {
        if (value instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("\"" + what + "\" must be true or false, not '" + value + "'");
    }

    // ------------------------------------------------------------------------------------------- settings ---

    /**
     * @param d the horizontal distance between the ends, positive
     * @return this
     */
    public CuChain span(double d) {
        if (!(d > 0 && d < 1e9)) {
            throw new IllegalArgumentException("span(" + d + "): the distance between the ends must be positive");
        }
        this.span = d;
        return this;
    }

    /**
     * @param v how much higher the right end is than the left one; negative: lower
     * @return this
     */
    public CuChain rise(double v) {
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException("rise(" + v + "): a number");
        }
        this.rise = v;
        return this;
    }

    /**
     * @param length the length of the chain or of the cable; more than the straight distance between the ends
     * @return this
     */
    public CuChain length(double length) {
        curve();
        if (!(length > 0) || !Double.isFinite(length)) {
            throw new IllegalArgumentException("length(" + length + "): a positive length");
        }
        return given(Given.LENGTH, length);
    }

    /**
     * @param sag the greatest vertical distance between the curve and the straight line between the ends
     * @return this
     */
    public CuChain sag(double sag) {
        curve();
        if (!(sag > 0) || !Double.isFinite(sag)) {
            throw new IllegalArgumentException("sag(" + sag + "): a positive distance");
        }
        return given(Given.SAG, sag);
    }

    /**
     * @param a the parameter of the catenary {@code y = a·cosh(x/a)}, the horizontal tension over the weight of a unit
     *          of length; for a suspension bridge the same {@code H/w}
     * @return this
     */
    public CuChain parameter(double a) {
        curve();
        if (!(a > 0) || !Double.isFinite(a)) {
            throw new IllegalArgumentException("parameter(" + a + "): a positive a");
        }
        return given(Given.PARAMETER, a);
    }

    private CuChain given(Given what, double v) {
        this.given = what;
        this.value = v;
        return this;
    }

    /**
     * @param w the weight of a unit of length (of the chain, or of the deck of a suspension bridge); the tensions are
     *          in its units: {@code tension(x) = w·...}; 1 by default
     * @return this
     */
    public CuChain weight(double w) {
        if (!(w > 0) || !Double.isFinite(w)) {
            throw new IllegalArgumentException("weight(" + w + "): a positive weight");
        }
        this.weight = w;
        return this;
    }

    /**
     * Straight links instead of the smooth curve: {@code n} rods of the same length, the weight of each one in its
     * middle. The tangent of the slope grows by {@code w·l/H} from link to link, so the joints lie on a parabola-like
     * polygon that tends to the catenary as {@code n} grows. The readings stay those of the smooth chain; the joints
     * are {@link #joints()}.
     *
     * @param n from 2 to 400, or 0 for the smooth curve
     * @return this chain
     */
    public CuChain links(int n) {
        if (!kind.equals("chain")) {
            throw new IllegalArgumentException("links(" + n + "): only a chain has links, not a " + kindName());
        }
        if (n != 0 && (n < 2 || n > 400)) {
            throw new IllegalArgumentException("links(" + n + "): from 2 to 400, or 0 for the smooth curve");
        }
        this.links = n;
        return this;
    }

    /**
     * @param look one of {@link #LOOKS}: a {@code rope} (the default of a chain), a {@code chain} of links, a
     *             {@code footbridge} with planks and a handrail, a {@code bridge} with a deck (the default of the bridges)
     * @return this
     */
    public CuChain look(String look) {
        if (!LOOKS.contains(look)) {
            throw new IllegalArgumentException("look(\"" + look + "\"): one of " + LOOKS);
        }
        if (kind.equals("stayed") && !look.equals("bridge")) {
            throw new IllegalArgumentException("look(\"" + look + "\"): a cable-stayed bridge is a bridge");
        }
        this.look = look;
        return this;
    }

    /**
     * @param scene one of {@link #SCENES}: a {@code gorge} (the default of a chain), a {@code river} (that of the
     *              bridges), a {@code valley} with a cable car, or {@code none}: only the ends, for a figure
     * @return this
     */
    public CuChain scene(String scene) {
        if (!SCENES.contains(scene)) {
            throw new IllegalArgumentException("scene(\"" + scene + "\"): one of " + SCENES);
        }
        this.scene = scene;
        return this;
    }

    /**
     * @param n the cabins of a cable car on the rope, from 0 to 6; 2 by default in a valley, 0 elsewhere. They are
     *          drawn, but weigh nothing.
     * @return this
     */
    public CuChain cabins(int n) {
        if (n < 0 || n > 6) {
            throw new IllegalArgumentException("cabins(" + n + "): from 0 to 6");
        }
        if (!kind.equals("chain")) {
            throw new IllegalArgumentException("cabins(" + n + "): a cable car hangs on a rope, not on a " + kindName());
        }
        this.cabins = n;
        return this;
    }

    /**
     * @param pattern one of {@link #STAYS}: a {@code fan} (all the stays from the top of a tower) or a {@code harp}
     *                (parallel stays, one above the other)
     * @param count   the stays on every side of a tower, from 2 to 16
     * @return this bridge
     */
    public CuChain stays(String pattern, int count) {
        if (!kind.equals("stayed")) {
            throw new IllegalArgumentException("stays(\"" + pattern + "\"): only a cable-stayed bridge has stays");
        }
        if (!STAYS.contains(pattern)) {
            throw new IllegalArgumentException("stays(\"" + pattern + "\"): one of " + STAYS);
        }
        if (count < 2 || count > 16) {
            throw new IllegalArgumentException("stays(\"" + pattern + "\", " + count + "): from 2 to 16 stays");
        }
        this.stays = pattern;
        this.stayCount = count;
        return this;
    }

    /**
     * @param pattern {@code "fan"} or {@code "harp"}, see {@link #stays(String, int)}
     * @return this bridge
     */
    public CuChain stays(String pattern) {
        return stays(pattern, stayCount);
    }

    /**
     * The marks of the figure in an article: {@code h} (the sag, below the line between the ends), {@code a} (from the
     * directrix up to the lowest point, for a catenary whose lowest point is in the span and whose {@code a} is not much
     * larger than the span), {@code s} (the arc from the lowest point to the right end) and the point where the
     * tangent is at 45° (there {@code s = a}). A mark whose point lies outside the span is left out.
     *
     * @return this
     */
    public CuChain marks() {
        curve();
        this.marks = true;
        return this;
    }

    /**
     * @return this, with the other curve through the same ends and with the same sag beside it, dashed: the parabola
     *         beside a chain, the catenary beside a suspension bridge
     */
    public CuChain parabola() {
        curve();
        this.parabola = true;
        return this;
    }

    /**
     * @return this chain, swaying gently (it comes nearer to the line between the ends and back, as if it swung out of
     *         the picture); it stands still with {@code prefers-reduced-motion: reduce}, and a bridge never sways
     */
    public CuChain sway() {
        if (!kind.equals("chain")) {
            throw new IllegalArgumentException("sway(): a " + kindName() + " stands still");
        }
        this.sway = true;
        return this;
    }

    /**
     * @param width  pixels, from 120 to 4000
     * @param height pixels, from 80 to 4000
     * @return this; 640 x 360 by default
     */
    public CuChain size(int width, int height) {
        if (width < 120 || width > 4000 || height < 80 || height > 4000) {
            throw new IllegalArgumentException("size(" + width + ", " + height + "): from 120 x 80 to 4000 x 4000 pixels");
        }
        this.width = width;
        this.height = height;
        return this;
    }

    /**
     * @param width pixels; the height is 9/16 of it
     * @return this
     */
    public CuChain size(int width) {
        return size(width, Math.max(80, Math.round(width * 9 / 16f)));
    }

    private void curve() {
        if (kind.equals("stayed")) {
            throw new IllegalStateException("a cable-stayed bridge has straight stays: no length, sag or a");
        }
    }

    private String kindName() {
        return switch (kind) {
            case "suspension" -> "suspension bridge";
            case "stayed" -> "cable-stayed bridge";
            default -> "chain";
        };
    }

    private String look() {
        return look != null ? look : kind.equals("chain") ? "rope" : "bridge";
    }

    private String scene() {
        return scene != null ? scene : kind.equals("chain") ? "gorge" : "river";
    }

    private int cabinCount() {
        return cabins >= 0 ? cabins : scene().equals("valley") && kind.equals("chain") ? 2 : 0;
    }

    // ------------------------------------------------------------------------------------------- the curve ---

    /** the solved curve: a catenary ({@code a}, the lowest point at {@code x0}) or a parabola (the sag {@code s}) */
    private record Curve(boolean catenary, double d, double v, double a, double x0, double s) {

        double y(double x) {
            if (catenary) {     // a·cosh((x − x0)/a) − a·cosh(x0/a), as a product: exact also for a very large a
                return 2 * a * Math.sinh(x / (2 * a)) * Math.sinh((x - 2 * x0) / (2 * a));
            }
            return v / d * x - 4 * s * x * (d - x) / (d * d);
        }

        double slope(double x) {
            return catenary ? Math.sinh((x - x0) / a) : v / d - 4 * s * (d - 2 * x) / (d * d);
        }

        double length() {
            if (catenary) {
                return Math.hypot(v, 2 * a * Math.sinh(d / (2 * a)));
            }
            double k = 8 * s / (d * d);
            return (prim(slope(d)) - prim(slope(0))) / k;
        }

        /** a primitive of sqrt(1 + p²) */
        private static double prim(double p) {
            return (p * Math.sqrt(1 + p * p) + asinh(p)) / 2;
        }

        double sag() {
            if (!catenary) {
                return s;
            }
            double m = v / d;
            double x = Math.clamp(x0 + a * asinh(m), 0, d);
            return m * x - y(x);
        }

        /** where the tangent is parallel to the line between the ends, the sag is measured there */
        double sagAt() {
            return catenary ? Math.clamp(x0 + a * asinh(v / d), 0, d) : d / 2;
        }

        double lowestX() {
            return catenary ? x0 : -slope(0) / (8 * s / (d * d));
        }

        /** the horizontal tension over the weight of a unit of length */
        double hOverW() {
            return catenary ? a : d * d / (8 * s);
        }

        /** the arc length from x1 to x2 */
        double arc(double x1, double x2) {
            if (catenary) {
                return a * (Math.sinh((x2 - x0) / a) - Math.sinh((x1 - x0) / a));
            }
            double k = 8 * s / (d * d);
            return (prim(slope(x2)) - prim(slope(x1))) / k;
        }

        /** where the slope is the given one */
        double xOfSlope(double p) {
            return catenary ? x0 + a * asinh(p) : (p - slope(0)) / (8 * s / (d * d));
        }
    }

    static double asinh(double z) {
        double t = Math.abs(z);
        double r = Math.log1p(t + t * t / (1 + Math.sqrt(1 + t * t)));
        return z < 0 ? -r : r;
    }

    /** sinh(u)/u − 1, exact also for a small u */
    private static double shm1(double u) {
        if (u < 1e-3) {
            double u2 = u * u;
            return u2 / 6 * (1 + u2 / 20 * (1 + u2 / 42));
        }
        return Math.sinh(u) / u - 1;
    }

    private Curve curveOf() {
        curve();
        boolean catenary = kind.equals("chain");
        double d = span;
        double v = rise;
        double chord = Math.hypot(d, v);
        Given what = given != null ? given : Given.SAG;
        double val = given != null ? value : catenary ? d / 4 : d / 10;
        if (what == Given.LENGTH && !(val > chord * (1 + 1e-12))) {
            throw new IllegalArgumentException("length(" + n3(val) + "): the ends are " + n3(chord)
                + " apart, so the " + (catenary ? "chain" : "cable") + " must be longer than that");
        }
        if (catenary) {
            double a = switch (what) {
                case PARAMETER -> val;
                case LENGTH -> {
                    double k1 = (val * val - v * v - d * d) / (d * (Math.sqrt(val * val - v * v) + d));
                    double lo = 0;
                    double hi = 1;
                    while (shm1(hi) < k1) {
                        hi *= 2;
                        if (hi > 600) {
                            throw new IllegalArgumentException("length(" + n3(val) + "): too long for a span of " + n3(d));
                        }
                    }
                    for (int i = 0; i < 200; i++) {
                        double mid = (lo + hi) / 2;
                        if (shm1(mid) < k1) {
                            lo = mid;
                        } else {
                            hi = mid;
                        }
                    }
                    yield d / (lo + hi);
                }
                case SAG -> {
                    double lo = Math.log(d / 1000);
                    double hi = Math.log(d * 1e7);
                    if (val >= catenary(d, v, Math.exp(lo)).sag()) {
                        throw new IllegalArgumentException("sag(" + n3(val) + "): too deep for a span of " + n3(d));
                    }
                    if (val <= catenary(d, v, Math.exp(hi)).sag()) {
                        throw new IllegalArgumentException("sag(" + n3(val) + "): too small, the chain would be straight");
                    }
                    for (int i = 0; i < 200; i++) {
                        double mid = (lo + hi) / 2;
                        if (catenary(d, v, Math.exp(mid)).sag() > val) {
                            lo = mid;
                        } else {
                            hi = mid;
                        }
                    }
                    yield Math.exp((lo + hi) / 2);
                }
            };
            if (a < d / 1200) {
                throw new IllegalArgumentException("a = " + n3(a) + ": too small for a span of " + n3(d));
            }
            return catenary(d, v, a);
        }
        double s = switch (what) {
            case SAG -> val;
            case PARAMETER -> d * d / (8 * val);
            case LENGTH -> {
                double lo = 0;
                double hi = d;
                while (new Curve(false, d, v, 0, 0, hi).length() < val) {
                    hi *= 2;
                }
                for (int i = 0; i < 200; i++) {
                    double mid = (lo + hi) / 2;
                    if (new Curve(false, d, v, 0, 0, mid).length() < val) {
                        lo = mid;
                    } else {
                        hi = mid;
                    }
                }
                yield (lo + hi) / 2;
            }
        };
        return new Curve(false, d, v, 0, 0, s);
    }

    private static Curve catenary(double d, double v, double a) {
        double x0 = d / 2 - a * asinh(v / (2 * a * Math.sinh(d / (2 * a))));
        return new Curve(true, d, v, a, x0, 0);
    }

    // ------------------------------------------------------------------------------------------- readings ---

    /**
     * @return the parameter {@code a = H/w}: of the catenary, or of the parabola of a suspension bridge
     */
    public double a() {
        return curveOf().hOverW();
    }

    /**
     * @return the length of the chain or of the cable between the ends
     */
    public double length() {
        return curveOf().length();
    }

    /**
     * @return the greatest vertical distance between the curve and the straight line between the ends
     */
    public double sag() {
        return curveOf().sag();
    }

    /**
     * @return the lowest point {x, y} of the whole curve, the left end at (0, 0); it lies outside the span when one end
     *         is much lower than the other and the chain is tight (then the lowest point of the chain itself is that end)
     */
    public double[] lowest() {
        Curve c = curveOf();
        double x = c.lowestX();
        return new double[]{x, c.y(x)};
    }

    /**
     * @param x from 0 to the span
     * @return the height of the curve there, the left end at 0
     */
    public double y(double x) {
        return curveOf().y(x);
    }

    /**
     * @return the angles of the curve with the horizontal at the left and at the right end, in degrees, positive when
     *         it goes down from the end into the span
     */
    public double[] angles() {
        Curve c = curveOf();
        return new double[]{-Math.toDegrees(Math.atan(c.slope(0))), Math.toDegrees(Math.atan(c.slope(span)))};
    }

    /**
     * @return the horizontal tension {@code H = w·a}, the same everywhere
     */
    public double horizontalTension() {
        return weight * a();
    }

    /**
     * @param x from 0 to the span
     * @return the tension of the chain or of the cable there: {@code H·sqrt(1 + y'²)}, for a chain also {@code w·a·cosh}
     */
    public double tension(double x) {
        Curve c = curveOf();
        double p = c.slope(x);
        return weight * c.hOverW() * Math.sqrt(1 + p * p);
    }

    /**
     * @return the joints of {@link #links(int)}: {x, y} from the left end to the right one; for a smooth chain the two
     *         ends only
     */
    public List<double[]> joints() {
        if (links == 0) {
            curve();
            return List.of(new double[]{0, 0}, new double[]{span, rise});
        }
        return linksOf().joints();
    }

    /**
     * @return the horizontal tension of the chain of {@link #links(int)} straight links (for the smooth chain that of
     *         the catenary)
     */
    public double linkTension() {
        return links == 0 ? horizontalTension() : linksOf().h() * weight;
    }

    private record Links(List<double[]> joints, double h) {
    }

    private Links linksOf() {
        double total = length();
        int n = links;
        double l = total / n;
        double chord = Math.hypot(span, rise);
        double dir = Math.atan2(rise, span);
        double lo = 0;
        double hi = 1e-3;
        while (reach(n, l, hi, dir)[0] > chord) {
            lo = hi;
            hi *= 2;
            if (hi > 1e9) {
                throw new IllegalArgumentException("links(" + n + "): " + n + " links of " + n3(l)
                    + " cannot hang between ends " + n3(chord) + " apart");
            }
        }
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            if (reach(n, l, mid, dir)[0] > chord) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double q = (lo + hi) / 2;
        double t0 = reach(n, l, q, dir)[1];
        List<double[]> joints = new ArrayList<>();
        double x = 0;
        double y = 0;
        joints.add(new double[]{0, 0});
        for (int k = 0; k < n; k++) {
            double t = Math.atan(t0 + (k - (n - 1) / 2.0) * q);
            x += l * Math.cos(t);
            y += l * Math.sin(t);
            joints.add(new double[]{x, y});
        }
        return new Links(joints, l / q);
    }

    /** {how far the ends of the links are, t0}: the tangents are t0 + (k − (n−1)/2)·q, turned to the given direction */
    private static double[] reach(int n, double l, double q, double dir) {
        double lo = -Math.PI / 2;
        double hi = Math.PI / 2;
        double sx = 0;
        double sy = 0;
        double t0 = 0;
        for (int i = 0; i < 100; i++) {
            double phi = (lo + hi) / 2;
            t0 = Math.tan(phi);
            sx = 0;
            sy = 0;
            for (int k = 0; k < n; k++) {
                double t = Math.atan(t0 + (k - (n - 1) / 2.0) * q);
                sx += Math.cos(t);
                sy += Math.sin(t);
            }
            if (Math.atan2(sy, sx) < dir) {
                lo = phi;
            } else {
                hi = phi;
            }
        }
        return new double[]{l * Math.hypot(sx, sy), t0};
    }

    @Override
    public String toString() {
        String ends = "ends " + n1(span) + " apart" + (rise == 0 ? ", level" : ", the right one " + n1(Math.abs(rise))
            + (rise > 0 ? " higher" : " lower"));
        if (kind.equals("stayed")) {
            return "A cable-stayed bridge: towers " + n1(span) + " apart, a " + stays + " of " + stayCount + " stays";
        }
        String what = kind.equals("chain") ? (look().equals("footbridge") ? "A footbridge" : "A hanging " + look())
            : "A suspension bridge";
        return what + ": " + ends + ", length " + n1(length()) + ", sag " + n1(sag()) + ", a = " + n1(a());
    }

    // ------------------------------------------------------------------------------------------- the picture ---

    /** what {@link #svg()} found while drawing, for the tests: the boxes of the labels and of what must be seen */
    record Drawn(String svg, double width, double height, List<double[]> labels, double[] seen) {
    }

    /**
     * @return the picture: one standalone SVG, light and dark by {@code prefers-color-scheme}
     */
    public String svg() {
        return draw().svg();
    }

    /**
     * @return {@link #svg()} drawn by {@link SvgRaster} as a PNG, in the light colors and standing still
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    Drawn draw() {
        return new Painter(this).paint();
    }

    /** one picture: the layout in the units of the span, then the layers from the sky to the labels */
    private static final class Painter {
        final CuChain c;
        final Curve curve;
        final String look;
        final String scene;
        final boolean stayed;
        final boolean bridge;
        final double d;
        final double v;
        final double m;
        final double vh;
        final List<double[]> labels = new ArrayList<>();
        final List<double[]> cablePoints = new ArrayList<>();
        final StringBuilder sb = new StringBuilder(32 * 1024);
        // the bounds of what must be seen, in units of the viewBox
        double seenX0 = Double.MAX_VALUE;
        double seenY0 = Double.MAX_VALUE;
        double seenX1 = -Double.MAX_VALUE;
        double seenY1 = -Double.MAX_VALUE;
        // the layout, in the units of the span (y up)
        double top;
        double bottom;
        double left;
        double right;
        double groundL;
        double groundR;
        double edgeL;
        double edgeR;
        double water;
        double floor;
        double deckL;
        double deckR;
        double tower;
        double baseL;
        double baseR;
        double post;
        double rail;
        // from the units of the span to those of the viewBox
        double ox;
        double oy;
        double sc;

        Painter(CuChain c) {
            this.c = c;
            this.stayed = c.kind.equals("stayed");
            this.curve = stayed ? null : c.curveOf();
            this.look = c.look();
            this.scene = c.scene();
            this.bridge = look.equals("bridge");
            this.d = c.span;
            this.v = c.rise;
            this.m = v / d;
            this.vh = BOX * c.height / c.width;
        }

        double y(double x) {
            return curve.y(x);
        }

        double X(double x) {
            return ox + sc * x;
        }

        double Y(double y) {
            return oy - sc * y;
        }

        double deck(double x) {
            double xc = Math.clamp(x, 0, d);
            return deckL + (deckR - deckL) * xc / d;
        }

        void layout() {
            double low = 0;           // the lowest point of the curve within the span
            if (curve != null) {
                for (int i = 0; i <= 400; i++) {
                    low = Math.min(low, y(d * i / 400));
                }
            }
            low = Math.min(low, Math.min(0, v));
            double sag = curve != null ? curve.sag() : 0;
            post = 0.16 * d;
            rail = look.equals("footbridge") ? 0.075 * d : 0;
            tower = stayed ? 0.24 * d : 0;
            if (bridge) {
                double gap = stayed ? tower : sag + 0.045 * d;
                deckL = -gap;
                deckR = v - gap;
                groundL = deckL;
                groundR = deckR;
                low = Math.min(low, Math.min(deckL, deckR));
            } else if (look.equals("footbridge")) {
                groundL = 0;
                groundR = v;
            } else {
                groundL = -post;
                groundR = v - post;
            }
            double hang = c.cabinCount() > 0 ? 0.1 * d : 0;
            low = Math.min(low - hang, Math.min(groundL, groundR));
            double inset = 0.05 * d;
            edgeL = scene.equals("river") && bridge ? -0.05 * d : inset;
            edgeR = d - edgeL;
            water = low - 0.07 * d;
            floor = low - (bridge ? 0.32 : 0.13) * d;
            bottom = switch (scene) {
                case "river" -> water - 0.06 * d;
                case "valley" -> floor - 0.04 * d;
                case "gorge" -> low - 0.1 * d;
                default -> low - 0.04 * d;
            };
            if (bridge) {
                baseL = switch (scene) {
                    case "river" -> water - 0.035 * d;
                    case "none" -> deckL - 0.1 * d;
                    default -> groundL;
                };
                baseR = baseL - deckL + deckR;
                bottom = Math.min(bottom, Math.min(baseL, baseR) - 0.03 * d);
            }
            top = Math.max(0, v) + rail + (scene.equals("none") ? 0.04 * d : 0.1 * d);
            double out = stayed ? 0.42 * d : bridge ? 0.3 * d : 0.13 * d;
            left = -out - 0.02 * d;
            right = d + out + 0.02 * d;
            if (c.marks && curve != null) {
                double[] a = markA();
                if (a != null) {
                    bottom = Math.min(bottom, a[1] - 0.04 * d);
                }
            }
            double w = right - left;
            double h = top - bottom;
            sc = Math.min((BOX - 2 * ROOM) / w, (vh - 2 * ROOM) / h);
            ox = BOX / 2 - sc * (left + right) / 2;
            oy = vh / 2 + sc * (top + bottom) / 2;
        }

        /** the mark a: {x of the lowest point, the directrix}, or null when it is not drawn */
        double[] markA() {
            if (!curve.catenary() || curve.x0() < 0.08 * d || curve.x0() > 0.92 * d || curve.a() > 0.9 * d) {
                return null;
            }
            return new double[]{curve.x0(), y(curve.x0()) - curve.a()};
        }

        double viewX0() {
            return (0 - ox) / sc;
        }

        double viewX1() {
            return (BOX - ox) / sc;
        }

        double viewY0() {
            return (oy - vh) / sc;
        }

        double viewY1() {
            return oy / sc;
        }

        void see(double x, double y) {
            seenX0 = Math.min(seenX0, x);
            seenX1 = Math.max(seenX1, x);
            seenY0 = Math.min(seenY0, y);
            seenY1 = Math.max(seenY1, y);
        }

        Drawn paint() {
            layout();
            sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(c.width).append("\" height=\"")
                .append(c.height).append("\" viewBox=\"0 0 ").append(n1(BOX)).append(' ').append(n1(vh))
                .append("\" role=\"img\">\n<title>").append(LaTeXSvg.escape(c.toString())).append("</title>\n<style>")
                .append(css()).append("</style>\n");
            if (!scene.equals("none")) {
                sb.append("<rect class=\"sky\" width=\"").append(n1(BOX)).append("\" height=\"").append(n1(vh)).append("\"/>\n");
                hills();
                switch (scene) {
                    case "gorge" -> gorge();
                    case "river" -> river();
                    default -> valley();
                }
            }
            if (bridge) {
                bridgeParts();
            } else {
                hanging();
            }
            if (c.parabola) {
                other();
            }
            if (c.marks) {
                marks();
            }
            String svg = SvgScope.svgScope(sb.append("</svg>\n").toString());
            return new Drawn(svg, BOX, vh, labels, new double[]{seenX0, seenY0, seenX1, seenY1});
        }

        // ---------------------------------------------------------------------------------------- the scenery ---

        /** two soft layers of far hills, the same for every scene but none */
        void hills() {
            double base = Y(Math.max(groundL, groundR));
            double amp = Math.min(vh * 0.12, sc * 0.12 * d);
            hillLayer("far", base - amp * 1.6, amp, 0.9, 1.3);
            hillLayer("hill", base - amp * 0.5, amp * 0.7, 1.7, 4.1);
        }

        void hillLayer(String cls, double base, double amp, double f, double phase) {
            StringBuilder p = new StringBuilder("M0 ").append(n1(vh));
            for (int i = 0; i <= 32; i++) {
                double x = BOX * i / 32;
                double t = x / BOX * Math.PI * 2;
                double y = base - amp * (0.6 * Math.sin(t * f + phase) + 0.4 * Math.sin(t * f * 2.3 + phase * 1.7));
                p.append(" L").append(n1(x)).append(' ').append(n1(y));
            }
            sb.append("<path class=\"").append(cls).append("\" d=\"").append(p).append(" L").append(n1(BOX)).append(' ')
                .append(n1(vh)).append("Z\"/>\n");
        }

        void gorge() {
            double low = vh + 4;
            double yL = Y(groundL);
            double yR = Y(groundR);
            double xl = X(edgeL);
            double xr = X(edgeR);
            double gap = xr - xl;
            // the far wall: lighter, seen between the near ones
            sb.append("<path class=\"far-rock\" d=\"M").append(n1(xl)).append(' ').append(n1(low)).append(" L").append(n1(xl))
                .append(' ').append(n1(yL + (low - yL) * 0.25));
            for (int i = 1; i < 8; i++) {
                double x = xl + gap * i / 8;
                double y = yL + (yR - yL) * i / 8 + (low - Math.max(yL, yR)) * (0.22 + 0.09 * ((i * 7) % 3));
                sb.append(" L").append(n1(x)).append(' ').append(n1(y));
            }
            sb.append(" L").append(n1(xr)).append(' ').append(n1(yR + (low - yR) * 0.25)).append(" L").append(n1(xr)).append(' ')
                .append(n1(low)).append("Z\"/>\n");
            double w = Math.max(14, gap * 0.07);
            cliff(xl, yL, low, w, 0);
            cliff(xr, yR, low, -w, BOX);
        }

        /** a bank and its cliff, down to the bottom; dir > 0: the cliff goes right */
        void cliff(double edge, double ground, double low, double dir, double outer) {
            double depth = low - ground;
            sb.append("<path class=\"rock\" d=\"M").append(n1(outer)).append(' ').append(n1(ground)).append(" L")
                .append(n1(edge)).append(' ').append(n1(ground)).append(" L").append(n1(edge + dir * 0.5)).append(' ')
                .append(n1(ground + depth * 0.22)).append(" L").append(n1(edge + dir * 1.3)).append(' ')
                .append(n1(ground + depth * 0.5)).append(" L").append(n1(edge + dir * 0.9)).append(' ')
                .append(n1(ground + depth * 0.75)).append(" L").append(n1(edge + dir * 1.8)).append(' ').append(n1(low))
                .append(" L").append(n1(outer)).append(' ').append(n1(low)).append("Z\"/>\n");
            sb.append("<path class=\"grass\" d=\"M").append(n1(outer)).append(' ').append(n1(ground + 1.5)).append(" L")
                .append(n1(edge)).append(' ').append(n1(ground + 1.5)).append("\"/>\n");
        }

        void river() {
            double yw = Y(water);
            double low = vh + 4;
            sb.append("<rect class=\"water\" x=\"0\" y=\"").append(n1(yw)).append("\" width=\"").append(n1(BOX))
                .append("\" height=\"").append(n1(low - yw)).append("\"/>\n");
            double xl = X(edgeL);
            double xr = X(edgeR);
            double gap = xr - xl;
            slope(xl, Y(groundL), yw, low, Math.max(10, gap * 0.12), 0);
            slope(xr, Y(groundR), yw, low, -Math.max(10, gap * 0.12), BOX);
            double run = Math.max(10, gap * 0.12);
            sb.append("<rect class=\"water over\" x=\"").append(n1(xl + run)).append("\" y=\"").append(n1(yw)).append("\" width=\"")
                .append(n1(Math.max(0, gap - 2 * run)))
                .append("\" height=\"").append(n1(low - yw)).append("\"/>\n");
            for (int i = 0; i < 3; i++) {     // a few soft waves
                double y = yw + (low - yw) * (0.3 + 0.22 * i);
                double x = xl + gap * (0.18 + 0.27 * i);
                sb.append("<path class=\"wave\" d=\"M").append(n1(x)).append(' ').append(n1(y)).append(" h")
                    .append(n1(gap * 0.16)).append("\"/>\n");
            }
        }

        /** a bank going down softly into the water or to the floor of a valley */
        void slope(double edge, double ground, double to, double low, double run, double outer) {
            sb.append("<path class=\"bank\" d=\"M").append(n1(outer)).append(' ').append(n1(ground)).append(" L")
                .append(n1(edge)).append(' ').append(n1(ground)).append(" C").append(n1(edge + run * 0.6)).append(' ')
                .append(n1(ground)).append(' ').append(n1(edge + run * 0.4)).append(' ').append(n1(to)).append(' ')
                .append(n1(edge + run)).append(' ').append(n1(to)).append(" C").append(n1(edge + run * 1.6)).append(' ')
                .append(n1(to)).append(' ').append(n1(edge + run * 1.8)).append(' ').append(n1(low)).append(' ')
                .append(n1(edge + run * 2.6)).append(' ').append(n1(low)).append(" L").append(n1(outer)).append(' ').append(n1(low)).append("Z\"/>\n");
        }

        void valley() {
            double low = vh + 4;
            double xl = X(edgeL);
            double xr = X(edgeR);
            double yl = Y(groundL);
            double yr = Y(groundR);
            double yf = Y(floor);
            double mid = (xl + xr) / 2;
            sb.append("<path class=\"bank\" d=\"M0 ").append(n1(yl)).append(" L").append(n1(xl)).append(' ').append(n1(yl))
                .append(" C").append(n1(xl + (mid - xl) * 0.5)).append(' ').append(n1(yl)).append(' ')
                .append(n1(mid - (mid - xl) * 0.45)).append(' ').append(n1(yf)).append(' ').append(n1(mid)).append(' ')
                .append(n1(yf)).append(" C").append(n1(mid + (xr - mid) * 0.45)).append(' ').append(n1(yf)).append(' ')
                .append(n1(xr - (xr - mid) * 0.5)).append(' ').append(n1(yr)).append(' ').append(n1(xr)).append(' ')
                .append(n1(yr)).append(" L").append(n1(BOX)).append(' ').append(n1(yr)).append(" L").append(n1(BOX)).append(' ')
                .append(n1(low)).append(" L0 ").append(n1(low)).append("Z\"/>\n");
            double tree = Math.max(9, Math.min(26, sc * 0.05 * d));
            double[][] trees = {{0.2, 0.55}, {0.3, 0.8}, {0.68, 0.75}, {0.8, 0.5}};
            for (double[] t : trees) {      // a few fir trees on the slopes, in a soft color
                double x = xl + (xr - xl) * t[0];
                double side = t[0] < 0.5 ? yl : yr;
                double y = side + (yf - side) * t[1];
                sb.append("<path class=\"tree\" d=\"M").append(n1(x)).append(' ').append(n1(y - tree)).append(" L")
                    .append(n1(x + tree * 0.32)).append(' ').append(n1(y)).append(" L").append(n1(x - tree * 0.32)).append(' ')
                    .append(n1(y)).append("Z\"/>\n");
            }
        }

        // ---------------------------------------------------------------------------------------- the chain ---

        /** a path through the curve, from x1 to x2, in units of the viewBox */
        String curvePath(Curve k, double x1, double x2, int steps, double dy) {
            StringBuilder p = new StringBuilder();
            for (int i = 0; i <= steps; i++) {
                double x = x1 + (x2 - x1) * i / steps;
                p.append(i == 0 ? "M" : " L").append(n1(X(x))).append(' ').append(n1(Y(k.y(x)) + dy));
            }
            return p.toString();
        }

        void hanging() {
            boolean none = scene.equals("none");
            boolean valley = scene.equals("valley");
            double xa = 0;
            double xb = d;
            // the posts (or pylons) and their guy lines, under the chain
            if (none) {
                support(X(xa), Y(0), -1);
                support(X(xb), Y(v), 1);
            } else {
                double topL = 0 + rail;
                double topR = v + rail;
                guy(xa, topL, -0.11 * d, groundL);
                guy(xb, topR, d + 0.11 * d, groundR);
                if (valley) {
                    pylon(X(xa), Y(topL), Y(groundL));
                    pylon(X(xb), Y(topR), Y(groundR));
                } else {
                    postAt(X(xa), Y(topL), Y(groundL));
                    postAt(X(xb), Y(topR), Y(groundR));
                }
                see(X(xa), Y(groundL));
                see(X(xb), Y(groundR));
            }
            String swayCls = c.sway ? " class=\"sway\"" : "";
            sb.append("<g").append(swayCls).append(">\n");
            if (look.equals("footbridge")) {
                footbridge();
            }
            List<double[]> joints = c.links > 0 ? c.joints() : null;
            String d0 = joints != null ? polyline(joints) : curvePath(curve, 0, d, 160, 0);
            sb.append("<path class=\"halo\" d=\"").append(d0).append("\"/>\n");
            if (look.equals("chain")) {
                chainLinks(joints);
            } else {
                sb.append("<path class=\"cable").append(look.equals("footbridge") ? " deck-rope" : "").append("\" d=\"")
                    .append(d0).append("\"/>\n");
            }
            if (joints != null && !look.equals("chain")) {
                for (double[] j : joints) {
                    sb.append("<circle class=\"joint\" cx=\"").append(n1(X(j[0]))).append("\" cy=\"").append(n1(Y(j[1])))
                        .append("\" r=\"2.6\"/>\n");
                }
            }
            for (int i = 0; i <= 80; i++) {
                double x = d * i / 80;
                double[] p = {X(x), Y(y(x))};
                cablePoints.add(p);
                see(p[0], p[1]);
            }
            cabinsOn();
            sb.append("</g>\n");
            for (double[] end : new double[][]{{xa, 0}, {xb, v}}) {
                sb.append("<circle class=\"end\" cx=\"").append(n1(X(end[0]))).append("\" cy=\"").append(n1(Y(end[1])))
                    .append("\" r=\"3.2\"/>\n");
            }
        }

        String polyline(List<double[]> points) {
            StringBuilder p = new StringBuilder();
            for (double[] j : points) {
                p.append(p.isEmpty() ? "M" : " L").append(n1(X(j[0]))).append(' ').append(n1(Y(j[1])));
            }
            return p.toString();
        }

        /** links of a chain along the curve: one seen from the side, the next one edge on */
        void chainLinks(List<double[]> joints) {
            if (joints != null) {   // a few long links: each one a stretched ring
                for (int i = 1; i < joints.size(); i++) {
                    double[] p = joints.get(i - 1);
                    double[] q = joints.get(i);
                    double x1 = X(p[0]);
                    double y1 = Y(p[1]);
                    double x2 = X(q[0]);
                    double y2 = Y(q[1]);
                    double len = Math.hypot(x2 - x1, y2 - y1);
                    double deg = Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
                    sb.append("<rect class=\"link\" x=\"").append(n1(-len / 2 - 3)).append("\" y=\"-4\" width=\"")
                        .append(n1(len + 6)).append("\" height=\"8\" rx=\"4\" transform=\"translate(").append(n1((x1 + x2) / 2))
                        .append(' ').append(n1((y1 + y2) / 2)).append(") rotate(").append(n1(deg)).append(")\"/>\n");
                }
                return;
            }
            List<double[]> pts = new ArrayList<>();
            for (int i = 0; i <= 600; i++) {
                double x = d * i / 600;
                pts.add(new double[]{X(x), Y(y(x))});
            }
            double step = 10;
            double walked = 0;
            double next = step / 2;
            int k = 0;
            StringBuilder edge = new StringBuilder();
            for (int i = 1; i < pts.size(); i++) {
                double[] a = pts.get(i - 1);
                double[] b = pts.get(i);
                double seg = Math.hypot(b[0] - a[0], b[1] - a[1]);
                while (walked + seg >= next) {
                    double t = (next - walked) / seg;
                    double x = a[0] + (b[0] - a[0]) * t;
                    double y = a[1] + (b[1] - a[1]) * t;
                    double ux = (b[0] - a[0]) / seg;
                    double uy = (b[1] - a[1]) / seg;
                    if (k % 2 == 0) {
                        double deg = Math.toDegrees(Math.atan2(uy, ux));
                        sb.append("<rect class=\"link\" x=\"-6.5\" y=\"-3.4\" width=\"13\" height=\"6.8\" rx=\"3.4\" transform=\"translate(")
                            .append(n1(x)).append(' ').append(n1(y)).append(") rotate(").append(n1(deg)).append(")\"/>\n");
                    } else {
                        edge.append('M').append(n1(x - ux * 5.5)).append(' ').append(n1(y - uy * 5.5)).append(" L")
                            .append(n1(x + ux * 5.5)).append(' ').append(n1(y + uy * 5.5));
                    }
                    k++;
                    next += step;
                }
                walked += seg;
            }
            sb.append("<path class=\"edge-on\" d=\"").append(edge).append("\"/>\n");
        }

        void footbridge() {
            double lift = rail;
            String deckPath = curvePath(curve, 0, d, 160, -3);
            sb.append("<path class=\"planks\" d=\"").append(deckPath).append("\"/>\n");
            StringBuilder strings = new StringBuilder();
            int n = 16;
            for (int i = 1; i < n; i++) {
                double x = d * i / n;
                strings.append('M').append(n1(X(x))).append(' ').append(n1(Y(y(x)) - 4)).append(" L").append(n1(X(x)))
                    .append(' ').append(n1(Y(y(x) + lift)));
            }
            sb.append("<path class=\"string\" d=\"").append(strings).append("\"/>\n");
            Curve up = curve;
            StringBuilder p = new StringBuilder();
            for (int i = 0; i <= 120; i++) {
                double x = d * i / 120;
                p.append(i == 0 ? "M" : " L").append(n1(X(x))).append(' ').append(n1(Y(up.y(x) + lift)));
                see(X(x), Y(up.y(x) + lift));
            }
            sb.append("<path class=\"rail\" d=\"").append(p).append("\"/>\n");
        }

        void cabinsOn() {
            int n = c.cabinCount();
            double w = Math.max(14, Math.min(40, sc * 0.06 * d));
            double h = w * 0.82;
            double hang = w * 0.55;
            for (int i = 0; i < n; i++) {
                double x = d * (i + 1) / (n + 1);
                double cx = X(x);
                double cy = Y(y(x));
                sb.append("<path class=\"hanger-car\" d=\"M").append(n1(cx)).append(' ').append(n1(cy)).append(" v")
                    .append(n1(hang)).append("\"/>\n");
                sb.append("<circle class=\"wheel\" cx=\"").append(n1(cx)).append("\" cy=\"").append(n1(cy)).append("\" r=\"2.4\"/>\n");
                sb.append("<rect class=\"cabin\" x=\"").append(n1(cx - w / 2)).append("\" y=\"").append(n1(cy + hang))
                    .append("\" width=\"").append(n1(w)).append("\" height=\"").append(n1(h)).append("\" rx=\"")
                    .append(n1(w * 0.18)).append("\"/>\n");
                sb.append("<rect class=\"window\" x=\"").append(n1(cx - w * 0.36)).append("\" y=\"").append(n1(cy + hang + h * 0.18))
                    .append("\" width=\"").append(n1(w * 0.72)).append("\" height=\"").append(n1(h * 0.34)).append("\" rx=\"")
                    .append(n1(w * 0.06)).append("\"/>\n");
                see(cx - w / 2, cy + hang + h);
                see(cx + w / 2, cy + hang + h);
            }
        }

        void guy(double x, double y, double xa, double ya) {
            sb.append("<path class=\"guy\" d=\"M").append(n1(X(x))).append(' ').append(n1(Y(y))).append(" L").append(n1(X(xa)))
                .append(' ').append(n1(Y(ya))).append("\"/>\n");
            see(X(xa), Y(ya));
        }

        void postAt(double x, double yTop, double yBase) {
            double w = Math.max(5, Math.min(12, sc * 0.016 * d));
            sb.append("<rect class=\"post\" x=\"").append(n1(x - w / 2)).append("\" y=\"").append(n1(yTop - 3)).append("\" width=\"")
                .append(n1(w)).append("\" height=\"").append(n1(yBase - yTop + 3)).append("\" rx=\"1.5\"/>\n");
            see(x - w / 2, yTop - 3);
            see(x + w / 2, yBase);
        }

        void pylon(double x, double yTop, double yBase) {
            double b = Math.max(7, Math.min(22, sc * 0.03 * d));
            double t = b * 0.3;
            double h = yBase - yTop;
            StringBuilder p = new StringBuilder("M").append(n1(x - b)).append(' ').append(n1(yBase)).append(" L").append(n1(x - t))
                .append(' ').append(n1(yTop)).append(" L").append(n1(x + t)).append(' ').append(n1(yTop)).append(" L")
                .append(n1(x + b)).append(' ').append(n1(yBase));
            for (int i = 0; i < 3; i++) {       // the lattice: a few crosses
                double y1 = yTop + h * i / 3;
                double y2 = yTop + h * (i + 1) / 3;
                double w1 = t + (b - t) * i / 3;
                double w2 = t + (b - t) * (i + 1) / 3;
                p.append(" M").append(n1(x - w1)).append(' ').append(n1(y1)).append(" L").append(n1(x + w2)).append(' ')
                    .append(n1(y2)).append(" M").append(n1(x + w1)).append(' ').append(n1(y1)).append(" L").append(n1(x - w2))
                    .append(' ').append(n1(y2));
            }
            p.append(" M").append(n1(x - t * 2.4)).append(' ').append(n1(yTop)).append(" h").append(n1(t * 4.8));
            sb.append("<path class=\"pylon\" d=\"").append(p).append("\"/>\n");
            see(x - b, yBase);
            see(x + b, yTop);
        }

        /** a wall to hang from, for a figure without scenery; side −1: the wall is on the left */
        void support(double x, double y, int side) {
            double w = 9;
            double h = 30;
            double x0 = side < 0 ? x - w : x;
            StringBuilder hatch = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                double yy = y - h / 2 + h * i / 5;
                hatch.append('M').append(n1(x0)).append(' ').append(n1(yy + 6)).append(" L").append(n1(x0 + w)).append(' ').append(n1(yy));
            }
            sb.append("<rect class=\"wall\" x=\"").append(n1(x0)).append("\" y=\"").append(n1(y - h / 2)).append("\" width=\"")
                .append(n1(w)).append("\" height=\"").append(n1(h)).append("\"/>\n<path class=\"hatch\" d=\"").append(hatch)
                .append("\"/>\n");
            see(x0, y - h / 2);
            see(x0 + w, y + h / 2);
        }

        // ---------------------------------------------------------------------------------------- the bridges ---

        void bridgeParts() {
            double thick = Math.max(4, Math.min(12, sc * 0.016 * d));
            double xl = Math.max(viewX0(), left - 0.5 * d);
            double xr = Math.min(viewX1(), right + 0.5 * d);
            // the towers
            for (double[] t : new double[][]{{0, 0, baseL}, {d, v, baseR}}) {
                double x = X(t[0]);
                double yt = Y(t[1]) - 6;
                double yb = Y(t[2]);
                double b = Math.max(5, Math.min(16, sc * 0.022 * d));
                double tt = b * 0.62;
                sb.append("<path class=\"tower\" d=\"M").append(n1(x - b)).append(' ').append(n1(yb)).append(" L").append(n1(x - tt))
                    .append(' ').append(n1(yt)).append(" L").append(n1(x + tt)).append(' ').append(n1(yt)).append(" L")
                    .append(n1(x + b)).append(' ').append(n1(yb)).append("Z\"/>\n");
                see(x - b, yt);
                see(x + b, yb);
            }
            if (stayed) {
                staysOf();
            } else {
                StringBuilder hangers = new StringBuilder();
                int n = 22;
                for (int i = 1; i < n; i++) {
                    double x = d * i / n;
                    hangers.append('M').append(n1(X(x))).append(' ').append(n1(Y(y(x)))).append(" L").append(n1(X(x))).append(' ')
                        .append(n1(Y(deck(x))));
                }
                sb.append("<path class=\"hanger\" d=\"").append(hangers).append("\"/>\n");
                String main = "M" + n1(X(-0.28 * d)) + " " + n1(Y(deckL)) + " L" + n1(X(0)) + " " + n1(Y(0)) + " "
                    + curvePath(curve, 0, d, 160, 0).substring(1) + " L" + n1(X(1.28 * d)) + " " + n1(Y(deckR));
                sb.append("<path class=\"halo\" d=\"").append(main).append("\"/>\n<path class=\"cable\" d=\"").append(main)
                    .append("\"/>\n");
                see(X(-0.28 * d), Y(deckL));
                see(X(1.28 * d), Y(deckR));
                for (int i = 0; i <= 80; i++) {
                    double x = d * i / 80;
                    cablePoints.add(new double[]{X(x), Y(y(x))});
                    see(X(x), Y(y(x)));
                }
            }
            // the deck: over the towers to the edges of the picture
            String deckPath = "M" + n1(X(xl)) + " " + n1(Y(deckL) + thick / 2) + " L" + n1(X(0)) + " " + n1(Y(deckL) + thick / 2)
                + " L" + n1(X(d)) + " " + n1(Y(deckR) + thick / 2) + " L" + n1(X(xr)) + " " + n1(Y(deckR) + thick / 2);
            sb.append("<path class=\"deck\" style=\"stroke-width:").append(n1(thick)).append("px\" d=\"").append(deckPath).append("\"/>\n");
            sb.append("<path class=\"rail-line\" d=\"M").append(n1(X(xl))).append(' ').append(n1(Y(deckL) - 2)).append(" L")
                .append(n1(X(0))).append(' ').append(n1(Y(deckL) - 2)).append(" L").append(n1(X(d))).append(' ')
                .append(n1(Y(deckR) - 2)).append(" L").append(n1(X(xr))).append(' ').append(n1(Y(deckR) - 2)).append("\"/>\n");
        }

        void staysOf() {
            int n = c.stayCount;
            boolean harp = c.stays.equals("harp");
            StringBuilder p = new StringBuilder();
            for (int side = 0; side < 2; side++) {
                double tx = side == 0 ? 0 : d;
                double ty = side == 0 ? 0 : v;
                double dk = side == 0 ? deckL : deckR;
                for (int dir : new int[]{1, -1}) {
                    double toward = side == 0 ? dir : -dir;      // +1: into the main span
                    double reach = toward > 0 ? 0.47 * d : 0.38 * d;
                    for (int i = 1; i <= n; i++) {
                        double x = tx + (side == 0 ? 1 : -1) * dir * reach * i / n;
                        double at = harp ? dk + (ty - dk) * (0.12 + 0.88 * i / n) : ty - (ty - dk) * 0.04 * (n - i) / n;
                        double yd = toward > 0 ? deck(x) : dk;
                        p.append('M').append(n1(X(tx))).append(' ').append(n1(Y(at))).append(" L").append(n1(X(x))).append(' ')
                            .append(n1(Y(yd)));
                        see(X(x), Y(yd));
                        cablePoints.add(new double[]{X(x), Y(yd)});
                    }
                }
                see(X(tx), Y(ty));
            }
            sb.append("<path class=\"halo thin\" d=\"").append(p).append("\"/>\n<path class=\"stay\" d=\"").append(p).append("\"/>\n");
        }

        // ---------------------------------------------------------------------------------------- the figure ---

        /** the other curve with the same ends and sag, dashed */
        void other() {
            if (curve == null) {
                return;
            }
            double s = curve.sag();
            Curve k = curve.catenary() ? new Curve(false, d, v, 0, 0, s) : sameSag(s);
            sb.append("<path class=\"other\" d=\"").append(curvePath(k, 0, d, 160, 0)).append("\"/>\n");
        }

        Curve sameSag(double s) {
            return CuChain.chain().span(d).rise(v).sag(s).curveOf();
        }

        void marks() {
            if (curve == null) {
                return;
            }
            StringBuilder lines = new StringBuilder();
            StringBuilder faint = new StringBuilder();
            // h: the sag, below the line between the ends
            double xs = curve.sagAt();
            double ych = m * xs;
            faint.append("M").append(n1(X(0))).append(' ').append(n1(Y(0))).append(" L").append(n1(X(d))).append(' ').append(n1(Y(v)));
            dimension(lines, X(xs), Y(ych), Y(y(xs)));
            List<Runnable> later = new ArrayList<>();
            later.add(() -> label("h", X(xs), (Y(ych) + Y(y(xs))) / 2, true));
            // a: from the directrix up to the lowest point
            double[] a = markA();
            if (a != null) {
                double xa = X(a[0]);
                faint.append(" M").append(n1(X(0))).append(' ').append(n1(Y(a[1]))).append(" L").append(n1(X(d))).append(' ')
                    .append(n1(Y(a[1])));
                double top = Y(y(a[0]));
                double bot = Y(a[1]);
                double shift = Math.abs(xa - X(xs)) < 16 ? -24 : 0;   // not over the mark h
                dimension(lines, xa + shift, top, bot);
                see(xa, bot);
                later.add(() -> label("a", xa + shift, (top + bot) / 2, false));
            }
            // s: the arc from the lowest point to the right end
            double x0 = curve.lowestX();
            if (x0 > 0.04 * d && x0 < 0.85 * d) {
                double from = x0;
                StringBuilder arc = new StringBuilder();
                double off = 9;
                for (int i = 0; i <= 60; i++) {
                    double x = from + (d - from) * i / 60;
                    double p = curve.slope(x);   // the normal away from the center of curvature: (p, 1) in the viewBox
                    double len = Math.hypot(p, 1);
                    double px = X(x) + off * p / len;
                    double py = Y(y(x)) + off / len;
                    arc.append(i == 0 ? "M" : " L").append(n1(px)).append(' ').append(n1(py));
                    cablePoints.add(new double[]{px, py});
                }
                sb.append("<path class=\"arc-mark\" d=\"").append(arc).append("\"/>\n");
                double xm = curve.xOfSlope(curve.slope(from) / 2 + curve.slope(d) / 2);
                double xmid = Math.clamp(xm, from, d);
                later.add(() -> {
                    double p = curve.slope(xmid);
                    double len = Math.hypot(p, 1);
                    label("s", X(xmid) + 24 * p / len, Y(y(xmid)) + 24 / len, true);
                });
            }
            // the point where the tangent is at 45°: there s = a
            double x45 = curve.xOfSlope(-1);
            if (x45 > 0.05 * d && x45 < 0.95 * d) {
                double px = X(x45);
                double py = Y(y(x45));
                double t = 34;
                lines.append(" M").append(n1(px - t * 0.7071)).append(' ').append(n1(py - t * 0.7071)).append(" L")
                    .append(n1(px + t * 0.7071)).append(' ').append(n1(py + t * 0.7071));
                lines.append(" M").append(n1(px)).append(' ').append(n1(py)).append(" h").append(n1(-t));
                obstacle(px - t * 0.7071, py - t * 0.7071, px + t * 0.7071, py + t * 0.7071);
                obstacle(px, py, px - t, py);
                double r = 20;
                for (int i = 0; i <= 9; i++) {      // the arc of the angle as short lines: SvgRaster draws no arcs (A)
                    double phi = Math.PI * (1 + 0.25 * i / 9);
                    lines.append(i == 0 ? " M" : " L").append(n1(px + r * Math.cos(phi))).append(' ').append(n1(py + r * Math.sin(phi)));
                }
                obstacle(px - r, py, px - r * 0.7071, py - r * 0.7071);
                sb.append("<circle class=\"dot\" cx=\"").append(n1(px)).append("\" cy=\"").append(n1(py)).append("\" r=\"3\"/>\n");
                later.add(() -> label("45^\\circ", px - r - 4, py - 8, false));
            }
            sb.append("<path class=\"faint\" d=\"").append(faint).append("\"/>\n<path class=\"mark\" d=\"").append(lines)
                .append("\"/>\n");
            later.forEach(Runnable::run);
        }

        /** the points of a line that the labels keep off */
        void obstacle(double x1, double y1, double x2, double y2) {
            int n = (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1) / 4);
            for (int i = 0; i <= n; i++) {
                cablePoints.add(new double[]{x1 + (x2 - x1) * i / n, y1 + (y2 - y1) * i / n});
            }
        }

        /** a vertical dimension with ticks at both ends */
        void dimension(StringBuilder p, double x, double y1, double y2) {
            obstacle(x, y1, x, y2);
            p.append(" M").append(n1(x)).append(' ').append(n1(y1)).append(" L").append(n1(x)).append(' ').append(n1(y2))
                .append(" M").append(n1(x - 5)).append(' ').append(n1(y1)).append(" h10 M").append(n1(x - 5)).append(' ')
                .append(n1(y2)).append(" h10");
        }

        /** a label near a point: the first place that is in the picture, off the cable and off the other labels */
        void label(String latex, double x, double y, boolean right) {
            LaTeX l = LaTeX.of(latex).size(LABEL);
            double w = l.width();
            double asc = l.ascent();
            double desc = l.descent();
            double hh = asc + desc;
            double[] best = null;
            int fewest = Integer.MAX_VALUE;
            for (int ring = 0; ring < 5 && fewest > 0; ring++) {
                double r = 6 + 12 * ring;
                double[][] tries = {{r, 0}, {-r - w, 0}, {r, -hh * 0.7}, {-r - w, -hh * 0.7}, {r, hh * 0.7}, {-r - w, hh * 0.7},
                    {-w / 2, -r - hh / 2 - 4}, {-w / 2, r + hh / 2 + 4}};
                for (int i = 0; i < tries.length && fewest > 0; i++) {
                    double[] t = tries[right ? i : i ^ 1];
                    double bx = x + t[0];
                    double base = y + t[1] + (asc - desc) / 2;
                    double[] box = {bx - 2, base - asc - 2, bx + w + 2, base + desc + 2};
                    if (box[0] < 2 || box[1] < 2 || box[2] > BOX - 2 || box[3] > vh - 2) {
                        continue;
                    }
                    int conflicts = conflicts(box);
                    if (conflicts < fewest) {
                        fewest = conflicts;
                        best = box;
                    }
                }
            }
            if (best == null) {
                return;
            }
            labels.add(best);
            sb.append("<g class=\"ml\" aria-label=\"").append(LaTeXSvg.escape(l.plain().replace("^∘", "°"))).append("\">")
                .append(l.paths(best[0] + 2, best[3] - 2 - desc, "start")).append("</g>\n");
        }

        /** how much a box is in the way: another label counts much, a point of a line little */
        int conflicts(double[] box) {
            int n = 0;
            for (double[] o : labels) {
                if (box[0] < o[2] && o[0] < box[2] && box[1] < o[3] && o[1] < box[3]) {
                    n += 1000;
                }
            }
            for (double[] p : cablePoints) {
                if (p[0] > box[0] - 3 && p[0] < box[2] + 3 && p[1] > box[1] - 3 && p[1] < box[3] + 3) {
                    n++;
                }
            }
            return n;
        }

        // ---------------------------------------------------------------------------------------- the colors ---

        String css() {
            String light = ".sky{fill:#eaf2f8}.far{fill:#d6e3ec}.hill{fill:#c4d8cc}.rock{fill:#b6a58f}.far-rock{fill:#d3c7b7}"
                + ".grass{fill:none;stroke:#8fb07c;stroke-width:3}.bank{fill:#a9c49a}.water{fill:#a8cfe6}.over{fill-opacity:.72}"
                + ".wave{fill:none;stroke:#e6f2fa;stroke-width:2;stroke-linecap:round}.tree{fill:#86a989}"
                + ".post{fill:#7a634c}.pylon{fill:none;stroke:#6f7a84;stroke-width:1.8;stroke-linejoin:round}"
                + ".tower{fill:#8d969e}.deck{fill:none;stroke:#59636c;stroke-linecap:butt}.rail-line{fill:none;stroke:#59636c;stroke-width:1}"
                + ".wall{fill:#c9ced3}.hatch{fill:none;stroke:#59636c;stroke-width:1}"
                + ".halo{fill:none;stroke:#fff;stroke-opacity:.55;stroke-width:8;stroke-linejoin:round;stroke-linecap:round}"
                + ".thin{stroke-width:4.5}"
                + ".cable{fill:none;stroke:#1b2630;stroke-width:3.4;stroke-linejoin:round;stroke-linecap:round}"
                + ".stay{fill:none;stroke:#1b2630;stroke-width:1.7;stroke-linecap:round}"
                + ".hanger{fill:none;stroke:#1b2630;stroke-opacity:.6;stroke-width:1}"
                + ".guy{fill:none;stroke:#1b2630;stroke-opacity:.55;stroke-width:1.4}"
                + ".link{fill:none;stroke:#1b2630;stroke-width:2.2}.edge-on{fill:none;stroke:#1b2630;stroke-width:3;stroke-linecap:round}"
                + ".joint,.end,.wheel{fill:#1b2630}"
                + ".planks{fill:none;stroke:#9a774f;stroke-width:5;stroke-dasharray:6 2.2}"
                + ".string{fill:none;stroke:#1b2630;stroke-opacity:.45;stroke-width:.9}"
                + ".rail{fill:none;stroke:#1b2630;stroke-opacity:.8;stroke-width:1.8;stroke-linejoin:round}"
                + ".deck-rope{stroke-width:2.6}"
                + ".hanger-car{fill:none;stroke:#1b2630;stroke-width:1.6}.cabin{fill:#d1490b}.window{fill:#fbe9dc}"
                + ".other{fill:none;stroke:#d1490b;stroke-width:2;stroke-dasharray:7 5}"
                + ".mark,.arc-mark{fill:none;stroke:#8e24aa;stroke-width:1.4}.faint{fill:none;stroke:#8e24aa;stroke-opacity:.45;"
                + "stroke-width:1;stroke-dasharray:4 4}.dot{fill:#8e24aa}"
                + ".ml{fill:#6a1b7f;paint-order:stroke;stroke:#fff;stroke-width:4px;stroke-linejoin:round}";
            String dark = ".sky{fill:#0f1822}.far{fill:#16222e}.hill{fill:#1a2b2b}.rock{fill:#3b342c}.far-rock{fill:#2a2620}"
                + ".grass{stroke:#3f5a3a}.bank{fill:#26392b}.water{fill:#183650}.wave{stroke:#2c5576}.tree{fill:#2f4a36}"
                + ".post{fill:#a58b70}.pylon{stroke:#8f9ba6}.tower{fill:#6f7a84}.deck,.rail-line,.hatch{stroke:#a7b1ba}.wall{fill:#30363d}"
                + ".halo{stroke:#0d1117}"
                + ".cable,.stay,.hanger,.guy,.link,.edge-on,.string,.rail,.hanger-car{stroke:#f1f4f7}.joint,.end,.wheel{fill:#f1f4f7}"
                + ".planks{stroke:#b48f62}.cabin{fill:#ff8a3d}.window{fill:#3a2418}.other{stroke:#ff9a50}"
                + ".mark,.arc-mark,.faint{stroke:#d291f0}.dot{fill:#d291f0}.ml{fill:#e5b8f7;stroke:#0d1117}";
            String css = light + "@media (prefers-color-scheme: dark){" + dark + "}";
            if (c.sway) {
                double ya = Y(0);
                double xa = X(0);
                double mm = (Y(v) - ya) / (X(d) - xa);
                css += ".sway{transform-box:view-box;transform-origin:0 0;animation:chain-sway 3.2s ease-in-out infinite alternate}"
                    + "@keyframes chain-sway{from{transform:none}to{transform:matrix(1," + n3((1 - SWAY) * mm) + ",0," + n3(SWAY)
                    + ",0," + n3((1 - SWAY) * (ya - mm * xa)) + ")}}"
                    + "@media (prefers-reduced-motion:reduce){.sway{animation:none}}";
            }
            return css;
        }
    }

    // ------------------------------------------------------------------------------------------- numbers ---

    private static String n1(double v) {
        return shortest(Math.round(v * 10) / 10.0);
    }

    private static String n3(double v) {
        return shortest(Math.round(v * 1000) / 1000.0);
    }

    private static String shortest(double v) {
        if (v == 0) {
            return "0";
        }
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.format(Locale.ROOT, "%s", v);
    }
}
