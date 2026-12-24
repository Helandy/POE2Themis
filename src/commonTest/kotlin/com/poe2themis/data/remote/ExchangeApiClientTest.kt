package com.poe2themis.data.remote

import com.poe2themis.data.mapper.toDomain
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExchangeApiClientTest {

    @Test
    fun `parses ggg response and stops when next_change_id equals cursor`() = runTest {
        var seenUserAgent: String? = null
        val hourTs = 1766444400L

        val engine = MockEngine { request ->
            seenUserAgent = request.headers[HttpHeaders.UserAgent]
            respond(
                content = """
                    {
                      "next_change_id": $hourTs,
                      "markets": [
                        {
                          "league": "Conquerors of Wraeclast",
                          "market_id": "chaos|divine",
                          "market_pair": ["chaos", "divine"],
                          "volume_traded": { "chaos": 12000, "divine": 120 },
                          "lowest_stock": { "chaos": 50, "divine": 1 },
                          "highest_stock": { "chaos": 2000, "divine": 20 },
                          "lowest_ratio": { "chaos": 100, "divine": 1 },
                          "highest_ratio": { "chaos": 110, "divine": 1 }
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        ExchangeApiClient(engine = engine, userAgent = "POE2Themis/1.0").use { client ->
            val pages = client.fetchLatestAvailable(
                lastSyncedTimestamp = null,
                nowEpochSeconds = hourTs + 3700L,
            ).getOrThrow()

            assertEquals(1, pages.size)
            assertNotNull(seenUserAgent)
            assertTrue(seenUserAgent!!.contains("POE2Themis"))

            val entry = pages.first().second.markets.first().toDomain(hourTs)
            assertNotNull(entry)
            assertEquals("Conquerors of Wraeclast", entry.league)
            assertEquals(12000L, entry.volumeA)
            assertEquals(120L, entry.volumeB)
            // 100 chaos = 1 divine => 1 chaos = 0.01 divine; 110 chaos = 1 divine => 1 chaos = 0.00909 divine
            assertTrue(entry.lowestRateAtoB < entry.highestRateAtoB)
            assertTrue(entry.highestRateBtoA == 110.0)
        }
    }

    @Test
    fun `retries on 429 and succeeds`() = runTest {
        var attempts = 0
        val engine = MockEngine {
            attempts++
            if (attempts == 1) {
                respond(
                    content = "Too Many Requests",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.RetryAfter, "0"),
                )
            } else {
                respond(
                    content = """{"next_change_id": 100, "markets": []}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        ExchangeApiClient(engine = engine, maxRetries = 2).use { client ->
            val dto = client.fetchHour(100L).getOrThrow()
            assertEquals(100L, dto.nextChangeId)
            assertEquals(2, attempts)
        }
    }

    @Test
    fun `fetchMissingHours skips cached timestamps and reports progress`() = runTest {
        val latestHour = 1766444400L
        val h1 = latestHour - 2 * 3600L
        val h2 = latestHour - 3600L
        val h3 = latestHour
        val requested = mutableListOf<String>()

        val engine = MockEngine { request ->
            requested += request.url.encodedPath
            respond(
                content = """{"next_change_id": $latestHour, "markets": []}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val progressEvents = mutableListOf<Pair<Int, Int>>()
        ExchangeApiClient(engine = engine).use { client ->
            val pages = client.fetchMissingHours(
                hours = 3,
                existingTimestamps = setOf(h2),
                nowEpochSeconds = latestHour + 3700L,
                requestDelayMs = 0L,
                onProgress = { completed, total, _ -> progressEvents += completed to total },
            ).getOrThrow()

            assertEquals(listOf(h1, h3), pages.map { it.first })
            assertEquals(2, requested.size)
            assertEquals(listOf(1 to 2, 2 to 2), progressEvents)
        }
    }

    @Test
    fun `parses static GitHub Pages manifest and compact hour snapshot`() = runTest {
        val hourTs = 1766444400L
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("data/manifest.json") -> respond(
                    content = """
                        {
                          "generatedAt": ${hourTs + 120},
                          "latestTimestamp": $hourTs,
                          "timestamps": [$hourTs],
                          "leagues": ["Conquerors of Wraeclast"]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                path.endsWith("data/hours/$hourTs.json") -> respond(
                    content = """
                        {
                          "timestamp": $hourTs,
                          "leagues": ["Conquerors of Wraeclast"],
                          "currencies": ["chaos", "divine"],
                          "entries": [
                            {
                              "l": 0,
                              "a": 0,
                              "b": 1,
                              "va": 12000,
                              "vb": 120,
                              "lsa": 50,
                              "lsb": 1,
                              "hsa": 2000,
                              "hsb": 20,
                              "lra": 100.0,
                              "lrb": 1.0,
                              "hra": 110.0,
                              "hrb": 1.0
                            }
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
                else -> respond("Not Found", HttpStatusCode.NotFound)
            }
        }

        ExchangeApiClient(engine = engine, useHttpCache = false).use { client ->
            val manifest = client.fetchStaticManifest(cacheBustSeconds = 1L).getOrThrow()
            assertEquals(hourTs, manifest.latestTimestamp)
            assertEquals(listOf("Conquerors of Wraeclast"), manifest.leagues)

            val entries = client.fetchStaticHourEntries(hourTs).getOrThrow()
            assertEquals(1, entries.size)
            val entry = entries.first()
            assertEquals("chaos|divine", entry.marketId)
            assertEquals(12000L, entry.volumeA)
            assertEquals(110.0, entry.highestRateBtoA)
        }
    }
}
