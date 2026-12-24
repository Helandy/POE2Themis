package com.poe2themis.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TimeWindow(val label: String, val hours: Int) {
    HOUR_1("1 час", 1),
    HOURS_24("24 часа", 24),
}
