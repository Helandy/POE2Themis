package com.poe2themis.scheduler

import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.domain.usecase.FindArbitrageCyclesUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.measureTime

/**
 * Замер стоимости пересчёта: холодный поиск циклов для всех режимов против
 * пост-фильтра по профиту и попадания в [MarketComputationCache].
 * Тест не ассертит время (флейки), а печатает замеры в stdout; корректность
 * пост-фильтра проверяется ассертами.
 */
class MarketComputationCacheBenchmarkTest {

    private val findCycles = FindArbitrageCyclesUseCase()

    /** Детерминированный псевдослучайный генератор (LCG), чтобы тест был воспроизводимым. */
    private class Lcg(seed: Long) {
        private var state = seed
        fun nextDouble(): Double {
            state = state * 6364136223846793005L + 1442695040888963407L
            return ((state ushr 11) and 2_147_483_647L).toDouble() / 2_147_483_648.0
        }
    }

    private fun syntheticMarkets(count: Int = 4500, currencies: Int = 250): List<MarketEntry> {
        val rng = Lcg(42L)
        val out = ArrayList<MarketEntry>(count)
        var i = 0
        while (out.size < count) {
            val a = rng.nextDouble() * currencies
            val b = rng.nextDouble() * currencies
            val from = a.toInt()
            val to = b.toInt()
            if (from == to) continue
            val id = "c$from|c$to"
            if (out.any { it.marketId == id }) continue
            val base = 0.2 + rng.nextDouble() * 5.0
            val spread = 0.05 + rng.nextDouble() * 0.6
            val low = base * (1.0 - spread)
            val high = base * (1.0 + spread)
            out += MarketEntry(
                league = "Standard",
                marketId = id,
                currencyA = "c$from",
                currencyB = "c$to",
                volumeA = (10 + rng.nextDouble() * 9000).toLong(),
                volumeB = (10 + rng.nextDouble() * 9000).toLong(),
                lowestStockA = 1, lowestStockB = 1,
                highestStockA = 100, highestStockB = 100,
                lowestRateAtoB = low, highestRateAtoB = high,
                lowestRateBtoA = 1.0 / high, highestRateBtoA = 1.0 / low,
                timestamp = 1_000L,
            )
            i++
        }
        return out
    }

    @Test
    fun `post-filtering cached cycles is far cheaper than recomputing all modes`() {
        val markets = syntheticMarkets()
        assertEquals(4500, markets.size)

        // Холодный базовый пересчёт: все режимы, minProfit=0.
        val coldMs = measureTime {
            val byMode = RateMode.entries.associateWith { mode ->
                findCycles(markets = markets, rateMode = mode, minProfitPercent = 0.0, maxCycleLength = 3)
            }
            // Сохраняем для пост-фильтра ниже через кэш.
            lastByMode = byMode
        }.toDouble(DurationUnit.MILLISECONDS)

        // Старый путь: тот же пересчёт на каждый фильтр (minProfit=3).
        val oldPathMs = measureTime {
            RateMode.entries.forEach { mode ->
                findCycles(markets = markets, rateMode = mode, minProfitPercent = 3.0, maxCycleLength = 3)
            }
        }.toDouble(DurationUnit.MILLISECONDS)

        // Новый путь: пост-фильтр закэшированного списка по нескольким порогам.
        val postFilterMs = measureTime {
            listOf(0.0, 3.0, 5.0, 10.0, 50.0).forEach { threshold ->
                RateMode.entries.forEach { mode ->
                    lastByMode.getValue(mode).filter { it.profitPercent >= threshold }
                }
            }
        }.toDouble(DurationUnit.MILLISECONDS)

        // Попадание в кэш.
        val cache = MarketComputationCache()
        val key = BaseComputationKey(
            league = "Standard", timestamp = 1_000L, timeWindow = TimeWindow.HOUR_1,
            excludedCurrenciesRaw = "", marketCount = markets.size, catalogSize = 0, matcherSize = 0,
        )
        val dummy = BaseComputation(lastByMode, emptyList(), emptyList(), emptyList())
        cache.baseComputation(key, 50L) { dummy }
        val hitMs = measureTime {
            repeat(5) { cache.baseComputation(key, 50L) { error("must hit cache") } }
        }.toDouble(DurationUnit.MILLISECONDS)

        // Корректность: пост-фильтр эквивалентен пересчёту с порогом.
        val recomputed = findCycles(markets = markets, rateMode = RateMode.MID, minProfitPercent = 5.0, maxCycleLength = 3)
        val postFiltered = lastByMode.getValue(RateMode.MID).filter { it.profitPercent >= 5.0 }
        assertEquals(recomputed.map { it.signature }, postFiltered.map { it.signature })

        println(
            "BENCH markets=${markets.size} cold3Modes=${coldMs.toInt()}ms " +
                "oldPath3Modes@3pct=${oldPathMs.toInt()}ms " +
                "postFilter5x3Modes=${postFilterMs.toInt()}ms cacheHit5x=${hitMs.toInt()}ms " +
                "cycles@0pct=${lastByMode.values.sumOf { it.size }}",
        )
        assertTrue(postFilterMs < coldMs, "post-filter should be much cheaper than cold recompute")
    }

    private companion object {
        lateinit var lastByMode: Map<RateMode, List<ArbitrageCycle>>
    }

}
