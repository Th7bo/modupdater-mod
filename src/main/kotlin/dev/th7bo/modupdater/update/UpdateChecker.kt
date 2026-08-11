package dev.th7bo.modupdater.update

import dev.th7bo.modupdater.ModUpdaterClient
import dev.th7bo.modupdater.config.UpdaterConfig
import dev.th7bo.modupdater.manifest.FetchResult
import dev.th7bo.modupdater.manifest.ManifestClient
import dev.th7bo.modupdater.mods.FabricMods
import dev.th7bo.modupdater.mods.InstalledMod
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Polls the manifest in the background and keeps the current answer.
 *
 * Nothing here runs on the render thread. Hashing ~100 JARs of tens of megabytes
 * takes long enough to be felt as a freeze, so it is done once and cached for the
 * session — mod JARs cannot change while the game holds them open anyway.
 */
object UpdateChecker {

    private const val FIRST_CHECK_SECONDS = 30L
    private const val REPEAT_MINUTES = 15L

    private val available = AtomicReference<List<AvailableUpdate>>(emptyList())
    private val installedCache = AtomicReference<List<InstalledMod>?>(null)

    private val scheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "modupdater-check").apply { isDaemon = true }
    }

    private var client = ManifestClient()

    /** The most recent result. Safe to read from the render thread. */
    fun available(): List<AvailableUpdate> = available.get()

    fun start() {
        val config = UpdaterConfig.load(FabricMods.gameDir)
        if (config == null) {
            // Not set up for this instance. That is a normal state — the updater may
            // simply not be installed here — so it stays quiet rather than nagging
            // about configuration it cannot fix.
            ModUpdaterClient.logger.info("no server configured for this instance; update checks are off")
            return
        }

        scheduler.scheduleWithFixedDelay(
            { runCatching { check(config) }.onFailure { logFailure(it) } },
            FIRST_CHECK_SECONDS,
            TimeUnit.MINUTES.toSeconds(REPEAT_MINUTES),
            TimeUnit.SECONDS,
        )
    }

    private fun check(config: UpdaterConfig) {
        val mcVersion = FabricMods.minecraftVersion()
        if (mcVersion.isBlank()) {
            ModUpdaterClient.logger.warn("could not determine the Minecraft version; skipping check")
            return
        }

        when (val result = client.fetch(config, mcVersion)) {
            is FetchResult.Ok -> {
                val installed = installedCache.updateAndGet { it ?: FabricMods.installed() }!!
                val updates = UpdateDiff.plan(installed, result.manifest)
                available.set(updates)

                if (updates.isEmpty()) {
                    ModUpdaterClient.logger.info("everything is up to date")
                } else {
                    ModUpdaterClient.logger.info("${updates.size} update(s) available")
                    updates.forEach {
                        ModUpdaterClient.logger.info("  ${it.label} ${it.installedLabel} -> ${it.availableLabel}")
                    }
                }
            }

            else -> ModUpdaterClient.logger.warn(result.describe)
        }
    }

    private fun logFailure(error: Throwable) {
        // A failed check must never take the game down with it.
        ModUpdaterClient.logger.warn("update check failed: ${error.message ?: error.javaClass.simpleName}")
    }

    /** Visible for testing. */
    internal fun useClient(replacement: ManifestClient) {
        client = replacement
    }
}
