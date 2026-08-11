package dev.th7bo.modupdater.mods

import dev.th7bo.modupdater.manifest.Manifest
import dev.th7bo.modupdater.update.AvailableUpdate

/**
 * A mod loaded from a JAR in `mods/`, described from its metadata alone.
 *
 * Distinct from [InstalledMod], which carries the SHA-256 the update diff is built
 * on. Hashing every JAR takes long enough to be felt as a freeze, so the inventory
 * screen is built from this instead and reads the hash-derived answers off whatever
 * the background check has already worked out.
 */
data class LoadedMod(
    val modId: String,
    val name: String,
    val version: String?,
    val jarName: String,
)

enum class ModStatus {
    /** The platform is offering different bytes for this mod. */
    UPDATE_AVAILABLE,

    /** The platform builds this mod and the installed JAR is what it is offering. */
    UP_TO_DATE,

    /** Installed from somewhere else; the platform has never built it. */
    NOT_TRACKED,

    /** No manifest yet — the first check has not landed, or the server is unreachable. */
    UNKNOWN,
}

/** One row of the "Your mods" list. */
data class ModEntry(
    val mod: LoadedMod,
    val status: ModStatus,
    val update: AvailableUpdate?,
) {
    val name: String get() = mod.name.takeIf { it.isNotBlank() } ?: mod.modId

    /**
     * "1.17.1 -> 1.17.2" when there is something to install, otherwise just what is
     * on disk.
     */
    val versionLabel: String
        get() = update?.let { "${it.installedLabel} -> ${it.availableLabel}" }
            ?: mod.version?.takeIf { it.isNotBlank() }
            ?: "unknown"

    val statusLabel: String
        get() = when (status) {
            ModStatus.UPDATE_AVAILABLE -> "update available"
            ModStatus.UP_TO_DATE -> "up to date"
            ModStatus.NOT_TRACKED -> "not built here"
            ModStatus.UNKNOWN -> "not checked yet"
        }
}

object ModInventory {

    /**
     * Joins the loaded mod list to what the last check found.
     *
     * [manifest] is null until a check succeeds, and that is reported as
     * [ModStatus.UNKNOWN] rather than guessed at: claiming "up to date" because the
     * server could not be reached is exactly the lie this mod exists to prevent.
     */
    fun of(
        loaded: List<LoadedMod>,
        manifest: Manifest?,
        updates: List<AvailableUpdate>,
    ): List<ModEntry> {
        val updatesByModId = updates.associateBy { it.installed.modId }
        val tracked: Set<String>? = manifest?.mods?.mapTo(HashSet()) { it.modId }

        return loaded
            .map { mod ->
                val update = updatesByModId[mod.modId]

                val status = when {
                    update != null -> ModStatus.UPDATE_AVAILABLE
                    tracked == null -> ModStatus.UNKNOWN
                    mod.modId in tracked -> ModStatus.UP_TO_DATE
                    else -> ModStatus.NOT_TRACKED
                }

                ModEntry(mod, status, update)
            }
            // What needs attention first, then what the platform can act on at all.
            // Alphabetical inside each group, so a mod keeps its place between opens.
            .sortedWith(compareBy({ it.status.ordinal }, { it.name.lowercase() }))
    }

    /** The one-line count under the list. */
    fun summary(entries: List<ModEntry>): String {
        val updates = entries.count { it.status == ModStatus.UPDATE_AVAILABLE }
        val tracked = entries.count {
            it.status == ModStatus.UPDATE_AVAILABLE || it.status == ModStatus.UP_TO_DATE
        }

        val parts = mutableListOf(
            "${entries.size} ${if (entries.size == 1) "mod" else "mods"} installed",
            "$tracked from the platform",
        )
        if (updates > 0) parts += "$updates to update"

        return parts.joinToString(" · ")
    }
}
