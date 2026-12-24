package com.poe2themis.scheduler

import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuote
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.SpreadOpportunity
import com.poe2themis.domain.model.TimeWindow

/**
 * Ключ базового пересчёта: всё, от чего зависят сами расчёты, но НЕ пороги
 * (minProfit/minSpread/minAnomaly) — они применяются пост-фильтром поверх
 * закэшированного результата, а не инвалидируют кэш.
 */
internal data class BaseComputationKey(
    val league: String,
    val timestamp: Long?,
    val timeWindow: TimeWindow,
    val excludedCurrenciesRaw: String,
    val marketCount: Int,
    val catalogSize: Int,
    val matcherSize: Int,
)

/** Дорогой базовый результат: циклы без порога профита, все пары/спреды/аномалии без порогов. */
internal data class BaseComputation(
    val cyclesByMode: Map<RateMode, List<ArbitrageCycle>>,
    val pairQuotes: List<PairQuote>,
    val spreads: List<SpreadOpportunity>,
    val anomalies: List<PriceAnomaly>,
)

/**
 * Кэш дорогих пересчётов AppController.
 *
 * Один базовый пересчёт на [BaseComputationKey] + под-кэш по `minPairVolume`
 * (объём реально режет рёбра графа, поэтому для каждого уровня объёма свой
 * набор, но повторные переключения между уровнями — мгновенные попадания).
 */
internal class MarketComputationCache {

    private var cachedBaseKey: BaseComputationKey? = null
    private val byVolume = LinkedHashMap<Long, BaseComputation>()
    private var cachedHistoryKey: Triple<String, Long, Int>? = null
    private var cachedHistoryMidRates: Map<String, List<Double>> = emptyMap()
    private var cachedAggregationKey: Triple<String, Long, Long>? = null
    private var cachedAggregated: List<MarketEntry> = emptyList()

    fun baseComputation(
        key: BaseComputationKey,
        minPairVolume: Long,
        compute: () -> BaseComputation,
    ): BaseComputation {
        if (cachedBaseKey != key) {
            cachedBaseKey = key
            byVolume.clear()
        }
        byVolume[minPairVolume]?.let { return it }
        return compute().also {
            byVolume[minPairVolume] = it
            // Держим не более 4 уровней объёма (пресетов в UI — 6, но частые
            // переключения обычно между двумя-тремя соседними).
            while (byVolume.size > MAX_VOLUME_LEVELS) {
                byVolume.remove(byVolume.keys.first())
            }
        }
    }

    /** Агрегация 24-часового окна: переключать 1ч ↔ 24ч без повторного прогона по ~100k записей. */
    fun aggregatedMarkets(
        key: Triple<String, Long, Long>,
        compute: () -> List<MarketEntry>,
    ): List<MarketEntry> {
        if (cachedAggregationKey == key) return cachedAggregated
        return compute().also {
            cachedAggregationKey = key
            cachedAggregated = it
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

    private companion object {
        const val MAX_VOLUME_LEVELS = 4
    }
}
