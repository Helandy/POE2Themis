package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.SpreadOpportunity

/** Пары с повышенным спредом ([MarketEntry.maxSpreadPercent]) выше порога. */
class FindHighSpreadPairsUseCase {

    /** Сортирует по убыванию спреда, при равенстве — по меньшему объёму пары. */
    operator fun invoke(
        markets: List<MarketEntry>,
        minSpreadPercent: Double = 5.0,
        limit: Int = 50,
    ): List<SpreadOpportunity> {
        return markets
            .mapNotNull { entry ->
                val spread = entry.maxSpreadPercent
                if (!spread.isFinite() || spread < minSpreadPercent) return@mapNotNull null
                SpreadOpportunity(
                    entry = entry,
                    spreadPercent = spread,
                    midRateAtoB = entry.midRateAtoB,
                )
            }
            .sortedWith(
                compareByDescending<SpreadOpportunity> { it.spreadPercent }
                    .thenByDescending { it.entry.minVolume },
            )
            .take(limit)
    }
}
