package dev.th7bo.modupdater.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/**
 * What the user asked for, left for `modupdater-cli` to carry out from the
 * launcher's post-exit hook.
 *
 * The mod cannot install anything itself: Fabric Loader holds every mod JAR open
 * for the whole session. Writing a file is the handover.
 */
@Serializable
data class UpdateRequest(
    val requestedAt: Long,
    val restartWanted: Boolean,
    val entries: List<Entry>,
) {
    @Serializable
    data class Entry(
        val modId: String,
        val buildId: String,
        val filename: String,
        val sha256: String,
        val downloadUrl: String,
        /** The JAR being replaced, so the CLI does not have to re-derive it. */
        val replaces: String,
    )

    companion object {
        const val FILE = "request.json"

        private val json = Json { prettyPrint = true }

        fun of(updates: List<AvailableUpdate>, restartWanted: Boolean): UpdateRequest =
            UpdateRequest(
                requestedAt = System.currentTimeMillis(),
                restartWanted = restartWanted,
                entries = updates.map {
                    Entry(
                        modId = it.installed.modId,
                        buildId = it.version.buildId,
                        filename = it.version.filename,
                        sha256 = it.version.sha256,
                        downloadUrl = it.version.downloadUrl,
                        replaces = it.installed.jar.toAbsolutePath().toString(),
                    )
                },
            )

        /**
         * @param stateDir `<gameDir>/mods/.modupdater`
         * @return true when the request was written
         */
        fun write(stateDir: Path, request: UpdateRequest): Boolean =
            try {
                stateDir.createDirectories()
                stateDir.resolve(FILE).writeText(json.encodeToString(request))
                true
            } catch (e: Exception) {
                false
            }
    }
}
