package org.krmdemo.core.plot;

import org.krmdemo.core.math.CuSteiner;
import org.krmdemo.cu.CU;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The Earth as a globe, drawn as SVG with no fonts and no JavaScript: the ocean, the land and the grid of parallels
 * and meridians, seen from far away (the orthographic projection). A picture for a background or an icon, not a map
 * to find a street on.
 *
 * {@snippet :
 * CuGlobe globe = CuGlobe.globe().center(25, 15);  // the latitude and the longitude in the middle
 * globe.svg();                                     // 480 x 480 pixels
 * globe.transparent(0.4).svg();                    // of glass: the far side shines through
 * globe.style("paper").grid(10).svg();             // an old map, a line every 10 degrees
 * globe.responsive().svg();                        // one file: fine coasts when big, an icon when small
 * globe.fromSun("2027-06-21").rollingTube().spin(144, 14);  // a day at the solstice, seen from the Sun, with a clock
 * globe.transparent(0.75).rollingTube().zeroMeridian().tropics().spin();  // the axis is seen to roll
 * globe.spin();                                    // an animated SVG: a full turn, by CSS only
 * globe.place("London", 51.5, -0.1).place("Sydney", -33.9, 151.2)
 *      .tunnel(new double[]{51.5, -0.1, 0}, new double[]{-33.9, 151.2, 0}).transparent(0.7).spin();
 * }
 * In templates: {@code cu.globe().center(25, 15).responsive().svg()}, or {@code cu.globeOf(data.globe)} for a
 * description in JSON (see {@link #globeOf(Map)}).
 * <p>
 * How it is drawn: every coastline is cut where it goes behind the horizon, and the pieces are closed along the edge
 * of the globe; the circles of the grid are Bézier curves, so they are short and smooth at any size. The coasts are
 * simplified to what a picture of that size can show.
 * <p>
 * The turning globe shows its frames one after another by CSS {@code @keyframes}, like {@link CuSurface#spin()}: it turns
 * in an {@code <img>} and in a GitHub README, and stands still with {@code prefers-reduced-motion: reduce}.
 * <p>
 * The land is the 1:110m land of <a href="https://www.naturalearthdata.com">Natural Earth</a> (public domain): no
 * countries and no borders.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuGlobe {

    /** the names for {@link #style(String)}, the first one is the default */
    public static final List<String> STYLES = List.of("atlas", "paper", "ink");
    /** the shapes of {@link #zeroMeridian(String, String, double)}, the first one is the default */
    public static final List<String> MERIDIAN_SHAPES = List.of("half", "circle");
    /** the lines of {@link #zeroMeridian(String, String, double)}, the first one is the default */
    public static final List<String> MERIDIAN_LINES = List.of("dashed", "solid");

    /** how much a globe shows, by the width it is shown at */
    private enum Level {
        ICON(0, 5, 26), MINI(96, 2.4, 7), FULL(200, 0.5, 1), DETAILED(600, 0.2, 0.4);

        /** the smallest width in pixels */
        final int minWidth;
        /** how far a simplified coast may be from the real one, for a globe 480 units wide */
        final double tolerance;
        /** the smallest island drawn: the side of a square of its area, for a globe 480 units wide */
        final double island;

        Level(int minWidth, double tolerance, double island) {
            this.minWidth = minWidth;
            this.tolerance = tolerance;
            this.island = island;
        }

        static Level of(double width) {
            Level level = ICON;
            for (Level l : values()) {
                if (width >= l.minWidth) {
                    level = l;
                }
            }
            return level;
        }
    }

    /** the coordinates of the picture: scaled by the viewBox to {@link #size(int)} */
    private static final double BOX = 480;
    private static final double RADIUS = 234;
    /** the mean radius of the Earth, km: the depth of a tunnel is measured by it */
    private static final double EARTH = 6371;

    /** a point with a name on the surface; x, y, z on the sphere of radius 1 */
    private record Place(String name, double latitude, double longitude, double[] xyz) {
    }

    private record Tunnel(double[] from, double[] to) {
    }

    /** a tunnel or a part of it, turned to us: how thick it is, and between what it is drawn, see {@link #order} */
    private record Section(double[] from, double[] to, int layer, int order) {
    }

    /** a strip along the tube of the axis, between two angles: 0 is the line nearest to us, 90 the right edge */
    private record Strip(String cls, double left, double right) {
    }

    /** the zero meridian: all the circle or a half of it, dashed or not, and how much of its plane is painted */
    private record Zero(boolean circle, boolean dashed, double fill) {
    }

    private double latitude = 25;
    private double longitude = 15;
    private double tilt;
    private double focal = 1;
    private boolean axis;
    /** null: not drawn */
    private Zero zero;
    /** the day seen from the Sun and the time of the first frame, UTC; null for a globe without a date */
    private LocalDateTime clock;
    /** seen from the orbit: the Sun on the right, the left half has night */
    private boolean orbit;
    private int grid = 15;
    private double gridStrength = 1;
    private boolean tropics;
    private double transparency;
    private String style = STYLES.getFirst();
    private int size = 480;
    private boolean responsive;
    private final List<Place> places = new ArrayList<>();
    private final List<Tunnel> tunnels = new ArrayList<>();
    private boolean shadows;
    /** a shaft from a tunnel up to the surface every so many degrees, 0 for none */
    private double shafts = 3;
    /** how far the coast of a turning globe may be from the real one, for a globe 480 units wide */
    private double coast = 2.5;
    /** the coasts in front and on the far side */
    private List<double[]> near = Land.RINGS;
    private List<double[]> back = Land.RINGS;
    /** a frame of {@link #spin()}: coarser coasts, because there are many of them */
    private boolean moving;

    private CuGlobe() {
    }

    /**
     * @return a globe with Europe and Africa in front, 480 pixels wide, a grid line every 15 degrees
     */
    public static CuGlobe globe() {
        return new CuGlobe();
    }

    /**
     * A globe from a description, as a JSON file gives it; every key may be left out:
     * <pre>
     * {"center": [25, 15], "tilt": 23.4, "grid": 15, "transparent": 0.4, "style": "paper", "size": 480, "responsive": true,
     *  "places": [{"name": "London", "at": [51.5, -0.1]}, {"name": "Sydney", "at": [-33.9, 151.2]}],
     *  "tunnels": [[[51.5, -0.1, 0], [-33.9, 151.2, 0]]]}
     * </pre>
     * {@code "gridStrength": 2} is that of {@link #grid(int, double)}, {@code "tropics": true} is {@link #tropics()},
     * {@code "fromSun": "2027-06-21"} is {@link #fromSun(String)}, {@code "fromOrbit": "2027-06-21"} is {@link #fromOrbit(String)}, {@code "rollingTube": true} is {@link #rollingTube()} (and so is {@code "axis": true}), {@code "focal": 2}
     * is {@link #focal(double)}. {@code "zeroMeridian": true} is {@link #zeroMeridian()}, and
     * {@code "zeroMeridian": {"shape": "circle", "line": "solid", "fill": 0.1}} is {@link #zeroMeridian(String, String, double)},
     * where every key may be left out. {@code "network": true} is {@link #network()}, {@code "shadows": true} is {@link #shadows()}, {@code "shadows": 5} a shaft every 5 degrees,
     * and {@code "coast": 2} is {@link #coast(double)}. The ends of a tunnel are {@code [latitude, longitude, depth in km]}.
     *
     * @param spec the description
     * @return the globe
     */
    public static CuGlobe globeOf(Map<String, ?> spec) {
        CuGlobe globe = globe();
        for (Map.Entry<String, ?> e : spec.entrySet()) {
            Object value = e.getValue();
            switch (e.getKey()) {
                case "center" -> {
                    if (!(value instanceof List<?> c) || c.size() != 2) {
                        throw new IllegalArgumentException("\"center\" must be [latitude, longitude], not " + value);
                    }
                    globe.center(num(c.get(0), "center[0]"), num(c.get(1), "center[1]"));
                }
                case "fromOrbit" -> {
                    if (!(value instanceof String)) {
                        throw new IllegalArgumentException("\"fromOrbit\" must be a date like \"2027-06-21\", not '" + value + "'");
                    }
                }
                case "fromSun" -> {
                }
                case "gridStrength" -> {
                }
                case "tropics" -> {
                    if (!(value instanceof Boolean on)) {
                        throw new IllegalArgumentException("\"tropics\" must be true or false, not '" + value + "'");
                    }
                    globe.tropics = on;
                }
                case "axis", "rollingTube" -> {
                    if (!(value instanceof Boolean on)) {
                        throw new IllegalArgumentException("\"" + e.getKey() + "\" must be true or false, not '" + value + "'");
                    }
                    globe.axis = globe.axis || on;
                }
                case "zeroMeridian" -> {
                    if (value instanceof Map<?, ?> zero) {
                        globe.zeroMeridian(zero);
                    } else if (!(value instanceof Boolean on)) {
                        throw new IllegalArgumentException("\"zeroMeridian\" must be true, false or "
                            + "{\"shape\": \"half\", \"line\": \"dashed\", \"fill\": 0.08}, not '" + value + "'");
                    } else if (on) {
                        globe.zeroMeridian();
                    }
                }
                case "focal" -> globe.focal(num(value, "focal"));
                case "tilt" -> globe.tilt(num(value, "tilt"));
                case "grid" -> globe.grid((int) num(value, "grid"));
                case "transparent" -> globe.transparent(num(value, "transparent"));
                case "style" -> globe.style(String.valueOf(value));
                case "size" -> globe.size((int) num(value, "size"));
                case "responsive" -> {
                    if (!(value instanceof Boolean on)) {
                        throw new IllegalArgumentException("\"responsive\" must be true or false, not '" + value + "'");
                    }
                    globe.responsive = on;
                }
                case "shadows" -> {
                    if (value instanceof Number degrees) {
                        globe.shadows(degrees.doubleValue());
                    } else if (value instanceof Boolean on) {
                        globe.shadows = on;
                    } else {
                        throw new IllegalArgumentException("\"shadows\" must be true, false or degrees, not '" + value + "'");
                    }
                }
                case "network" -> {
                    if (!(value instanceof Boolean)) {
                        throw new IllegalArgumentException("\"network\" must be true or false, not '" + value + "'");
                    }
                }
                case "coast" -> globe.coast(num(value, "coast"));
                case "places" -> {
                    for (Object item : list(value, "places")) {
                        if (!(item instanceof Map<?, ?> place) || place.get("name") == null) {
                            throw new IllegalArgumentException("a place is {\"name\": ..., \"at\": [latitude, longitude]}, not " + item);
                        }
                        double[] at = numbers(place.get("at"), 2, "at");
                        globe.place(String.valueOf(place.get("name")), at[0], at[1]);
                    }
                }
                case "tunnels" -> {
                    for (Object item : list(value, "tunnels")) {
                        List<?> ends = list(item, "tunnels");
                        if (ends.size() != 2) {
                            throw new IllegalArgumentException("a tunnel has two ends, not " + item);
                        }
                        globe.tunnel(numbers(ends.get(0), 3, "tunnels"), numbers(ends.get(1), 3, "tunnels"));
                    }
                }
                default -> throw new IllegalArgumentException("unknown key \"" + e.getKey() + "\" of a globe: "
                    + "center, tilt, fromSun, fromOrbit, rollingTube, axis, zeroMeridian, focal, grid, gridStrength, tropics, transparent, style, size, responsive, places, tunnels, network, shadows, coast");
            }
        }
        if (spec.get("gridStrength") != null) {
            globe.grid(globe.grid, num(spec.get("gridStrength"), "gridStrength"));
        }
        if (spec.get("fromSun") != null) {
            globe.fromSun(String.valueOf(spec.get("fromSun")));
        }
        if (spec.get("fromOrbit") != null) {
            globe.fromOrbit(String.valueOf(spec.get("fromOrbit")));
        }
        return Boolean.TRUE.equals(spec.get("network")) ? globe.network() : globe;
    }

    private static List<?> list(Object value, String what) {
        if (value instanceof List<?> list) {
            return list;
        }
        throw new IllegalArgumentException("\"" + what + "\" must be a list, not '" + value + "'");
    }

    private static double[] numbers(Object value, int count, String what) {
        List<?> list = list(value, what);
        if (list.size() != count) {
            throw new IllegalArgumentException("\"" + what + "\" must have " + count + " numbers, not " + value);
        }
        return list.stream().mapToDouble(v -> num(v, what)).toArray();
    }

    private static double num(Object value, String what) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException("\"" + what + "\" must be a number, not '" + value + "'");
    }

    // ------------------------------------------------------------------------------------------- settings ---

    /**
     * @param latitude  the latitude in the middle of the picture, from -90 (south) to 90 (north)
     * @param longitude the longitude in the middle, from -180 (west) to 180 (east)
     * @return this globe
     */
    public CuGlobe center(double latitude, double longitude) {
        if (!(Math.abs(latitude) <= 90) || !(Math.abs(longitude) <= 180)) {
            throw new IllegalArgumentException("center(" + latitude + ", " + longitude
                + "): the latitude is from -90 to 90, the longitude from -180 to 180");
        }
        this.latitude = latitude;
        this.longitude = longitude;
        return this;
    }

    /**
     * Leans the axis of the Earth to the right, like that of a globe on a desk. With {@code center(0, ...)} and
     * {@code tilt(23.4)} the eye is in the plane of the ecliptic, the plane of the Earth's way around the Sun.
     *
     * @param degrees from -180 to 180; negative: to the left; default 0
     * @return this globe
     */
    public CuGlobe tilt(double degrees) {
        if (!(Math.abs(degrees) <= 180)) {
            throw new IllegalArgumentException("tilt(" + degrees + "): from -180 to 180 degrees");
        }
        this.tilt = degrees;
        return this;
    }

    /**
     * Looks at the Earth from the Sun on a day of a year: the eye is on the line between their centers, the north of the
     * ecliptic is up. So the whole side in front has day, and the axis shows the season: in June the north pole is turned to
     * us, in December the south pole, and at an equinox the axis leans to the right (March) or to the left (September). The date and
     * the time (UTC) are written in the corner; one turn of {@link #spin(int, double)} is one day, so 144 frames are a step of
     * 10 minutes. It sets {@link #center(double, double)} and {@link #tilt(double)}.
     * <p>
     * The place of the Sun is that of the noon of the day, to about 0.01 degree for the years 1950 to 2050.
     *
     * @param date a day, {@code 2027-06-21}, or a day and the time of the first frame, {@code 2027-06-21T06:00}; without it
     *             the first frame is at 00:00
     * @return this globe
     */
    public CuGlobe fromSun(String date) {
        return view(date, "fromSun", false);
    }

    /**
     * Looks at the Earth on a day of a year from its orbit around the Sun, as a passer-by sees it: <b>the eye is on the
     * orbit ahead of the Earth (where the Earth will be in a few hours), looks back at it, and the north of the ecliptic is up.</b>
     * So the Sun is to the right and lights the globe from the side: the right half has day, the left half night, and the
     * terminator between them is a straight line from top to bottom. The axis leans as the season says: in June the north pole
     * leans to the right, toward the Sun, in December to the left, at the March equinox away from the eye and in September toward it,
     * by 23.4 degrees. One turn of {@link #spin(int, double)} is one day: the Earth turns under the Sun and the terminator stays.
     * It sets {@link #center(double, double)} and {@link #tilt(double)}; without a date (no {@code fromOrbit}, no
     * {@link #fromSun(String)}) the axis is upright.
     * <p>
     * The place of the Sun is that of the noon of the day, to about 0.01 degree for the years 1950 to 2050.
     *
     * @param date a day, {@code 2027-06-21}, or a day and the time of the first frame, {@code 2027-06-21T06:00}; without it
     *             the first frame is at 00:00
     * @return this globe
     */
    public CuGlobe fromOrbit(String date) {
        return view(date, "fromOrbit", true);
    }

    private CuGlobe view(String date, String what, boolean fromOrbit) {
        LocalDateTime time;
        try {
            time = date.contains("T") ? LocalDateTime.parse(date) : LocalDate.parse(date).atStartOfDay();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(what + ": a date is 2027-06-21 or 2027-06-21T06:00, not '" + date + "'", ex);
        }
        // the low-precision formulas of the Astronomical Almanac; n: days from the noon of 1 January 2000
        double n = ChronoUnit.DAYS.between(LocalDate.of(2000, 1, 1), time.toLocalDate());
        double mean = 280.460 + 0.9856474 * n;
        double anomaly = Math.toRadians(357.528 + 0.9856003 * n);
        double sun = Math.toRadians(mean + 1.915 * Math.sin(anomaly) + 0.020 * Math.sin(2 * anomaly));
        double ecliptic = Math.toRadians(23.439 - 0.0000004 * n);
        double ascension = Math.toDegrees(Math.atan2(Math.cos(ecliptic) * Math.sin(sun), Math.cos(sun)));
        double equation = Math.IEEEremainder(mean - ascension, 360);     // the equation of time, degrees
        double hours = time.getHour() + time.getMinute() / 60.0 + time.getSecond() / 3600.0;
        double noon = 15 * (12 - hours) - equation;                       // the longitude where the Sun is highest
        if (fromOrbit) {
            // the eye looks from the way of the Earth, (sin λ, -cos λ, 0) in the ecliptic with λ the longitude of the Sun;
            // the axis of the Earth is (0, sin ε, cos ε), the right of the picture points to the Sun
            double eye = Math.toDegrees(Math.atan2(-Math.cos(sun) * Math.cos(ecliptic), Math.sin(sun)));
            center(Math.toDegrees(Math.asin(-Math.cos(sun) * Math.sin(ecliptic))), Math.IEEEremainder(noon + eye - ascension, 360));
            tilt(Math.toDegrees(Math.atan2(Math.sin(ecliptic) * Math.sin(sun), Math.cos(ecliptic))));
        } else {
            center(Math.toDegrees(Math.asin(Math.sin(ecliptic) * Math.sin(sun))), Math.IEEEremainder(noon, 360));
            // the axis on the picture: how far it goes along the ecliptic, and how far along its north
            tilt(Math.toDegrees(Math.atan2(Math.sin(ecliptic) * Math.cos(sun), Math.cos(ecliptic))));
        }
        this.clock = time;
        this.orbit = fromOrbit;
        return this;
    }

    /**
     * Shows the axis of the Earth: a thin tube through the globe that comes out of a hole at each pole and turns with it.
     * What is nearer to us than the tube goes over it: the coasts, the grid and the near tunnels; inside a
     * {@link #transparent(double)} globe it is seen through the glass, inside a solid one it is not seen.
     * <p>
     * Five points on the tube, on the side of the zero meridian, show that it rolls: at the heights of the equator, the two
     * tropics and the two polar circles. For a half of the turn they are behind the tube. With {@link #zeroMeridian()}, five
     * cables join them to the surface. The globe becomes a little smaller to make room for the ends of the tube.
     *
     * @return this globe
     */
    public CuGlobe rollingTube() {
        this.axis = true;
        return this;
    }

    /**
     * The shorter name of {@link #rollingTube()}: the axis of the Earth.
     *
     * @return this globe
     */
    public CuGlobe axis() {
        return rollingTube();
    }

    /**
     * Shows the zero meridian, the one of Greenwich: a dashed half of a circle from pole to pole, and its plane, hardly
     * painted, down to the axis. It turns with the globe like a door on its hinges. The same as
     * {@code zeroMeridian("half", "dashed", 0.08)}.
     *
     * @return this globe
     */
    public CuGlobe zeroMeridian() {
        return zeroMeridian("half", "dashed", 0.08);
    }

    /**
     * Shows the zero meridian the way you like. Small dots on it are where it crosses the equator, the two tropics and the two
     * polar circles; with {@link #rollingTube()} a cable goes from each of them straight to the axis. The plane and the
     * cables are inside the Earth, so they are seen through a {@link #transparent(double)} globe only.
     *
     * @param shape one of {@link #MERIDIAN_SHAPES}: {@code half}, from pole to pole through Greenwich, or {@code circle},
     *              with the meridian of 180 degrees on the other side
     * @param line  one of {@link #MERIDIAN_LINES}: {@code dashed} or {@code solid}
     * @param fill  how much of the plane is painted, from 0 (not at all) to 1 (nothing is seen through it)
     * @return this globe
     */
    public CuGlobe zeroMeridian(String shape, String line, double fill) {
        if (!MERIDIAN_SHAPES.contains(shape)) {
            throw new IllegalArgumentException("unknown shape \"" + shape + "\" of the zero meridian: " + String.join(", ", MERIDIAN_SHAPES));
        }
        if (!MERIDIAN_LINES.contains(line)) {
            throw new IllegalArgumentException("unknown line \"" + line + "\" of the zero meridian: " + String.join(", ", MERIDIAN_LINES));
        }
        if (!(fill >= 0 && fill <= 1)) {
            throw new IllegalArgumentException("zeroMeridian(..., " + fill + "): the fill is from 0 to 1");
        }
        this.zero = new Zero(shape.equals("circle"), line.equals("dashed"), fill);
        return this;
    }

    private void zeroMeridian(Map<?, ?> spec) {
        for (Object key : spec.keySet()) {
            if (!List.of("shape", "line", "fill").contains(key)) {
                throw new IllegalArgumentException("unknown key \"" + key + "\" of \"zeroMeridian\": shape, line, fill");
            }
        }
        zeroMeridian(spec.get("shape") == null ? "half" : String.valueOf(spec.get("shape")),
            spec.get("line") == null ? "dashed" : String.valueOf(spec.get("line")),
            spec.get("fill") == null ? 0.08 : num(spec.get("fill"), "fill"));
    }

    /**
     * The focal length of the lens. The eye does not move, so a longer lens only makes the Earth bigger in the frame.
     *
     * @param times 1 (the default): the whole Earth just fits; 2: a lens twice as long, only the middle is seen;
     *              0.5: twice as short, the Earth takes half of the width; from 0.2 to 10
     * @return this globe
     */
    public CuGlobe focal(double times) {
        if (!(times >= 0.2 && times <= 10)) {
            throw new IllegalArgumentException("focal(" + times + "): from 0.2 to 10");
        }
        this.focal = times;
        return this;
    }

    /**
     * @param degrees a parallel and a meridian every this many degrees, a divisor of 90; 0 for no grid (default 15)
     * @return this globe
     */
    public CuGlobe grid(int degrees) {
        if (degrees != 0 && (degrees < 5 || degrees > 90 || 90 % degrees != 0)) {
            throw new IllegalArgumentException("grid(" + degrees + "): a divisor of 90 from 5 to 90, or 0 for no grid");
        }
        this.grid = degrees;
        return this;
    }

    /**
     * {@link #grid(int)} with lines that are easier or harder to see. The lines in front are always darker than those on
     * the far side: a stronger grid makes the globe look rounder.
     *
     * @param degrees  a line every this many degrees, 0 for no grid
     * @param strength 1 (the default): hardly seen; 2: twice as dark; from 0.2 to 2.5
     * @return this globe
     */
    public CuGlobe grid(int degrees, double strength) {
        if (!(strength >= 0.2 && strength <= 2.5)) {
            throw new IllegalArgumentException("grid(" + degrees + ", " + strength + "): the strength is from 0.2 to 2.5");
        }
        this.gridStrength = strength;
        return grid(degrees);
    }

    /**
     * Shows the five circles that the Sun draws on the Earth: the equator, and dashed, the two tropics (23.4 degrees) and the two
     * polar circles (66.6 degrees).
     *
     * @return this globe
     */
    public CuGlobe tropics() {
        this.tropics = true;
        return this;
    }

    /**
     * @param transparency from 0 (solid, the default) to 1 (the ocean is not painted at all): the far side of the globe
     *                     shines through, and so does what is behind the picture
     * @return this globe
     */
    public CuGlobe transparent(double transparency) {
        if (!(transparency >= 0 && transparency <= 1)) {
            throw new IllegalArgumentException("transparent(" + transparency + "): from 0 to 1");
        }
        this.transparency = transparency;
        return this;
    }

    /**
     * @param style one of {@link #STYLES}: {@code atlas} (blue ocean, green land), {@code paper} (an old map),
     *              {@code ink} (one color on white, for a background)
     * @return this globe
     */
    public CuGlobe style(String style) {
        if (!STYLES.contains(style)) {
            throw new IllegalArgumentException("unknown style \"" + style + "\" of a globe: " + String.join(", ", STYLES));
        }
        this.style = style;
        return this;
    }

    /**
     * @param pixels the width and the height of the picture (default 480); a small one shows less
     * @return this globe
     */
    public CuGlobe size(int pixels) {
        if (pixels < 16 || pixels > 4000) {
            throw new IllegalArgumentException("size(" + pixels + "): from 16 to 4000 pixels");
        }
        this.size = pixels;
        return this;
    }

    /**
     * One file for every size. The picture shows as much as the width it is shown at allows: from 600 pixels the finest
     * coasts and faint lines between those of the grid; from 200 pixels the grid; from 96 pixels the land only; below that an
     * icon, the continents in a few strokes. Without this call a picture has only the level of its {@link #size(int)}.
     * <p>
     * As with {@link CuPlot#responsive()}, an {@code <img>} measures itself, and an {@code <svg>} inside a page
     * measures the window.
     *
     * @return this globe
     */
    public CuGlobe responsive() {
        this.responsive = true;
        return this;
    }

    /**
     * A dot on the surface with its name beside it (from 200 pixels; smaller globes have only the dot). On the far side of
     * a transparent globe the dot is pale and without the name. Where two names
     * would overlap, only the nearer one is written.
     *
     * @param name      the name, in any language
     * @param latitude  from -90 (south) to 90 (north)
     * @param longitude from -180 (west) to 180 (east)
     * @return this globe
     */
    public CuGlobe place(String name, double latitude, double longitude) {
        places.add(new Place(name, latitude, longitude, inside(new double[]{latitude, longitude, 0}, "place")));
        return this;
    }

    /**
     * A straight line inside the Earth. It is seen through a transparent globe only: see {@link #transparent(double)}.
     *
     * @param from its beginning: the latitude, the longitude and the depth in km (0 on the surface, 6371 in the center)
     * @param to   its end, the same three numbers
     * @return this globe
     */
    public CuGlobe tunnel(double[] from, double[] to) {
        tunnels.add(new Tunnel(inside(from, "tunnel"), inside(to, "tunnel")));
        return this;
    }

    /**
     * Joins all the places added so far by the shortest network of straight tunnels, from 2 to 10 of them:
     * {@link CuSteiner#tunnels(java.util.Collection)}.
     *
     * @return this globe
     */
    public CuGlobe network() {
        CuSteiner network = CuSteiner.tunnels(places.stream().map(place -> new double[]{place.latitude(), place.longitude()}).toList());
        for (int i = 0; i < network.lines().size(); i++) {
            double[][] ends = network.ends(i);
            tunnel(ends[0], ends[1]);
        }
        return this;
    }

    /**
     * Shows how deep the tunnels are: a light in the center of the Earth, the shadow of every tunnel on the surface, and
     * shafts from the tunnel straight up to its shadow, one every 3 degrees. The shadow of a straight line is an arc of a
     * great circle, the shortest way over the surface between the same places.
     *
     * @return this globe
     */
    public CuGlobe shadows() {
        return shadows(3);
    }

    /**
     * {@link #shadows()} with shafts as dense as you like.
     *
     * @param degrees a shaft every so many degrees, seen from the center of the Earth: from 0.5 to 90, or 0 for no shafts
     * @return this globe
     */
    public CuGlobe shadows(double degrees) {
        if (degrees != 0 && !(degrees >= 0.5 && degrees <= 90)) {
            throw new IllegalArgumentException("shadows(" + degrees + "): from 0.5 to 90 degrees, or 0 for no shafts");
        }
        this.shadows = true;
        this.shafts = degrees;
        return this;
    }

    /**
     * How simple the coasts of {@link #spin()} are. A turning globe is a drawing for every frame, and most of it is the
     * coasts: simpler ones make room for more frames, so the turn is smoother in a file of the same size.
     *
     * @param tolerance how far a coast may be from the real one: from 0.5 (fine) to 10 (a few strokes), in units of a
     *                  picture 480 units wide; default 2.5
     * @return this globe
     */
    public CuGlobe coast(double tolerance) {
        if (!(tolerance >= 0.5 && tolerance <= 10)) {
            throw new IllegalArgumentException("coast(" + tolerance + "): from 0.5 to 10");
        }
        this.coast = tolerance;
        return this;
    }

    private static double[] inside(double[] p, String what) {
        if (p.length != 3 || !(Math.abs(p[0]) <= 90) || !(Math.abs(p[1]) <= 180) || !(p[2] >= 0 && p[2] <= EARTH)) {
            throw new IllegalArgumentException(what + ": the latitude is from -90 to 90, the longitude from -180 to 180, "
                + "the depth from 0 to 6371 km, not " + Arrays.toString(p));
        }
        double[] xyz = sphere(p[0], p[1]);
        double r = 1 - p[2] / EARTH;
        return new double[]{xyz[0] * r, xyz[1] * r, xyz[2] * r};
    }

    // ------------------------------------------------------------------------------------------- outputs ---

    /**
     * @return the globe as a standalone SVG, nothing painted around it
     */
    public String svg() {
        List<Level> levels = responsive ? List.of(Level.values()) : List.of(Level.of(size));
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(size).append("\" height=\"").append(size)
            .append("\" viewBox=\"" + viewBox() + "\" role=\"img\">\n<title>").append(this).append("</title>\n<style>")
            .append(css()).append("</style>\n").append(tubeDefs()).append(labels());
        for (Level level : levels) {
            sb.append("<g class=\"level ").append(name(level)).append("\">\n").append(picture(level)).append("</g>\n");
        }
        sb.append(date()).append(time(clock));
        return SvgScope.svgScope(sb.append("</svg>\n").toString());
    }

    /**
     * @return a turning globe: 120 frames of a full turn in 15 seconds
     */
    public String spin() {
        return spin(120, 15);
    }

    /**
     * The globe turns as the Earth does, to the east; the first frame has {@link #center(double, double)} in the middle.
     * The coasts are coarser than in {@link #svg()}, see {@link #coast(double)}, and every frame has the level of
     * {@link #size(int)}. With {@link #responsive()} the same file shows less where it is shown small: below 320 pixels no names and
     * no clock, below 160 no grid, no shafts, no axis and no zero meridian, and below 96 it is an icon that stands still. The size of the file grows with the frames.
     *
     * <p>
     * The frames are almost all of the file, so its size grows with them. A globe with ten places, tunnels and shadows,
     * one day in 14.4 seconds:
     * <table>
     * <caption>frames, the step, the size</caption>
     * <tr><th>frames</th><th>step</th><th>size</th><th>gzipped</th></tr>
     * <tr><td>144</td><td>2.5°, 10 a second</td><td>2.1 MB</td><td>0.7 MB</td></tr>
     * <tr><td>240</td><td>1.5°, 17 a second</td><td>3.4 MB</td><td>1.1 MB</td></tr>
     * <tr><td>360</td><td>1°, 25 a second</td><td>5.1 MB</td><td>1.6 MB</td></tr>
     * </table>
     * A phone needs no more than 144; a large screen shows the steps of 144 and turns smoothly with 360.
     *
     * @param frames  the frames of one turn (from 4 to 360); 10 and more in a second look smooth
     * @param seconds how long one turn takes
     * @return an animated SVG: each frame a {@code <g>}, shown in turn by CSS {@code @keyframes}
     */
    public String spin(int frames, double seconds) {
        if (frames < 4 || frames > 360 || !(seconds > 0)) {
            throw new IllegalArgumentException("spin: from 4 to 360 frames and a positive time, not " + frames + ", " + seconds);
        }
        Level level = Level.of(Math.min(size, Level.DETAILED.minWidth - 1));
        boolean lines = grid > 0 && level == Level.FULL;
        boolean far = transparency > 0 && level != Level.ICON;
        StringBuilder behind = new StringBuilder();
        StringBuilder front = new StringBuilder();
        Map<String, String> meridians = new LinkedHashMap<>();   // the same again after every step of the grid
        List<double[]> nearCoasts = simpler(Land.RINGS, Math.max(coast, level.tolerance), Math.max(4, level.island));
        List<double[]> farCoasts = simpler(Land.RINGS, 2 * Math.max(coast, level.tolerance), 12);
        for (int i = 0; i < frames; i++) {
            CuGlobe frame = frame(longitude - 360.0 * i / frames);
            frame.near = nearCoasts;
            frame.back = farCoasts;
            String open = "<g class=\"f f" + i + "\">\n";
            if (far) {
                behind.append(open);
                path(behind, "land far", compact(frame.land(level, true)));
                if (lines) {
                    behind.append(use(meridians, "grid back", frame.meridians(true)));
                }
                path(behind, "shadow dim", frame.shadow(true));
                behind.append(frame.zeroLine(level, true)).append("</g>\n");
            }
            front.append(open).append(frame.inside(level));
            path(front, level == Level.ICON ? "land bare" : "land", compact(frame.land(level, false)));
            if (lines) {
                front.append(use(meridians, "grid", frame.meridians(false)));
            }
            path(front, "shadow", frame.shadow(false));
            front.append(frame.zeroLine(level, false)).append(frame.places(level));
            if (clock != null) {
                front.append(time(clock.plusSeconds(Math.round(86400.0 * i / frames))));
            }
            front.append("</g>\n");
        }
        StringBuilder sb = new StringBuilder(256 * 1024);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(size).append("\" height=\"").append(size)
            .append("\" viewBox=\"").append(viewBox()).append("\" role=\"img\">\n<title>The Earth, turning</title>\n<style>")
            .append(responsive ? frame(longitude).css() : css()).append(spinCss(frames, seconds))
            .append(responsive ? SMALLER : "").append("</style>\n").append(tubeDefs()).append(labels()).append("<defs>\n");
        meridians.forEach((d, id) -> sb.append("<path id=\"").append(id).append("\" d=\"").append(d).append("\"/>\n"));
        sb.append("</defs>\n");
        if (responsive) {
            sb.append("<g class=\"small\">\n").append(frame(longitude).picture(Level.ICON)).append("</g>\n<g class=\"big\">\n");
        }
        sb.append(axisEnds(false)).append(behind);
        if (far && lines) {
            path(sb, "grid back", parallels(grid, true));
        }
        if (far) {
            sb.append(circles(level, true));
        }
        sb.append(circle("sea")).append(front);
        if (lines) {
            path(sb, "grid", parallels(grid, false));
        }
        sb.append(circles(level, false));
        return SvgScope.svgScope(sb.append(shadeAndEdge(level)).append(axisEnds(true)).append(date()).append(responsive ? "</g>\n" : "")
            .append("</svg>\n").toString());
    }

    private CuGlobe frame(double longitude) {
        CuGlobe frame = new CuGlobe();
        frame.latitude = latitude;
        frame.tilt = tilt;
        frame.focal = focal;
        frame.gridStrength = gridStrength;
        frame.tropics = tropics;
        frame.axis = axis;
        frame.zero = zero;
        frame.clock = clock;
        frame.orbit = orbit;
        frame.longitude = longitude;
        frame.grid = grid;
        frame.transparency = transparency;
        frame.places.addAll(places);
        frame.tunnels.addAll(tunnels);
        frame.shadows = shadows;
        frame.shafts = shafts;
        frame.moving = true;
        return frame;
    }

    /** the meridians of one frame; the turn by a step of the grid shows the same lines */
    private String meridians(boolean far) {
        double rest = Math.round(longitude % grid * 1e6) / 1e6;
        CuGlobe same = frame(rest < 0 ? rest + grid : rest);
        return same.meridians(grid, far);
    }

    private static String use(Map<String, String> paths, String cls, String d) {
        return "<use class=\"" + cls + "\" href=\"#" + paths.computeIfAbsent(d, k -> "m" + paths.size()) + "\"/>\n";
    }

    /** what a turning globe leaves out where it is shown small: the later rules win */
    private static final String SMALLER = ".small{display:none}"
        + "@media (max-width:319.98px){.name,.clock{display:none}.dot{stroke-width:2}.t1{stroke-width:4}.t2{stroke-width:5}"
        + ".c1{stroke-width:7}.c2{stroke-width:8}}"
        + "@media (max-width:159.98px){.grid,.shaft,.circle,.axis,.zero,.glow,.lamp,.dot,.dim{display:none}.t0{stroke-width:4}.t1{stroke-width:7}"
        + ".t2{stroke-width:9}.c0{stroke-width:6}.c1{stroke-width:11}.c2{stroke-width:14}.shadow{stroke-width:4}}"
        + "@media (max-width:95.98px){.big{display:none}.small{display:inline}}";

    private static String spinCss(int frames, double seconds) {
        StringBuilder sb = new StringBuilder();
        // the first frame is seen where CSS animations are not (a PNG, a viewer without them)
        sb.append(".f{visibility:hidden;animation:globe-spin ").append(n2(seconds)).append("s step-end infinite}")
            .append(".f0{visibility:visible}@keyframes globe-spin{0%{visibility:visible}")
            .append(String.format(Locale.ROOT, "%.4f", 100.0 / frames)).append("%{visibility:hidden}100%{visibility:hidden}}");
        for (int i = 1; i < frames; i++) {
            sb.append(".f").append(i).append("{animation-delay:").append(Math.round(1000 * seconds * i / frames)).append("ms}");
        }
        return sb.append("@media (prefers-reduced-motion:reduce){.f{animation:none}.f0{visibility:visible}}").toString();
    }

    /** the lines of a path with relative steps: a third shorter; every point is still exact to 0.1 */
    private static String compact(String d) {
        StringBuilder sb = new StringBuilder(d.length());
        long x = 0;
        long y = 0;
        boolean line = false;
        for (int i = 0; i < d.length(); ) {
            char command = d.charAt(i++);
            int end = i;
            while (end < d.length() && "MLCZ".indexOf(d.charAt(end)) < 0) {
                end++;
            }
            if (command == 'Z') {
                sb.append('Z');
                line = false;
                continue;
            }
            String[] v = d.substring(i, end).split(" ");
            long x1 = Math.round(Double.parseDouble(v[v.length - 2]) * 10);
            long y1 = Math.round(Double.parseDouble(v[v.length - 1]) * 10);
            if (command == 'L') {
                String dx = tenth(x1 - x);
                String dy = tenth(y1 - y);
                sb.append(line ? dx.startsWith("-") ? "" : " " : "l").append(dx).append(dy.startsWith("-") ? "" : " ").append(dy);
            } else {
                sb.append(command).append(d, i, end);
            }
            line = command == 'L';
            x = x1;
            y = y1;
            i = end;
        }
        return sb.toString();
    }

    private static String tenth(long v) {
        String s = n(v / 10.0);
        return s.startsWith("0.") ? s.substring(1) : s.startsWith("-0.") ? "-" + s.substring(2) : s;
    }

    /**
     * @return the globe as a PNG picture: {@link #svg()} drawn by {@link SvgRaster}, 2 pixels per unit
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    @Override
    public String toString() {
        return "The Earth from above " + degrees(latitude, "N", "S") + ", " + degrees(longitude, "E", "W");
    }

    private static String degrees(double value, String plus, String minus) {
        return n(Math.abs(value)) + "°" + (value == 0 ? "" : value > 0 ? plus : minus);
    }

    private static String name(Level level) {
        return level.name().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------------------------------- drawing ---

    /** for tests: where a place is on the picture, and how near it is (negative: on the far side) */
    double[] pixel(double lat, double lon) {
        double[] p = turn(sphere(lat, lon));
        double scale = size / (2 * half());
        return new double[]{(half() + RADIUS * p[0]) * scale, (half() - RADIUS * p[1]) * scale, p[2]};
    }

    private String css() {
        String[] c = switch (style) {   // ocean, land, coast, grid, edge, tunnels, places, the axis, the zero meridian
            case "paper" -> new String[]{"#f7f0df", "#dcc196", "#8a6a3b", "#8a6a3b", "#8a6a3b", "#a8321a", "#3b2a12", "#e9d3a4", "#5b3a8c"};
            case "ink" -> new String[]{"#fff", "#5b7fb5", "#2f558f", "#2f558f", "#2f558f", "#d1490b", "#14294a", "#dbe4f3", "#7b3fa0"};
            default -> new String[]{"#cbe3f6", "#a5cc95", "#5d8f55", "#3f739f", "#3f739f", "#d1490b", "#12304a", "#dfe8ee", "#8e24aa"};
        };
        StringBuilder sb = new StringBuilder();
        sb.append(".sea{fill:").append(c[0]).append(";fill-opacity:").append(n2(1 - transparency)).append('}')
            .append(".land{fill:").append(c[1]).append(";fill-rule:evenodd;fill-opacity:")
            .append(n2(1 - transparency * (tunnels.isEmpty() ? 0.5 : 0.7)))
            .append(";stroke:").append(c[2]).append(";stroke-width:.8;stroke-linejoin:round}")
            .append(".far{stroke:none;fill-opacity:").append(tunnels.isEmpty() ? ".75" : ".4").append("}")
            .append(".grid{fill:none;stroke:").append(c[3]).append(";stroke-opacity:").append(opacity(.4)).append(";stroke-width:.7}")
            .append(".back{stroke-opacity:").append(opacity(.25)).append("}")
            .append(".shade{fill:").append(c[4]).append(";fill-opacity:.07}")
            .append(".edge{fill:none;stroke:").append(c[4]).append(";stroke-width:1.2}")
            .append(".land,.grid,.edge{vector-effect:non-scaling-stroke}")
            .append(".bare{stroke:none}.fine{stroke-opacity:").append(opacity(.2)).append("}");
        if (orbit) {
            sb.append(".night{fill:#0a1430;fill-opacity:.065}.all{fill-opacity:.45}");
        }
        if (!tunnels.isEmpty()) {
            sb.append(".tube{fill:none;stroke:").append(c[5]).append(";stroke-linecap:round;stroke-linejoin:round}")
                .append(".case{stroke:#fff}.t0{stroke-width:1.8;stroke-opacity:.75}.t1{stroke-width:2.6}.t2{stroke-width:3.6}")
                .append(".c0{stroke-width:3.2;stroke-opacity:.6}.c1{stroke-width:4.4}.c2{stroke-width:5.6}")
                .append(".thick{stroke-width:34}.thin{stroke-width:20}.solid{fill-opacity:1}");
        }
        if (lit()) {
            sb.append(".shadow{fill:none;stroke:").append(c[6]).append(";stroke-width:2.4;stroke-opacity:.6;stroke-linecap:round}")
                .append(".dim{stroke-width:1.8;stroke-opacity:.35}.shaft{fill:none;stroke:#e08a00;stroke-width:1.3;stroke-opacity:.9}.deep{stroke-width:1;stroke-opacity:.45}")
                .append(".glow{fill:#ffc933;fill-opacity:.4}.lamp{fill:#ffb300;stroke:#fff;stroke-width:1}");
        }
        if (tropics) {
            sb.append(".circle{fill:none;stroke:").append(c[3]).append(";stroke-width:1.5;stroke-opacity:.8}.dash{stroke-dasharray:6 4;stroke-width:1.3}")
                .append(".beyond{stroke-opacity:.3;stroke-width:1}");
        }
        if (axis) {     // no gradients (SvgRaster has none): the light and the shade are strips along the tube
            sb.append(".wall,.mouth{fill:").append(c[7]).append("}.dusk,.throat{fill:").append(c[6]).append("}.d1{fill-opacity:.13}.d2{fill-opacity:.2}")
                .append(".shine{fill:#fff;fill-opacity:.7}.rim{fill:none}.rim,.mouth{stroke:").append(c[6])
                .append(";stroke-width:.9;stroke-opacity:.8}.glass{opacity:.92}")
                .append(".hole{fill:").append(c[6]).append(";fill-opacity:.3;stroke:").append(c[6]).append(";stroke-width:1.2}")
                .append(".point{fill:").append(zero == null ? c[6] : c[8]).append("}");
        }
        if (zero != null) {
            sb.append(".arc{fill:none;stroke:").append(c[8]).append(";stroke-width:1.6;stroke-opacity:.6;stroke-linecap:round}")
                .append(".behind{stroke-width:1.1;stroke-opacity:.3}.plane{fill:").append(c[8]).append(";fill-opacity:").append(n2(zero.fill()))
                .append("}.cable{fill:none;stroke:").append(c[8]).append(";stroke-width:.8;stroke-opacity:.75}.knot{fill:").append(c[8])
                .append(";stroke:#fff;stroke-width:.8}.hid{fill-opacity:.5;stroke:none}.case{stroke-linecap:butt}");
        }
        if (clock != null) {
            sb.append(".clock{fill:").append(c[6]).append(";stroke:#fff;stroke-width:3;stroke-linejoin:round;paint-order:stroke}");
        }
        if (!places.isEmpty()) {
            sb.append(".dot{fill:").append(c[6]).append(";stroke:#fff;stroke-width:1.5}.pale{fill-opacity:.45;stroke:none}")
                .append(".name{fill:").append(c[6]).append(";stroke:#fff;stroke-width:3;stroke-linejoin:round;paint-order:stroke}");
        }
        if (responsive) {
            sb.append(".level{display:none}.").append(name(Level.of(size))).append("{display:inline}");
            for (Level level : Level.values()) {   // from narrow to wide: the last rule that matches wins
                sb.append("@media (min-width:").append(level.minWidth).append("px){.level{display:none}.")
                    .append(name(level)).append("{display:inline}}");
            }
        }
        return sb.toString();
    }

    private String opacity(double usual) {
        String s = n2(Math.min(1, usual * gridStrength));
        return s.startsWith("0.") ? s.substring(1) : s;
    }

    /** the equator, the tropics and the polar circles on one side of the horizon */
    private String circles(Level level, boolean far) {
        if (!tropics || level.compareTo(Level.MINI) < 0) {
            return "";
        }
        StringBuilder dashed = new StringBuilder();
        for (double lat : new double[]{-66.56, -23.44, 23.44, 66.56}) {
            parallel(dashed, lat, far);
        }
        StringBuilder equator = new StringBuilder();
        parallel(equator, 0, far);
        StringBuilder sb = new StringBuilder();
        path(sb, far ? "circle beyond" : "circle", equator.toString());
        path(sb, far ? "circle dash beyond" : "circle dash", dashed.toString());
        return sb.toString();
    }

    private String picture(Level level) {
        boolean lines = grid > 0 && level.compareTo(Level.FULL) >= 0;
        boolean far = transparency > 0 && level != Level.ICON;
        StringBuilder sb = new StringBuilder();
        boolean icon = level == Level.ICON && !tunnels.isEmpty();
        if (!icon) {
            sb.append(axisEnds(false));
        }
        if (far) {
            path(sb, "land far", land(level, true));
            if (lines) {
                path(sb, "grid back", gridLines(grid, true));
            }
            sb.append(circles(level, true));
            path(sb, "shadow dim", shadow(true));
            sb.append(zeroLine(level, true));
        }
        if (icon) {                      // nothing is seen through an icon
            sb.append(circle("sea solid"));
            path(sb, "land bare solid", land(level, false));
            path(sb, "shade", crescent(0.3));
            return sb.append(tunnels(level)).append(circle("edge")).toString();
        }
        sb.append(circle("sea")).append(inside(level));
        path(sb, level == Level.ICON ? "land bare" : "land", land(level, false));
        if (lines) {
            int fine = grid % 3 == 0 ? grid / 3 : grid / 2;
            if (level == Level.DETAILED && fine >= 5) {
                path(sb, "grid fine", gridLines(fine, false));
            }
            path(sb, "grid", gridLines(grid, false));
        }
        sb.append(circles(level, false));
        path(sb, "shadow", shadow(false));
        return sb.append(zeroLine(level, false)).append(shadeAndEdge(level)).append(axisEnds(true)).append(places(level)).toString();
    }

    private static String circle(String cls) {
        return "<circle class=\"" + cls + "\" cx=\"240\" cy=\"240\" r=\"" + n(RADIUS) + "\"/>\n";
    }

    private String shadeAndEdge(Level level) {
        StringBuilder sb = new StringBuilder();
        if (orbit) {            // the Sun is to the right: night on the left, a soft terminator down the middle
            for (double w : level == Level.ICON ? new double[]{0} : new double[]{0.16, 0.11, 0.07, 0.03, -0.01, -0.05, -0.1, -0.16, -0.24}) {
                StringBuilder half = new StringBuilder();
                arc(half, new double[3], new double[]{1, 0, 0}, new double[]{0, 1, 0}, Math.PI / 2, 3 * Math.PI / 2, true);
                arc(half, new double[3], new double[]{w, 0, 0}, new double[]{0, 1, 0}, 3 * Math.PI / 2, 5 * Math.PI / 2, false);
                path(sb, level == Level.ICON ? "night all" : "night", half.append('Z').toString());
            }
            return sb.append(circle("edge")).toString();
        }
        if (clock != null) {    // the light is behind us: only the edge is darker, on all sides
            for (double inner : new double[]{0.98, 0.93, 0.85}) {
                StringBuilder ring = new StringBuilder();
                arc(ring, new double[3], new double[]{1, 0, 0}, new double[]{0, 1, 0}, 0, 2 * Math.PI, true);
                arc(ring.append('Z'), new double[3], new double[]{inner, 0, 0}, new double[]{0, inner, 0}, 2 * Math.PI, 0, true);
                path(sb, "shade", ring.append('Z').toString());
            }
            return sb.append(circle("edge")).toString();
        }
        for (double shift : level == Level.ICON ? new double[]{0.3} : new double[]{0.12, 0.26, 0.42}) {
            path(sb, "shade", crescent(shift));
        }
        return sb.append(circle("edge")).toString();
    }

    // ----------------------------------------------------------------------------------- the frame, the axis, the clock ---

    /** half of the width of what is seen, in units of the drawing */
    private double half() {
        return BOX / 2 * (axis || clock != null ? 1.1 : 1) / focal;
    }

    private String viewBox() {
        double half = half();
        return n(BOX / 2 - half) + " " + n(BOX / 2 - half) + " " + n(2 * half) + " " + n(2 * half);
    }

    /** the tube of the axis, the radius of the Earth is 1: how far it goes from the center, its radius, that of a point on it */
    private static final double AXIS = 1.12;
    private static final double TUBE = 0.012;
    private static final double POINT = 0.0068;
    /** the height where the tube comes out of the Earth */
    private static final double OUTSIDE = Math.sqrt(1 - TUBE * TUBE);
    /** the hole around the tube at a pole, and how far from the pole the grid stops, degrees */
    private static final double HOLE = 1.7;
    private static final double GRID_HOLE = 3;
    /** where the zero meridian has a dot, and the tube a point: the polar circles, the tropics and the equator */
    private static final double[] MARKS = {-66.56, -23.44, 0, 23.44, 66.56};

    /** the wall of the tube, painted from the first strip to the last one: the light comes from the upper left */
    private static final List<Strip> WALL = List.of(new Strip("wall", -90, 90), new Strip("dusk d1", 5, 90), new Strip("dusk d1", 30, 90),
        new Strip("dusk d2", 50, 90), new Strip("dusk d2", 68, 90), new Strip("dusk d1", -90, -68), new Strip("shine", -52, -22),
        new Strip("rim", -90, 90));

    /** how long the axis is on the picture; 0: we look along it */
    private static double flat(double[] north) {
        return Math.hypot(north[0], north[1]);
    }

    /** a point at a height on the axis and at a distance from it; the angle is 0 on the line nearest to us, 90 on the right */
    private double[] around(double height, double radius, double angle) {
        double[] north = turn(0, 1, 0);
        double flat = flat(north);
        double[] side = flat < 1e-9 ? new double[]{1, 0, 0} : new double[]{north[1] / flat, -north[0] / flat, 0};
        double[] face = flat < 1e-9 ? new double[]{0, 1, 0}
            : new double[]{-north[0] * north[2] / flat, -north[1] * north[2] / flat, flat};
        double p = radius * Math.sin(Math.toRadians(angle));
        double q = radius * Math.cos(Math.toRadians(angle));
        double[] point = new double[3];
        for (int i = 0; i < 3; i++) {
            point[i] = height * north[i] + p * side[i] + q * face[i];
        }
        return point;
    }

    private void around(StringBuilder sb, double height, double radius, double from, double to, int steps) {
        for (int i = 0; i <= steps; i++) {
            double[] p = around(height, radius, from + (to - from) * i / steps);
            xy(sb.append(sb.isEmpty() ? 'M' : 'L'), p[0], p[1]);
        }
    }

    private String outline(Strip strip, double bottom, double top) {
        StringBuilder d = new StringBuilder();
        around(d, bottom, TUBE, strip.left(), strip.right(), 6);
        around(d, top, TUBE, strip.right(), strip.left(), 6);
        return d.append('Z').toString();
    }

    /** the ends of the tube outside the Earth: those on our side, or those behind it, which are drawn before all the rest */
    private String axisEnds(boolean near) {
        StringBuilder sb = new StringBuilder();
        for (int pole = -1; axis && pole <= 1; pole += 2) {
            double z = turn(0, pole, 0)[2];
            StringBuilder hole = new StringBuilder();
            parallel(hole, pole * (90 - HOLE), !near);
            path(sb, near ? "axis hole" : "axis hole glass", hole.toString());
            if (z >= -1e-9 != near) {
                continue;
            }
            for (Strip strip : WALL) {
                path(sb, "axis " + strip.cls(), outline(strip, pole * OUTSIDE, pole * AXIS));
            }
            if (z > 1e-6) {       // we look into the tube
                StringBuilder mouth = new StringBuilder();
                around(mouth, pole * AXIS, TUBE, 0, 345, 23);
                path(sb, "axis mouth", mouth.append('Z').toString());
                StringBuilder throat = new StringBuilder();
                around(throat, pole * AXIS, 0.68 * TUBE, 0, 345, 23);
                path(sb, "axis throat", throat.append('Z').toString());
            }
        }
        return sb.toString();
    }

    private boolean tubeSeen() {
        return axis && transparency > 0;
    }

    /** the tube and its points inside the Earth, drawn once: every frame of a turning globe has the same tube */
    private String tubeDefs() {
        if (!tubeSeen()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("<defs>\n");
        for (int i = 0; i < WALL.size(); i++) {
            sb.append("<path id=\"w").append(i).append("\" d=\"").append(outline(WALL.get(i), -OUTSIDE, OUTSIDE)).append("\"/>\n");
        }
        double flat = flat(turn(0, 1, 0));
        sb.append("<g id=\"points\">");       // face to face with us, the axis upright
        for (double mark : MARKS) {
            sb.append("<ellipse cx=\"0\" cy=\"").append(n(-RADIUS * flat * Math.sin(Math.toRadians(mark)))).append("\" rx=\"")
                .append(n2(RADIUS * POINT)).append("\" ry=\"").append(n2(RADIUS * POINT * flat)).append("\"/>");
        }
        return sb.append("</g>\n</defs>\n").toString();
    }

    private String tube() {
        // the classes are on <use>: inside it a browser does not see the id of the picture, which every rule of SvgScope begins with
        StringBuilder sb = new StringBuilder("<g class=\"glass\">");
        for (int i = 0; i < WALL.size(); i++) {
            sb.append("<use class=\"axis ").append(WALL.get(i).cls()).append("\" href=\"#w").append(i).append("\"/>");
        }
        return sb.append("</g>\n").toString();
    }

    /** the points of the tube, moved and narrowed as the wall turns; nothing when they are behind it */
    private String points() {
        double[] north = turn(0, 1, 0);
        double[] zeroSide = turn(0, 0, 1);
        double flat = flat(north);
        if (flat < 1e-3 || zeroSide[2] / flat < 0.06) {
            return "";
        }
        double sin = (zeroSide[0] * north[1] - zeroSide[1] * north[0]) / flat;
        double cos = Math.min(1, zeroSide[2] / flat);
        return "<use class=\"axis point\" href=\"#points\" transform=\"translate(240 240) rotate("
            + n(Math.toDegrees(Math.atan2(north[0], north[1]))) + ") translate(" + n(RADIUS * TUBE * sin) + " "
            + n(RADIUS * TUBE * cos * north[2]) + ") scale(" + n2(cos) + " 1)\"/>\n";
    }

    // --------------------------------------------------------------------------------------- the zero meridian ---

    /** a place on the zero meridian (side 1) or on that of 180 degrees (side -1) */
    private double[] onZero(int side, double lat) {
        double f = Math.toRadians(lat);
        return turn(0, Math.sin(f), side * Math.cos(f));
    }

    /** the line of the zero meridian on the surface and the dots on it, on one side of the horizon */
    private String zeroLine(Level level, boolean far) {
        if (zero == null || level == Level.ICON) {
            return "";
        }
        StringBuilder d = new StringBuilder();
        List<long[]> dashes = new ArrayList<>();
        for (int side = 1; side >= (zero.circle() ? -1 : 1); side -= 2) {
            double end = Math.toRadians(90 - HOLE);
            if (!zero.dashed()) {
                circle(d, new double[3], turn(0, 0, side), turn(0, 1, 0), -end, end, far);
            }
            // the dashes lie on the Earth, every 6 degrees: they turn with it and do not run along the line
            for (int lat = -84; zero.dashed() && lat < 84; lat += 6) {
                double[] a = onZero(side, lat + 1.4);
                double[] b = onZero(side, lat + 4.6);
                if (a[2] + b[2] < 0 == far) {
                    dashes.add(stroke(a, b));
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        path(sb, far ? "zero arc behind" : "zero arc", d + strokes(dashes));
        for (double mark : MARKS) {
            double[] p = onZero(1, mark);
            if (p[2] < 0 == far) {
                sb.append("<circle class=\"zero knot").append(far ? " hid" : "").append("\" cx=\"").append(n(BOX / 2 + RADIUS * p[0]))
                    .append("\" cy=\"").append(n(BOX / 2 - RADIUS * p[1])).append("\" r=\"").append(far ? "1.6" : "2.2").append("\"/>\n");
            }
        }
        return sb.toString();
    }

    /** the half of the plane of the zero meridian on one side of the axis, and the cables in it */
    private String zeroPlane(int side, Level level) {
        if (zero == null || level == Level.ICON || side < 0 && !zero.circle()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (zero.fill() > 0) {
            StringBuilder d = new StringBuilder();
            double end = Math.asin(OUTSIDE);
            arc(d, new double[3], turn(0, 0, side), turn(0, 1, 0), -end, end, true);
            path(sb, "zero plane", d.append('Z').toString());
        }
        if (axis && side > 0) {
            path(sb, "zero cable", strokes(Arrays.stream(MARKS)
                .mapToObj(mark -> stroke(turn(0, Math.sin(Math.toRadians(mark)), TUBE), onZero(1, mark))).toList()));
        }
        return sb.toString();
    }

    private static long[] stroke(double[] a, double[] b) {
        return new long[]{Math.round(10 * RADIUS * a[0]), Math.round(-10 * RADIUS * a[1]),
            Math.round(10 * RADIUS * b[0]), Math.round(-10 * RADIUS * b[1])};
    }

    // ------------------------------------------------------------------------------------- inside the Earth ---

    /** is there anything the tunnels may go in front of or behind? */
    private boolean sorted(Level level) {
        return level != Level.ICON && (axis || zero != null);
    }

    /**
     * All that is inside the Earth, from the far things to the near ones. The plane of the zero meridian cuts the tunnels, and
     * the tube is in that plane; so what is on the far side of the plane, the plane itself and what is on our side of it
     * follow one another, once behind the tube and once in front of it, see {@link #order}.
     */
    private String inside(Level level) {
        if (transparency == 0) {
            return "";
        }
        if (!sorted(level)) {
            return rays(true) + (tubeSeen() ? tube() : "") + rays(false) + tunnels(level);
        }
        List<Section> sections = sections();
        boolean inFront = turn(0, 0, 1)[2] > 0;     // is the zero meridian on our side of the tube?
        StringBuilder sb = new StringBuilder(farPlaces());
        for (int order = 0; order < 4; order++) {
            sb.append(rays(order)).append(tunnels(sections, order));
            if (order == 0) {
                sb.append(zeroPlane(inFront ? -1 : 1, level));
            } else if (order == 1) {
                sb.append(tubeSeen() ? tube() : "").append(lamp()).append(axis ? points() : "");
            } else if (order == 2) {
                sb.append(zeroPlane(inFront ? 1 : -1, level));
            }
        }
        return sb.toString();
    }

    /**
     * Where a straight line inside the Earth (its ends turned to us) is drawn: 0 and 1 before the tube, 2 and 3 after it; 0
     * and 2 are on the far side of the plane of the zero meridian, 1 and 3 on our side. It must not cross that plane.
     */
    private int order(double[] a, double[] b) {
        double[] east = turn(1, 0, 0);
        boolean near = (dot(a, east) + dot(b, east)) * (east[2] < 0 ? -1 : 1) > 0;
        boolean inFront = near;
        if (axis) {
            double[] north = turn(0, 1, 0);
            double flat = Math.max(1e-9, flat(north));
            double sideA = (a[0] * north[1] - a[1] * north[0]) / flat;
            double sideB = (b[0] * north[1] - b[1] * north[0]) / flat;
            // where it covers the tube, or is covered by it, only the tube decides
            if (zero == null || sideA * sideB <= 0 || Math.min(Math.abs(sideA), Math.abs(sideB)) < 1.2 * TUBE) {
                inFront = !behindAxis(a, b);
            }
        }
        return (inFront ? 2 : 0) + (near ? 1 : 0);
    }

    /** the tunnels, cut by the plane of the zero meridian where it is drawn */
    private List<Section> sections() {
        List<Section> sections = new ArrayList<>();
        for (Tunnel tunnel : tunnels) {
            double[] from = tunnel.from();
            double[] to = tunnel.to();
            double[] a = turn(from);
            double[] b = turn(to);
            int layer = layer(a, b);
            if (zero != null && from[0] * to[0] < -1e-12) {
                double t = from[0] / (from[0] - to[0]);
                double[] cut = turn(0, from[1] + t * (to[1] - from[1]), from[2] + t * (to[2] - from[2]));
                sections.add(new Section(a, cut, layer, order(a, cut)));
                sections.add(new Section(cut, b, layer, order(cut, b)));
            } else {
                sections.add(new Section(a, b, layer, order(a, b)));
            }
        }
        return sections;
    }

    private static String tunnels(List<Section> sections, int order) {
        StringBuilder[] layers = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        for (Section section : sections) {
            if (section.order() == order) {
                line(layers[section.layer()], section.from(), section.to());
            }
        }
        return tubes(layers);
    }

    /** is a tunnel (its ends turned to us) behind the axis, where it crosses it on the picture or comes nearest to it? */
    private boolean behindAxis(double[] a, double[] b) {
        double[] north = turn(0, 1, 0);
        double sideA = a[0] * north[1] - a[1] * north[0];
        double sideB = b[0] * north[1] - b[1] * north[0];
        double t = sideA * sideB < 0 ? sideA / (sideA - sideB) : Math.abs(sideA) < Math.abs(sideB) ? 0 : 1;
        double x = a[0] + t * (b[0] - a[0]);
        double y = a[1] + t * (b[1] - a[1]);
        double seen = Math.max(1e-9, north[0] * north[0] + north[1] * north[1]);    // 0: we look along the axis
        double along = Math.clamp((x * north[0] + y * north[1]) / seen, -1, 1);
        return a[2] + t * (b[2] - a[2]) < along * north[2];
    }

    private static final String CLOCK = "0123456789:-";

    private static LaTeX glyph(String text) {
        return LaTeX.text(text).size(17);
    }

    /** the digits of the date and the time, drawn once like the names of the places */
    private String glyphs() {
        if (clock == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder("<defs>\n");
        for (int i = 0; i < CLOCK.length(); i++) {
            sb.append("<g id=\"c").append(i).append("\">").append(glyph(CLOCK.substring(i, i + 1)).paths(0, 0)).append("</g>\n");
        }
        return sb.append("</defs>\n").toString();
    }

    /** a text of digits in the lower left corner, one unit of it a pixel of a picture 480 wide at any focal length */
    private String written(String text, double line, String after) {
        double scale = half() / (BOX / 2);
        double digit = glyph("0").width();
        StringBuilder sb = new StringBuilder("<g class=\"clock\" transform=\"translate(").append(n(BOX / 2 - half() + 10 * scale))
            .append(' ').append(n(BOX / 2 + half() - line * scale)).append(") scale(").append(shortest(Math.round(scale * 1000) / 1000.0))
            .append(")\">");
        double x = 0;
        for (char c : text.toCharArray()) {        // every digit is as wide as 0: the text does not tremble
            double width = glyph(String.valueOf(c)).width();
            double step = Character.isDigit(c) ? digit : width + 2;
            sb.append("<use href=\"#c").append(CLOCK.indexOf(c)).append("\" x=\"").append(n(x + (step - width) / 2)).append("\"/>");
            x += step;
        }
        if (!after.isEmpty()) {
            sb.append(glyph(after).paths(x + 5, 0));
        }
        return sb.append("</g>\n").toString();
    }

    private String date() {
        return clock == null ? "" : written(clock.toLocalDate().toString(), 34, "")
            + written("", 12, "UTC").replace("translate(" + n(BOX / 2 - half() + 10 * half() / (BOX / 2)),
                "translate(" + n(BOX / 2 - half() + (14 + 4 * glyph("0").width() + glyph(":").width()) * half() / (BOX / 2)));
    }

    private String time(LocalDateTime at) {
        return at == null ? "" : written(String.format(Locale.ROOT, "%02d:%02d", at.getHour(), at.getMinute()), 12, "");
    }

    /** the tunnels in three layers, from the far ones to the near ones: thicker, and with a white edge over the others */
    private String tunnels(Level level) {
        if (tunnels.isEmpty() || transparency == 0) {
            return "";
        }
        if (level == Level.ICON) {       // only the near ones, thick
            StringBuilder d = new StringBuilder();
            for (Tunnel tunnel : tunnels) {
                double[] a = turn(tunnel.from());
                double[] b = turn(tunnel.to());
                if (a[2] + b[2] > 0) {
                    line(d, a, b);
                }
            }
            StringBuilder sb = new StringBuilder();
            path(sb, "tube case thick", d.toString());
            path(sb, "tube thin", d.toString());
            return sb.toString();
        }
        StringBuilder[] layers = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        for (Tunnel tunnel : tunnels) {
            double[] a = turn(tunnel.from());
            double[] b = turn(tunnel.to());
            line(layers[layer(a, b)], a, b);
        }
        return tubes(layers);
    }

    private static int layer(double[] a, double[] b) {
        double z = (a[2] + b[2]) / 2;
        return z < -0.2 ? 0 : z < 0.3 ? 1 : 2;
    }

    private static void line(StringBuilder sb, double[] a, double[] b) {
        xy(sb.append('M'), a[0], a[1]);
        xy(sb.append('L'), b[0], b[1]);
    }

    private static String tubes(StringBuilder[] layers) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < layers.length; i++) {
            path(sb, "tube case c" + i, layers[i].toString());
            path(sb, "tube t" + i, layers[i].toString());
        }
        return sb.toString();
    }

    /** the ends of a tunnel as the light throws them on the surface; {@code null} for a tunnel through the center */
    private double[][] thrown(Tunnel tunnel) {
        double[] a = turn(tunnel.from());
        double[] b = turn(tunnel.to());
        double ra = Math.sqrt(dot(a, a));
        double rb = Math.sqrt(dot(b, b));
        if (ra < 1e-6 || rb < 1e-6) {
            return null;
        }
        for (int i = 0; i < 3; i++) {
            a[i] /= ra;
            b[i] /= rb;
        }
        double cos = dot(a, b);
        double sin = Math.sqrt(Math.max(0, 1 - cos * cos));
        if (sin < 1e-6) {
            return null;
        }
        double[] side = new double[3];   // at a right angle to a, towards b
        for (int i = 0; i < 3; i++) {
            side[i] = (b[i] - cos * a[i]) / sin;
        }
        return new double[][]{a, side, {Math.atan2(sin, cos)}, b};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private boolean lit() {
        return shadows && transparency > 0 && !tunnels.isEmpty();
    }

    private String shadow(boolean far) {
        StringBuilder sb = new StringBuilder();
        if (lit()) {
            for (Tunnel tunnel : tunnels) {
                double[][] t = thrown(tunnel);
                if (t != null) {
                    circle(sb, new double[3], t[0], t[1], 0, t[2][0], far);
                }
            }
        }
        return sb.toString();
    }

    /** the shafts from the tunnels to their shadows, every one points at the light: where it begins and where it ends */
    private List<double[][]> shafts() {
        List<double[][]> lines = new ArrayList<>();
        for (Tunnel tunnel : lit() && shafts > 0 ? tunnels : List.<Tunnel>of()) {
            double[][] t = thrown(tunnel);
            if (t == null) {
                continue;
            }
            double[] a = turn(tunnel.from());
            double[] b = turn(tunnel.to());
            double ra = Math.sqrt(dot(a, a));
            double rb = Math.sqrt(dot(b, b));
            double whole = t[2][0];
            int n = Math.max(1, (int) Math.round(Math.toDegrees(whole) / shafts));
            for (int i = 0; i <= n; i++) {
                double angle = whole * i / n;
                // the tunnel crosses the ray at this angle at the depth r (the area of a triangle in two ways)
                double r = ra * rb * Math.sin(whole) / (ra * Math.sin(angle) + rb * Math.sin(whole - angle));
                double[] up = new double[3];
                double[] down = new double[3];
                for (int k = 0; k < 3; k++) {
                    up[k] = t[0][k] * Math.cos(angle) + t[1][k] * Math.sin(angle);
                    down[k] = up[k] * r;
                }
                if (1 - r > 0.004) {
                    lines.add(new double[][]{down, up});
                }
            }
        }
        return lines;
    }

    /** the shafts on the far side, or the light and the shafts on our side */
    private String rays(boolean far) {
        StringBuilder sb = new StringBuilder(far ? "" : lamp());
        path(sb, far ? "shaft deep" : "shaft", strokes(shafts().stream().filter(line -> line[1][2] < 0 == far)
            .map(line -> stroke(line[0], line[1])).toList()));
        return sb.toString();
    }

    /** the shafts of one step of {@link #inside(Level)} */
    private String rays(int order) {
        List<double[][]> lines = shafts().stream().filter(line -> order(line[0], line[1]) == order).toList();
        StringBuilder sb = new StringBuilder();
        path(sb, "shaft deep", strokes(lines.stream().filter(line -> line[1][2] < 0).map(line -> stroke(line[0], line[1])).toList()));
        path(sb, "shaft", strokes(lines.stream().filter(line -> line[1][2] >= 0).map(line -> stroke(line[0], line[1])).toList()));
        return sb.toString();
    }

    private String lamp() {
        return !lit() ? "" : "<circle class=\"glow\" cx=\"240\" cy=\"240\" r=\"11\"/>\n"
            + "<circle class=\"lamp\" cx=\"240\" cy=\"240\" r=\"5\"/>\n";
    }

    /** short lines x1, y1, x2, y2 in tenths from the center of the picture, each written from the end of the one before */
    private static String strokes(List<long[]> lines) {
        StringBuilder sb = new StringBuilder();
        long x = Math.round(-10 * BOX / 2);
        long y = x;
        for (long[] line : lines) {
            if (line[0] == line[2] && line[1] == line[3]) {
                continue;
            }
            step(sb.append(sb.isEmpty() ? 'M' : 'm'), line[0] - x, line[1] - y);
            step(sb.append('l'), line[2] - line[0], line[3] - line[1]);
            x = line[2];
            y = line[3];
        }
        return sb.toString();
    }

    private static void step(StringBuilder sb, long dx, long dy) {
        String second = tenth(dy);
        sb.append(tenth(dx)).append(second.startsWith("-") ? "" : " ").append(second);
    }

    /** the names of the places, drawn once: {@link #places(Level)} only puts them where they are now */
    private String labels() {
        if (places.isEmpty()) {
            return glyphs();
        }
        StringBuilder sb = new StringBuilder(glyphs()).append("<defs>\n");
        for (int i = 0; i < places.size(); i++) {
            sb.append("<g id=\"p").append(i).append("\">").append(label(i).paths(0, 5)).append("</g>\n");
        }
        return sb.append("</defs>\n").toString();
    }

    private LaTeX label(int i) {
        return LaTeX.text(places.get(i).name()).size(15).bold();
    }

    /** the places on the far side of a glass globe */
    private String farPlaces() {
        StringBuilder sb = new StringBuilder();
        for (Place place : places) {
            double[] p = turn(place.xyz());
            if (p[2] < 0) {
                dot(sb, p);
            }
        }
        return sb.toString();
    }

    private static void dot(StringBuilder sb, double[] p) {
        boolean pale = p[2] < 0;
        sb.append("<circle class=\"dot").append(pale ? " pale" : "").append("\" cx=\"").append(n(BOX / 2 + RADIUS * p[0]))
            .append("\" cy=\"").append(n(BOX / 2 - RADIUS * p[1])).append("\" r=\"").append(pale ? "3" : "4.5").append("\"/>\n");
    }

    private String places(Level level) {
        StringBuilder sb = new StringBuilder();
        StringBuilder names = new StringBuilder();
        List<double[]> taken = new ArrayList<>();   // left, right and the middle line of the names drawn already
        List<Integer> nearFirst = IntStream.range(0, places.size()).boxed()
            .sorted(Comparator.comparingDouble(i -> -turn(places.get(i).xyz())[2])).toList();
        for (int i : nearFirst) {
            double[] p = turn(places.get(i).xyz());
            boolean pale = p[2] < 0;
            if (pale && (transparency == 0 || sorted(level))) {      // sorted: they are behind all the rest already
                continue;
            }
            double x = BOX / 2 + RADIUS * p[0];
            double y = BOX / 2 - RADIUS * p[1];
            dot(sb, p);
            if (pale || level.compareTo(Level.FULL) < 0) {
                continue;
            }
            double width = label(i).width();
            double left = x + 8 + width > Math.max(BOX, BOX / 2 + half()) - 2 ? x - 8 - width : x + 8;
            if (taken.stream().noneMatch(t -> left < t[1] && t[0] < left + width && Math.abs(y - t[2]) < 14)) {
                taken.add(new double[]{left, left + width, y});
                names.append("<use class=\"name\" href=\"#p").append(i).append("\" x=\"").append(n(left)).append("\" y=\"")
                    .append(n(y)).append("\"/>\n");
            }
        }
        return sb.append(names).toString();
    }

    private static void path(StringBuilder sb, String cls, String d) {
        if (!d.isEmpty()) {
            sb.append("<path class=\"").append(cls).append("\" d=\"").append(d).append("\"/>\n");
        }
    }

    /** the shadow on the side away from the light, which comes from the upper left */
    private static String crescent(double shift) {
        double light = Math.toRadians(135);
        double phi = Math.acos(shift / 2);
        double[] none = {0, 0, 0};
        double[] a = {1, 0, 0};
        double[] b = {0, 1, 0};
        double[] moved = {shift * Math.cos(light), shift * Math.sin(light), 0};
        StringBuilder sb = new StringBuilder();
        arc(sb, none, a, b, light + phi, light + 2 * Math.PI - phi, true);
        arc(sb, moved, a, b, light + Math.PI + phi, light + Math.PI - phi, false);
        return sb.append('Z').toString();
    }

    // --------------------------------------------------------------------------------------------- the grid ---

    private String gridLines(int step, boolean far) {
        return parallels(step, far) + meridians(step, far);
    }

    private String parallels(int step, boolean far) {
        StringBuilder sb = new StringBuilder();
        for (int lat = -90 + step; lat < 90; lat += step) {
            parallel(sb, lat, far);
        }
        return sb.toString();
    }

    private void parallel(StringBuilder sb, double lat, boolean far) {
        double r = Math.cos(Math.toRadians(lat));
        double h = Math.sin(Math.toRadians(lat));
        circle(sb, turn(0, h, 0), turn(r, 0, 0), turn(0, 0, r), 0, 2 * Math.PI, far);
    }

    private String meridians(int step, boolean far) {
        StringBuilder sb = new StringBuilder();
        // all the meridians meet at the poles: most of them stop before, or at the hole of the axis
        double end = Math.toRadians(90 - (axis ? GRID_HOLE : step));
        for (int lon = 0; lon < 360; lon += step) {
            double t = Math.toRadians(lon);
            double to = !moving && !axis && lon % 90 == 0 ? Math.PI / 2 : end;
            circle(sb, new double[3], turn(Math.sin(t), 0, Math.cos(t)), turn(0, 1, 0), -to, to, far);
        }
        return sb.toString();
    }

    /** the part of the circle {@code c + a cos t + b sin t}, t from {@code from} to {@code to}, on one side of the horizon */
    private static void circle(StringBuilder sb, double[] c, double[] a, double[] b, double from, double to, boolean far) {
        double sign = far ? -1 : 1;
        double amplitude = Math.hypot(a[2], b[2]);
        double level = -sign * c[2];
        if (amplitude < 1e-9 || Math.abs(level) >= amplitude) {   // it does not cross the horizon
            if (level <= 0) {
                arc(sb, c, a, b, from, to, true);
            }
            return;
        }
        double middle = Math.atan2(sign * b[2], sign * a[2]);
        double half = Math.acos(level / amplitude);
        for (int k = -1; k <= 1; k++) {
            double t0 = Math.max(from, middle - half + 2 * Math.PI * k);
            double t1 = Math.min(to, middle + half + 2 * Math.PI * k);
            if (t1 - t0 > 1e-6) {
                arc(sb, c, a, b, t0, t1, true);
            }
        }
    }

    /** an arc in space as cubic Bézier curves; their control points are projected like any other point */
    private static void arc(StringBuilder sb, double[] c, double[] a, double[] b, double from, double to, boolean move) {
        int n = Math.max(1, (int) Math.ceil(Math.abs(to - from) / (Math.PI / 4) - 1e-9));
        double dt = (to - from) / n;
        double k = 4.0 / 3 * Math.tan(dt / 4);
        if (move) {
            sb.append('M');
            point(sb, c, a, b, from, 0);
        }
        for (int i = 0; i < n; i++) {
            double t = from + i * dt;
            sb.append('C');
            point(sb, c, a, b, t, k);
            sb.append(' ');
            point(sb, c, a, b, t + dt, -k);
            sb.append(' ');
            point(sb, c, a, b, t + dt, 0);
        }
    }

    /** the point of the circle at t, moved by {@code k} along the tangent */
    private static void point(StringBuilder sb, double[] c, double[] a, double[] b, double t, double k) {
        double p = Math.cos(t) - k * Math.sin(t);
        double q = Math.sin(t) + k * Math.cos(t);
        xy(sb, c[0] + a[0] * p + b[0] * q, c[1] + a[1] * p + b[1] * q);
    }

    private static void xy(StringBuilder sb, double x, double y) {
        sb.append(n(BOX / 2 + RADIUS * x)).append(' ').append(n(BOX / 2 - RADIUS * y));
    }

    /** a place on the sphere of radius 1: x to 90° E, y to the north pole, z to 0° N 0° E */
    private static double[] sphere(double lat, double lon) {
        double f = Math.toRadians(lat);
        double l = Math.toRadians(lon);
        return new double[]{Math.cos(f) * Math.sin(l), Math.sin(f), Math.cos(f) * Math.cos(l)};
    }

    private double[] turn(double[] p) {
        return turn(p[0], p[1], p[2]);
    }

    /** a point of the globe (x to 90° E, y to the north pole, z to 0° N 0° E), turned so that the center looks at us */
    private double[] turn(double x, double y, double z) {
        double lon = Math.toRadians(longitude);
        double lat = Math.toRadians(latitude);
        double x1 = x * Math.cos(lon) - z * Math.sin(lon);
        double z1 = x * Math.sin(lon) + z * Math.cos(lon);
double y1 = y * Math.cos(lat) - z1 * Math.sin(lat);
        double z2 = y * Math.sin(lat) + z1 * Math.cos(lat);
        double lean = Math.toRadians(tilt);
        return new double[]{x1 * Math.cos(lean) + y1 * Math.sin(lean), y1 * Math.cos(lean) - x1 * Math.sin(lean), z2};
    }

    // --------------------------------------------------------------------------------------------- the land ---

    /** a piece of a coast on one side of the horizon, from the edge of the globe to its edge */
    private record Piece(List<double[]> points, double start, double end) {
    }

    /**
     * The land on one side of the horizon. The coasts have the land on their right; so where one goes behind the horizon,
     * the land goes on clockwise along the edge of the globe, up to the next coast that comes out from behind it.
     */
    private String land(Level level, boolean far) {
        // the coasts of a moving globe are simple already, the same in every frame: here they would tremble
        double tolerance = (moving ? 0.25 : level.tolerance) / RADIUS;
        double island = moving ? 0 : level.island;
        StringBuilder sb = new StringBuilder();
        List<Piece> pieces = new ArrayList<>();
        for (double[] ring : far ? back : near) {
            int n = ring.length / 3;
            double[][] p = new double[n][];
            int hidden = -1;
            for (int i = 0; i < n; i++) {
                int k = far ? n - 1 - i : i;   // seen from inside, a coast runs the other way round
                p[i] = turn(ring[3 * k], ring[3 * k + 1], ring[3 * k + 2]);
                if (far) {
                    p[i][2] = -p[i][2];
                }
                if (p[i][2] < 0) {
                    hidden = i;
                }
            }
            if (hidden < 0) {
                closed(sb, List.of(p), tolerance, island);
                continue;
            }
            List<double[]> run = null;
            for (int i = 1; i <= n; i++) {
                double[] a = p[(hidden + i - 1) % n];
                double[] b = p[(hidden + i) % n];
                if (a[2] < 0 && b[2] >= 0) {
                    run = new ArrayList<>(List.of(horizon(a, b)));
                }
                if (b[2] >= 0) {
                    run.add(b);
                } else if (a[2] >= 0) {
                    run.add(horizon(a, b));
                    pieces.add(new Piece(run, angle(run.getFirst()), angle(run.getLast())));
                }
            }
        }
        while (!pieces.isEmpty()) {
            Piece first = pieces.removeFirst();
            StringBuilder d = new StringBuilder("M");
            List<double[]> outline = new ArrayList<>();
            Piece piece = first;
            while (true) {
                List<double[]> line = simplify(piece.points(), tolerance);
                for (int i = 0; i < line.size(); i++) {
                    if (piece == first && i == 0) {
                        xy(d, line.get(i)[0], line.get(i)[1]);
                    } else if (i > 0) {
                        xy(d.append('L'), line.get(i)[0], line.get(i)[1]);
                    }
                }
                outline.addAll(piece.points());
                double end = piece.end();
                Piece next = pieces.stream().min(Comparator.comparingDouble(q -> clockwise(end, q.start()))).orElse(first);
                if (clockwise(end, first.start()) <= clockwise(end, next.start())) {
                    next = first;
                }
                double turn = clockwise(end, next.start());
                arc(d, new double[3], new double[]{1, 0, 0}, new double[]{0, 1, 0}, end, end - turn, false);
                for (int i = 1; i < 16; i++) {
                    double t = end - turn * i / 16;
                    outline.add(new double[]{Math.cos(t), Math.sin(t)});
                }
                if (next == first) {
                    break;
                }
                pieces.remove(next);
                piece = next;
            }
            if (bigEnough(outline, island)) {
                sb.append(d).append('Z');
            }
        }
        return sb.toString();
    }

    private static double clockwise(double from, double to) {
        double t = (from - to) % (2 * Math.PI);
        return t < 0 ? t + 2 * Math.PI : t;
    }

    private static double angle(double[] p) {
        return Math.atan2(p[1], p[0]);
    }

    /** where the way from a to b crosses the horizon */
    private static double[] horizon(double[] a, double[] b) {
        double t = a[2] / (a[2] - b[2]);
        double x = a[0] + t * (b[0] - a[0]);
        double y = a[1] + t * (b[1] - a[1]);
        double r = Math.hypot(x, y);
        return new double[]{x / r, y / r, 0};
    }

    /** the same coasts with fewer points, without the small islands: simplified on the globe, not on the picture */
    private static List<double[]> simpler(List<double[]> rings, double tolerance, double island) {
        List<double[]> result = new ArrayList<>();
        for (double[] ring : rings) {
            int n = ring.length / 3;
            boolean[] keep = new boolean[n + 1];
            int far = 0;
            for (int i = 1; i < n; i++) {
                if (away(ring, i, 0, 0) > away(ring, far, 0, 0)) {
                    far = i;
                }
            }
            keep[0] = true;
            keep[far] = true;
            keep(ring, 0, far, tolerance / RADIUS, keep);
            keep(ring, far, n, tolerance / RADIUS, keep);
            double[] normal = new double[3];       // twice the area of the ring, as a vector
            for (int i = 0; i < n; i++) {
                int a = 3 * i;
                int b = 3 * ((i + 1) % n);
                for (int k = 0; k < 3; k++) {
                    normal[k] += ring[a + (k + 1) % 3] * ring[b + (k + 2) % 3] - ring[a + (k + 2) % 3] * ring[b + (k + 1) % 3];
                }
            }
            int count = 0;
            for (int i = 0; i < n; i++) {
                count += keep[i] ? 1 : 0;
            }
            if (count < 3 || Math.sqrt(Math.sqrt(dot(normal, normal)) / 2) * RADIUS < island) {
                continue;
            }
            double[] simple = new double[3 * count];
            for (int i = 0, at = 0; i < n; i++) {
                if (keep[i]) {
                    System.arraycopy(ring, 3 * i, simple, 3 * at++, 3);
                }
            }
            result.add(simple);
        }
        return result;
    }

    /** Douglas and Peucker in space, between the points {@code from} and {@code to} of a ring */
    private static void keep(double[] ring, int from, int to, double tolerance, boolean[] keep) {
        double most = tolerance;
        int at = -1;
        for (int i = from + 1; i < to; i++) {
            double away = away(ring, i, from, to);
            if (away > most) {
                most = away;
                at = i;
            }
        }
        if (at >= 0) {
            keep[at] = true;
            keep(ring, from, at, tolerance, keep);
            keep(ring, at, to, tolerance, keep);
        }
    }

    /** how far the point i of a ring is from the line through its points a and b, or from a when they are the same */
    private static double away(double[] ring, int i, int a, int b) {
        int n = ring.length;
        double[] ab = new double[3];
        double[] ai = new double[3];
        for (int k = 0; k < 3; k++) {
            ab[k] = ring[(3 * b + k) % n] - ring[3 * a + k];
            ai[k] = ring[3 * i + k] - ring[3 * a + k];
        }
        double length = dot(ab, ab);
        double t = length < 1e-18 ? 0 : dot(ai, ab) / length;
        return Math.sqrt(Math.max(0, dot(ai, ai) - t * t * length));
    }

    /** a coast that is seen as a whole */
    private static void closed(StringBuilder sb, List<double[]> ring, double tolerance, double island) {
        if (!bigEnough(ring, island)) {
            return;
        }
        int far = 0;   // two halves, from the first point to the one farthest from it and back
        for (int i = 1; i < ring.size(); i++) {
            if (distance(ring.get(i), ring.get(0)) > distance(ring.get(far), ring.get(0))) {
                far = i;
            }
        }
        List<double[]> back = new ArrayList<>(ring.subList(far, ring.size()));
        back.add(ring.get(0));
        List<double[]> points = new ArrayList<>(simplify(ring.subList(0, far + 1), tolerance));
        List<double[]> rest = simplify(back, tolerance);
        points.addAll(rest.subList(1, rest.size() - 1));
        if (points.size() < 3) {
            return;
        }
        for (int i = 0; i < points.size(); i++) {
            xy(sb.append(i == 0 ? 'M' : 'L'), points.get(i)[0], points.get(i)[1]);
        }
        sb.append('Z');
    }

    private static boolean bigEnough(List<double[]> ring, double island) {
        double area = 0;
        for (int i = 0; i < ring.size(); i++) {
            double[] a = ring.get(i);
            double[] b = ring.get((i + 1) % ring.size());
            area += (a[0] * b[1] - b[0] * a[1]) / 2;
        }
        return Math.sqrt(Math.abs(area)) * RADIUS >= island;
    }

    private static double distance(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** Douglas and Peucker: only the points without which the line would move by more than the tolerance */
    private static List<double[]> simplify(List<double[]> line, double tolerance) {
        double[] a = line.getFirst();
        double[] b = line.getLast();
        double length = distance(a, b);
        double most = 0;
        int at = 0;
        for (int i = 1; i < line.size() - 1; i++) {
            double[] p = line.get(i);
            double away = length < 1e-9 ? distance(p, a)
                : Math.abs((b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])) / length;
            if (away > most) {
                most = away;
                at = i;
            }
        }
        if (most <= tolerance) {
            return List.of(a, b);
        }
        List<double[]> result = new ArrayList<>(simplify(line.subList(0, at + 1), tolerance));
        result.removeLast();
        result.addAll(simplify(line.subList(at, line.size()), tolerance));
        return result;
    }

    /** the coasts, read once: a line for each, the steps of longitude and latitude in 1/100 of a degree */
    private static final class Land {

        static final String FILE = "globe/land-110m.txt";
        static final List<double[]> RINGS = read();

        private static List<double[]> read() {
            try (InputStream in = CuGlobe.class.getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IllegalStateException(FILE + " is not on the class path");
                }
                return new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().map(Land::ring).toList();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }

        /** the points on the sphere of radius 1: x to 90° E, y to the north pole, z to 0° N 0° E */
        private static double[] ring(String line) {
            String[] steps = line.strip().split(" ");
            double[] xyz = new double[steps.length / 2 * 3];
            int lon = 0;
            int lat = 0;
            for (int i = 0; i < steps.length / 2; i++) {
                lon += Integer.parseInt(steps[2 * i]);
                lat += Integer.parseInt(steps[2 * i + 1]);
                double l = Math.toRadians(lon / 100.0);
                double f = Math.toRadians(lat / 100.0);
                xyz[3 * i] = Math.cos(f) * Math.sin(l);
                xyz[3 * i + 1] = Math.sin(f);
                xyz[3 * i + 2] = Math.cos(f) * Math.cos(l);
            }
            return xyz;
        }
    }

    /** a number with one decimal at most: 12.3, 12, -0.5 */
    private static String n(double v) {
        return shortest(Math.round(v * 10) / 10.0);
    }

    private static String n2(double v) {
        return shortest(Math.round(v * 100) / 100.0);
    }

    private static String shortest(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
