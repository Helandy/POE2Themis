package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.MarketEntry

/** Агрегация часовых снимков в один [MarketEntry] на `marketId` за окно; границы курсов сглаживаются перцентилями P10/P90. */
class AggregateMarketsByMarketUseCase {

    /**
     * Группирует по `marketId`, суммирует объёмы и берёт последний `timestamp`.
     * `trimFraction` обрезает концы распределения курсов (только при 3+ наблюдениях).
     */
    operator fun invoke(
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
    /** Нижняя граница: минимум или перцентиль P10 при обрезке. */
    private fun trimmedLow(values: List<Double>, trimFraction: Double): Double {
        if (values.isEmpty()) return 0.0
        if (trimFraction <= 0.0 || values.size < 3) return values.min()
        return percentile(values.sorted(), trimFraction)
    }

    /** Верхняя граница: максимум или перцентиль P90 при обрезке. */
    private fun trimmedHigh(values: List<Double>, trimFraction: Double): Double {
        if (values.isEmpty()) return 0.0
        if (trimFraction <= 0.0 || values.size < 3) return values.max()
        return percentile(values.sorted(), 1.0 - trimFraction)
    }

    /** Перцентиль `p` (0.0–1.0) в отсортированном списке, с линейной интерполяцией. */
    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.size == 1) return sorted.first()
        val index = p.coerceIn(0.0, 1.0) * (sorted.size - 1)
        val lower = index.toInt()
        val upper = minOf(lower + 1, sorted.lastIndex)
        val weight = index - lower
        return sorted[lower] + (sorted[upper] - sorted[lower]) * weight
    }

    /** Конечное строго положительное значение курса. */
    private fun Double.isValidPositive(): Boolean = isFinite() && this > 0.0

    companion object {
        const val DEFAULT_TRIM_FRACTION = 0.10
    }
}
