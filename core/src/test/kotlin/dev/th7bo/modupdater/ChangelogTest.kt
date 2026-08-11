package dev.th7bo.modupdater

import dev.th7bo.modupdater.manifest.Changelog
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChangelogTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `flattens commits across builds, newest first`() {
        val changelog = Changelog(
            modId = "skyhanni",
            baseKnown = true,
            builds = listOf(
                Changelog.Build("b3", "2026-01-03", listOf(commit("c3", "third"))),
                Changelog.Build("b2", "2026-01-02", listOf(commit("c2b", "second b"), commit("c2a", "second a"))),
            ),
        )

        assertEquals(listOf("third", "second b", "second a"), changelog.commits().map { it.message })
    }

    @Test
    fun `formats a commit as short hash and summary`() {
        assertEquals("abc1234  Fix the thing", commit("abc1234def", "Fix the thing").line())
    }

    @Test
    fun `formats a commit with no usable hash`() {
        assertEquals("Fix the thing", Changelog.Commit(hash = "abc", message = "Fix the thing").line())
        assertEquals("Fix the thing", Changelog.Commit(hash = null, message = "Fix the thing").line())
    }

    @Test
    fun `formats a commit with no message`() {
        assertEquals("abc1234  (no message)", Changelog.Commit(hash = "abc1234def", message = null).line())
    }

    @Test
    fun `parses the server payload and ignores unknown fields`() {
        val payload = """
            {
              "modId": "skyhanni",
              "baseKnown": true,
              "commitCount": 2,
              "somethingNew": 42,
              "builds": [
                {
                  "buildId": "b1",
                  "builtAt": "2026-01-02T00:00:00.000Z",
                  "commits": [
                    { "hash": "abc1234def", "author": "Dev", "message": "Fix a thing", "date": "2026-01-02" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val changelog = json.decodeFromString<Changelog>(payload)

        assertTrue(changelog.baseKnown)
        assertEquals(1, changelog.commits().size)
        assertEquals("Dev", changelog.commits()[0].author)
    }

    @Test
    fun `defaults to not knowing the base`() {
        assertFalse(json.decodeFromString<Changelog>("{}").baseKnown)
        assertTrue(json.decodeFromString<Changelog>("{}").commits().isEmpty())
    }

    private fun commit(hash: String, message: String) =
        Changelog.Commit(hash = hash, author = "Dev", message = message, date = "2026-01-01")
}
