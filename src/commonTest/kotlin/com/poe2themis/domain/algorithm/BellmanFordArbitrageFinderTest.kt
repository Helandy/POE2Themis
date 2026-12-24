package com.poe2themis.domain.algorithm

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BellmanFordArbitrageFinderTest {

    private val finder = BellmanFordArbitrageFinder()

    private fun market(
        a: String,
        b: String,
        rateAtoB: Double,
        rateBtoA: Double = 1.0 / rateAtoB,
        volA: Long = 1000L,
        volB: Long = 1000L,
        league: String = "Conquerors of Wraeclast",
    ): MarketEntry = MarketEntry(
        league = league,
        marketId = "$a|$b",
        currencyA = a,
        currencyB = b,
        volumeA = volA,
        volumeB = volB,
        lowestStockA = 10L,
        lowestStockB = 10L,
        highestStockA = 100L,
        highestStockB = 100L,
        lowestRateAtoB = rateAtoB,
        highestRateAtoB = rateAtoB,
        lowestRateBtoA = rateBtoA,
        highestRateBtoA = rateBtoA,
        timestamp = 1766448000L,
    )

    @Test
    fun `finds profitable triangular arbitrage cycle`() {
        // A -> B (2.0), B -> C (3.0), C -> A (0.2) => 2 * 3 * 0.2 = 1.2 (+20%)
        val markets = listOf(
            market("a", "b", rateAtoB = 2.0, rateBtoA = 0.45),
            market("b", "c", rateAtoB = 3.0, rateBtoA = 0.30),
            market("c", "a", rateAtoB = 0.2, rateBtoA = 4.5),
        )

        val cycles = finder.findCycles(
            markets = markets,
            rateMode = RateMode.MID,
            minProfitPercent = 5.0,
            maxCycleLength = 4,
        )

        assertEquals(1, cycles.size)
        val cycle = cycles.first()
        assertEquals(3, cycle.steps.size)
        assertTrue(abs(cycle.profitPercent - 20.0) < 0.01, "Expected ~20% profit, got ${cycle.profitPercent}")
    }

    @Test
    fun `returns empty list on balanced market`() {
        val markets = listOf(
            market("a", "b", rateAtoB = 2.0),
            market("b", "c", rateAtoB = 3.0),
            market("c", "a", rateAtoB = 1.0 / 6.0),
        )

        val cycles = finder.findCycles(markets = markets, minProfitPercent = 0.5)
        assertTrue(cycles.isEmpty())
    }

    @Test
    fun `respects minProfitPercent and maxCycleLength`() {
        // 1.05x (+5%) 3-step cycle
        val markets = listOf(
            market("a", "b", rateAtoB = 1.0, rateBtoA = 0.9),
            market("b", "c", rateAtoB = 1.0, rateBtoA = 0.9),
            market("c", "a", rateAtoB = 1.05, rateBtoA = 0.9),
        )

        assertTrue(finder.findCycles(markets, minProfitPercent = 10.0, maxCycleLength = 4).isEmpty())
        assertTrue(finder.findCycles(markets, minProfitPercent = 3.0, maxCycleLength = 2).isEmpty())
        assertEquals(1, finder.findCycles(markets, minProfitPercent = 3.0, maxCycleLength = 3).size)
    }

    @Test
    fun `finds cycle in disconnected graph component`() {
        val markets = listOf(
            // Balanced component 1
            market("chaos", "divine", rateAtoB = 0.01),
            // Profitable component 2 (x -> y -> z -> x = 1.10)
            market("x", "y", rateAtoB = 2.0, rateBtoA = 0.45),
            market("y", "z", rateAtoB = 1.1, rateBtoA = 0.85),
            market("z", "x", rateAtoB = 0.5, rateBtoA = 1.8),
        )

        val cycles = finder.findCycles(markets, minProfitPercent = 5.0)
        assertEquals(1, cycles.size)
        assertTrue(abs(cycles.first().profitPercent - 10.0) < 0.01)
    }

    @Test
    fun `preserves rate bounds and stock ranges on arbitrage edges`() {
        val entry = MarketEntry(
            league = "Conquerors of Wraeclast",
            marketId = "a|b",
            currencyA = "a",
            currencyB = "b",
            volumeA = 1000L,
            volumeB = 2500L,
            lowestStockA = 12L,
            lowestStockB = 34L,
            highestStockA = 120L,
            highestStockB = 340L,
            lowestRateAtoB = 2.0,
            highestRateAtoB = 3.0,
            lowestRateBtoA = 0.4,
            highestRateBtoA = 0.5,
            timestamp = 1766448000L,
        )

        val cycles = finder.findCycles(
            markets = listOf(entry),
            rateMode = RateMode.AGGRESSIVE,
            minProfitPercent = 1.0,
            maxCycleLength = 2,
        )

        assertEquals(1, cycles.size)
        val stepAB = cycles.first().steps.first { it.from == "a" && it.to == "b" }
        assertTrue(abs(stepAB.rate - 2.9) < 1e-9, "Expected aggressive rate trimmed by 10% (2.9), got ${stepAB.rate}")
        assertEquals(2.0, stepAB.lowestRate)
        assertEquals(3.0, stepAB.highestRate)
        assertEquals(0.4, stepAB.reverseLowestRate)
        assertEquals(0.5, stepAB.reverseHighestRate)
        assertEquals(12L, stepAB.lowestStockFrom)
        assertEquals(120L, stepAB.highestStockFrom)
        assertEquals(34L, stepAB.lowestStockTo)
        assertEquals(340L, stepAB.highestStockTo)

        val stepBA = cycles.first().steps.first { it.from == "b" && it.to == "a" }
        assertTrue(abs(stepBA.rate - 0.49) < 1e-9, "Expected aggressive reverse rate trimmed by 10% (0.49), got ${stepBA.rate}")
        assertEquals(0.4, stepBA.lowestRate)
        assertEquals(0.5, stepBA.highestRate)
        assertEquals(2.0, stepBA.reverseLowestRate)
        assertEquals(3.0, stepBA.reverseHighestRate)
        assertEquals(34L, stepBA.lowestStockFrom)
        assertEquals(340L, stepBA.highestStockFrom)
        assertEquals(12L, stepBA.lowestStockTo)
        assertEquals(120L, stepBA.highestStockTo)
    }

    @Test
    fun `keeps shorter profitable cycle when a stronger negative cycle is added`() {
        // High-volume 2-step cycle: chaos -> breach -> chaos (1.2 * 1.2 = 1.44, +44%)
        val shortCycleMarket = MarketEntry(
            league = "Standard",
            marketId = "chaos|breach",
            currencyA = "chaos",
            currencyB = "breach",
            volumeA = 25_000L,
            volumeB = 25_000L,
            lowestStockA = 100L,
            lowestStockB = 100L,
            highestStockA = 5_000L,
            highestStockB = 5_000L,
            lowestRateAtoB = 1.0,
            highestRateAtoB = 1.25,
            lowestRateBtoA = 1.0,
            highestRateBtoA = 1.25,
            timestamp = 1766448000L,
        )
        // Lower-volume 4-step cycle passing through `chaos` with much higher profit
        val maskingMarkets = listOf(
            market("chaos", "x", rateAtoB = 5.0, rateBtoA = 0.01, volA = 600L, volB = 600L),
            market("x", "y", rateAtoB = 5.0, rateBtoA = 0.01, volA = 600L, volB = 600L),
            market("y", "z", rateAtoB = 5.0, rateBtoA = 0.01, volA = 600L, volB = 600L),
            market("z", "chaos", rateAtoB = 5.0, rateBtoA = 0.01, volA = 600L, volB = 600L),
        )

        val withoutMasking = finder.findCycles(
            markets = listOf(shortCycleMarket),
            rateMode = RateMode.AGGRESSIVE,
            minProfitPercent = 1.0,
            maxCycleLength = 3,
        )
        val withMasking = finder.findCycles(
            markets = listOf(shortCycleMarket) + maskingMarkets,
            rateMode = RateMode.AGGRESSIVE,
            minProfitPercent = 1.0,
            maxCycleLength = 3,
        )

        assertTrue(withoutMasking.any { it.steps.size == 2 })
        assertTrue(withMasking.any { it.steps.size == 2 }, "2-step cycle must remain visible when lower-volume edges are added")
    }

    @Test
    fun `preserves high-volume cycles when more than 500 low-volume cycles have higher profit`() {
        val highVolumeMarket = market(
            a = "chaos",
            b = "divine",
            rateAtoB = 1.05,
            rateBtoA = 1.05,
            volA = 2_000L,
            volB = 2_000L,
        )
        // 600 low-volume (vol = 10) 2-step cycles with much higher profit (+400%)
        val lowVolumeMarkets = (1..600).map { i ->
            market(
                a = "junk_a_$i",
                b = "junk_b_$i",
                rateAtoB = 2.5,
                rateBtoA = 2.0,
                volA = 10L,
                volB = 10L,
            )
        }

        val allCycles = finder.findCycles(
            markets = lowVolumeMarkets + highVolumeMarket,
            rateMode = RateMode.MID,
            minProfitPercent = 1.0,
            maxCycleLength = 3,
        )
        val highVolOnly = finder.findCycles(
            markets = listOf(highVolumeMarket),
            rateMode = RateMode.MID,
            minProfitPercent = 1.0,
            maxCycleLength = 3,
        )

        val highVolSignatures = highVolOnly.map { it.signature }.toSet()
        val allSignatures = allCycles.map { it.signature }.toSet()

        assertEquals(601, allCycles.size)
        assertTrue(
            highVolSignatures.all { it in allSignatures },
            "All cycles from >=500 volume filter must also appear in unfiltered results",
        )
    }
}
