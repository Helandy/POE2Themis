package com.poe2themis.domain.analytics

import com.poe2themis.domain.usecase.*

import com.poe2themis.domain.model.MarketEntry
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AggregateMarketsByMarketUseCaseTest {

    private val aggregate = AggregateMarketsByMarketUseCase()
    private val buildQuotes = BuildPairQuotesUseCase()

    @Test
    fun `aggregateByMarket with fewer than 3 hours trims range pair instead of raw min-max`() {
        val h1 = MarketEntry(
            league = "Standard",
            marketId = "rune|chaos",
            currencyA = "rune_iron",
            currencyB = "chaos",
            volumeA = 100,
            volumeB = 220,
            lowestStockA = 5,
            lowestStockB = 10,
            highestStockA = 50,
            highestStockB = 100,
            lowestRateAtoB = 2.0,
            highestRateAtoB = 2.4,
            lowestRateBtoA = 0.41,
            highestRateBtoA = 0.50,
            timestamp = 1000L,
        )
        val h2 = MarketEntry(
            league = "Standard",
            marketId = "rune|chaos",
            currencyA = "rune_iron",
            currencyB = "chaos",
            volumeA = 150,
            volumeB = 420,
            lowestStockA = 2,
            lowestStockB = 8,
            highestStockA = 80,
            highestStockB = 200,
            lowestRateAtoB = 2.5,
            highestRateAtoB = 3.0,
            lowestRateBtoA = 0.33,
            highestRateBtoA = 0.40,
            timestamp = 4600L,
        )

        val result = aggregate(listOf(h1, h2))
        assertEquals(1, result.size)

        val agg = result.first()
        assertEquals(250L, agg.volumeA)
        assertEquals(640L, agg.volumeB)
        assertEquals(2L, agg.lowestStockA)
        assertEquals(8L, agg.lowestStockB)
        assertEquals(80L, agg.highestStockA)
        assertEquals(200L, agg.highestStockB)
        // 2 часа — перцентиль недостоверен: пара (2.0..3.0) ужата на 10% размаха -> 2.1..2.9
        assertEquals(2.1, agg.lowestRateAtoB, 1e-9)
        assertEquals(2.9, agg.highestRateAtoB, 1e-9)
        assertEquals(0.347, agg.lowestRateBtoA, 1e-9)
        assertEquals(0.483, agg.highestRateBtoA, 1e-9)
        assertEquals(4600L, agg.timestamp)
    }

    @Test
    fun `buildPairQuotes puts base currency on the right and computes spread`() {
        val runeVsChaos = MarketEntry(
            league = "Standard",
            marketId = "chaos|rune",
            currencyA = "chaos",
            currencyB = "rune_iron",
            volumeA = 500,
            volumeB = 200,
            lowestStockA = 1,
            lowestStockB = 1,
            highestStockA = 100,
            highestStockB = 40,
            lowestRateAtoB = 1.0 / 3.0,
            highestRateAtoB = 0.5,
            lowestRateBtoA = 2.0,
            highestRateBtoA = 3.0,
            timestamp = 1000L,
        )

        val quotes = buildQuotes(listOf(runeVsChaos))
        assertEquals(1, quotes.size)

        val q = quotes.first()
        assertEquals("rune_iron", q.itemCurrency)
        assertEquals("chaos", q.quoteCurrency)
        assertEquals(2.0, q.buyPrice)
        assertEquals(3.0, q.sellPrice)
        assertTrue(abs(q.absoluteDiff - 1.0) < 1e-9)
        assertTrue(abs(q.profitPercent - 50.0) < 1e-9)
        assertEquals(200L, q.itemVolume)
        assertEquals(500L, q.quoteVolume)
    }

    @Test
    fun `aggregateByMarket trims bottom 10 and top 10 percent outlier hours`() {
        val hours = (1..11).map { i ->
            val low = if (i == 1) 1.0 else 100.0
            val high = if (i == 11) 490.0 else 120.0
            MarketEntry(
                league = "Standard",
                marketId = "spark|exalt",
                currencyA = "spark",
                currencyB = "exalt",
                volumeA = 10,
                volumeB = 1000,
                lowestStockA = 1,
                lowestStockB = 1,
                highestStockA = 10,
                highestStockB = 100,
                lowestRateAtoB = low,
                highestRateAtoB = high,
                lowestRateBtoA = 1.0 / high,
                highestRateBtoA = 1.0 / low,
                timestamp = i * 3600L,
            )
        }

        val agg = aggregate(hours, trimFraction = 0.10).single()
        // Sorted lows: [1, 100, 100, ..., 100] -> P10 = index 1.0 -> 100.0 (outlier 1.0 dropped)
        // Sorted highs: [120, 120, ..., 120, 490] -> P90 = index 9.0 -> 120.0 (outlier 490.0 dropped)
        assertEquals(100.0, agg.lowestRateAtoB)
        assertEquals(120.0, agg.highestRateAtoB)
    }

    @Test
    fun `withTrimmedRange trims both directions by 10 percent of span`() {
        val entry = MarketEntry(
            league = "Standard",
            marketId = "rune|chaos",
            currencyA = "rune_iron",
            currencyB = "chaos",
            volumeA = 100,
            volumeB = 500,
            lowestStockA = 1,
            lowestStockB = 1,
            highestStockA = 10,
            highestStockB = 50,
            lowestRateAtoB = 10.0,
            highestRateAtoB = 20.0,
            lowestRateBtoA = 0.05,
            highestRateBtoA = 0.10,
            timestamp = 1000L,
        )

        val trimmed = entry.withTrimmedRange()
        assertEquals(11.0, trimmed.lowestRateAtoB, 1e-9)
        assertEquals(19.0, trimmed.highestRateAtoB, 1e-9)
        assertEquals(0.055, trimmed.lowestRateBtoA, 1e-9)
        assertEquals(0.095, trimmed.highestRateBtoA, 1e-9)

        // Котировки строятся из уже обрезанных границ — без повторного отсечения.
        val q = buildQuotes(listOf(trimmed)).single()
        assertEquals(11.0, q.buyPrice, 1e-9)
        assertEquals(19.0, q.sellPrice, 1e-9)
        assertEquals(8.0, q.absoluteDiff, 1e-9)
    }

    @Test
    fun `aggregateByMarket with a single hour trims range pair`() {
        val entry = MarketEntry(
            league = "Standard",
            marketId = "rune|chaos",
            currencyA = "rune_iron",
            currencyB = "chaos",
            volumeA = 100,
            volumeB = 500,
            lowestStockA = 1,
            lowestStockB = 1,
            highestStockA = 10,
            highestStockB = 50,
            lowestRateAtoB = 10.0,
            highestRateAtoB = 20.0,
            lowestRateBtoA = 0.05,
            highestRateBtoA = 0.10,
            timestamp = 1000L,
        )

        val agg = aggregate(listOf(entry)).single()
        assertEquals(11.0, agg.lowestRateAtoB, 1e-9)
        assertEquals(19.0, agg.highestRateAtoB, 1e-9)
        assertEquals(0.055, agg.lowestRateBtoA, 1e-9)
        assertEquals(0.095, agg.highestRateBtoA, 1e-9)
    }
}
