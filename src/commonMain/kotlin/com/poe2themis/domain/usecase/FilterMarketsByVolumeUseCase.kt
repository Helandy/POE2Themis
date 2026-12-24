package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode

/** Фильтрация пар перед аналитикой: малый объём, исключённые валюты, пары внутри одной категории механик и невалидные курсы. */
class FilterMarketsByVolumeUseCase {

    /** Оставляет ликвидные пары с валидными курсами в исходном порядке. */
    operator fun invoke(
        entries: List<MarketEntry>,
        minPairVolume: Long,
        excludedCurrencies: Set<String> = emptySet(),
        rateMode: RateMode = RateMode.MID,
        categoryResolver: (String) -> Set<MarketCategory> = CurrencyCategories::categoriesOf,
    ): List<MarketEntry> {
        val normalizedExcluded = excludedCurrencies
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        return entries.filter { entry ->
            if (entry.currencyA.lowercase() in normalizedExcluded ||
                entry.currencyB.lowercase() in normalizedExcluded
            ) {
                return@filter false
            }

            if (isSameLeagueCategorySwap(entry.currencyA, entry.currencyB, categoryResolver)) {
                return@filter false
            }

            if (entry.volumeA < minPairVolume || entry.volumeB < minPairVolume) {
                return@filter false
            }

            val rateAB = entry.rateAtoB(rateMode)
            val rateBA = entry.rateBtoA(rateMode)
            rateAB.isFinite() && rateAB > 0.0 && rateBA.isFinite() && rateBA > 0.0
        }
    }

    /** True, если обе валюты — в одной не-`CURRENCY` категории механик. */
    private fun isSameLeagueCategorySwap(
        currencyA: String,
        currencyB: String,
        categoryResolver: (String) -> Set<MarketCategory>,
    ): Boolean {
        val leagueCatsA = categoryResolver(currencyA)
            .filterTo(mutableSetOf()) { it != MarketCategory.ALL && it != MarketCategory.CURRENCY }
        if (leagueCatsA.isEmpty()) return false

        val leagueCatsB = categoryResolver(currencyB)
            .filterTo(mutableSetOf()) { it != MarketCategory.ALL && it != MarketCategory.CURRENCY }
        return leagueCatsA.any { it in leagueCatsB }
    }
}
