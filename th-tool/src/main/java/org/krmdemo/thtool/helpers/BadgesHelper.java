package org.krmdemo.thtool.helpers;

import org.krmdemo.badges.Badge;
import org.krmdemo.badges.Badges;
import org.krmdemo.badges.Coverage;
import org.krmdemo.badges.TestSummary;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.nio.file.Path;

/**
 * The badges of {@code core-utils-badges} in th-tool templates, as the variable {@code badges}:
 * {@snippet :
 * [(${badges.coverage('core-utils/build/reports/jacoco/test/jacocoTestReport.xml').svg()})]
 * [(${badges.tests('core-utils/build/test-results/test').markdown()})]
 * [(${badges.mavenCentral('core-utils', '21.30.2').html()})]
 * [(${badges.badge('build', 'passing', 'brightgreen').svg()})]
 * }
 */
public class BadgesHelper {

    /** the name of the variable in templates */
    public static final String VAR_NAME__HELPER = "badges";

    /** the Maven group of this project */
    public static final String GROUP_ID = "io.github.krm-demo";

    /**
     * @param ttCtx th-tool context to register this helper in
     */
    public static void register(ThymeleafToolCtx ttCtx) {
        ttCtx.setVariable(VAR_NAME__HELPER, new BadgesHelper());
    }

    /**
     * @param label   the text on the left
     * @param message the text on the right
     * @param color   a shields.io color name or hex digits
     * @return a badge
     */
    public Badge badge(String label, String message, String color) {
        return new Badge(label, message, color);
    }

    /**
     * @param jacocoXml path of a JaCoCo XML report
     * @return its line coverage as a badge
     */
    public Badge coverage(String jacocoXml) {
        return Badges.coverage(Coverage.fromJacocoXml(Path.of(jacocoXml)));
    }

    /**
     * @param junitXmlDir a directory with JUnit XML reports
     * @return their totals as a badge
     */
    public Badge tests(String junitXmlDir) {
        return Badges.tests(TestSummary.fromJunitXml(Path.of(junitXmlDir)));
    }

    /**
     * @param label   the text on the left
     * @param version a version
     * @return a version badge
     */
    public Badge version(String label, String version) {
        return Badges.version(label, version);
    }

    /**
     * @param artifactId an artifact of this project ({@value #GROUP_ID})
     * @param version    its version
     * @return a badge that leads to Maven Central
     */
    public Badge mavenCentral(String artifactId, String version) {
        return Badges.mavenCentral(GROUP_ID, artifactId, version);
    }

    /**
     * @return the license badge of this project
     */
    public Badge license() {
        return Badges.license("Apache-2.0");
    }
}
