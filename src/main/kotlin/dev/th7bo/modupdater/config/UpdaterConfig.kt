package dev.th7bo.modupdater.config

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

/**
 * Settings written by the `modupdater-cli` installer.
 *
 * Deliberately reads the CLI's files rather than owning any configuration of its
 * own: the installer already asked for a server and a token, and a second copy of
 * a token on disk is a second thing to leak and to keep in sync.
 */
data class UpdaterConfig(
    val baseUrl: String,
    val token: String,
) {
    companion object {

        private const val PROPERTIES = "modupdater.properties"
        private const val TOKEN = "mods/.modupdater/token"

        /**
         * @param gameDir the directory containing `mods/` — Fabric's run directory
         * @return null when the updater has not been set up for this instance, which
         *         is a normal state and not an error worth telling the user about
         */
        fun load(gameDir: Path): UpdaterConfig? {
            val baseUrl = readProperty(gameDir.resolve(PROPERTIES), "base.url")?.trimEnd('/')
            val token = readToken(gameDir.resolve(TOKEN))

            if (baseUrl.isNullOrBlank() || token.isNullOrBlank()) {
                return null
            }
            return UpdaterConfig(baseUrl, token)
        }

        private fun readProperty(file: Path, key: String): String? {
            if (!file.isRegularFile()) return null

            return try {
                Files.readAllLines(file)
                    .firstOrNull { it.startsWith("$key=") }
                    ?.substringAfter('=')
                    ?.trim()
            } catch (e: Exception) {
                null
            }
        }

        private fun readToken(file: Path): String? {
            if (!file.isRegularFile()) return null
            return try {
                file.readText().trim()
            } catch (e: Exception) {
                null
            }
        }
    }
}
