package com.poe2themis.domain.model


/** Отклонение текущего курса пары от медианы за последние 48 часов. */

data class PriceAnomaly(
    val entry: MarketEntry,
    val currentRateAtoB: Double,
    val baselineRateAtoB: Double,
    val deviationPercent: Double,
    val sampleCount: Int,
)
