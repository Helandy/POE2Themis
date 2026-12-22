package com.poe2themis.domain.analytics

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuoteView

/**
 * Pure domain helpers for aggregating multiple hourly snapshots into a single
 * time-window entry per market and formatting intuitive buy/sell quote views.
 */
class MarketAggregator {

    /**
     * Aggregates multiple hourly snapshots per `marketId`.
     *
     * When [trimFraction] > 0 and there are at least 3 valid hourly samples for a side,
     * uses trimmed percentiles (P10 for lowest rates, P90 for highest rates) so single
     * fat-finger outlier hours (e.g. 1 Exalt or 490 Exalt) do not distort the range.
     */
    fun aggregateByMarket(
        entries: List<MarketEntry>,
        trimFraction: Double = DEFAULT_TRIM_FRACTION,
    ): List<MarketEntry> {
        if (entries.isEmpty()) return emptyList()
        val safeTrim = trimFraction.coerceIn(0.0, 0.4)

        return entries
            .groupBy { it.marketId }
            .values
            .map { group ->
                val first = group.first()
                var totalVolA = 0L
                var totalVolB = 0L
                var minStockA = Long.MAX_VALUE
                var minStockB = Long.MAX_VALUE
                var maxStockA = 0L
                var maxStockB = 0L
                var latestTimestamp = first.timestamp

                val lowRatesAB = ArrayList<Double>(group.size)
                val highRatesAB = ArrayList<Double>(group.size)
                val lowRatesBA = ArrayList<Double>(group.size)
                val highRatesBA = ArrayList<Double>(group.size)

                for (e in group) {
                    totalVolA += e.volumeA
                    totalVolB += e.volumeB
                    if (e.lowestStockA < minStockA) minStockA = e.lowestStockA
                    if (e.lowestStockB < minStockB) minStockB = e.lowestStockB
                    if (e.highestStockA > maxStockA) maxStockA = e.highestStockA
                    if (e.highestStockB > maxStockB) maxStockB = e.highestStockB
                    if (e.timestamp > latestTimestamp) latestTimestamp = e.timestamp

                    if (e.lowestRateAtoB.isValidPositive()) lowRatesAB += e.lowestRateAtoB
                    if (e.highestRateAtoB.isValidPositive()) highRatesAB += e.highestRateAtoB
                    if (e.lowestRateBtoA.isValidPositive()) lowRatesBA += e.lowestRateBtoA
                    if (e.highestRateBtoA.isValidPositive()) highRatesBA += e.highestRateBtoA
                }

                MarketEntry(
                    league = first.league,
                    marketId = first.marketId,
                    currencyA = first.currencyA,
                    currencyB = first.currencyB,
                    volumeA = totalVolA,
                    volumeB = totalVolB,
                    lowestStockA = if (minStockA == Long.MAX_VALUE) 0L else minStockA,
                    lowestStockB = if (minStockB == Long.MAX_VALUE) 0L else minStockB,
                    highestStockA = maxStockA,
                    highestStockB = maxStockB,
                    lowestRateAtoB = trimmedLow(lowRatesAB, safeTrim),
                    highestRateAtoB = trimmedHigh(highRatesAB, safeTrim),
                    lowestRateBtoA = trimmedLow(lowRatesBA, safeTrim),
                    highestRateBtoA = trimmedHigh(highRatesBA, safeTrim),
                    timestamp = latestTimestamp,
                )
            }
            .sortedBy { it.marketId }
    }

    /**
     * Builds buy/sell quote views with the more liquid base currency on the right.
     *
     * When [rangeTrimFraction] > 0 (e.g. for a single-hour snapshot where P10/P90 across
     * hours cannot be computed), trims that fraction off both ends of the [buy, sell] range.
     */
    fun buildPairQuotes(
        markets: List<MarketEntry>,
        rangeTrimFraction: Double = 0.0,
    ): List<PairQuoteView> {
        val safeTrim = rangeTrimFraction.coerceIn(0.0, 0.4)
        return markets
            .mapNotNull { entry -> toPairQuote(entry, safeTrim) }
            .sortedWith(
                compareByDescending<PairQuoteView> { it.profitPercent }
                    .thenByDescending { minOf(it.itemVolume, it.quoteVolume) },
            )
    }

    private fun toPairQuote(entry: MarketEntry, rangeTrimFraction: Double): PairQuoteView? {
        val rankA = quotePriority(entry.currencyA)
        val rankB = quotePriority(entry.currencyB)

        // Put the more liquid/common quote currency (Divine > Chaos > Exalted > ...) on the right
        // so prices read naturally: "1 Rune = 2.00 – 3.00 Chaos Orbs".
        val quoteIsB = rankB >= rankA

        val itemCurrency: String
        val quoteCurrency: String
        val buyPrice: Double
        val sellPrice: Double
        val itemVolume: Long
        val quoteVolume: Long

        if (quoteIsB) {
            itemCurrency = entry.currencyA
            quoteCurrency = entry.currencyB
            buyPrice = entry.lowestRateAtoB
            sellPrice = entry.highestRateAtoB
            itemVolume = entry.volumeA
            quoteVolume = entry.volumeB
        } else {
            itemCurrency = entry.currencyB
            quoteCurrency = entry.currencyA
            buyPrice = entry.lowestRateBtoA
            sellPrice = entry.highestRateBtoA
            itemVolume = entry.volumeB
            quoteVolume = entry.volumeA
        }

        if (!buyPrice.isValidPositive() || !sellPrice.isValidPositive()) return null

        val rawLow = minOf(buyPrice, sellPrice)
        val rawHigh = maxOf(buyPrice, sellPrice)
        val rawSpan = rawHigh - rawLow
        val low = if (rangeTrimFraction > 0.0 && rawSpan > 0.0) rawLow + rawSpan * rangeTrimFraction else rawLow
        val high = if (rangeTrimFraction > 0.0 && rawSpan > 0.0) rawHigh - rawSpan * rangeTrimFraction else rawHigh
        if (!low.isValidPositive() || !high.isValidPositive()) return null

        val absoluteDiff = (high - low).coerceAtLeast(0.0)
        val profitPercent = (absoluteDiff / low) * 100.0
        if (!profitPercent.isFinite()) return null

        return PairQuoteView(
            entry = entry,
            itemCurrency = itemCurrency,
            quoteCurrency = quoteCurrency,
            buyPrice = low,
            sellPrice = high,
            profitPercent = profitPercent,
            absoluteDiff = absoluteDiff,
            itemVolume = itemVolume,
            quoteVolume = quoteVolume,
        )
    }

    private fun trimmedLow(values: List<Double>, trimFraction: Double): Double {
        if (values.isEmpty()) return 0.0
        if (trimFraction <= 0.0 || values.size < 3) return values.min()
        return percentile(values.sorted(), trimFraction)
    }

    private fun trimmedHigh(values: List<Double>, trimFraction: Double): Double {
        if (values.isEmpty()) return 0.0
        if (trimFraction <= 0.0 || values.size < 3) return values.max()
        return percentile(values.sorted(), 1.0 - trimFraction)
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.size == 1) return sorted.first()
        val index = p.coerceIn(0.0, 1.0) * (sorted.size - 1)
        val lower = index.toInt()
        val upper = minOf(lower + 1, sorted.lastIndex)
        val weight = index - lower
        return sorted[lower] + (sorted[upper] - sorted[lower]) * weight
    }

    private fun Double.isValidPositive(): Boolean = isFinite() && this > 0.0

    companion object {
        const val DEFAULT_TRIM_FRACTION = 0.10

        fun quotePriority(rawId: String): Int {
            val segment = rawId.trim().substringAfterLast('/').lowercase()
            return when {
                segment == "divine" || segment == "currencymodvalues" -> 100
                segment == "chaos" || segment == "currencyrerollrare" -> 90
                segment == "exalt" || segment == "exalted" || segment == "currencyaddmodtorare" -> 80
                segment == "annul" || segment == "currencyremovemod" -> 70
                segment == "regal" || segment == "currencyupgrademagictorare" -> 60
                segment == "alchemy" || segment == "currencyupgradetorare" -> 50
                segment == "vaal" || segment == "vaals" || segment == "currencycorrupt" -> 40
                else -> 0
            }
        }
    }
}
