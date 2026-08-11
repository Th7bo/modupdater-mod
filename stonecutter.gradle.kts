plugins {
    id("dev.kikugie.stonecutter")
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}

stonecutter active "26.1.2"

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
