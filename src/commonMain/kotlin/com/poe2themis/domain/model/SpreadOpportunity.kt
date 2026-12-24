package com.poe2themis.domain.model


/** Пара валют с повышенным спредом между нижней и верхней границей курса. */

data class SpreadOpportunity(
    val entry: MarketEntry,
    val spreadPercent: Double,
    val midRateAtoB: Double,
)
