///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}
//SOURCES GlobeTunnels.java

import org.krmdemo.core.plot.CuGlobe;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The tunnels of GlobeTunnels.java seen from the Sun on four days of a year: the equinoxes and the solstices. Each turning
 * globe is one day, 144 frames of 10 minutes, with the time in UTC; the tube is the axis of the Earth,
 * and the half of a circle that turns with it is the zero meridian.
 * <pre>
 *   jbang examples/jbang/GlobeSeasons.java            # 2027: globe-03-20.svg, -06-21, -09-23, -12-22 and globe-seasons.svg
 *   jbang examples/jbang/GlobeSeasons.java 2028 2     # another year; a lens twice as long
 * </pre>
 * The days are those of 2027; in other years an equinox or a solstice can be a day earlier or later.
 */
public class GlobeSeasons {

    static final String[] DAYS = {"03-20", "06-21", "09-23", "12-22"};

    public static void main(String... args) throws Exception {
        int year = args.length > 0 ? Integer.parseInt(args[0]) : 2027;
        double focal = args.length > 1 ? Double.parseDouble(args[1]) : 1;

        StringBuilder sheet = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"960\" height=\"960\" "
            + "viewBox=\"0 0 960 960\" role=\"img\">\n");
        for (int i = 0; i < DAYS.length; i++) {
            String date = year + "-" + DAYS[i];
            Path out = Path.of("globe-" + DAYS[i] + ".svg");
            Files.writeString(out, globe(date, focal).spin(144, 14.4));
            System.out.println(out.toAbsolutePath());
            sheet.append(globe(date + "T16:00", focal).svg()
                .replaceFirst("<svg ", "<svg x=\"" + i % 2 * 480 + "\" y=\"" + i / 2 * 480 + "\" "));
        }
        Path all = Path.of("globe-seasons.svg");
        Files.writeString(all, sheet.append("</svg>\n"));
        System.out.println(all.toAbsolutePath());
    }

    static CuGlobe globe(String date, double focal) {
        CuGlobe globe = CuGlobe.globe().fromSun(date).rollingTube().zeroMeridian().tropics()
            .grid(15, 1.5).focal(focal).transparent(0.75).coast(3);
        GlobeTunnels.CITIES.forEach(city -> globe.place(city.name(), city.latitude(), city.longitude()));
        return globe.network().shadows();
    }
}
