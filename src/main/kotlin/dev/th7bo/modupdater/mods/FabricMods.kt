package dev.th7bo.modupdater.mods

import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Path
import kotlin.io.path.isRegularFile

/**
 * Reads the loaded mod list out of Fabric.
 *
 * The only place in this mod that touches loader types, so everything downstream —
 * the diff, the UI model — can be tested without a game.
 */
object FabricMods {

    /** Mods that came from a real JAR on disk and could be hashed. */
    fun installed(): List<InstalledMod> =
        FabricLoader.getInstance().allMods.mapNotNull { container ->
            val metadata = container.metadata

            // Built-in containers (minecraft, java, fabricloader) and, in a dev
            // environment, mods loaded from directories rather than JARs. Neither is
            // something the platform can offer a replacement for.
            val jar = container.origin.paths
                .firstOrNull { it.isRegularFile() && it.fileName.toString().endsWith(".jar") }
                ?: return@mapNotNull null

            val sha = ModHashes.sha256(jar) ?: return@mapNotNull null

            InstalledMod(
                modId = metadata.id,
                version = metadata.version.friendlyString,
                jar = jar,
                sha256 = sha,
            )
        }

    /** The running Minecraft version, used to ask the server for matching builds. */
    fun minecraftVersion(): String =
        FabricLoader.getInstance()
            .getModContainer("minecraft")
            .map { it.metadata.version.friendlyString }
            .orElse("")

    val gameDir: Path get() = FabricLoader.getInstance().gameDir
}
