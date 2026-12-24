package com.poe2themis.scheduler

import androidx.compose.ui.graphics.ImageBitmap
import com.poe2themis.data.local.MarketStore
import com.poe2themis.data.remote.ExchangeApiClient
import com.poe2themis.data.remote.MarketDataManifestDto
import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.remote.PoeNinjaCatalogClient
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.data.settings.SettingsRepository
import com.poe2themis.domain.algorithm.BellmanFordArbitrageFinder
import com.poe2themis.domain.analytics.MarketAggregator
import com.poe2themis.domain.analytics.MarketAnalyzer
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.filter.MarketVolumeFilter
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuoteView
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.SpreadOpportunity
import com.poe2themis.domain.model.SyncStatus
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.presentation.util.decodeImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class DashboardState(
    val settings: AppSettings = AppSettings(),
    val status: SyncStatus = SyncStatus.Idle,
    val lastUpdatedTimestamp: Long? = null,
    val nextPollEpochSeconds: Long? = null,
    val knownLeagues: List<String> = listOf("Conquerors of Wraeclast"),
    val allLeagueMarkets: List<MarketEntry> = emptyList(),
    val filteredMarkets: List<MarketEntry> = emptyList(),
    val recommendations: List<ArbitrageCycle> = emptyList(),
    val modeCycleCounts: Map<RateMode, Int> = emptyMap(),
    val itemMatcher: ItemNameMatcher = ItemNameMatcher(emptyList()),
    val catalog: PoeNinjaCatalog = PoeNinjaCatalog.EMPTY,
    val spreadOpportunities: List<SpreadOpportunity> = emptyList(),
    val priceAnomalies: List<PriceAnomaly> = emptyList(),
    val pairQuotes: List<PairQuoteView> = emptyList(),
    val loadedHoursInWindow: Int = 0,
    val selectedHistoryMarketId: String? = null,
    val selectedHistoryEntries: List<MarketEntry> = emptyList(),
    val inspectedStepMarketId: String? = null,
    val inspectedStepHistory: List<MarketEntry> = emptyList(),
)

class AppController(
    private val apiClient: ExchangeApiClient = ExchangeApiClient(),
    private val poeNinjaClient: PoeNinjaCatalogClient = PoeNinjaCatalogClient(),
    private val store: MarketStore = MarketStore(),
    private val settingsRepository: SettingsRepository = SettingsRepository(),
    private val volumeFilter: MarketVolumeFilter = MarketVolumeFilter(),
    private val arbitrageFinder: BellmanFordArbitrageFinder = BellmanFordArbitrageFinder(),
    private val analyzer: MarketAnalyzer = MarketAnalyzer(),
    private val aggregator: MarketAggregator = MarketAggregator(),
) : AutoCloseable {

    private val iconMemoryCache = HashMap<String, ImageBitmap>()
    private val loadedGlobalHours = HashSet<Long>()
    private var latestManifest: MarketDataManifestDto? = null
    private var backgroundHistoryJob: Job? = null

    private var cachedHistoryKey: Triple<String, Long, Int>? = null
    private var cachedHistoryMidRates: Map<String, List<Double>> = emptyMap()
    private var cachedCyclesKey: CyclesCacheKey? = null
    private var cachedCyclesByMode: Map<RateMode, List<ArbitrageCycle>> = emptyMap()

    private data class CyclesCacheKey(
        val league: String,
        val timestamp: Long?,
        val timeWindow: TimeWindow,
        val minPairVolume: Long,
        val minProfitPercent: Double,
        val maxCycleLength: Int,
        val excludedCurrenciesRaw: String,
        val marketCount: Int,
        val catalogSize: Int,
        val matcherSize: Int,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var schedulerJob: Job? = null

    private val initialSettings = settingsRepository.load()
    private val bundledMatcher = ItemNameMatcher.loadBundled()
    private val _state = MutableStateFlow(
        DashboardState(
            settings = initialSettings,
            itemMatcher = bundledMatcher,
            nextPollEpochSeconds = if (initialSettings.autoRefreshEnabled) {
                ExchangeApiClient.nextPollEpochSeconds(intervalMinutes = initialSettings.pollIntervalMinutes)
            } else {
                null
            },
        ),
    )
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    fun start() {
        scope.launch {
            ensureBundledCatalogLoaded()
            launch { refreshPoeNinjaCatalog(_state.value.settings.league) }
            if (_state.value.settings.autoRefreshEnabled) {
                restartScheduler()
            }
            performSync()
        }
    }

    fun getCachedIconBitmap(iconPath: String): ImageBitmap? = iconMemoryCache[iconPath]

    suspend fun loadIconBitmap(iconPath: String): ImageBitmap? {
        if (iconPath.isBlank()) return null
        iconMemoryCache[iconPath]?.let { return it }
        val bytes = poeNinjaClient.fetchIconBytes(iconPath) ?: return null
        val bitmap = decodeImageBitmap(bytes) ?: return null
        iconMemoryCache[iconPath] = bitmap
        return bitmap
    }

    private suspend fun ensureBundledCatalogLoaded() {
        if (_state.value.itemMatcher.items.isNotEmpty()) return
        val rawJson = apiClient.fetchBundledCatalogJson() ?: return
        val loadedMatcher = ItemNameMatcher.fromJson(rawJson)
        if (loadedMatcher.items.isNotEmpty()) {
            _state.update { it.copy(itemMatcher = loadedMatcher) }
        }
    }

    private suspend fun refreshPoeNinjaCatalog(league: String) {
        val loaded = runCatching { poeNinjaClient.fetchCatalog(league) }.getOrNull() ?: return
        if (loaded.size > 0) {
            _state.update { it.copy(catalog = loaded) }
            if (_state.value.allLeagueMarkets.isNotEmpty()) {
                recomputeFromMarkets(
                    leagueMarkets = _state.value.allLeagueMarkets,
                    timestamp = _state.value.lastUpdatedTimestamp,
                    loadedHoursInWindow = _state.value.loadedHoursInWindow,
                )
            }
        }
    }

    fun syncNow() {
        if (_state.value.status is SyncStatus.Syncing) return
        scope.launch {
            performSync()
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        val oldSettings = _state.value.settings
        settingsRepository.save(newSettings)
        _state.update {
            it.copy(
                settings = newSettings,
                nextPollEpochSeconds = if (newSettings.autoRefreshEnabled) {
                    ExchangeApiClient.nextPollEpochSeconds(intervalMinutes = newSettings.pollIntervalMinutes)
                } else {
                    null
                },
            )
        }

        if (oldSettings.autoRefreshEnabled != newSettings.autoRefreshEnabled ||
            oldSettings.pollIntervalMinutes != newSettings.pollIntervalMinutes
        ) {
            restartScheduler()
        }

        scope.launch {
            when {
                oldSettings.league != newSettings.league -> {
                    launch { refreshPoeNinjaCatalog(newSettings.league) }
                    if (newSettings.timeWindow == TimeWindow.HOURS_24) {
                        ensureWindowHoursLoaded(newSettings.league, TimeWindow.HOURS_24.hours)
                    } else {
                        reloadAndRecomputeForWindow(newSettings.league, newSettings.timeWindow)
                    }
                }
                oldSettings.timeWindow != newSettings.timeWindow -> {
                    if (newSettings.timeWindow == TimeWindow.HOURS_24) {
                        ensureWindowHoursLoaded(newSettings.league, TimeWindow.HOURS_24.hours)
                    } else {
                        reloadAndRecomputeForWindow(newSettings.league, newSettings.timeWindow)
                    }
                }
                oldSettings.maxGoldFee != newSettings.maxGoldFee -> {
                    // Фильтр по золоту применяется только на экране отображения; пересчёт графа не требуется.
                }
                else -> {
                    recomputeFromMarkets(
                        leagueMarkets = _state.value.allLeagueMarkets,
                        timestamp = _state.value.lastUpdatedTimestamp,
                        loadedHoursInWindow = _state.value.loadedHoursInWindow,
                    )
                }
            }
        }
    }

    fun selectHistoryMarket(marketId: String) {
        _state.update { it.copy(selectedHistoryMarketId = marketId) }
        scope.launch {
            val league = _state.value.settings.league
            val history = store.loadMarketHistory(league = league, marketId = marketId, limitHours = 72)
            _state.update { current ->
                if (current.selectedHistoryMarketId == marketId) {
                    current.copy(selectedHistoryEntries = history)
                } else {
                    current
                }
            }
        }
    }

    fun inspectStepMarket(marketId: String) {
        _state.update { it.copy(inspectedStepMarketId = marketId, inspectedStepHistory = emptyList()) }
        scope.launch {
            val league = _state.value.settings.league
            val history = store.loadMarketHistory(league = league, marketId = marketId, limitHours = 24)
            _state.update { current ->
                if (current.inspectedStepMarketId == marketId) {
                    current.copy(inspectedStepHistory = history.asReversed())
                } else {
                    current
                }
            }
        }
    }

    fun clearInspectedStep() {
        _state.update { it.copy(inspectedStepMarketId = null, inspectedStepHistory = emptyList()) }
    }

    private fun restartScheduler() {
        schedulerJob?.cancel()
        if (!_state.value.settings.autoRefreshEnabled) {
            _state.update { it.copy(nextPollEpochSeconds = null) }
            return
        }

        schedulerJob = scope.launch {
            while (isActive) {
                val intervalMinutes = _state.value.settings.pollIntervalMinutes.coerceIn(1, 60)
                val now = currentEpochSeconds()
                val nextPoll = ExchangeApiClient.nextPollEpochSeconds(now, intervalMinutes)
                _state.update { it.copy(nextPollEpochSeconds = nextPoll) }

                val waitMs = ((nextPoll - now).coerceAtLeast(10L)) * 1000L
                delay(waitMs)
                performSync()
            }
        }
    }

    private suspend fun performSync() {
        val settings = _state.value.settings
        _state.update { it.copy(status = SyncStatus.Syncing("Загрузка свежих снимков рынка...")) }

        val manifestResult = apiClient.fetchStaticManifest()
        val manifest = manifestResult.getOrElse { error ->
            _state.update {
                it.copy(
                    status = SyncStatus.Error(
                        error.message ?: "Данные рынка ещё не опубликованы в data/manifest.json",
                    ),
                )
            }
            return
        }

        latestManifest = manifest
        val sortedTimestamps = manifest.timestamps.distinct().sorted()
        val latestTs = manifest.latestTimestamp.takeIf { it > 0L } ?: sortedTimestamps.lastOrNull()
        if (latestTs == null) {
            _state.update {
                it.copy(status = SyncStatus.Error("Манифест снимков пуст (нет доступных часов)"))
            }
            return
        }

        val knownLeagues = (store.loadKnownLeagues() + manifest.leagues + settings.league)
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        val activeLeague = if (settings.league in manifest.leagues || manifest.leagues.isEmpty()) {
            settings.league
        } else {
            manifest.leagues.first()
        }
        if (activeLeague != settings.league) {
            val adjusted = settings.copy(league = activeLeague)
            settingsRepository.save(adjusted)
            _state.update { it.copy(settings = adjusted, knownLeagues = knownLeagues) }
        } else {
            _state.update { it.copy(knownLeagues = knownLeagues) }
        }

        if (latestTs !in loadedGlobalHours) {
            val hourResult = apiClient.fetchStaticHourEntries(latestTs)
            hourResult.fold(
                onSuccess = { entries ->
                    store.saveMarkets(entries)
                    loadedGlobalHours += latestTs
                    store.setSyncState(LAST_SYNCED_KEY, latestTs.toString())
                    val allLeagues = (knownLeagues + store.loadKnownLeagues()).distinct().sorted()
                    _state.update { it.copy(knownLeagues = allLeagues) }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(status = SyncStatus.Error(error.message ?: "Ошибка загрузки последнего часа"))
                    }
                    return
                },
            )
        }

        if (_state.value.settings.timeWindow == TimeWindow.HOURS_24) {
            ensureWindowHoursLoaded(_state.value.settings.league, TimeWindow.HOURS_24.hours)
        } else {
            reloadAndRecomputeForWindow(_state.value.settings.league, _state.value.settings.timeWindow)
        }

        startBackgroundHistoryPrefetch(sortedTimestamps)
    }

    /**
     * Догружает часы для выбранного окна (например, 24ч) из списка опубликованных снимков в `manifest.json`.
     */
    private suspend fun ensureWindowHoursLoaded(league: String, hours: Int) {
        val manifestTimestamps = latestManifest?.timestamps?.distinct()?.sorted().orEmpty()
        if (manifestTimestamps.isEmpty()) {
            reloadAndRecomputeForWindow(league, _state.value.settings.timeWindow)
            return
        }

        val latestTs = manifestTimestamps.last()
        val fromTs = latestTs - (hours - 1) * ExchangeApiClient.SECONDS_PER_HOUR
        val needed = manifestTimestamps.filter { it in fromTs..latestTs && it !in loadedGlobalHours }

        if (needed.isNotEmpty()) {
            val total = needed.size
            var completed = 0
            val semaphore = Semaphore(MAX_CONCURRENT_HOUR_FETCHES)
            val fetched = coroutineScope {
                needed.map { ts ->
                    async {
                        semaphore.withPermit {
                            val entries = apiClient.fetchStaticHourEntries(ts).getOrNull()
                            completed++
                            _state.update {
                                it.copy(status = SyncStatus.Syncing("Загрузка истории ${hours}ч: $completed / $total..."))
                            }
                            ts to entries
                        }
                    }
                }.awaitAll()
            }
            for ((ts, entries) in fetched) {
                if (entries != null) {
                    store.saveMarkets(entries)
                    loadedGlobalHours += ts
                }
            }
            val updatedLeagues = (_state.value.knownLeagues + store.loadKnownLeagues()).distinct().sorted()
            _state.update { it.copy(knownLeagues = updatedLeagues) }
        }

        reloadAndRecomputeForWindow(league, _state.value.settings.timeWindow)
    }

    /**
     * В фоне без блокировки интерфейса подгружает оставшиеся часы (до 72ч) из `manifest.json`,
     * чтобы графики истории, стакан шага и детектор 48ч-аномалий имели полную выборку.
     */
    private fun startBackgroundHistoryPrefetch(allTimestamps: List<Long>) {
        if (backgroundHistoryJob?.isActive == true) return
        val remaining = allTimestamps
            .sortedDescending()
            .take(72)
            .filter { it !in loadedGlobalHours }
        if (remaining.isEmpty()) return

        backgroundHistoryJob = scope.launch {
            // Очищаем устаревшие часовые снимки за пределами окна 72ч в браузерном Cache API.
            apiClient.pruneStaticHourCache(allTimestamps.sortedDescending().take(72))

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
            if (addedAny && _state.value.status !is SyncStatus.Syncing) {
                val cur = _state.value.settings
                reloadAndRecomputeForWindow(cur.league, cur.timeWindow)
            }
        }
    }

    private fun reloadAndRecomputeForWindow(league: String, window: TimeWindow) {
        val latestTs = store.loadLatestTimestamp(league)
        if (latestTs == null) {
            recomputeFromMarkets(emptyList(), null, loadedHoursInWindow = 0)
            return
        }

        when (window) {
            TimeWindow.HOUR_1 -> {
                val markets = store.loadMarketsAt(league, latestTs)
                recomputeFromMarkets(markets, latestTs, loadedHoursInWindow = if (markets.isNotEmpty()) 1 else 0)
            }
            TimeWindow.HOURS_24 -> {
                val fromTs = latestTs - (window.hours - 1) * ExchangeApiClient.SECONDS_PER_HOUR
                val existing = store.loadExistingTimestamps(league, fromTs, latestTs)
                val rangeEntries = store.loadMarketsInRange(league, fromTs, latestTs)
                val aggregated = aggregator.aggregateByMarket(rangeEntries)
                recomputeFromMarkets(aggregated, latestTs, loadedHoursInWindow = existing.size)
            }
        }
    }

    private fun recomputeFromMarkets(
        leagueMarkets: List<MarketEntry>,
        timestamp: Long?,
        loadedHoursInWindow: Int = 1,
    ) {
        val settings = _state.value.settings
        val currentMatcher = _state.value.itemMatcher
        val currentCatalog = _state.value.catalog
        val filtered = volumeFilter.filter(
            entries = leagueMarkets,
            minPairVolume = settings.minPairVolume,
            excludedCurrencies = settings.excludedCurrencies,
            rateMode = settings.rateMode,
            categoryResolver = { rawId ->
                buildSet {
                    currentCatalog.find(rawId)?.marketCategory?.let(this::add)
                    currentMatcher.match(rawId)?.marketCategory?.let(this::add)
                    addAll(CurrencyCategories.categoriesOf(rawId))
                }
            },
        )

        val cyclesCacheKey = CyclesCacheKey(
            league = settings.league,
            timestamp = timestamp,
            timeWindow = settings.timeWindow,
            minPairVolume = settings.minPairVolume,
            minProfitPercent = settings.minProfitPercent,
            maxCycleLength = settings.maxCycleLength,
            excludedCurrenciesRaw = settings.excludedCurrenciesRaw,
            marketCount = leagueMarkets.size,
            catalogSize = currentCatalog.size,
            matcherSize = currentMatcher.items.size,
        )
        val cyclesByMode = if (cachedCyclesKey == cyclesCacheKey && cachedCyclesByMode.isNotEmpty()) {
            cachedCyclesByMode
        } else {
            RateMode.entries.associateWith { mode ->
                arbitrageFinder.findCycles(
                    markets = filtered,
                    rateMode = mode,
                    minProfitPercent = settings.minProfitPercent,
                    maxCycleLength = settings.maxCycleLength,
                )
            }.also {
                cachedCyclesKey = cyclesCacheKey
                cachedCyclesByMode = it
            }
        }
        val cycles = cyclesByMode[settings.rateMode].orEmpty()
        val modeCounts = cyclesByMode.mapValues { it.value.size }

        val pairQuotes = aggregator.buildPairQuotes(
            markets = filtered,
            rangeTrimFraction = if (settings.timeWindow == TimeWindow.HOUR_1) MarketAggregator.DEFAULT_TRIM_FRACTION else 0.0,
        )

        val spreads = analyzer.findHighSpreadPairs(
            markets = filtered,
            minSpreadPercent = settings.minSpreadPercent,
        )

        val anomalies = if (timestamp != null) {
            val historyKey = Triple(settings.league, timestamp, loadedGlobalHours.size)
            val historyMap = if (cachedHistoryKey == historyKey) {
                cachedHistoryMidRates
            } else {
                store.loadHistoricalMidRatesByMarket(
                    league = settings.league,
                    beforeTimestamp = timestamp,
                    lookbackHours = 48,
                ).also {
                    cachedHistoryKey = historyKey
                    cachedHistoryMidRates = it
                }
            }
            analyzer.findPriceAnomalies(
                currentMarkets = filtered,
                historicalMidRatesByMarketId = historyMap,
                minDeviationPercent = settings.minAnomalyDeviationPercent,
            )
        } else {
            emptyList()
        }

        val selectedId = _state.value.selectedHistoryMarketId
            ?.takeIf { id -> leagueMarkets.any { it.marketId == id } }
            ?: filtered.maxByOrNull { it.minVolume }?.marketId
            ?: leagueMarkets.firstOrNull()?.marketId

        val historyEntries = if (selectedId != null) {
            store.loadMarketHistory(settings.league, selectedId, limitHours = 72)
        } else {
            emptyList()
        }

        val inspectedId = _state.value.inspectedStepMarketId
        val inspectedHistory = if (inspectedId != null) {
            store.loadMarketHistory(settings.league, inspectedId, limitHours = 24).asReversed()
        } else {
            emptyList()
        }

        _state.update {
            it.copy(
                lastUpdatedTimestamp = timestamp,
                allLeagueMarkets = leagueMarkets,
                filteredMarkets = filtered,
                recommendations = cycles,
                modeCycleCounts = modeCounts,
                spreadOpportunities = spreads,
                priceAnomalies = anomalies,
                pairQuotes = pairQuotes,
                loadedHoursInWindow = loadedHoursInWindow,
                selectedHistoryMarketId = selectedId,
                selectedHistoryEntries = historyEntries,
                inspectedStepHistory = inspectedHistory,
                status = if (timestamp != null) {
                    SyncStatus.Success(
                        timestamp = timestamp,
                        league = settings.league,
                        totalMarkets = leagueMarkets.size,
                        filteredMarkets = filtered.size,
                        cyclesFound = cycles.size,
                    )
                } else {
                    SyncStatus.Idle
                },
            )
        }
    }

    override fun close() {
        schedulerJob?.cancel()
        backgroundHistoryJob?.cancel()
        scope.cancel()
        apiClient.close()
        poeNinjaClient.close()
        store.close()
    }

    companion object {
        private const val LAST_SYNCED_KEY = "last_synced_hour_timestamp"
        private const val MAX_CONCURRENT_HOUR_FETCHES = 6
    }
}
