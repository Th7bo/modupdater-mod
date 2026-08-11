package dev.th7bo.modupdater

import dev.th7bo.modupdater.manifest.Manifest
import dev.th7bo.modupdater.mods.InstalledMod
import dev.th7bo.modupdater.update.UpdateDiff
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

class UpdateDiffTest {

    private fun installed(modId: String, version: String?, sha: String) =
        InstalledMod(modId, version, Path.of("mods/$modId.jar"), sha)

    private fun manifest(modId: String, vararg versions: Manifest.Version) =
        Manifest(mods = listOf(Manifest.Mod(modId, "Example Mod", "example-repo", versions.toList())))

    private fun version(sha: String, modVersion: String? = "2.0.0") =
        Manifest.Version(modVersion = modVersion, filename = "mod.jar", sha256 = sha, size = 10)

    @Test
    fun `offers an update when the hash differs`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "old-sha")),
            manifest("examplemod", version("new-sha")),
        )

        assertEquals(1, plan.size)
        assertEquals("new-sha", plan[0].version.sha256)
    }

    @Test
    fun `offers nothing when the hash matches`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "same-sha")),
            manifest("examplemod", version("same-sha")),
        )

        assertTrue(plan.isEmpty(), "the installed bytes are already current")
    }

    @Test
    fun `ignores hash case`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "abcdef")),
            manifest("examplemod", version("ABCDEF")),
        )

        assertTrue(plan.isEmpty())
    }

    @Test
    fun `leaves mods the manifest does not know about`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "old"), installed("somethingelse", "1.0.0", "x")),
            manifest("examplemod", version("new")),
        )

        assertEquals(listOf("examplemod"), plan.map { it.installed.modId })
    }

    @Test
    fun `does not install mods that are not present`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "old")),
            manifest("notinstalled", version("new")),
        )

        assertTrue(plan.isEmpty(), "this is an updater, not an installer")
    }

    @Test
    fun `skips manifest entries with no hash`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", "1.0.0", "old")),
            manifest("examplemod", version("")),
        )

        assertTrue(plan.isEmpty())
    }

    @Test
    fun `names the build when the version string is unchanged`() {
        // SkyHanni 7.44.0 rebuilt from a newer commit: same version, new bytes.
        val plan = UpdateDiff.plan(
            listOf(installed("skyhanni", "7.44.0", "old-sha")),
            manifest("skyhanni", version("c14afbf6aa7cc0cc", modVersion = "7.44.0")),
        )

        assertEquals("7.44.0", plan[0].installedLabel)
        assertEquals("7.44.0 (build c14afbf6)", plan[0].availableLabel)
    }

    @Test
    fun `labels a missing installed version`() {
        val plan = UpdateDiff.plan(
            listOf(installed("examplemod", null, "old")),
            manifest("examplemod", version("new", modVersion = null)),
        )

        assertEquals("unknown", plan[0].installedLabel)
        assertEquals("new build", plan[0].availableLabel)
    }

    @Test
    fun `handles empty inputs`() {
        assertTrue(UpdateDiff.plan(emptyList(), manifest("x", version("a"))).isEmpty())
        assertTrue(UpdateDiff.plan(listOf(installed("x", "1", "a")), Manifest()).isEmpty())
    }
}
