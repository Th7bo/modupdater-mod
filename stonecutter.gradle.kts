import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("dev.kikugie.stonecutter")
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// The newest target is active, matching the uncommented branch of every
// version conditional: stonecutter compiles the active version's sources
// directly, so what is written plainly has to be valid for it.
stonecutter active "26.2"

stonecutter parameters {
    // Version-conditional code uses `//? if >=26.2 {` ... `//?}` comments.
}

stonecutter tasks {
    // `./gradlew build` from the root builds every target; run them one at a time
    // so stonecutter's source switching never races between versions.
    order("build")
}

/**
 * Launches only the active version's client.
 *
 * Plain `./gradlew runClient` matches the task in *every* stonecutter node and starts a
 * Minecraft instance per version, which is almost never what anyone wants.
 */
val activeNode = checkNotNull(stonecutter.current) {
    "No active stonecutter version; check the `stonecutter active` call above."
}

tasks.register("runActive") {
    group = "modupdater"
    description = "Runs the client for the active Minecraft version (${activeNode.version})."
    dependsOn(":${activeNode.project}:runClient")
}

// ---------------------------------------------------------------------------
// The framework-independent module. Not a stonecutter node — those are named
// after Minecraft versions — and it contains no Minecraft code, so it compiles
// once at Java 21 and every Minecraft target shares the result.
// ---------------------------------------------------------------------------
configure(subprojects.filter { it.name == "core" }) {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.plugin.serialization")

    group = "dev.th7bo.modupdater"
    version = rootProject.version

    repositories {
        mavenCentral()
    }

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion = JavaLanguageVersion.of(21)
        withSourcesJar()
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
            allWarningsAsErrors = true
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 21
    }

    dependencies {
        "testImplementation"(platform(rootProject.libs.junit.bom))
        "testImplementation"(rootProject.libs.junit.jupiter)
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging { events("failed") }
    }
}
