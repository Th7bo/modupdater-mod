import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    idea
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.fabric.loom)
}

/** The Minecraft version this stonecutter node builds, e.g. `26.1.2`. */
val mcVersion: String = stonecutter.current.version

/** Per-version catalog declared in settings.gradle.kts, e.g. `libs2612`. */
val versioned: VersionCatalog = extensions.getByType<VersionCatalogsExtension>()
    .named("libs" + mcVersion.replace(".", ""))

fun lib(alias: String) = versioned.findLibrary(alias).orElseThrow {
    IllegalStateException("No library '$alias' in the $mcVersion catalog")
}

fun ver(alias: String): String = versioned.findVersion(alias).orElseThrow {
    IllegalStateException("No version '$alias' in the $mcVersion catalog")
}.requiredVersion

// Minecraft 26.1+ ships unobfuscated, so no mappings and no `mod*` remapping configurations.
val javaVersion = 25

group = "dev.th7bo.modupdater"
version = "1.0.0+mc$mcVersion"
base.archivesName = "modupdater-mod"

repositories {
    mavenCentral()

    exclusiveContent {
        forRepository { maven("https://maven.fabricmc.net/") }
        filter {
            includeGroup("net.fabricmc")
            includeGroup("net.fabricmc.fabric-api")
        }
    }
}

dependencies {
    "minecraft"(lib("minecraft"))

    implementation(lib("fabric-api"))

    // `implementation`, not `compileOnly`: Loom takes the dev-launch loader from the
    // runtime classpath, and hiding it there makes the launcher fall back to a much
    // older bundled loader than the one this mod declares it needs.
    implementation(libs.fabric.loader)
    runtimeOnly(libs.fabric.language.kotlin)

    // Provided at runtime by fabric-language-kotlin, whose bundled versions the
    // shared catalog pins to match. Compiled against, never nested into the jar.
    compileOnly(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.serialization.json)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
    withSourcesJar()
}

kotlin {
    jvmToolchain(javaVersion)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget(javaVersion.toString())
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed")
    }
}

tasks.processResources {
    // The mod's supported Minecraft range comes from the per-version catalog, so
    // fabric.mod.json never has a version hard-coded into it.
    val properties = mapOf(
        "version" to project.version.toString(),
        "minecraft_range" to ver("minecraft-range"),
        "loader_version" to libs.versions.fabric.loader.get(),
        "flk_version" to libs.versions.fabric.language.kotlin.get(),
    )

    inputs.properties(properties)
    filesMatching("fabric.mod.json") {
        expand(properties)
    }
}

// Each stonecutter node keeps its own build directory, so the jars land in
// versions/<mc>/build/libs and are already named by the version they target.
//
// Do not redirect these into a shared directory: stonecutter switches the source
// tree between nodes, and pointing both jar tasks at one output produced a 1 KB
// jar containing metadata and no classes for whichever node was not active.
