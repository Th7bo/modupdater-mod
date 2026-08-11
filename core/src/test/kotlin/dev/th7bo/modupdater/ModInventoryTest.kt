package dev.th7bo.modupdater

import dev.th7bo.modupdater.manifest.Manifest
import dev.th7bo.modupdater.mods.InstalledMod
import dev.th7bo.modupdater.mods.LoadedMod
import dev.th7bo.modupdater.mods.ModInventory
import dev.th7bo.modupdater.mods.ModStatus
import dev.th7bo.modupdater.update.AvailableUpdate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

class ModInventoryTest {

    private fun loaded(modId: String, name: String = modId, version: String? = "1.0.0") =
        LoadedMod(modId, name, version, "$modId.jar")

    private fun manifestOf(vararg modIds: String) =
        Manifest(mods = modIds.map { Manifest.Mod(it, it, "repo", listOf(version("sha-$it"))) })

    private fun version(sha: String, modVersion: String? = "2.0.0") =
        Manifest.Version(modVersion = modVersion, filename = "mod.jar", sha256 = sha, size = 10)

    private fun update(modId: String, installedVersion: String? = "1.0.0", availableVersion: String? = "2.0.0") =
        AvailableUpdate(
            InstalledMod(modId, installedVersion, Path.of("mods/$modId.jar"), "old-sha"),
            Manifest.Mod(modId, modId, "repo", emptyList()),
            version("new-sha", availableVersion),
        )

    @Test
    fun `marks a mod the platform has newer bytes for`() {
        val entries = ModInventory.of(
            listOf(loaded("skyhanni")),
            manifestOf("skyhanni"),
            listOf(update("skyhanni")),
        )

        assertEquals(ModStatus.UPDATE_AVAILABLE, entries[0].status)
        assertEquals("1.0.0 -> 2.0.0", entries[0].versionLabel)
    }

    @Test
    fun `marks a tracked mod with no update as up to date`() {
        val entries = ModInventory.of(listOf(loaded("skyhanni")), manifestOf("skyhanni"), emptyList())

        assertEquals(ModStatus.UP_TO_DATE, entries[0].status)
        assertEquals("1.0.0", entries[0].versionLabel)
        assertNull(entries[0].update)
    }

    @Test
    fun `marks a mod the platform does not build`() {
        val entries = ModInventory.of(listOf(loaded("sodium")), manifestOf("skyhanni"), emptyList())

        assertEquals(ModStatus.NOT_TRACKED, entries[0].status)
        assertEquals("not built here", entries[0].statusLabel)
    }

    @Test
    fun `does not claim up to date before a check has landed`() {
        // An unreachable server must not read as good news.
        val entries = ModInventory.of(listOf(loaded("skyhanni")), null, emptyList())

        assertEquals(ModStatus.UNKNOWN, entries[0].status)
        assertEquals("not checked yet", entries[0].statusLabel)
    }

    @Test
    fun `still lists every mod when nothing is tracked`() {
        val entries = ModInventory.of(listOf(loaded("a"), loaded("b")), Manifest(), emptyList())

        assertEquals(2, entries.size)
        assertTrue(entries.all { it.status == ModStatus.NOT_TRACKED })
    }

    @Test
    fun `puts updates first, then tracked, then the rest`() {
        val entries = ModInventory.of(
            listOf(loaded("sodium"), loaded("skyhanni"), loaded("skyocean")),
            manifestOf("skyhanni", "skyocean"),
            listOf(update("skyocean")),
        )

        assertEquals(listOf("skyocean", "skyhanni", "sodium"), entries.map { it.mod.modId })
    }

    @Test
    fun `sorts alphabetically inside a group, ignoring case`() {
        val entries = ModInventory.of(
            listOf(loaded("c", "Zebra"), loaded("a", "apple"), loaded("b", "Banana")),
            Manifest(),
            emptyList(),
        )

        assertEquals(listOf("apple", "Banana", "Zebra"), entries.map { it.name })
    }

    @Test
    fun `falls back to the mod id when there is no display name`() {
        val entries = ModInventory.of(listOf(loaded("someid", name = "  ")), Manifest(), emptyList())

        assertEquals("someid", entries[0].name)
    }

    @Test
    fun `labels a mod with no version`() {
        val entries = ModInventory.of(listOf(loaded("x", version = null)), Manifest(), emptyList())

        assertEquals("unknown", entries[0].versionLabel)
    }

    @Test
    fun `handles an empty instance`() {
        val entries = ModInventory.of(emptyList(), manifestOf("skyhanni"), emptyList())

        assertTrue(entries.isEmpty())
        assertEquals("0 mods installed · 0 from the platform", ModInventory.summary(entries))
    }

    @Test
    fun `counts the summary line`() {
        val entries = ModInventory.of(
            listOf(loaded("skyhanni"), loaded("skyocean"), loaded("sodium"), loaded("fabric-api")),
            manifestOf("skyhanni", "skyocean"),
            listOf(update("skyocean")),
        )

        assertEquals("4 mods installed · 2 from the platform · 1 to update", ModInventory.summary(entries))
    }

    @Test
    fun `says nothing about updates when there are none`() {
        val entries = ModInventory.of(listOf(loaded("skyhanni")), manifestOf("skyhanni"), emptyList())

        assertEquals("1 mod installed · 1 from the platform", ModInventory.summary(entries))
    }
}
