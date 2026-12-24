package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuote

/** Нормализованные котировки покупки/продажи: ликвидная валюта (Divine > Chaos > Exalted > …) всегда справа. */
class BuildPairQuotesUseCase {

    /**
     * Сортирует по убыванию [PairQuote.profitPercent]; `rangeTrimFraction` обрезает концы диапазона `[buy, sell]` для одночасового окна.
     */
    operator fun invoke(
        markets: List<MarketEntry>,
        rangeTrimFraction: Double = 0.0,
    ): List<PairQuote> {
        val safeTrim = rangeTrimFraction.coerceIn(0.0, 0.4)
        return markets
            .mapNotNull { entry -> toPairQuote(entry, safeTrim) }
            .sortedWith(
                compareByDescending<PairQuote> { it.profitPercent }
                    .thenByDescending { minOf(it.itemVolume, it.quoteVolume) },
            )
    }

    /** Одна пара → одна котировка (или `null` при невалидных границах); сторона выбирается по [quotePriority]. */
    private fun toPairQuote(entry: MarketEntry, rangeTrimFraction: Double): PairQuote? {
        val rankA = quotePriority(entry.currencyA)
        val rankB = quotePriority(entry.currencyB)

        // Put the more liquid/common quote currency (Divine > Chaos > Exalted > ...) on the right
        // so prices read naturally: "1 Rune = 2.00 – 3.00 Chaos Orbs".
        val quoteIsB = rankB >= rankA

        val itemCurrency: String
        val quoteCurrency: String
        val buyPrice: Double
        val sellPrice: Double
        val itemVolume: Long
        val quoteVolume: Long

        if (quoteIsB) {
            itemCurrency = entry.currencyA
            quoteCurrency = entry.currencyB
            buyPrice = entry.lowestRateAtoB
            sellPrice = entry.highestRateAtoB
            itemVolume = entry.volumeA
            quoteVolume = entry.volumeB
        } else {
            itemCurrency = entry.currencyB
            quoteCurrency = entry.currencyA
            buyPrice = entry.lowestRateBtoA
            sellPrice = entry.highestRateBtoA
            itemVolume = entry.volumeB
            quoteVolume = entry.volumeA
        }

        if (!buyPrice.isValidPositive() || !sellPrice.isValidPositive()) return null

        val rawLow = minOf(buyPrice, sellPrice)
        val rawHigh = maxOf(buyPrice, sellPrice)
        val rawSpan = rawHigh - rawLow
        val low = if (rangeTrimFraction > 0.0 && rawSpan > 0.0) rawLow + rawSpan * rangeTrimFraction else rawLow
        val high = if (rangeTrimFraction > 0.0 && rawSpan > 0.0) rawHigh - rawSpan * rangeTrimFraction else rawHigh
        if (!low.isValidPositive() || !high.isValidPositive()) return null

        val absoluteDiff = (high - low).coerceAtLeast(0.0)
        val profitPercent = (absoluteDiff / low) * 100.0
        if (!profitPercent.isFinite()) return null

        return PairQuote(
            entry = entry,
            itemCurrency = itemCurrency,
            quoteCurrency = quoteCurrency,
            buyPrice = low,
            sellPrice = high,
            profitPercent = profitPercent,
            absoluteDiff = absoluteDiff,
            itemVolume = itemVolume,
            quoteVolume = quoteVolume,
        )
    }

    /** Конечное строго положительное значение цены. */
    private fun Double.isValidPositive(): Boolean = isFinite() && this > 0.0

    companion object {
        const val DEFAULT_TRIM_FRACTION = 0.10

        /** Приоритет квотовой валюты: Divine 100, Chaos 90, Exalted 80, далее Annul, Regal, Alchemy, Vaal 40, прочие 0. */
        fun quotePriority(rawId: String): Int {
            val segment = rawId.trim().substringAfterLast('/').lowercase()
            return when {
                segment == "divine" || segment == "currencymodvalues" -> 100
                segment == "chaos" || segment == "currencyrerollrare" -> 90
                segment == "exalt" || segment == "exalted" || segment == "currencyaddmodtorare" -> 80
                segment == "annul" || segment == "currencyremovemod" -> 70
                segment == "regal" || segment == "currencyupgrademagictorare" -> 60
                segment == "alchemy" || segment == "currencyupgradetorare" -> 50
                segment == "vaal" || segment == "vaals" || segment == "currencycorrupt" -> 40
                else -> 0
            }
        }
    }
}
