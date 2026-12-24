package com.poe2themis.data.mapper

import com.poe2themis.data.remote.CompactHourSnapshotDto
import com.poe2themis.data.remote.MarketEntryDto
import com.poe2themis.domain.model.MarketEntry

/**
 * Преобразует компактный часовой снимок [CompactHourSnapshotDto] в доменный список [MarketEntry].
 * Некорректные записи с пустыми идентификаторами или совпадающими валютами пары пропускаются.
 */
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

        val (lowestRateAtoB, highestRateAtoB) = normalizeBounds(
            r1 = ratioFromValues(e.lra, e.lrb),
            r2 = ratioFromValues(e.hra, e.hrb),
            fallback = impliedAtoB,
        )
        val (lowestRateBtoA, highestRateBtoA) = normalizeBounds(
            r1 = ratioFromValues(e.lrb, e.lra),
            r2 = ratioFromValues(e.hrb, e.hra),
            fallback = impliedBtoA,
        )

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
 * Преобразует сырую запись [MarketEntryDto] из GGG API в доменную модель [MarketEntry].
 * Возвращает `null`, если пара неполна, идентификаторы пусты или валюты совпадают.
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

    val (lowestRateAtoB, highestRateAtoB) = normalizeBounds(
        r1 = pairRate(lowestRatio, from = currencyA, to = currencyB),
        r2 = pairRate(highestRatio, from = currencyA, to = currencyB),
        fallback = impliedAtoB,
    )
    val (lowestRateBtoA, highestRateBtoA) = normalizeBounds(
        r1 = pairRate(lowestRatio, from = currencyB, to = currencyA),
        r2 = pairRate(highestRatio, from = currencyB, to = currencyA),
        fallback = impliedBtoA,
    )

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
