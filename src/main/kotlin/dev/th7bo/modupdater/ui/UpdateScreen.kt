package dev.th7bo.modupdater.ui

import dev.th7bo.modupdater.ModUpdaterClient
import dev.th7bo.modupdater.mods.FabricMods
import dev.th7bo.modupdater.update.AvailableUpdate
import dev.th7bo.modupdater.update.UpdateChecker
import dev.th7bo.modupdater.update.UpdateRequest
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Checkbox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Lists the updates the platform is offering and hands the chosen ones to
 * `modupdater-cli` by writing a request file.
 *
 * Built from stock Minecraft widgets on purpose: no dependency for anyone to
 * install, it inherits the game's look at every GUI scale, and it works on both
 * Minecraft targets. The two libraries considered — Modern UI and LDLib — have
 * no Fabric build covering both 26.1.2 and 26.2, and both would have been a
 * second mod every user had to install.
 */
class UpdateScreen : Screen(TITLE) {

    private val layout = HeaderAndFooterLayout(this)
    private val updates: List<AvailableUpdate> = UpdateChecker.available()

    /** Everything is chosen by default; opting out is the exception. */
    private val chosen: MutableSet<String> =
        updates.mapTo(LinkedHashSet()) { it.installed.modId }

    override fun init() {
        layout.addToHeader(StringWidget(title, font))

        val rows = LinearLayout.vertical().spacing(6)

        if (updates.isEmpty()) {
            rows.addChild(StringWidget(Component.literal("Everything is up to date."), font))
        } else {
            val shown = updates.take(MAX_ROWS)
            // Split the available lines between the mods on screen, so one mod with
            // a long history cannot push the others off it.
            val budget = (COMMIT_LINES / shown.size).coerceIn(1, 8)

            shown.forEach { update ->
                rows.addChild(checkboxFor(update))
                commitLines(update, budget).forEach { line ->
                    rows.addChild(StringWidget(Component.literal("    $line"), font))
                }
            }

            if (updates.size > MAX_ROWS) {
                rows.addChild(
                    StringWidget(
                        Component.literal("and ${updates.size - MAX_ROWS} more, shown in full before the next launch"),
                        font,
                    )
                )
            }
        }

        layout.addToContents(rows)

        val buttons = LinearLayout.horizontal().spacing(8)
        if (updates.isNotEmpty()) {
            buttons.addChild(
                Button.builder(Component.literal("Update on exit")) { request(restart = false) }
                    .size(BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()
            )
            buttons.addChild(
                Button.builder(Component.literal("Update and quit now")) { request(restart = true) }
                    .size(BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()
            )
        }
        buttons.addChild(
            Button.builder(Component.literal("Close")) { onClose() }
                .size(80, BUTTON_HEIGHT)
                .build()
        )
        layout.addToFooter(buttons)

        layout.visitWidgets { addRenderableWidget(it) }
        repositionElements()
    }

    private fun checkboxFor(update: AvailableUpdate): Checkbox =
        Checkbox.builder(Component.literal(rowLabel(update)), font)
            .selected(true)
            .onValueChange { _, selected ->
                if (selected) chosen.add(update.installed.modId) else chosen.remove(update.installed.modId)
            }
            .build()

    /**
     * The commits between the installed build and the one on offer.
     *
     * Falls back to the manifest's single commit summary when the server has no
     * changelog for this JAR — which is what happens for a mod installed from
     * somewhere other than the platform.
     */
    private fun commitLines(update: AvailableUpdate, budget: Int): List<String> {
        val changelog = UpdateChecker.changelogFor(update.installed.modId)
            ?: return listOfNotNull(update.version.commitSummary?.takeIf { it.isNotBlank() })

        val commits = changelog.commits()
        if (commits.isEmpty()) {
            return listOfNotNull(update.version.commitSummary?.takeIf { it.isNotBlank() })
        }

        val lines = commits.take(budget).map { it.line() }.toMutableList()

        if (commits.size > budget) {
            lines += "... and ${commits.size - budget} more commit(s)"
        }
        if (!changelog.baseKnown) {
            // Saying nothing here would present the newest build's commits as the
            // full story, which is exactly the confusion this screen is fixing.
            lines += "(this JAR was not built here, so earlier changes are unknown)"
        }

        return lines
    }

    private fun rowLabel(update: AvailableUpdate): String =
        "${update.label}   ${update.installedLabel} -> ${update.availableLabel}   ${humanSize(update.version.size)}"

    private fun request(restart: Boolean) {
        val selected = updates.filter { it.installed.modId in chosen }
        if (selected.isEmpty()) {
            onClose()
            return
        }

        val stateDir = FabricMods.gameDir.resolve("mods/.modupdater")
        val written = UpdateRequest.write(stateDir, UpdateRequest.of(selected, restart))

        if (!written) {
            ModUpdaterClient.logger.error("could not write the update request; nothing will be installed")
            onClose()
            return
        }

        ModUpdaterClient.logger.info("requested ${selected.size} update(s) for the next launch")

        if (restart) {
            // A clean stop so worlds save. The post-exit hook installs the update
            // once the loader has let go of the JARs.
            minecraft.stop()
        } else {
            onClose()
        }
    }

    override fun repositionElements() {
        layout.arrangeElements()
    }

    companion object {
        private val TITLE: Component = Component.literal("Mod updates")

        /**
         * Stock layouts do not scroll, and the only widget that does needs custom
         * render-state extraction. A handful of mods updating at once is the normal
         * case, so the list is capped and the pre-launch dialog shows the rest.
         */
        private const val MAX_ROWS = 8

        /** Total commit lines the screen will show, shared between the mods on it. */
        private const val COMMIT_LINES = 10
        private const val BUTTON_WIDTH = 150
        private const val BUTTON_HEIGHT = 20

        fun humanSize(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
            else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
        }
    }
}
