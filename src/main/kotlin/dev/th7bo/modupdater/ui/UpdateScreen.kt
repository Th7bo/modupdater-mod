package dev.th7bo.modupdater.ui

import dev.th7bo.modupdater.ModUpdaterClient
import dev.th7bo.modupdater.mods.FabricMods
import dev.th7bo.modupdater.mods.ModEntry
import dev.th7bo.modupdater.mods.ModInventory
import dev.th7bo.modupdater.mods.ModStatus
import dev.th7bo.modupdater.update.AvailableUpdate
import dev.th7bo.modupdater.update.UpdateChecker
import dev.th7bo.modupdater.update.UpdateRequest
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Checkbox
import net.minecraft.client.gui.components.ScrollableLayout
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout
import net.minecraft.client.gui.layouts.LinearLayout
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Two views of the same instance: the updates the platform is offering, and every
 * mod JAR that is loaded with where it came from.
 *
 * Built from stock Minecraft widgets on purpose: no dependency for anyone to
 * install, it inherits the game's look at every GUI scale, and it works on both
 * Minecraft targets. The two libraries considered — Modern UI and LDLib — have
 * no Fabric build covering both 26.1.2 and 26.2, and both would have been a
 * second mod every user had to install.
 *
 * The tabs are plain buttons rather than vanilla's [net.minecraft.client.gui.components.tabs.TabNavigationBar],
 * whose builder, `Tab` interface and layout handling all changed between 26.1.2
 * and 26.2 — several conditionals to buy a highlight on a two-tab screen.
 */
class UpdateScreen : Screen(TITLE) {

    enum class Tab(val label: String) {
        UPDATES("Updates"),
        INSTALLED("Your mods"),
    }

    private val updates: List<AvailableUpdate> = UpdateChecker.available()

    /**
     * Nothing to install means the update tab has nothing to say, so the key opens
     * on the list that does.
     */
    private var tab: Tab = if (updates.isEmpty()) Tab.INSTALLED else Tab.UPDATES

    /** Everything is chosen by default; opting out is the exception. */
    private val chosen: MutableSet<String> =
        updates.mapTo(LinkedHashSet()) { it.installed.modId }

    /**
     * Read once and kept, so switching tabs does not re-walk the loader. Cheap
     * either way — [FabricMods.listed] reads metadata and never opens a JAR.
     */
    private val inventory: List<ModEntry> by lazy {
        ModInventory.of(FabricMods.listed(), UpdateChecker.manifest(), updates)
    }

    // Rebuilt on every init, because switching tabs re-runs it and a layout cannot
    // be filled twice.
    private var layout = HeaderAndFooterLayout(this)
    private var scrollArea: ScrollableLayout? = null

    override fun init() {
        layout = HeaderAndFooterLayout(this, HEADER_HEIGHT, footerHeight())

        layout.addToHeader(header())

        val rows = LinearLayout.vertical().spacing(ROW_SPACING)
        when (tab) {
            Tab.UPDATES -> updateRows(rows)
            Tab.INSTALLED -> installedRows(rows)
        }

        // Seeded small and grown to fit in repositionElements, the way vanilla's
        // ExperimentsScreen does it.
        val scroll = ScrollableLayout(minecraft, rows, SEED_HEIGHT)
        // A floor, not a width. ScrollableLayout sizes itself from its content plus
        // the scrollbar reserve, so anything larger here only parks the scrollbar
        // out to the right of the text it scrolls.
        scroll.setMinWidth(MIN_CONTENT_WIDTH)
        scrollArea = scroll
        layout.addToContents(LinearLayout.vertical().apply { addChild(scroll) })

        layout.addToFooter(footer())

        layout.visitWidgets { addRenderableWidget(it) }
        repositionElements()
    }

    private fun header(): LinearLayout {
        val header = LinearLayout.vertical().spacing(4)
        header.addChild(StringWidget(title, font))

        val tabs = LinearLayout.horizontal().spacing(4)
        Tab.entries.forEach { target ->
            tabs.addChild(
                Button.builder(Component.literal(target.label)) { switchTo(target) }
                    .size(TAB_WIDTH, BUTTON_HEIGHT)
                    .build()
                    // The tab you are on is the one you cannot go to.
                    .apply { active = target != tab }
            )
        }
        header.addChild(tabs)

        return header
    }

    private fun updateRows(rows: LinearLayout) {
        if (updates.isEmpty()) {
            rows.addChild(StringWidget(Component.literal("Everything is up to date."), font))
            return
        }

        updates.forEach { update ->
            rows.addChild(checkboxFor(update)) { it.alignHorizontallyLeft() }
            commitLines(update).forEach { line ->
                rows.addChild(
                    StringWidget(Component.literal("    $line").withStyle(ChatFormatting.GRAY), font)
                ) { it.alignHorizontallyLeft() }
            }
        }
    }

    private fun installedRows(rows: LinearLayout) {
        if (inventory.isEmpty()) {
            rows.addChild(StringWidget(Component.literal("No mod JARs found in this instance."), font))
            return
        }

        inventory.forEach { entry ->
            rows.addChild(StringWidget(rowText(entry), font)) { it.alignHorizontallyLeft() }
        }
    }

    /** `SkyHanni  1.17.1 -> 1.17.2  update available`, the status carrying the colour. */
    private fun rowText(entry: ModEntry): Component =
        Component.literal(entry.name)
            .append(Component.literal("  ${entry.versionLabel}").withStyle(ChatFormatting.GRAY))
            .append(Component.literal("  ${entry.statusLabel}").withStyle(colourOf(entry.status)))

    private fun footer(): LinearLayout {
        val footer = LinearLayout.vertical().spacing(4)

        if (tab == Tab.INSTALLED) {
            footer.addChild(
                StringWidget(
                    Component.literal(ModInventory.summary(inventory)).withStyle(ChatFormatting.GRAY),
                    font,
                )
            )
        }

        val buttons = LinearLayout.horizontal().spacing(8)
        if (tab == Tab.UPDATES && updates.isNotEmpty()) {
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
        footer.addChild(buttons)

        return footer
    }

    /** Room for the summary line above the buttons on the inventory tab. */
    private fun footerHeight(): Int =
        if (tab == Tab.INSTALLED) HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT + 14
        else HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT

    private fun switchTo(target: Tab) {
        if (target == tab) return
        tab = target
        rebuildWidgets()
    }

    private fun checkboxFor(update: AvailableUpdate): Checkbox =
        Checkbox.builder(Component.literal(rowLabel(update)), font)
            .selected(update.installed.modId in chosen)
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
    private fun commitLines(update: AvailableUpdate): List<String> {
        val changelog = UpdateChecker.changelogFor(update.installed.modId)
            ?: return listOfNotNull(update.version.commitSummary?.takeIf { it.isNotBlank() })

        val commits = changelog.commits()
        if (commits.isEmpty()) {
            return listOfNotNull(update.version.commitSummary?.takeIf { it.isNotBlank() })
        }

        val lines = commits.take(COMMIT_BUDGET).map { it.line() }.toMutableList()

        if (commits.size > COMMIT_BUDGET) {
            lines += "... and ${commits.size - COMMIT_BUDGET} more commit(s)"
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

    /**
     * Two passes, as vanilla does it: arrange with a small scroll area to find out
     * where the rest of the screen lands, then give the scroll area everything left
     * between it and the footer.
     */
    override fun repositionElements() {
        val scroll = scrollArea
        if (scroll == null) {
            layout.arrangeElements()
            return
        }

        scroll.setMaxHeight(SEED_HEIGHT)
        layout.arrangeElements()

        val slack = height - layout.footerHeight - scroll.rectangle.bottom()
        scroll.setMaxHeight(scroll.height + slack)
    }

    companion object {
        private val TITLE: Component = Component.literal("Mod updates")

        private const val HEADER_HEIGHT = 56
        private const val SEED_HEIGHT = 130
        private const val ROW_SPACING = 6
        private const val BUTTON_WIDTH = 150
        private const val BUTTON_HEIGHT = 20
        private const val TAB_WIDTH = 100
        private const val MIN_CONTENT_WIDTH = 220

        /** Commit lines per mod. The list scrolls, but a long history still buries the next mod. */
        private const val COMMIT_BUDGET = 5

        private fun colourOf(status: ModStatus): ChatFormatting = when (status) {
            ModStatus.UPDATE_AVAILABLE -> ChatFormatting.YELLOW
            ModStatus.UP_TO_DATE -> ChatFormatting.GREEN
            ModStatus.NOT_TRACKED -> ChatFormatting.DARK_GRAY
            ModStatus.UNKNOWN -> ChatFormatting.GRAY
        }

        fun humanSize(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
            else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
        }
    }
}
