package com.poe2themis.data.local

import com.poe2themis.domain.model.MarketEntry
import kotlin.math.sqrt

/**
 * Кроссплатформенное in-memory хранилище часовых срезов рынка для браузера (GitHub Pages) и тестов.
 * Хранит данные по лигам и часовым меткам времени, заменяя десктопный SQLite.
 */
class MarketStore : AutoCloseable {

    // league -> (timestamp -> (marketId -> MarketEntry))
    private val byLeagueAndHour = LinkedHashMap<String, LinkedHashMap<Long, LinkedHashMap<String, MarketEntry>>>()
    private val syncState = LinkedHashMap<String, String>()

    fun saveMarkets(entries: List<MarketEntry>) {
        if (entries.isEmpty()) return
        for (entry in entries) {
            val leagueMap = byLeagueAndHour.getOrPut(entry.league) { LinkedHashMap() }
            val hourMap = leagueMap.getOrPut(entry.timestamp) { LinkedHashMap() }
            hourMap[entry.marketId] = entry
        }
    }

    fun loadLatestTimestamp(league: String): Long? =
        byLeagueAndHour[league]?.keys?.maxOrNull()

    fun loadMarketsAt(league: String, timestamp: Long): List<MarketEntry> =
        byLeagueAndHour[league]
            ?.get(timestamp)
            ?.values
            ?.sortedBy { it.marketId }
            .orEmpty()

    fun loadExistingTimestamps(
        league: String,
        fromTimestamp: Long,
        toTimestamp: Long,
    ): Set<Long> {
        val hours = byLeagueAndHour[league]?.keys ?: return emptySet()
        return hours
            .filter { it in fromTimestamp..toTimestamp }
            .sorted()
            .toCollection( LinkedHashSet() )
    }

    fun loadMarketsInRange(
        league: String,
        fromTimestamp: Long,
        toTimestamp: Long,
    ): List<MarketEntry> {
        val leagueMap = byLeagueAndHour[league] ?: return emptyList()
        val matchingTimestamps = leagueMap.keys
            .filter { it in fromTimestamp..toTimestamp }
            .sorted()

        val result = ArrayList<MarketEntry>()
        for (ts in matchingTimestamps) {
            val entries = leagueMap[ts]?.values?.sortedBy { it.marketId }.orEmpty()
            result.addAll(entries)
        }
        return result
    }

    fun loadKnownLeagues(): List<String> =
        byLeagueAndHour.keys.sorted()

    fun loadMarketHistory(
        league: String,
        marketId: String,
        limitHours: Int = 72,
    ): List<MarketEntry> {
        val leagueMap = byLeagueAndHour[league] ?: return emptyList()
        val timestampsDesc = leagueMap.keys.sortedDescending()
        val collected = ArrayList<MarketEntry>(minOf(limitHours, timestampsDesc.size))

        for (ts in timestampsDesc) {
            val entry = leagueMap[ts]?.get(marketId) ?: continue
            collected += entry
            if (collected.size >= limitHours) break
        }
        return collected.asReversed()
    }

    fun loadHistoricalMidRatesByMarket(
        league: String,
        beforeTimestamp: Long,
        lookbackHours: Int = 48,
    ): Map<String, List<Double>> {
        val leagueMap = byLeagueAndHour[league] ?: return emptyMap()
        val minTimestamp = beforeTimestamp - lookbackHours * 3600L
        val map = LinkedHashMap<String, MutableList<Double>>()

        for ((ts, hourMap) in leagueMap) {
            if (ts < minTimestamp || ts >= beforeTimestamp) continue
            for (entry in hourMap.values) {
                val low = entry.lowestRateAtoB
                val high = entry.highestRateAtoB
                if (low > 0.0 && high > 0.0 && low.isFinite() && high.isFinite()) {
                    val mid = sqrt(low * high)
                    map.getOrPut(entry.marketId) { ArrayList() } += mid
                }
            }
        }
        return map
    }

    fun getSyncState(key: String): String? = syncState[key]

    fun setSyncState(key: String, value: String) {
        syncState[key] = value
    }

    override fun close() {
        // Nothing to close for in-memory store
    }
}
