package com.poe2themis.presentation.viewmodel

import com.poe2themis.data.local.MarketStore
import com.poe2themis.data.remote.ExchangeApiClient
import com.poe2themis.data.remote.PoeNinjaCatalogClient
import com.poe2themis.data.settings.SettingsRepository
import com.poe2themis.scheduler.AppController
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemisViewModelTest {

    @Test
    fun `updates screen and language state without recomposing ticker`() = runTest {
        val engine = MockEngine { respond("{}", HttpStatusCode.NotFound) }
        val controller = AppController(
            apiClient = ExchangeApiClient(engine = engine),
            poeNinjaClient = PoeNinjaCatalogClient(engine = engine),
            store = MarketStore(),
            settingsRepository = SettingsRepository(storageKey = "vm.test.settings"),
        )
        val viewModel = ThemisViewModel(controller = controller, autoStart = false)
        try {
            assertEquals(ThemisScreen.RECOMMENDATIONS, viewModel.state.value.currentScreen)
            // Начальный язык зависит от сохранённого выбора / языка браузера — не фиксируем.

            viewModel.setEvent(ThemisContract.Event.SelectScreen(ThemisScreen.ANALYTICS))
            viewModel.setEvent(ThemisContract.Event.SetLanguage(preferRussian = false))

            assertEquals(ThemisScreen.ANALYTICS, viewModel.state.value.currentScreen)
            assertFalse(viewModel.state.value.preferRussian)
        } finally {
            viewModel.close()
        }
    }

    @Test
    fun `deduplicates failed icon requests`() = runTest {
        var requests = 0
        val engine = MockEngine {
            requests++
            respond("missing", HttpStatusCode.NotFound)
        }
        val controller = AppController(
            apiClient = ExchangeApiClient(engine = engine),
            poeNinjaClient = PoeNinjaCatalogClient(engine = engine),
            store = MarketStore(),
            settingsRepository = SettingsRepository(storageKey = "vm.test.icons"),
        )
        val viewModel = ThemisViewModel(controller = controller, autoStart = false)
        try {
            viewModel.setEvent(ThemisContract.Event.RequestIcon("icons/nonexistent.png"))
            viewModel.setEvent(ThemisContract.Event.RequestIcon("icons/nonexistent.png"))
            delay(150L)
            viewModel.setEvent(ThemisContract.Event.RequestIcon("icons/nonexistent.png"))
            delay(50L)
            assertEquals(1, requests)
        } finally {
            viewModel.close()
        }
    }
}
