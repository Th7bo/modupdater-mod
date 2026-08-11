package dev.th7bo.modupdater.manifest

import dev.th7bo.modupdater.config.UpdaterConfig
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

/** Every way fetching the manifest can end, as data rather than exceptions. */
sealed interface FetchResult {
    data class Ok(val manifest: Manifest) : FetchResult
    data object Unauthorized : FetchResult
    data object Unavailable : FetchResult
    data class Unreachable(val detail: String) : FetchResult
    data class Malformed(val detail: String) : FetchResult

    val describe: String
        get() = when (this) {
            is Ok -> "manifest with ${manifest.mods.size} mod(s)"
            Unauthorized -> "server rejected the token (401)"
            Unavailable -> "server has no manifest token configured (503)"
            is Unreachable -> "could not reach the server: $detail"
            is Malformed -> "server returned an unreadable manifest: $detail"
        }
}

class ManifestClient(
    private val http: HttpClient = defaultClient(),
) {
    private val json = Json {
        // The server is free to add fields; an older mod must not break on them.
        ignoreUnknownKeys = true
    }

    /**
     * @param mcVersion asked for explicitly so the *server* applies the version-range
     *     rules (`~26.1` covering 26.1.2, and so on). Duplicating that logic here is
     *     how the two would eventually disagree.
     */
    fun fetch(config: UpdaterConfig, mcVersion: String): FetchResult {
        val uri = try {
            val encoded = URLEncoder.encode(mcVersion, StandardCharsets.UTF_8)
            URI.create("${config.baseUrl}/api/manifest?mc=$encoded")
        } catch (e: IllegalArgumentException) {
            return FetchResult.Unreachable("bad base URL: ${e.message}")
        }

        val request = HttpRequest.newBuilder(uri)
            .header("Authorization", "Bearer ${config.token}")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(20))
            .GET()
            .build()

        return try {
            val response = http.send(request, HttpResponse.BodyHandlers.ofString())
            when (response.statusCode()) {
                200 -> parse(response.body())
                401, 403 -> FetchResult.Unauthorized
                503 -> FetchResult.Unavailable
                else -> FetchResult.Unreachable("HTTP ${response.statusCode()}")
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            FetchResult.Unreachable("interrupted")
        } catch (e: Exception) {
            FetchResult.Unreachable(e.message ?: e.javaClass.simpleName)
        }
    }

    /**
     * The commits between an installed JAR and the newest build.
     *
     * @return null when it cannot be fetched. This is extra detail on a screen
     *     that is useful without it, so a failure here is never worth surfacing.
     */
    fun changelog(config: UpdaterConfig, modId: String, fromSha: String): Changelog? {
        val uri = try {
            val mod = URLEncoder.encode(modId, StandardCharsets.UTF_8)
            val sha = URLEncoder.encode(fromSha, StandardCharsets.UTF_8)
            URI.create("${config.baseUrl}/api/changelog?modId=$mod&fromSha=$sha")
        } catch (e: IllegalArgumentException) {
            return null
        }

        val request = HttpRequest.newBuilder(uri)
            .header("Authorization", "Bearer ${config.token}")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(20))
            .GET()
            .build()

        return try {
            val response = http.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) return null
            json.decodeFromString<Changelog>(response.body())
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun parse(body: String): FetchResult =
        try {
            FetchResult.Ok(json.decodeFromString<Manifest>(body))
        } catch (e: Exception) {
            FetchResult.Malformed(e.message ?: e.javaClass.simpleName)
        }

    companion object {
        fun defaultClient(): HttpClient = HttpClient.newBuilder()
            // HTTP/1.1 explicitly. The default HTTP/2 client attempts an h2c upgrade
            // over cleartext, which some servers answer by closing the connection with
            // no response at all — the same trap modupdater-cli hit.
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build()
    }
}
