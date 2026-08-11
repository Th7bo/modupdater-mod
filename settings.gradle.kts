rootProject.name = "modupdater-mod"

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/releases")
        maven("https://maven.kikugie.dev/snapshots")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.9.7"
}

// Newest first; the first entry is the default/vcs version.
val targets = listOf("26.2", "26.1.2")

stonecutter {
    create(rootProject) {
        versions(*targets.toTypedArray())
        vcsVersion = targets.first()
    }
}

// Everything that does not touch Minecraft, tested once instead of once per
// Minecraft target. See core/build.gradle.kts.
include("core")

dependencyResolutionManagement {
    versionCatalogs {
        // One catalog per Minecraft version, resolved in build.gradle.kts via `versioned(...)`.
        targets.forEach { target ->
            create("libs${target.replace(".", "")}") {
                from(files(rootProject.projectDir.resolve("gradle/${target.replace(".", "_")}.versions.toml")))
            }
        }
    }
}
