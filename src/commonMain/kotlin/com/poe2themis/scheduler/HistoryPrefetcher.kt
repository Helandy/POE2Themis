package com.poe2themis.scheduler

import com.poe2themis.data.local.MarketStore
import com.poe2themis.data.remote.ExchangeApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Фоновый догрузчик часовых снимков до 72 ч. */
internal class HistoryPrefetcher(
    private val apiClient: ExchangeApiClient,
    private val store: MarketStore,
    private val loadedGlobalHours: MutableSet<Long>,
    private val scope: CoroutineScope,
    private val onComplete: () -> Unit,
) {

    private var job: Job? = null

    fun start(allTimestamps: List<Long>) {
        if (job?.isActive == true) return
        val remaining = allTimestamps
            .sortedDescending()
            .take(MAX_HISTORY_HOURS)
            .filter { it !in loadedGlobalHours }
        if (remaining.isEmpty()) return

        job = scope.launch {
            // Очищаем устаревшие часовые снимки за пределами окна 72ч в браузерном Cache API.
            apiClient.pruneStaticHourCache(allTimestamps.sortedDescending().take(MAX_HISTORY_HOURS))

            val semaphore = Semaphore(MAX_CONCURRENT_HOUR_FETCHES)
            var addedAny = false
            for (batch in remaining.chunked(MAX_CONCURRENT_HOUR_FETCHES * 2)) {
                if (!isActive) return@launch
                val fetched = coroutineScope {
                    batch
                        .filter { it !in loadedGlobalHours }
                        .map { ts ->
                            async {
                                semaphore.withPermit {
                                    ts to apiClient.fetchStaticHourEntries(ts).getOrNull()
                                }
                            }
                        }
                        .awaitAll()
                }
                for ((ts, entries) in fetched) {
                    if (entries != null) {
                        store.saveMarkets(entries)
                        loadedGlobalHours += ts
                        addedAny = true
                    }
                }
            }
            if (addedAny) onComplete()
        }
    }

    fun cancel() {
        job?.cancel()
    }

    companion object {
        private const val MAX_HISTORY_HOURS = 72
        private const val MAX_CONCURRENT_HOUR_FETCHES = 6
    }
}
