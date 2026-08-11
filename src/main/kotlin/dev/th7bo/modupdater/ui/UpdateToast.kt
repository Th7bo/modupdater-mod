package dev.th7bo.modupdater.ui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.network.chat.Component

/**
 * Tells the user updates exist, without interrupting them.
 *
 * A toast rather than a screen on purpose: this can fire mid-session, and taking
 * over the screen while somebody is playing is worse than the problem it solves.
 */
object UpdateToast {

    /** Its own id, so repeated checks replace the toast instead of stacking them. */
    private val TOAST_ID = SystemToast.SystemToastId()

    fun show(minecraft: Minecraft, count: Int) {
        val title = Component.literal("Mod updates available")
        val message = Component.literal(
            if (count == 1) "1 mod has a newer build" else "$count mods have newer builds"
        )

        // 26.2 moved the toast manager off Minecraft and onto the Gui.
        //? if >=26.2 {
        val toasts = minecraft.gui.toastManager()
        //?} else
        /*val toasts = minecraft.toastManager*/

        SystemToast.addOrUpdate(toasts, TOAST_ID, title, message)
    }
}
