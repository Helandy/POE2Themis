package com.poe2themis.domain.analytics

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.SpreadOpportunity
import kotlin.math.abs

class MarketAnalyzer {

    fun findHighSpreadPairs(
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

    fun findPriceAnomalies(
        currentMarkets: List<MarketEntry>,
        historicalMidRatesByMarketId: Map<String, List<Double>>,
        minDeviationPercent: Double = 15.0,
        minSamples: Int = 2,
        limit: Int = 50,
    ): List<PriceAnomaly> {
        return currentMarkets
            .mapNotNull { entry ->
                val currentRate = entry.midRateAtoB
                if (!currentRate.isFinite() || currentRate <= 0.0) return@mapNotNull null

                val samples = historicalMidRatesByMarketId[entry.marketId]
                    ?.filter { it.isFinite() && it > 0.0 }
                    .orEmpty()
                if (samples.size < minSamples) return@mapNotNull null

                val baseline = median(samples)
                if (baseline <= 0.0) return@mapNotNull null

                val deviationPercent = ((currentRate - baseline) / baseline) * 100.0
                if (abs(deviationPercent) < minDeviationPercent) return@mapNotNull null

                PriceAnomaly(
                    entry = entry,
                    currentRateAtoB = currentRate,
                    baselineRateAtoB = baseline,
                    deviationPercent = deviationPercent,
                    sampleCount = samples.size,
                )
            }
            .sortedByDescending { abs(it.deviationPercent) }
            .take(limit)
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        } else {
            sorted[mid]
        }
    }
}
