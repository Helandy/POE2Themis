package com.poe2themis.domain.usecase

import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuote

/** Нормализованные котировки покупки/продажи: ликвидная валюта (Divine > Chaos > Exalted > …) всегда справа. */
class BuildPairQuotesUseCase {

    /**
     * Сортирует по убыванию [PairQuote.profitPercent]. Границы [MarketEntry] на входе уже
     * обрезанные (P10/P90 для 24ч, ужимание диапазона для 1ч) — здесь ничего не отсекается.
     */
    operator fun invoke(markets: List<MarketEntry>): List<PairQuote> {
        return markets
            .mapNotNull { entry -> toPairQuote(entry) }
            .sortedWith(
                compareByDescending<PairQuote> { it.profitPercent }
                    .thenByDescending { minOf(it.itemVolume, it.quoteVolume) },
            )
    }

    /** Одна пара → одна котировка (или `null` при невалидных границах); сторона выбирается по [quotePriority]. */
    private fun toPairQuote(entry: MarketEntry): PairQuote? {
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

        val low = minOf(buyPrice, sellPrice)
        val high = maxOf(buyPrice, sellPrice)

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
