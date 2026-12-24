package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.MarketEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class FilterMarketsByVolumeUseCaseTest {

    private val filter = FilterMarketsByVolumeUseCase()

    private fun entry(
        id: String,
        a: String,
        b: String,
        volA: Long,
        volB: Long,
        rate: Double = 1.0,
    ) = MarketEntry(
        league = "Conquerors of Wraeclast",
        marketId = id,
        currencyA = a,
        currencyB = b,
        volumeA = volA,
        volumeB = volB,
        lowestStockA = 1,
        lowestStockB = 1,
        highestStockA = 10,
        highestStockB = 10,
        lowestRateAtoB = rate,
        highestRateAtoB = rate,
        lowestRateBtoA = if (rate > 0) 1.0 / rate else 0.0,
        highestRateBtoA = if (rate > 0) 1.0 / rate else 0.0,
        timestamp = 1766448000L,
    )

    @Test
    fun `filters low volume, excluded currencies, and invalid rates`() {
        val items = listOf(
            entry("ok", "chaos", "divine", volA = 500, volB = 100),
            entry("low", "chaos", "chance", volA = 10, volB = 500),
            entry("excluded", "gold", "chaos", volA = 5000, volB = 500),
            entry("invalid", "regal", "vaal", volA = 500, volB = 500, rate = 0.0),
        )

        val result = filter(
            entries = items,
            minPairVolume = 50L,
            excludedCurrencies = setOf("Gold"),
        )

        assertEquals(listOf("ok"), result.map { it.marketId })
    }

    @Test
    fun `excludes swaps between two league currencies of the same category`() {
        val items = listOf(
            entry("currency_pair", "chaos", "divine", volA = 500, volB = 500),
            entry("chaos_to_omen", "chaos", "CurrencyOmenDecay", volA = 500, volB = 500),
            entry("omen_to_omen", "CurrencyOmenDecay", "CurrencyOmenHoning", volA = 500, volB = 500),
            entry("rune_to_rune", "CurrencyRuneIron", "CurrencyRuneFire", volA = 500, volB = 500),
            entry("rune_to_essence", "CurrencyRuneIron", "CurrencyEssenceGreed", volA = 500, volB = 500),
        )

        val result = filter(entries = items, minPairVolume = 50L)

        assertEquals(
            listOf("currency_pair", "chaos_to_omen", "rune_to_essence"),
            result.map { it.marketId },
        )
    }
}
