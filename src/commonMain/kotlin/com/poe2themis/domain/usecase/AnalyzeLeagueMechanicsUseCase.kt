package com.poe2themis.domain.usecase

import com.poe2themis.domain.analytics.LeagueCurrencyValuation
import com.poe2themis.domain.analytics.LeagueMechanicSummary
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.MarketEntry

/** Цены и объёмы валют по категориям механик лиги: цена в Divine/Chaos — прямая пара, иначе косвенная через курс Divine↔Chaos. */
class AnalyzeLeagueMechanicsUseCase {


    /**
     * Категория — из [ItemNameMatcher], иначе эвристика по ID; Divine и Chaos сами не оцениваются.
     * Категории `ALL` и `CURRENCY` пропускаются.
     */
    operator fun invoke(
        markets: List<MarketEntry>,
        matcher: ItemNameMatcher,
    ): List<LeagueMechanicSummary> {
        if (markets.isEmpty()) return emptyList()

        val allIds = markets.flatMap { listOf(it.currencyA, it.currencyB) }.distinct()
        val divineId = allIds.firstOrNull { isDivineId(it) }
        val chaosId = allIds.firstOrNull { isChaosId(it) }

        // Direct mid rates: item -> Divine and item -> Chaos
        val directToDivine = mutableMapOf<String, Pair<Double, Long>>()
        val directToChaos = mutableMapOf<String, Pair<Double, Long>>()
        val volumeByItem = mutableMapOf<String, Long>()

        for (m in markets) {
            if (m.volumeA > 0L) volumeByItem[m.currencyA] = (volumeByItem[m.currencyA] ?: 0L) + m.volumeA
            if (m.volumeB > 0L) volumeByItem[m.currencyB] = (volumeByItem[m.currencyB] ?: 0L) + m.volumeB

            val rateAB = m.midRateAtoB
            val rateBA = m.midRateBtoA
            val pairVol = m.minVolume

            if (divineId != null) {
                if (m.currencyB == divineId && rateAB > 0.0) {
                    keepHigherVolume(directToDivine, m.currencyA, rateAB, pairVol)
                } else if (m.currencyA == divineId && rateBA > 0.0) {
                    keepHigherVolume(directToDivine, m.currencyB, rateBA, pairVol)
                }
            }
            if (chaosId != null) {
                if (m.currencyB == chaosId && rateAB > 0.0) {
                    keepHigherVolume(directToChaos, m.currencyA, rateAB, pairVol)
                } else if (m.currencyA == chaosId && rateBA > 0.0) {
                    keepHigherVolume(directToChaos, m.currencyB, rateBA, pairVol)
                }
            }
        }

        val divineInChaos = when {
            divineId != null && chaosId != null -> directToChaos[divineId]?.first
                ?: directToDivine[chaosId]?.first?.takeIf { it > 0.0 }?.let { 1.0 / it }
            else -> null
        }

        val valuationsByCategory = mutableMapOf<MarketCategory, MutableList<LeagueCurrencyValuation>>()

        for (rawId in allIds) {
            if (rawId == divineId || rawId == chaosId) continue
            val cat = resolveCategory(rawId, matcher)
            if (cat == MarketCategory.ALL || cat == MarketCategory.CURRENCY) continue

            val directDiv = directToDivine[rawId]?.first
            val directCh = directToChaos[rawId]?.first

            val priceInDivine = directDiv
                ?: if (directCh != null && divineInChaos != null && divineInChaos > 0.0) directCh / divineInChaos else null
            val priceInChaos = directCh
                ?: if (directDiv != null && divineInChaos != null && divineInChaos > 0.0) directDiv * divineInChaos else null

            if (priceInDivine == null && priceInChaos == null) continue

            val hourlyVol = volumeByItem[rawId] ?: 0L
            val volInDiv = if (priceInDivine != null && priceInDivine.isFinite() && priceInDivine > 0.0) {
                hourlyVol * priceInDivine
            } else {
                0.0
            }

            valuationsByCategory.getOrPut(cat) { mutableListOf() } += LeagueCurrencyValuation(
                rawId = rawId,
                category = cat,
                priceInDivine = priceInDivine,
                priceInChaos = priceInChaos,
                directDivine = directDiv != null,
                directChaos = directCh != null,
                hourlyVolume = hourlyVol,
                volumeInDivine = volInDiv,
                goldFee = matcher.match(rawId)?.goldFee ?: 0,
            )
        }

        return valuationsByCategory.map { (cat, items) ->
            val sortedItems = items.sortedWith(
                compareByDescending<LeagueCurrencyValuation> { it.priceInDivine ?: 0.0 }
                    .thenByDescending { it.priceInChaos ?: 0.0 }
                    .thenByDescending { it.hourlyVolume },
            )
            val divPrices = sortedItems.mapNotNull { it.priceInDivine }.filter { it.isFinite() && it > 0.0 }
            val chaosPrices = sortedItems.mapNotNull { it.priceInChaos }.filter { it.isFinite() && it > 0.0 }
            LeagueMechanicSummary(
                category = cat,
                items = sortedItems,
                totalVolumeDivine = sortedItems.sumOf { it.volumeInDivine },
                avgPriceDivine = if (divPrices.isNotEmpty()) divPrices.average() else 0.0,
                maxPriceDivine = divPrices.maxOrNull() ?: 0.0,
                avgPriceChaos = if (chaosPrices.isNotEmpty()) chaosPrices.average() else 0.0,
            )
        }.sortedByDescending { it.totalVolumeDivine }
    }
    /** Категория: сначала из каталога через [matcher], затем эвристика по ID. */
    private fun resolveCategory(rawId: String, matcher: ItemNameMatcher): MarketCategory {
        matcher.match(rawId)?.marketCategory?.let { return it }
        return CurrencyCategories.categoriesOf(rawId).firstOrNull() ?: MarketCategory.CURRENCY
    }

    /** Сохраняет курс только если объём пары больше уже сохранённого. */
    private fun keepHigherVolume(
        target: MutableMap<String, Pair<Double, Long>>,
        key: String,
        rate: Double,
        volume: Long,
    ) {
        val current = target[key]
        if (current == null || volume > current.second) {
            target[key] = rate to volume
        }
    }

    /** True для ID Divine Orb. */
    private fun isDivineId(rawId: String): Boolean {
        val lower = rawId.trim().lowercase()
        val seg = lower.substringAfterLast('/')
        return seg == "currencymodvalues" || seg == "divine"
    }

    /** True для ID Chaos Orb. */
    private fun isChaosId(rawId: String): Boolean {
        val lower = rawId.trim().lowercase()
        val seg = lower.substringAfterLast('/')
        return seg == "currencyrerollrare" || seg == "chaos"
    }
}
