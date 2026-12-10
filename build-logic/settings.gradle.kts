// the same repositories and versions as the main build: cu.repo.url, cu.version.<name> (see ../settings.gradle.kts)
pluginManagement {
    repositories {
        val repoUrl = providers.gradleProperty("cu.repo.url").orNull
        if (repoUrl.isNullOrBlank()) {
            gradlePluginPortal()
        } else {
            maven {
                name = "cuRepo"
                url = uri(repoUrl)
                val user = providers.gradleProperty("cu.repo.username").orNull
                if (user != null) {
                    credentials {
                        username = user
                        password = providers.gradleProperty("cu.repo.password").orNull
                    }
                }
            }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        val repoUrl = providers.gradleProperty("cu.repo.url").orNull
        if (repoUrl.isNullOrBlank()) {
            gradlePluginPortal()
            mavenCentral()
        } else {
            maven {
                name = "cuRepo"
                url = uri(repoUrl)
                val user = providers.gradleProperty("cu.repo.username").orNull
                if (user != null) {
                    credentials {
                        username = user
                        password = providers.gradleProperty("cu.repo.password").orNull
                    }
                }
            }
        }
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
            providers.gradlePropertiesPrefixedBy("cu.version.").get().forEach { (key, value) ->
                version(key.removePrefix("cu.version."), value)
            }
        }
    }
}

rootProject.name = "build-logic"
