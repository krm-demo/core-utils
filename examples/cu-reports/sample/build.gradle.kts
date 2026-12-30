// The plugin as a project uses it; the version is that of ~/.m2 (scripts/record-summary.sh publishes it there first).
plugins {
    java
    jacoco
    id("io.github.krm-demo.cu-reports") version (System.getProperty("cu.version") ?: "21.100-SNAPSHOT")
}
repositories { mavenCentral() }
dependencies {
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.compileJava { options.release = 21 }
tasks.test {
    useJUnitPlatform()
    environment("SAMPLE_FAIL", System.getenv("SAMPLE_FAIL") ?: "")
}
