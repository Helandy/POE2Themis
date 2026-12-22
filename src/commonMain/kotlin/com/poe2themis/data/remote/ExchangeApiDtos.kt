package com.poe2themis.data.remote

import com.poe2themis.domain.model.MarketEntry
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MarketDataManifestDto(
    val generatedAt: Long = 0L,
    val latestTimestamp: Long = 0L,
    val timestamps: List<Long> = emptyList(),
    val leagues: List<String> = emptyList(),
)

/**
 * Компактный формат часового среза для раздачи через GitHub Pages:
 * идентификаторы лиг и валют вынесены в таблицы строк `leagues` и `currencies`,
 * что уменьшает размер JSON примерно в 6 раз без потери точности исходных котировок GGG.
 */
@Serializable
data class CompactHourSnapshotDto(
    val timestamp: Long = 0L,
    val leagues: List<String> = emptyList(),
    val currencies: List<String> = emptyList(),
    val entries: List<CompactMarketDto> = emptyList(),
)

@Serializable
data class CompactMarketDto(
    val l: Int,
    val a: Int,
    val b: Int,
    val id: String? = null,
    val va: Long = 0L,
    val vb: Long = 0L,
    val lsa: Long = 0L,
    val lsb: Long = 0L,
    val hsa: Long = 0L,
    val hsb: Long = 0L,
    val lra: Double = 0.0,
    val lrb: Double = 0.0,
    val hra: Double = 0.0,
    val hrb: Double = 0.0,
)

@Serializable
data class CurrencyExchangeResponseDto(
    @SerialName("next_change_id") val nextChangeId: Long = 0L,
    val markets: List<MarketEntryDto> = emptyList(),
)

@Serializable
data class MarketEntryDto(
    val league: String = "",
    @SerialName("market_id") val marketId: String = "",
    @SerialName("market_pair") val marketPair: List<String> = emptyList(),
    @SerialName("volume_traded") val volumeTraded: Map<String, Long> = emptyMap(),
    @SerialName("lowest_stock") val lowestStock: Map<String, Long> = emptyMap(),
    @SerialName("highest_stock") val highestStock: Map<String, Long> = emptyMap(),
    @SerialName("lowest_ratio") val lowestRatio: Map<String, Double> = emptyMap(),
    @SerialName("highest_ratio") val highestRatio: Map<String, Double> = emptyMap(),
)

fun CompactHourSnapshotDto.toDomainEntries(fallbackTimestamp: Long = timestamp): List<MarketEntry> {
    val ts = if (timestamp > 0L) timestamp else fallbackTimestamp
    val result = ArrayList<MarketEntry>(entries.size)
    for (e in entries) {
        val league = leagues.getOrNull(e.l) ?: continue
        val currencyA = currencies.getOrNull(e.a) ?: continue
        val currencyB = currencies.getOrNull(e.b) ?: continue
        if (league.isBlank() || currencyA.isBlank() || currencyB.isBlank() || currencyA == currencyB) continue

        val marketId = e.id?.takeIf { it.isNotBlank() } ?: "$currencyA|$currencyB"
        val impliedAtoB = if (e.va > 0L && e.vb > 0L) e.vb.toDouble() / e.va.toDouble() else 0.0
        val impliedBtoA = if (e.va > 0L && e.vb > 0L) e.va.toDouble() / e.vb.toDouble() else 0.0

        val lowPairAtoB = ratioFromValues(e.lra, e.lrb)
        val highPairAtoB = ratioFromValues(e.hra, e.hrb)
        val (lowestRateAtoB, highestRateAtoB) = normalizeBounds(lowPairAtoB, highPairAtoB, impliedAtoB)

        val lowPairBtoA = ratioFromValues(e.lrb, e.lra)
        val highPairBtoA = ratioFromValues(e.hrb, e.hra)
        val (lowestRateBtoA, highestRateBtoA) = normalizeBounds(lowPairBtoA, highPairBtoA, impliedBtoA)

        result += MarketEntry(
            league = league,
            marketId = marketId,
            currencyA = currencyA,
            currencyB = currencyB,
            volumeA = e.va,
            volumeB = e.vb,
            lowestStockA = e.lsa,
            lowestStockB = e.lsb,
            highestStockA = e.hsa,
            highestStockB = e.hsb,
            lowestRateAtoB = lowestRateAtoB,
            highestRateAtoB = highestRateAtoB,
            lowestRateBtoA = lowestRateBtoA,
            highestRateBtoA = highestRateBtoA,
            timestamp = ts,
        )
    }
    return result
}

/**
 * Maps a raw GGG market entry DTO into the domain [MarketEntry].
 */
fun MarketEntryDto.toDomain(timestamp: Long): MarketEntry? {
    if (marketPair.size != 2 || league.isBlank() || marketId.isBlank()) return null
    val currencyA = marketPair[0]
    val currencyB = marketPair[1]
    if (currencyA.isBlank() || currencyB.isBlank() || currencyA == currencyB) return null

    val volA = volumeTraded[currencyA] ?: 0L
    val volB = volumeTraded[currencyB] ?: 0L

    val impliedAtoB = if (volA > 0L && volB > 0L) volB.toDouble() / volA.toDouble() else 0.0
    val impliedBtoA = if (volA > 0L && volB > 0L) volA.toDouble() / volB.toDouble() else 0.0

    val lowPairAtoB = pairRate(lowestRatio, from = currencyA, to = currencyB)
    val highPairAtoB = pairRate(highestRatio, from = currencyA, to = currencyB)

    val (lowestRateAtoB, highestRateAtoB) = normalizeBounds(lowPairAtoB, highPairAtoB, impliedAtoB)

    val lowPairBtoA = pairRate(lowestRatio, from = currencyB, to = currencyA)
    val highPairBtoA = pairRate(highestRatio, from = currencyB, to = currencyA)

    val (lowestRateBtoA, highestRateBtoA) = normalizeBounds(lowPairBtoA, highPairBtoA, impliedBtoA)

    return MarketEntry(
        league = league,
        marketId = marketId,
        currencyA = currencyA,
        currencyB = currencyB,
        volumeA = volA,
        volumeB = volB,
        lowestStockA = lowestStock[currencyA] ?: 0L,
        lowestStockB = lowestStock[currencyB] ?: 0L,
        highestStockA = highestStock[currencyA] ?: 0L,
        highestStockB = highestStock[currencyB] ?: 0L,
        lowestRateAtoB = lowestRateAtoB,
        highestRateAtoB = highestRateAtoB,
        lowestRateBtoA = lowestRateBtoA,
        highestRateBtoA = highestRateBtoA,
        timestamp = timestamp,
    )
}

private fun pairRate(ratioMap: Map<String, Double>, from: String, to: String): Double {
    val fromVal = ratioMap[from] ?: return 0.0
    val toVal = ratioMap[to] ?: return 0.0
    return ratioFromValues(fromVal, toVal)
}

private fun ratioFromValues(fromVal: Double, toVal: Double): Double {
    if (fromVal <= 0.0 || toVal <= 0.0 || !fromVal.isFinite() || !toVal.isFinite()) return 0.0
    return toVal / fromVal
}

private fun normalizeBounds(r1: Double, r2: Double, fallback: Double): Pair<Double, Double> {
    val valid = listOf(r1, r2).filter { it.isFinite() && it > 0.0 }
    return when (valid.size) {
        2 -> minOf(valid[0], valid[1]) to maxOf(valid[0], valid[1])
        1 -> valid[0] to valid[0]
        else -> if (fallback.isFinite() && fallback > 0.0) fallback to fallback else 0.0 to 0.0
    }
}
