// The native binary of a released th-tool, made only from the jars that Maven Central serves for it: this build has
// no sources, so nothing of the repository can slip into the binary (see th-tool/native-image/README.md).
//   ./gradlew -p th-tool/native-image/release nativeCompile -Pth-tool.release=21.37.1
pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../../../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "th-tool-native-release"
