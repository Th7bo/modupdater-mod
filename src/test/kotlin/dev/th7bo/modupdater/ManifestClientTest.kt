package dev.th7bo.modupdater

import com.sun.net.httpserver.HttpServer
import dev.th7bo.modupdater.config.UpdaterConfig
import dev.th7bo.modupdater.manifest.FetchResult
import dev.th7bo.modupdater.manifest.ManifestClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress

class ManifestClientTest {

    private var server: HttpServer? = null
    private val queries = mutableListOf<String?>()
    private val authHeaders = mutableListOf<String?>()

    private val payload = """
        {
          "generatedAt": "2026-08-11T00:00:00.000Z",
          "mods": [
            {
              "modId": "skyhanni",
              "displayName": "SkyHanni",
              "repoName": "SkyHanni",
              "versions": [
                {
                  "modVersion": "7.44.0",
                  "mcVersions": ["26.1"],
                  "mcVersionsRaw": "~26.1",
                  "mcVersionMatch": "prefix",
                  "filename": "SkyHanni-7.44.0-mc26.1.jar",
                  "sha256": "c14afbf6",
                  "size": 34287937,
                  "downloadUrl": "http://example.test/s.jar",
                  "buildId": "b1",
                  "builtAt": "2026-08-11T00:00:00.000Z",
                  "commitHash": "abc1234",
                  "commitSummary": "Fix a thing"
                }
              ]
            }
          ]
        }
    """.trimIndent()

    private fun start(status: Int, body: String): UpdaterConfig {
        val created = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        created.createContext("/api/manifest") { exchange ->
            queries += exchange.requestURI.query
            authHeaders += exchange.requestHeaders.getFirst("Authorization")

            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        created.start()
        server = created

        return UpdaterConfig("http://127.0.0.1:${created.address.port}", "a-token")
    }

    @AfterEach
    fun stop() {
        server?.stop(0)
    }

    @Test
    fun `parses a manifest`() {
        val config = start(200, payload)

        val result = assertInstanceOf(FetchResult.Ok::class.java, ManifestClient().fetch(config, "26.1.2"))

        assertEquals(1, result.manifest.mods.size)
        assertEquals("SkyHanni", result.manifest.mods[0].label)
        assertEquals("c14afbf6", result.manifest.mods[0].versions[0].sha256)
    }

    @Test
    fun `ignores fields it does not know`() {
        // mcVersionsRaw and mcVersionMatch are in the payload and undeclared here; the
        // server must be free to add fields without breaking an older mod.
        val config = start(200, payload)

        assertInstanceOf(FetchResult.Ok::class.java, ManifestClient().fetch(config, "26.1.2"))
    }

    @Test
    fun `asks the server to filter by minecraft version`() {
        val config = start(200, payload)

        ManifestClient().fetch(config, "26.1.2")

        assertEquals("mc=26.1.2", queries[0])
    }

    @Test
    fun `sends the bearer token`() {
        val config = start(200, payload)

        ManifestClient().fetch(config, "26.1.2")

        assertEquals("Bearer a-token", authHeaders[0])
    }

    @Test
    fun `reports a rejected token`() {
        val config = start(401, """{"error":"Unauthorized"}""")

        assertInstanceOf(FetchResult.Unauthorized::class.java, ManifestClient().fetch(config, "26.1.2"))
    }

    @Test
    fun `reports an unconfigured endpoint`() {
        val config = start(503, """{"error":"not configured"}""")

        assertInstanceOf(FetchResult.Unavailable::class.java, ManifestClient().fetch(config, "26.1.2"))
    }

    @Test
    fun `reports malformed json`() {
        val config = start(200, "{ not json")

        assertInstanceOf(FetchResult.Malformed::class.java, ManifestClient().fetch(config, "26.1.2"))
    }

    @Test
    fun `reports an unexpected status`() {
        val config = start(500, "boom")

        val result = assertInstanceOf(FetchResult.Unreachable::class.java, ManifestClient().fetch(config, "26.1.2"))
        assertEquals("HTTP 500", result.detail)
    }

    @Test
    fun `reports a closed port rather than throwing`() {
        val config = UpdaterConfig("http://127.0.0.1:1", "a-token")

        assertInstanceOf(FetchResult.Unreachable::class.java, ManifestClient().fetch(config, "26.1.2"))
    }

    @Test
    fun `describes every outcome`() {
        val config = start(401, "{}")

        assertTrue(ManifestClient().fetch(config, "26.1.2").describe.isNotBlank())
    }
}
