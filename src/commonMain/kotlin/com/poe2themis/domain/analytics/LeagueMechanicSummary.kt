package com.poe2themis.domain.analytics

import com.poe2themis.domain.model.MarketCategory

/** Агрегированная оценка категории предметов лиги (сущности, разлом, руны и т.д.). */
data class LeagueMechanicSummary(
    val category: MarketCategory,
    val items: List<LeagueCurrencyValuation>,
    val totalVolumeDivine: Double,
    val avgPriceDivine: Double,
    val maxPriceDivine: Double,
    val avgPriceChaos: Double,
) {
    val itemCount: Int get() = items.size
}
