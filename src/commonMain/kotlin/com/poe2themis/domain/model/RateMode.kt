package com.poe2themis.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class RateMode(val label: String, val description: String) {
    CONSERVATIVE("Консервативный", "Наихудший курс из диапазона (меньше ложных сигналов)"),
    MID("Средний", "Геометрическое среднее между мин. и макс. (рекомендуется)"),
    AGGRESSIVE("Агрессивный", "Лучший курс из диапазона (больше сигналов, выше риск)"),
}
