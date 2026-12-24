package com.poe2themis.scheduler

import com.poe2themis.data.local.MarketStore
import com.poe2themis.data.remote.ExchangeApiClient
import com.poe2themis.data.remote.PoeNinjaCatalogClient
import com.poe2themis.data.settings.SettingsRepository
import com.poe2themis.domain.model.SyncStatus
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppControllerWebSyncTest {

    @Test
    fun `loads static GitHub Pages manifest and computes arbitrage cycles`() = runTest {
        val ts1 = 1766440800L
        val ts2 = 1766444400L
        val jsonHeader = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("item_catalog.json") -> respond(
                    content = """{"items":[{"id":"chaos","nameEn":"Chaos Orb","nameRu":"Сфера хаоса","categoryId":"currency","goldFee":160}]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeader,
                )
                path.endsWith("data/poe_ninja_catalog.json") -> respond(
                    content = """{"generatedAt":$ts2,"byLeague":{"Conquerors of Wraeclast":[{"id":"chaos","name":"Chaos Orb","image":"icons/chaos.png","category":"Currency"}]}}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeader,
                )
                path.endsWith("data/manifest.json") -> respond(
                    content = """{"generatedAt":$ts2,"latestTimestamp":$ts2,"timestamps":[$ts1,$ts2],"leagues":["Conquerors of Wraeclast"]}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeader,
                )
                path.endsWith("data/hours/$ts2.json") || path.endsWith("data/hours/$ts1.json") -> respond(
                    content = """
                        {
                          "timestamp": ${if (path.endsWith("$ts1.json")) ts1 else ts2},
                          "leagues": ["Conquerors of Wraeclast"],
                          "currencies": ["chaos", "divine", "exalted"],
                          "entries": [
                            {"l":0,"a":0,"b":1,"va":5000,"vb":100,"lsa":100,"lsb":2,"hsa":1000,"hsb":20,"lra":50.0,"lrb":1.0,"hra":50.0,"hrb":1.0},
                            {"l":0,"a":1,"b":2,"va":100,"vb":6000,"lsa":2,"lsb":120,"hsa":20,"hsb":1200,"lra":1.0,"lrb":60.0,"hra":1.0,"hrb":60.0},
                            {"l":0,"a":2,"b":0,"va":6000,"vb":6000,"lsa":120,"lsb":120,"hsa":1200,"hsb":1200,"lra":1.0,"lrb":1.0,"hra":1.0,"hrb":1.0}
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = jsonHeader,
                )
                else -> respond("Not Found", HttpStatusCode.NotFound)
            }
        }

        val controller = AppController(
            apiClient = ExchangeApiClient(engine = engine, useHttpCache = false),
            poeNinjaClient = PoeNinjaCatalogClient(engine = engine),
            store = MarketStore(),
            settingsRepository = SettingsRepository(storageKey = "test.settings"),
        )
        try {
            controller.start()
            withTimeout(5_000L) {
                while (controller.state.value.status !is SyncStatus.Success) {
                    delay(25L)
                }
            }

            val state = controller.state.value
            val success = state.status as SyncStatus.Success
            assertEquals(ts2, success.timestamp)
            assertEquals(3, success.totalMarkets)
            assertTrue(state.recommendations.isNotEmpty(), "Expected profitable 3-step cycle chaos->divine->exalted->chaos")
            assertTrue(state.itemMatcher.items.isNotEmpty(), "Expected item_catalog.json to load over HTTP")
        } finally {
            controller.close()
        }
    }
}
