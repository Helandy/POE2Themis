package com.poe2themis.scheduler

import androidx.compose.ui.graphics.ImageBitmap
import com.poe2themis.data.catalog.BundledCatalogLoader
import com.poe2themis.data.local.MarketStore
import com.poe2themis.data.remote.ExchangeApiClient
import com.poe2themis.data.remote.MarketDataManifestDto
import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.remote.PoeNinjaCatalogClient
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.data.settings.SettingsRepository
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.usecase.AggregateMarketsByMarketUseCase
import com.poe2themis.domain.usecase.BuildPairQuotesUseCase
import com.poe2themis.domain.usecase.FilterMarketsByVolumeUseCase
import com.poe2themis.domain.usecase.FindArbitrageCyclesUseCase
import com.poe2themis.domain.usecase.FindHighSpreadPairsUseCase
import com.poe2themis.domain.usecase.FindPriceAnomaliesUseCase
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.CurrencyCategories
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuote
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.RateMode
import com.poe2themis.domain.model.SpreadOpportunity
import com.poe2themis.domain.model.SyncStatus
import com.poe2themis.domain.model.TimeWindow
import com.poe2themis.platform.currentEpochSeconds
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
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
    val pairQuotes: List<PairQuote> = emptyList(),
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
    private val filterMarkets: FilterMarketsByVolumeUseCase = FilterMarketsByVolumeUseCase(),
    private val findArbitrageCycles: FindArbitrageCyclesUseCase = FindArbitrageCyclesUseCase(),
    private val findHighSpreadPairs: FindHighSpreadPairsUseCase = FindHighSpreadPairsUseCase(),
    private val findPriceAnomalies: FindPriceAnomaliesUseCase = FindPriceAnomaliesUseCase(),
    private val aggregateMarkets: AggregateMarketsByMarketUseCase = AggregateMarketsByMarketUseCase(),
    private val buildPairQuotes: BuildPairQuotesUseCase = BuildPairQuotesUseCase(),
) : AutoCloseable {

    private val loadedGlobalHours = HashSet<Long>()
    private var latestManifest: MarketDataManifestDto? = null

    // Вся сетевая, файловая и вычислительная работа — только на Dispatchers.Default:
    // ни один launch/suspend-вызов не должен выполняться на Main (UI-потоке).
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var schedulerJob: Job? = null
    private var syncJob: Job? = null
    private var settingsRecomputeJob: Job? = null
    private var catalogRefreshJob: Job? = null
    // Сериализует догрузку часов окна: параллельные вызовы (синк и смена
    // настроек) не должны тянуть одни и те же часы дважды.
    private val windowLoadMutex = Mutex()

    private val computationCache = MarketComputationCache()
    private val iconLoader = IconLoader(poeNinjaClient)
    private val historyPrefetcher = HistoryPrefetcher(
        apiClient = apiClient,
        store = store,
        loadedGlobalHours = loadedGlobalHours,
        scope = scope,
        onComplete = {
            if (_state.value.status !is SyncStatus.Syncing) {
                val cur = _state.value.settings
                reloadAndRecomputeForWindow(cur.league, cur.timeWindow)
            }
        },
    )

    private val initialSettings = settingsRepository.load()
    // Встроенный каталог намеренно НЕ парсится в конструкторе: разбор JSON
    // и построение индексов — синхронная тяжёлая работа, а конструктор
    // вызывается из Main. Каталог загружается в start() на Dispatchers.Default.
    private val _state = MutableStateFlow(
        DashboardState(
            settings = initialSettings,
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
            loadBundledCatalog()
            ensureBundledCatalogLoaded()
            refreshPoeNinjaCatalogAsync(_state.value.settings.league)
            if (_state.value.settings.autoRefreshEnabled) {
                restartScheduler()
            }
            launchSync()
        }
    }

    /**
     * Запускает [performSync], только если синк не идёт. Защита от дублей:
     * повторный `syncNow()` до того, как первый синк успел выставить статус
     * `Syncing`, раньше запускал второй параллельный синк.
     */
    private fun launchSync(): Job? {
        if (syncJob?.isActive == true) return null
        syncJob = scope.launch { performSync() }
        return syncJob
    }

    /** Синхронный разбор встроенного каталога — только на Dispatchers.Default. */
    private fun loadBundledCatalog() {
        val matcher = BundledCatalogLoader.loadBundled()
        if (matcher.items.isNotEmpty()) {
            _state.update { it.copy(itemMatcher = matcher) }
        }
    }

    fun getCachedIconBitmap(iconPath: String): ImageBitmap? = iconLoader.getCached(iconPath)

    suspend fun loadIconBitmap(iconPath: String): ImageBitmap? = iconLoader.load(iconPath)

    private suspend fun ensureBundledCatalogLoaded() {
        if (_state.value.itemMatcher.items.isNotEmpty()) return
        val rawJson = apiClient.fetchBundledCatalogJson() ?: return
        val loadedMatcher = BundledCatalogLoader.fromJson(rawJson)
        if (loadedMatcher.items.isNotEmpty()) {
            _state.update { it.copy(itemMatcher = loadedMatcher) }
        }
    }

    /** Перезапускает обновление каталога PoE Ninja, отменяя предыдущий запрос. */
    private fun refreshPoeNinjaCatalogAsync(league: String) {
        catalogRefreshJob?.cancel()
        catalogRefreshJob = scope.launch { fetchPoeNinjaCatalog(league) }
    }

    private suspend fun fetchPoeNinjaCatalog(league: String) {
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
        launchSync()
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
                    refreshPoeNinjaCatalogAsync(newSettings.league)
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
                    // Быстрые переключения фильтров: отменяем ещё не отработавший
                    // пересчёт - он посчитал бы уже устаревшие настройки.
                    settingsRecomputeJob?.cancel()
                    settingsRecomputeJob = scope.launch {
                        recomputeFromMarkets(
                            leagueMarkets = _state.value.allLeagueMarkets,
                            timestamp = _state.value.lastUpdatedTimestamp,
                            loadedHoursInWindow = _state.value.loadedHoursInWindow,
                        )
                    }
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
                // Если синк уже идёт (ручной syncNow), не запускаем второй:
                // дождёмся текущего и перейдём к следующей итерации.
                launchSync()?.join()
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
        windowLoadMutex.withLock { ensureWindowHoursLoadedLocked(league, hours) }
    }

    private suspend fun ensureWindowHoursLoadedLocked(league: String, hours: Int) {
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

    private fun startBackgroundHistoryPrefetch(allTimestamps: List<Long>) {
        historyPrefetcher.start(allTimestamps)
    }

    private fun reloadAndRecomputeForWindow(league: String, window: TimeWindow) {
        val latestTs = store.loadLatestTimestamp(league)
        if (latestTs == null) {
            recomputeFromMarkets(emptyList(), null, loadedHoursInWindow = 0)
            return
        }

        when (window) {
            TimeWindow.HOUR_1 -> {
                // Перцентиль из одного часа бессмыслен: диапазон ужимается на 10% с каждой
                // стороны, как в агрегаторе при нехватке часов. Дальше все потребители
                // (цепочки, пары, спред) видят только обрезанные границы.
                val markets = store.loadMarketsAt(league, latestTs).map { it.withTrimmedRange() }
                recomputeFromMarkets(markets, latestTs, loadedHoursInWindow = if (markets.isNotEmpty()) 1 else 0)
            }
            TimeWindow.HOURS_24 -> {
                val fromTs = latestTs - (window.hours - 1) * ExchangeApiClient.SECONDS_PER_HOUR
                val existing = store.loadExistingTimestamps(league, fromTs, latestTs)
                // Агрегация ~100k записей дорогая; при переключении 1ч <-> 24ч
                // (и обратно) повторять её не нужно, пока окно не сдвинулось.
                val aggregated = computationCache.aggregatedMarkets(Triple(league, fromTs, latestTs)) {
                    aggregateMarkets(store.loadMarketsInRange(league, fromTs, latestTs))
                }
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
        // Валидность курсов проверяем по MID: она эквивалентна для всех режимов
        // (границы low <= mid <= high), поэтому rateMode не входит в ключ кэша
        // и переключение режима - просто выбор из уже посчитанных циклов.
        val filtered = filterMarkets(
            entries = leagueMarkets,
            minPairVolume = settings.minPairVolume,
            excludedCurrencies = settings.excludedCurrencies,
            rateMode = RateMode.MID,
            categoryResolver = { rawId ->
                buildSet {
                    currentCatalog.find(rawId)?.marketCategory?.let(this::add)
                    currentMatcher.match(rawId)?.marketCategory?.let(this::add)
                    addAll(CurrencyCategories.categoriesOf(rawId))
                }
            },
        )

        val baseKey = BaseComputationKey(
            league = settings.league,
            timestamp = timestamp,
            timeWindow = settings.timeWindow,
            excludedCurrenciesRaw = settings.excludedCurrenciesRaw,
            marketCount = leagueMarkets.size,
            catalogSize = currentCatalog.size,
            matcherSize = currentMatcher.items.size,
        )
        // Базовый пересчёт без порогов: циклы с minProfit=0 (finder всё равно
        // требует multiplier > 1), спреды и аномалии без отсечения. Пороги
        // применяются ниже как дешёвый пост-фильтр поверх кэша.
        val base = computationCache.baseComputation(baseKey, settings.minPairVolume) {
            val historyMap = if (timestamp != null) {
                val historyKey = Triple(settings.league, timestamp, loadedGlobalHours.size)
                computationCache.historicalMidRates(historyKey) {
                    store.loadHistoricalMidRatesByMarket(
                        league = settings.league,
                        beforeTimestamp = timestamp,
                        lookbackHours = 48,
                    )
                }
            } else {
                emptyMap()
            }
            BaseComputation(
                cyclesByMode = RateMode.entries.associateWith { mode ->
                    findArbitrageCycles(
                        markets = filtered,
                        rateMode = mode,
                        minProfitPercent = 0.0,
                        maxCycleLength = settings.maxCycleLength,
                    )
                },
                pairQuotes = buildPairQuotes(markets = filtered),
                spreads = findHighSpreadPairs(markets = filtered, minSpreadPercent = 0.0, limit = Int.MAX_VALUE),
                anomalies = if (historyMap.isNotEmpty()) {
                    findPriceAnomalies(
                        currentMarkets = filtered,
                        historicalMidRatesByMarketId = historyMap,
                        minDeviationPercent = 0.0,
                        limit = Int.MAX_VALUE,
                    )
                } else {
                    emptyList()
                },
            )
        }

        // Пост-фильтры порогов: O(число циклов/пар), а не O(пересчёт графа).
        // Сортировки юзкейсов сохраняются - фильтруем уже отсортированные списки.
        val cycles = base.cyclesByMode[settings.rateMode].orEmpty()
            .filter { it.profitPercent >= settings.minProfitPercent }
        val modeCounts = base.cyclesByMode.mapValues { (_, list) ->
            list.count { it.profitPercent >= settings.minProfitPercent }
        }
        val pairQuotes = base.pairQuotes
        val spreads = base.spreads
            .filter { it.spreadPercent >= settings.minSpreadPercent }
            .take(SPREAD_LIMIT)
        val anomalies = base.anomalies
            .filter { kotlin.math.abs(it.deviationPercent) >= settings.minAnomalyDeviationPercent }
            .take(ANOMALY_LIMIT)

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
        historyPrefetcher.cancel()
        scope.cancel()
        apiClient.close()
        poeNinjaClient.close()
        store.close()
    }

    companion object {
        private const val LAST_SYNCED_KEY = "last_synced_hour_timestamp"
        private const val SPREAD_LIMIT = 50
        private const val ANOMALY_LIMIT = 50
        private const val MAX_CONCURRENT_HOUR_FETCHES = 6
    }
}
