package com.poe2themis.presentation.viewmodel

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

/**
 * Единое состояние UI для корневого экрана [com.poe2themis.presentation.Poe2ThemisApp].
 * Секундный таймер обратного отсчёта вынесен в отдельный поток `nowEpochSeconds` во ViewModel,
 * чтобы не вызывать перекомпозицию всего дерева экранов каждую секунду.
 *
 * @property currentScreen Текущий активный раздел интерфейса.
 * @property preferRussian Если `true`, названия предметов выводятся на русском языке.
 * @property dashboard Текущее состояние рынка, фильтров, циклов арбитража и истории.
 */
data class ThemisUiState(
    val currentScreen: ThemisScreen = ThemisScreen.RECOMMENDATIONS,
    val preferRussian: Boolean = true,
    val dashboard: DashboardState = DashboardState(),
)
