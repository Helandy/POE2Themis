package com.poe2themis.presentation.viewmodel

import androidx.compose.ui.graphics.ImageBitmap
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.platform.copyTextToClipboard
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.scheduler.AppController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
 */
class ThemisViewModel(
    private val controller: AppController = AppController(),
    autoStart: Boolean = true,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var started = false

    private val _uiState = MutableStateFlow(ThemisUiState(dashboard = controller.state.value))
    val uiState: StateFlow<ThemisUiState> = _uiState.asStateFlow()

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
                _uiState.update { it.copy(dashboard = dashboard) }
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

    fun selectScreen(screen: ThemisScreen) {
        _uiState.update { current ->
            if (current.currentScreen == screen) current else current.copy(currentScreen = screen)
        }
    }

    fun toggleLanguage() {
        _uiState.update { it.copy(preferRussian = !it.preferRussian) }
    }

    fun updateSettings(newSettings: AppSettings) {
        controller.updateSettings(newSettings)
    }

    fun selectHistoryMarket(marketId: String) {
        controller.selectHistoryMarket(marketId)
    }

    fun inspectStepMarket(marketId: String) {
        controller.inspectStepMarket(marketId)
    }

    fun dismissInspectedStep() {
        controller.clearInspectedStep()
    }

    fun syncNow() {
        controller.syncNow()
    }

    fun copyToClipboard(text: String) {
        copyTextToClipboard(text)
    }

    fun getCachedIcon(iconPath: String): ImageBitmap? =
        _icons.value[iconPath] ?: controller.getCachedIconBitmap(iconPath)

    /**
     * Запрашивает асинхронную загрузку статической иконки.
     * Повторные запросы для уже загружающегося или отсутствующего файла игнорируются.
     */
    fun requestIcon(iconPath: String) {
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

    override fun close() {
        tickerJob?.cancel()
        scope.cancel()
        controller.close()
    }
}
