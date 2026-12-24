package com.poe2themis.scheduler

import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.TimeWindow

internal data class CyclesCacheKey(
    val league: String,
    val timestamp: Long?,
    val timeWindow: TimeWindow,
    val minPairVolume: Long,
    val minProfitPercent: Double,
    val maxCycleLength: Int,
    val excludedCurrenciesRaw: String,
    val marketCount: Int,
    val catalogSize: Int,
    val matcherSize: Int,
)

/** Кэш дорогих пересчётов AppController: циклы по режимам и исторические медианные курсы. */
internal class MarketComputationCache {

    private var cachedCyclesKey: CyclesCacheKey? = null
    private var cachedCyclesByMode: Map<RateMode, List<ArbitrageCycle>> = emptyMap()
    private var cachedHistoryKey: Triple<String, Long, Int>? = null
    private var cachedHistoryMidRates: Map<String, List<Double>> = emptyMap()

    /** Возвращает циклы по режимам, пересчитывая только при смене [key] или пустом кэше. */
    fun cycles(
        key: CyclesCacheKey,
        computeAll: () -> Map<RateMode, List<ArbitrageCycle>>,
    ): Map<RateMode, List<ArbitrageCycle>> {
        if (cachedCyclesKey == key && cachedCyclesByMode.isNotEmpty()) return cachedCyclesByMode
        return computeAll().also {
            cachedCyclesKey = key
            cachedCyclesByMode = it
        }
    }

    /** Возвращает исторические медианные курсы, пересчитывая только при смене [key]. */
    fun historicalMidRates(
        key: Triple<String, Long, Int>,
        load: () -> Map<String, List<Double>>,
    ): Map<String, List<Double>> {
        if (cachedHistoryKey == key) return cachedHistoryMidRates
        return load().also {
            cachedHistoryKey = key
            cachedHistoryMidRates = it
        }
    }
}
