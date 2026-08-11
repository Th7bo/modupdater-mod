package dev.th7bo.modupdater.mods

import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.inputStream

/**
 * A mod loaded in this session, with the hash of the JAR it came from.
 *
 * Deliberately free of Minecraft and Fabric types so the diff can be tested
 * without a game.
 */
data class InstalledMod(
    val modId: String,
    val version: String?,
    val jar: Path,
    val sha256: String,
)

object ModHashes {

    /** @return the SHA-256 of [file], or null if it cannot be read */
    fun sha256(file: Path): String? =
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
}
