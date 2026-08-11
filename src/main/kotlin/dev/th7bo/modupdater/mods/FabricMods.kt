package dev.th7bo.modupdater.mods

import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.metadata.ModOrigin
import java.nio.file.Path
import kotlin.io.path.isRegularFile

/**
 * Reads the loaded mod list out of Fabric.
 *
 * The only place in this mod that touches loader types, so everything downstream —
 * the diff, the UI model — can be tested without a game.
 */
object FabricMods {

    /** Mods that came from a real JAR in `mods/` and could be hashed. */
    fun installed(): List<InstalledMod> =
        jarMods { container, jar ->
            val sha = ModHashes.sha256(jar) ?: return@jarMods null

            InstalledMod(
                modId = container.metadata.id,
                version = container.metadata.version.friendlyString,
                jar = jar,
                sha256 = sha,
            )
        }

    /**
     * The same mods, described from metadata only.
     *
     * Reads no file contents, so it is cheap enough to call from the render thread
     * when a screen opens — unlike [installed], which hashes every JAR.
     */
    fun listed(): List<LoadedMod> =
        jarMods { container, jar ->
            LoadedMod(
                modId = container.metadata.id,
                name = container.metadata.name,
                version = container.metadata.version.friendlyString,
                jarName = jar.fileName.toString(),
            )
        }

    /** Walks the loaded mods that are backed by their own JAR file. */
    private fun <T> jarMods(build: (ModContainer, Path) -> T?): List<T> =
        FabricLoader.getInstance().allMods.mapNotNull { container ->
            try {
                // `paths` throws for anything that is not PATH — a NESTED origin is a
                // jar-in-jar library (this instance loads 355 mods, most of them
                // nested) and UNKNOWN covers the built-in containers. Neither can be
                // replaced on its own: a nested library ships inside its parent's JAR.
                if (container.origin.kind != ModOrigin.Kind.PATH) return@mapNotNull null

                val jar = container.origin.paths
                    .firstOrNull { it.isRegularFile() && it.fileName.toString().endsWith(".jar") }
                    ?: return@mapNotNull null

                build(container, jar)
            } catch (e: Exception) {
                // One awkward container must not cost the whole check.
                null
            }
        }

    /** The running Minecraft version, used to ask the server for matching builds. */
    fun minecraftVersion(): String =
        FabricLoader.getInstance()
            .getModContainer("minecraft")
            .map { it.metadata.version.friendlyString }
            .orElse("")

    val gameDir: Path get() = FabricLoader.getInstance().gameDir
}
