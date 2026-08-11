package dev.th7bo.modupdater.manifest

import kotlinx.serialization.Serializable

/**
 * The commits between an installed JAR and the newest build
 * (ModUpdater REQUIREMENTS §12.3).
 *
 * The manifest only carries the newest build's commit, which says nothing about
 * what happened in the builds in between when somebody is several behind.
 */
@Serializable
data class Changelog(
    val modId: String = "",
    /**
     * False when the server could not place the installed JAR in build history —
     * a manual download, or a build whose artifacts were pruned. Then only the
     * newest build is described, and the list is not the whole story.
     */
    val baseKnown: Boolean = false,
    val builds: List<Build> = emptyList(),
    val commitCount: Int = 0,
) {
    @Serializable
    data class Build(
        val buildId: String = "",
        val builtAt: String = "",
        val commits: List<Commit> = emptyList(),
    )

    @Serializable
    data class Commit(
        val hash: String? = null,
        val author: String? = null,
        val message: String? = null,
        val date: String? = null,
    ) {
        /** A single readable line: "abc1234 Fix the thing". */
        fun line(): String {
            val summary = message?.takeIf { it.isNotBlank() } ?: "(no message)"
            val short = hash?.takeIf { it.length >= 7 }?.take(7)
            return if (short != null) "$short  $summary" else summary
        }
    }

    /** Every commit, newest first, flattened across builds. */
    fun commits(): List<Commit> = builds.flatMap { it.commits }
}
