package dev.th7bo.modupdater.update

import dev.th7bo.modupdater.manifest.Manifest
import dev.th7bo.modupdater.mods.InstalledMod

/** An installed mod, and the newer build the platform is offering for it. */
data class AvailableUpdate(
    val installed: InstalledMod,
    val mod: Manifest.Mod,
    val version: Manifest.Version,
) {
    val label: String get() = mod.label

    /**
     * The platform rebuilds the same release from newer commits, so identical
     * version strings with different bytes are normal. Showing "7.44.0 → 7.44.0"
     * reads as a bug, so the build is named instead.
     */
    val availableLabel: String
        get() {
            val available = version.modVersion?.takeIf { it.isNotBlank() } ?: return "new build"
            if (available != installed.version) return available
            val sha = version.sha256
            return if (sha.length >= 8) "$available (build ${sha.take(8)})" else "$available (new build)"
        }

    val installedLabel: String get() = installed.version?.takeIf { it.isNotBlank() } ?: "unknown"
}

object UpdateDiff {

    /**
     * Compares by SHA-256 only.
     *
     * Minecraft-version compatibility is decided by the server, which is asked for
     * `?mc=<version>` and applies the range rules (REQUIREMENTS §12.1). Re-deriving
     * them here would create a second implementation to disagree with.
     */
    fun plan(installed: List<InstalledMod>, manifest: Manifest): List<AvailableUpdate> {
        if (installed.isEmpty() || manifest.mods.isEmpty()) return emptyList()

        val byModId = installed.groupBy { it.modId }

        return manifest.mods.flatMap { mod ->
            val candidates = byModId[mod.modId].orEmpty()

            candidates.mapNotNull { local ->
                mod.versions
                    .firstOrNull { it.sha256.isNotBlank() && !it.sha256.equals(local.sha256, ignoreCase = true) }
                    ?.let { AvailableUpdate(local, mod, it) }
            }
        }
    }
}
