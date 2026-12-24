package com.poe2themis.domain.analytics

import com.poe2themis.domain.model.MarketCategory

/** Оценка одной валюты лиги: цены в Divine/Chaos, объёмы и пошлина в золоте. */
data class LeagueCurrencyValuation(
    val rawId: String,
    val category: MarketCategory,
    val priceInDivine: Double?,
    val priceInChaos: Double?,
    val directDivine: Boolean,
    val directChaos: Boolean,
    val hourlyVolume: Long,
    val volumeInDivine: Double,
    val goldFee: Int,
)
