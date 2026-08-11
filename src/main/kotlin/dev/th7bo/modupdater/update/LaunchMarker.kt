package dev.th7bo.modupdater.update

import dev.th7bo.modupdater.ModUpdaterClient
import dev.th7bo.modupdater.mods.FabricMods
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/**
 * Tells `modupdater-cli` that the client actually started.
 *
 * Without this the CLI can only guess from how long the session lasted, because
 * the launcher's post-exit hook fires whether the game played or died on init —
 * so quitting a minute after an update looked identical to a crash, and the
 * update was rolled back. Reaching this point proves the new JARs load.
 */
object LaunchMarker {

    private const val FILE = "launch-ok"

    fun register() {
        ClientLifecycleEvents.CLIENT_STARTED.register { write() }
    }

    private fun write() {
        try {
            val stateDir = FabricMods.gameDir.resolve("mods/.modupdater")
            stateDir.createDirectories()
            stateDir.resolve(FILE).writeText(System.currentTimeMillis().toString())
        } catch (e: Exception) {
            // Only costs the CLI its shortcut; it falls back to session length.
            ModUpdaterClient.logger.warn("could not record a successful launch: ${e.message}")
        }
    }
}
