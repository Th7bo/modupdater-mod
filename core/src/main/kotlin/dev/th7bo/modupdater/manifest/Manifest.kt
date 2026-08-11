package dev.th7bo.modupdater.manifest

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The platform's client manifest (ModUpdater REQUIREMENTS §12.3).
 *
 * Only the fields this mod uses are declared; the client is configured to ignore
 * the rest so the server can add fields without breaking older mods.
 */
@Serializable
data class Manifest(
    val generatedAt: String = "",
    val mods: List<Mod> = emptyList(),
) {
    @Serializable
    data class Mod(
        val modId: String,
        val displayName: String? = null,
        val repoName: String = "",
        val versions: List<Version> = emptyList(),
    ) {
        val label: String get() = displayName?.takeIf { it.isNotBlank() } ?: modId
    }

    @Serializable
    data class Version(
        val modVersion: String? = null,
        val filename: String = "",
        val sha256: String = "",
        val size: Long = 0,
        val downloadUrl: String = "",
        val buildId: String = "",
        val builtAt: String = "",
        val commitHash: String? = null,
        val commitSummary: String? = null,
        @SerialName("mcVersions") val mcVersions: List<String> = emptyList(),
    )
}
