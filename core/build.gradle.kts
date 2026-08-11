// Everything that does not need Minecraft: config loading, the manifest client,
// hashing, the diff, and the request file.
//
// Deliberately outside the stonecutter tree. Keeping Minecraft off this
// classpath is the enforcement mechanism, not a convention — version-specific
// detail physically cannot leak in here — and it means these tests run once
// rather than once per Minecraft target.

dependencies {
    // Provided at runtime by fabric-language-kotlin, whose bundled versions the
    // shared catalog pins to match. Never nested into the jar.
    compileOnly(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.serialization.json)
}
