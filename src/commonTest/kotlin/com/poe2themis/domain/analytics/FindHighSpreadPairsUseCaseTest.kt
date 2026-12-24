package com.poe2themis.domain.analytics

import com.poe2themis.domain.usecase.*

import com.poe2themis.domain.model.MarketEntry
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FindHighSpreadPairsUseCaseTest {

    private val findSpread = FindHighSpreadPairsUseCase()
    private val findAnomalies = FindPriceAnomaliesUseCase()

    private fun entry(id: String, low: Double, high: Double) = MarketEntry(
        league = "Conquerors of Wraeclast",
        marketId = id,
        currencyA = "a",
        currencyB = "b",
        volumeA = 1000L,
        volumeB = 1000L,
        lowestStockA = 10L,
        lowestStockB = 10L,
        highestStockA = 100L,
        highestStockB = 100L,
        lowestRateAtoB = low,
        highestRateAtoB = high,
        lowestRateBtoA = 1.0 / high,
        highestRateBtoA = 1.0 / low,
        timestamp = 1766448000L,
    )

    @Test
    fun `finds high spread pairs sorted descending`() {
        val pairs = listOf(
            entry("tight", low = 1.0, high = 1.02),
            entry("wide", low = 1.0, high = 1.5),
            entry("medium", low = 1.0, high = 1.2),
        )

        val result = findSpread(pairs, minSpreadPercent = 10.0)
        assertEquals(listOf("wide", "medium"), result.map { it.entry.marketId })
    }

    @Test
    fun `detects price anomaly against historical median`() {
        val current = listOf(
            entry("stable", low = 10.0, high = 10.0),
            entry("spike", low = 14.0, high = 14.0),
        )
        val history = mapOf(
            "stable" to listOf(9.8, 10.0, 10.1),
            "spike" to listOf(10.0, 10.0, 10.2),
        )

        val anomalies = findAnomalies(current, history, minDeviationPercent = 20.0)
        assertEquals(1, anomalies.size)
        assertEquals("spike", anomalies.first().entry.marketId)
        assertTrue(abs(anomalies.first().deviationPercent - 40.0) < 0.01)
    }
}
