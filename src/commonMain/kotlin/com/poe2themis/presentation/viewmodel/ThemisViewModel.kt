package com.poe2themis.presentation.viewmodel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.poe2themis.platform.browserLanguageIsRussian
import com.poe2themis.platform.copyTextToClipboard
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.platform.readStorageItem
import com.poe2themis.platform.writeStorageItem
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.mvi.NoEffect
import com.poe2themis.scheduler.AppController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ViewModel корневого интерфейса POE2Themis.
 * Владеет жизненным циклом [AppController], секундным таймером автообновления и
 * дедуплицированным кэшем иконок, убирая `LaunchedEffect`-загрузки и тикеры из Composable.
 * UI-действия приходят только через [ThemisContract.Event] → [onEvent].
 */
class ThemisViewModel(
    private val controller: AppController = AppController(),
    autoStart: Boolean = true,
) : BaseViewModel<ThemisContract.State, ThemisContract.Event, NoEffect>(
        initialState = ThemisContract.State(
            preferRussian = initialPreferRussian(),
            languageChosen = hasStoredLanguage(),
            dashboard = controller.state.value,
        ),
    ) {

    // Отдельный scope на Dispatchers.Default (как в исходной реализации): подписка на
    // DashboardState и загрузка иконок не должны зависеть от Main-диспетчера,
    // который в тестах заменяется тестовым диспетчером и не отпускает runTest.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var started = false
    private var closed = false

    /** Отдельный поток текущего Unix-времени (секунды), на который подписан только индикатор обратного отсчёта. */
    private val _nowEpochSeconds = MutableStateFlow(currentEpochSeconds())
    val nowEpochSeconds: StateFlow<Long> = _nowEpochSeconds.asStateFlow()

    /** Дедуплицированный кэш загруженных иконок, разделяемый между всеми карточками на экране. */
    private val _icons = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val icons: StateFlow<Map<String, ImageBitmap>> = _icons.asStateFlow()

    private val inFlightIcons = HashSet<String>()
    private val failedIcons = HashSet<String>()

    init {
        scope.launch {
            controller.state.collect { dashboard ->
                setState { copy(dashboard = dashboard) }
            }
        }
        if (autoStart) {
            start()
        }
    }

    /** Безопасно запускает первичную синхронизацию и таймер обратного отсчёта ровно один раз. */
    fun start() {
        if (started) return
        started = true
        controller.start()
        startTicker()
    }

    override fun onEvent(event: ThemisContract.Event) {
        when (event) {
            is ThemisContract.Event.SelectScreen -> {
                if (event.screen != currentState.currentScreen) {
                    setState { copy(currentScreen = event.screen) }
                }
            }
            is ThemisContract.Event.SetLanguage -> {
                writeStorageItem(LANGUAGE_STORAGE_KEY, if (event.preferRussian) "ru" else "en")
                setState { copy(preferRussian = event.preferRussian, languageChosen = true) }
            }
            is ThemisContract.Event.UpdateSettings -> controller.updateSettings(event.settings)
            is ThemisContract.Event.SelectHistoryMarket -> controller.selectHistoryMarket(event.marketId)
            is ThemisContract.Event.InspectStepMarket -> controller.inspectStepMarket(event.marketId)
            ThemisContract.Event.DismissInspectedStep -> controller.clearInspectedStep()
            ThemisContract.Event.SyncNow -> controller.syncNow()
            is ThemisContract.Event.CopyToClipboard -> copyTextToClipboard(event.text)
            is ThemisContract.Event.RequestIcon -> requestIcon(event.iconPath)
        }
    }

    fun getCachedIcon(iconPath: String): ImageBitmap? =
        _icons.value[iconPath] ?: controller.getCachedIconBitmap(iconPath)

    /**
     * Запрашивает асинхронную загрузку статической иконки.
     * Повторные запросы для уже загружающегося или отсутствующего файла игнорируются.
     */
    private fun requestIcon(iconPath: String) {
        if (iconPath.isBlank()) return
        if (iconPath in _icons.value || iconPath in inFlightIcons || iconPath in failedIcons) return

        controller.getCachedIconBitmap(iconPath)?.let { cached ->
            _icons.update { it + (iconPath to cached) }
            return
        }

        inFlightIcons += iconPath
        scope.launch {
            val bitmap = try {
                controller.loadIconBitmap(iconPath)
            } catch (_: Throwable) {
                null
            } finally {
                inFlightIcons.remove(iconPath)
            }

            if (bitmap != null) {
                _icons.update { it + (iconPath to bitmap) }
            } else {
                failedIcons += iconPath
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                _nowEpochSeconds.value = currentEpochSeconds()
            }
        }
    }

    /** Идемпотентное завершение: отмена тикера и закрытие [AppController]. Вызывается из [onCleared]. */
    fun close() {
        if (closed) return
        closed = true
        tickerJob?.cancel()
        scope.cancel()
        controller.close()
    }

    override fun onCleared() {
        close()
    }

    companion object {
        private const val LANGUAGE_STORAGE_KEY = "poe2themis.language.v1"

        private fun hasStoredLanguage(): Boolean =
            readStorageItem(LANGUAGE_STORAGE_KEY) in setOf("ru", "en")

        /** Сохранённый выбор важнее языка браузера; при первом запуске предвыбираем язык браузера. */
        private fun initialPreferRussian(): Boolean =
            when (readStorageItem(LANGUAGE_STORAGE_KEY)) {
                "ru" -> true
                "en" -> false
                else -> browserLanguageIsRussian() ?: true
            }

        /** Фабрика для composable `viewModel()`: корневой VM без явного конструктора. */
        fun factory(autoStart: Boolean = true): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    ThemisViewModel(autoStart = autoStart) as T
            }
    }
}
