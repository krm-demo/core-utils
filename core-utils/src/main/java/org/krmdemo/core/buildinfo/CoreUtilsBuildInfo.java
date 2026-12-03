package org.krmdemo.core.buildinfo;


/**
 * This Java-singleton represents the build-information of {@value #MAVEN_PROJECT_ARTIFACT}-library,
 * which is loaded from {@code maven-project.properties} resource via parent class {@link MavenBuildInfo}.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public class CoreUtilsBuildInfo extends MavenBuildInfo {

    /**
     * the value of {@code <groupId>}-tag in {@code pom.xml} of the current maven-project
     */
    public static final String MAVEN_PROJECT_GROUP = "io.github.krm-demo";

    /**
     * the value of {@code <artifactId>}-tag in {@code pom.xml} of the current maven-project
     */
    public static final String MAVEN_PROJECT_ARTIFACT = "core-utils";

    /**
     * a single instance of {@link CoreUtilsBuildInfo}
     */
    private static final CoreUtilsBuildInfo instance = new CoreUtilsBuildInfo();

    /**
     * @return the single instance of {@link CoreUtilsBuildInfo}
     */
    public static CoreUtilsBuildInfo getInstance() {
        return instance;
    }

    private CoreUtilsBuildInfo() {
        super(MAVEN_PROJECT_GROUP, MAVEN_PROJECT_ARTIFACT);
    }
}
