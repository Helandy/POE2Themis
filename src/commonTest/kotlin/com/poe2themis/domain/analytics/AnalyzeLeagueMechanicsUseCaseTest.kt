package com.poe2themis.domain.analytics

import com.poe2themis.data.catalog.BundledCatalogLoader

import com.poe2themis.domain.usecase.*

import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.catalog.generatedTestCatalogJson
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.MarketEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AnalyzeLeagueMechanicsUseCaseTest {

    private val useCase = AnalyzeLeagueMechanicsUseCase()
    private val matcher = BundledCatalogLoader.fromJson(generatedTestCatalogJson())

    private fun entry(
        a: String,
        b: String,
        volA: Long,
        volB: Long,
        rateAB: Double,
    ): MarketEntry = MarketEntry(
        league = "Standard",
        marketId = "$a|$b",
        currencyA = a,
        currencyB = b,
        volumeA = volA,
        volumeB = volB,
        lowestStockA = volA,
        lowestStockB = volB,
        highestStockA = volA,
        highestStockB = volB,
        lowestRateAtoB = rateAB,
        highestRateAtoB = rateAB,
        lowestRateBtoA = 1.0 / rateAB,
        highestRateBtoA = 1.0 / rateAB,
        timestamp = 1_700_000_000L,
    )

    @Test
    fun `computes direct and transitive divine and chaos prices and ranks mechanics`() {
        val divine = "Metadata/Items/Currency/CurrencyModValues"
        val chaos = "Metadata/Items/Currency/CurrencyRerollRare"
        val breachKey = "Metadata/Items/Currency/Breach/BreachPinnacleKey"
        val essence = "Metadata/Items/Currency/CurrencyEssenceFire"

        val markets = listOf(
            // 1 Divine = 40 Chaos
            entry(divine, chaos, volA = 100, volB = 4000, rateAB = 40.0),
            // 1 Breach key = 2 Divine (volume = 50 -> 100 div)
            entry(breachKey, divine, volA = 50, volB = 100, rateAB = 2.0),
            // 1 Essence = 4 Chaos (= 0.1 Divine via Chaos, volume = 200 -> 20 div)
            entry(essence, chaos, volA = 200, volB = 800, rateAB = 4.0),
        )

        val summaries = useCase(markets, matcher)
        assertTrue(summaries.size >= 2)
        assertEquals(MarketCategory.FRAGMENTS, summaries.first().category)

        val breachItem = summaries.first().items.firstOrNull { it.rawId == breachKey }
        assertNotNull(breachItem)
        assertEquals(2.0, breachItem.priceInDivine!!, 1e-6)
        assertEquals(80.0, breachItem.priceInChaos!!, 1e-6)

        val essenceItem = summaries.firstOrNull { it.category == MarketCategory.ESSENCE }
            ?.items?.firstOrNull { it.rawId == essence }
        assertNotNull(essenceItem)
        assertEquals(4.0, essenceItem.priceInChaos!!, 1e-6)
        assertEquals(0.1, essenceItem.priceInDivine!!, 1e-6)
    }
}
