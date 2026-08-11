package dev.th7bo.modupdater.ui

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import org.lwjgl.glfw.GLFW

/**
 * Opens the update list on demand.
 *
 * Bound to F6, which vanilla leaves free. The alternative — opening a screen by
 * itself when a check finds something — would take over the game while somebody
 * is playing, which is exactly what the toast exists to avoid.
 */
object UpdateKeybind {

    private lateinit var open: KeyMapping

    fun register() {
        open = KeyMappingHelper.registerKeyMapping(
            KeyMapping(
                "key.modupdater.open",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F6,
                KeyMapping.Category.MISC,
            )
        )

        // Key mappings only fire while no screen is open, so there is no need to
        // check whether this screen is already showing.
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (open.consumeClick()) {
                // 26.2 renamed setScreen to setScreenAndShow.
                //? if >=26.2 {
                client.setScreenAndShow(UpdateScreen())
                //?} else
                /*client.setScreen(UpdateScreen())*/
            }
        }
    }
}
