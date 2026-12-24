package com.poe2themis.presentation.viewmodel

import com.poe2themis.data.settings.AppSettings
import com.poe2themis.presentation.mvi.UiEvent
import com.poe2themis.presentation.mvi.UiState
import com.poe2themis.scheduler.DashboardState

/**
 * Доступные разделы боковой навигации приложения.
 *
 * @property title Отображаемая подпись раздела на русском языке.
 * @property badge Короткое обозначение для иконки в `NavigationRail`.
 */
enum class ThemisScreen(val title: String, val badge: String) {
    RECOMMENDATIONS("Рынок", "BF"),
    LEAGUE_MECHANICS("Лиг механики", "LM"),
    ANALYTICS("Аномалии и спред", "%"),
    HISTORY("История", "H"),
    SETTINGS("Настройки", "⚙"),
}

/** MVI-контракт корневого экрана приложения. */
interface ThemisContract {

    /**
     * Состояние корневого экрана. Секундный таймер обратного отсчёта и кэш иконок
     * намеренно вынесены за пределы [State] в отдельные потоки в ViewModel,
     * чтобы не вызывать перекомпозицию всего дерева экранов каждую секунду
     * и при каждой загрузке иконки.
     */
    data class State(
        val currentScreen: ThemisScreen = ThemisScreen.RECOMMENDATIONS,
        val preferRussian: Boolean = true,
        /** Пользователь уже выбирал язык (сохранён в localStorage); иначе при первом запуске показывается диалог выбора. */
        val languageChosen: Boolean = false,
        val dashboard: DashboardState = DashboardState(),
    ) : UiState

    sealed interface Event : UiEvent {
        data class SelectScreen(val screen: ThemisScreen) : Event
        data class SetLanguage(val preferRussian: Boolean) : Event
        data class UpdateSettings(val settings: AppSettings) : Event
        data class SelectHistoryMarket(val marketId: String) : Event
        data class InspectStepMarket(val marketId: String) : Event
        data object DismissInspectedStep : Event
        data object SyncNow : Event
        data class CopyToClipboard(val text: String) : Event
        data class RequestIcon(val iconPath: String) : Event
    }
}
