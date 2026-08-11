package dev.th7bo.modupdater

import dev.th7bo.modupdater.ui.UpdateKeybind
import dev.th7bo.modupdater.update.LaunchMarker
import dev.th7bo.modupdater.update.UpdateChecker
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

/**
 * Client entrypoint.
 *
 * This mod never modifies a JAR. Fabric Loader holds every mod JAR open for the
 * whole session, so replacing one from in here is not possible on any platform.
 * It reports what is available and writes a request; `modupdater-cli` performs
 * the swap from the launcher's post-exit hook, when nothing is loaded.
 */
object ModUpdaterClient : ClientModInitializer {

    const val MOD_ID = "modupdater"

    val logger = LoggerFactory.getLogger("ModUpdater")!!

    override fun onInitializeClient() {
        val version = FabricLoader.getInstance()
            .getModContainer(MOD_ID)
            .map { it.metadata.version.friendlyString }
            .orElse("unknown")

        logger.info("ModUpdater $version loaded")

        LaunchMarker.register()
        UpdateKeybind.register()
        UpdateChecker.start()
    }
}
