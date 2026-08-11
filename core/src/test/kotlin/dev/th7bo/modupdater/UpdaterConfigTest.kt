package dev.th7bo.modupdater

import dev.th7bo.modupdater.config.UpdaterConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

class UpdaterConfigTest {

    private fun setUp(gameDir: Path, baseUrl: String? = null, token: String? = null) {
        if (baseUrl != null) {
            gameDir.resolve("modupdater.properties").writeText("base.url=$baseUrl\nmc.version=26.1.2\n")
        }
        if (token != null) {
            val stateDir = gameDir.resolve("mods/.modupdater")
            stateDir.createDirectories()
            stateDir.resolve("token").writeText(token)
        }
    }

    @Test
    fun `reads what the installer wrote`(@TempDir gameDir: Path) {
        setUp(gameDir, "https://mod.example.com", "a-token")

        val config = UpdaterConfig.load(gameDir)!!

        assertEquals("https://mod.example.com", config.baseUrl)
        assertEquals("a-token", config.token)
    }

    @Test
    fun `strips a trailing slash from the base url`(@TempDir gameDir: Path) {
        setUp(gameDir, "https://mod.example.com/", "a-token")

        assertEquals("https://mod.example.com", UpdaterConfig.load(gameDir)!!.baseUrl)
    }

    @Test
    fun `trims whitespace around the token`(@TempDir gameDir: Path) {
        setUp(gameDir, "https://mod.example.com", "  a-token\n")

        assertEquals("a-token", UpdaterConfig.load(gameDir)!!.token)
    }

    @Test
    fun `is absent when nothing is configured`(@TempDir gameDir: Path) {
        assertNull(UpdaterConfig.load(gameDir))
    }

    @Test
    fun `is absent when only the token exists`(@TempDir gameDir: Path) {
        setUp(gameDir, token = "a-token")

        assertNull(UpdaterConfig.load(gameDir))
    }

    @Test
    fun `is absent when only the server exists`(@TempDir gameDir: Path) {
        setUp(gameDir, baseUrl = "https://mod.example.com")

        assertNull(UpdaterConfig.load(gameDir))
    }

    @Test
    fun `is absent when the token file is empty`(@TempDir gameDir: Path) {
        setUp(gameDir, "https://mod.example.com", "   \n")

        assertNull(UpdaterConfig.load(gameDir))
    }

    @Test
    fun `tolerates an unreadable properties file`(@TempDir gameDir: Path) {
        Files.createDirectory(gameDir.resolve("modupdater.properties"))
        setUp(gameDir, token = "a-token")

        assertNull(UpdaterConfig.load(gameDir), "a directory where a file belongs must not throw")
    }
}
