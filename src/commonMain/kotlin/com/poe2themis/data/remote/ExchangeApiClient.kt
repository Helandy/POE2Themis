package com.poe2themis.data.remote

import com.poe2themis.data.mapper.toDomain
import com.poe2themis.data.mapper.toDomainEntries
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.platform.createDefaultHttpClientEngine
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.platform.pruneHttpCache
import com.poe2themis.platform.readHttpCacheText
import com.poe2themis.platform.resolvePageAssetUrl
import com.poe2themis.platform.writeHttpCacheText
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class ExchangeApiClient(
    engine: HttpClientEngine = createDefaultHttpClientEngine(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val userAgent: String? = null,
    private val maxRetries: Int = 3,
    private val useHttpCache: Boolean = true,
) : AutoCloseable {

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val httpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
        defaultRequest {
            if (!userAgent.isNullOrBlank()) {
                header(HttpHeaders.UserAgent, userAgent)
            }
            header(HttpHeaders.Accept, "application/json")
        }
    }

    /**
     * Загружает манифест предсобранных часовых снимков (`data/manifest.json`) с GitHub Pages.
     * Добавляет query-параметр `t`, чтобы браузер не отдавал устаревший кэш после деплоя нового часа.
     */
    suspend fun fetchStaticManifest(cacheBustSeconds: Long = currentEpochSeconds() / 60L): Result<MarketDataManifestDto> =
        runCatching {
            val baseAssetUrl = resolvePageAssetUrl("data/manifest.json")
            val url = "$baseAssetUrl?t=$cacheBustSeconds"
            val response = httpClient.get(url)
            if (!response.status.isSuccess()) {
                throw IllegalStateException("Не найден data/manifest.json (HTTP ${response.status.value})")
            }
            response.body<MarketDataManifestDto>()
        }

    /**
     * Загружает один предсобранный часовой снимок (`data/hours/<timestamp>.json`).
     * Сначала проверяет персистентный браузерный кэш (`Cache API`): так как завершённые UTC-часы
     * неизменяемы, повторные визиты загружают историю с диска пользователя без обращения к сети.
     */
    suspend fun fetchStaticHourEntries(timestamp: Long): Result<List<MarketEntry>> = runCatching {
        val url = resolvePageAssetUrl("data/hours/$timestamp.json")
        val cached = if (useHttpCache) readHttpCacheText(HOURS_CACHE_NAME, url) else null
        val rawText = if (cached != null) {
            cached
        } else {
            val response = httpClient.get(url)
            if (!response.status.isSuccess()) {
                throw IllegalStateException("HTTP ${response.status.value} для data/hours/$timestamp.json")
            }
            val body = response.bodyAsText()
            if (useHttpCache) {
                writeHttpCacheText(HOURS_CACHE_NAME, url, body)
            }
            body
        }
        val root = jsonConfig.parseToJsonElement(rawText).jsonObject
        if ("entries" in root) {
            val compact = jsonConfig.decodeFromJsonElement(CompactHourSnapshotDto.serializer(), root)
            compact.toDomainEntries(fallbackTimestamp = timestamp)
        } else {
            val raw = jsonConfig.decodeFromJsonElement(CurrencyExchangeResponseDto.serializer(), root)
            raw.markets.mapNotNull { it.toDomain(timestamp) }
        }
    }

    /**
     * Удаляет из персистентного кэша устаревшие часовые снимки, вышедшие за окно манифеста.
     */
    suspend fun pruneStaticHourCache(activeTimestamps: Collection<Long>) {
        if (!useHttpCache || activeTimestamps.isEmpty()) return
        val keepUrls = activeTimestamps
            .mapTo(HashSet(activeTimestamps.size)) { ts -> resolvePageAssetUrl("data/hours/$ts.json") }
        pruneHttpCache(HOURS_CACHE_NAME, keepUrls)
    }

    suspend fun fetchBundledCatalogJson(): String? = runCatching {
        val url = resolvePageAssetUrl("item_catalog.json")
        val response = httpClient.get(url)
        if (response.status.isSuccess()) response.bodyAsText() else null
    }.getOrNull()

    /**
     * Fetches a single completed hourly digest for the given Unix [timestamp] (UTC hour boundary).
     */
    suspend fun fetchHour(timestamp: Long): Result<CurrencyExchangeResponseDto> = runCatching {
        val url = "$baseUrl/$timestamp"
        var lastError: Throwable? = null

        repeat(maxRetries) { attempt ->
            val response = httpClient.get(url)
            if (response.status.isSuccess()) {
                return@runCatching response.body<CurrencyExchangeResponseDto>()
            }

            val retryable = response.status == HttpStatusCode.TooManyRequests ||
                response.status.value in 500..599
            lastError = IllegalStateException("HTTP ${response.status.value} for $url")

            if (!retryable || attempt == maxRetries - 1) {
                throw lastError
            }

            val retryAfterSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
            val backoffMs = retryAfterSeconds?.times(1000L) ?: (1500L * (attempt + 1))
            delay(backoffMs.coerceAtMost(30_000L))
        }

        throw lastError ?: IllegalStateException("Failed to fetch $url")
    }

    suspend fun fetchLatestAvailable(
        lastSyncedTimestamp: Long? = null,
        nowEpochSeconds: Long = currentEpochSeconds(),
        maxPages: Int = 24,
    ): Result<List<Pair<Long, CurrencyExchangeResponseDto>>> = runCatching {
        val latestCompletedHour = latestCompletedUtcHour(nowEpochSeconds)
        val earliestAllowed = latestCompletedHour - (maxPages - 1) * SECONDS_PER_HOUR

        var cursor = when {
            lastSyncedTimestamp != null && lastSyncedTimestamp in earliestAllowed until latestCompletedHour ->
                lastSyncedTimestamp + SECONDS_PER_HOUR
            lastSyncedTimestamp == latestCompletedHour -> latestCompletedHour
            else -> latestCompletedHour
        }

        val collected = mutableListOf<Pair<Long, CurrencyExchangeResponseDto>>()
        var pages = 0

        while (pages < maxPages) {
            val dto = fetchHour(cursor).getOrThrow()
            collected += cursor to dto
            pages++

            val next = dto.nextChangeId
            if (next <= 0L || next == cursor || next > latestCompletedHour) {
                break
            }
            cursor = next
        }

        collected
    }

    suspend fun fetchMissingHours(
        hours: Int,
        existingTimestamps: Set<Long>,
        nowEpochSeconds: Long = currentEpochSeconds(),
        requestDelayMs: Long = 150L,
        onProgress: ((completed: Int, total: Int, timestamp: Long) -> Unit)? = null,
    ): Result<List<Pair<Long, CurrencyExchangeResponseDto>>> = runCatching {
        val safeHours = hours.coerceIn(1, 168)
        val latestCompletedHour = latestCompletedUtcHour(nowEpochSeconds)
        val startHour = latestCompletedHour - (safeHours - 1) * SECONDS_PER_HOUR

        val missingTimestamps = buildList {
            var cursor = startHour
            while (cursor <= latestCompletedHour) {
                if (cursor !in existingTimestamps) add(cursor)
                cursor += SECONDS_PER_HOUR
            }
        }

        val collected = mutableListOf<Pair<Long, CurrencyExchangeResponseDto>>()
        val total = missingTimestamps.size
        for ((index, ts) in missingTimestamps.withIndex()) {
            onProgress?.invoke(index + 1, total, ts)
            val dto = fetchHour(ts).getOrThrow()
            collected += ts to dto
            if (requestDelayMs > 0L && index < total - 1) {
                delay(requestDelayMs)
            }
        }

        collected
    }

    override fun close() {
        httpClient.close()
    }

    companion object {
        const val SECONDS_PER_HOUR = 3600L
        const val DEFAULT_BASE_URL = "https://web.poecdn.com/api/currency-exchange/poe2"
        const val HOURS_CACHE_NAME = "poe2themis-hours-v1"

        fun latestCompletedUtcHour(nowEpochSeconds: Long = currentEpochSeconds()): Long {
            val currentHourStart = (nowEpochSeconds / SECONDS_PER_HOUR) * SECONDS_PER_HOUR
            return currentHourStart - SECONDS_PER_HOUR
        }

        fun nextPollEpochSeconds(
            nowEpochSeconds: Long = currentEpochSeconds(),
            intervalMinutes: Int = 5,
        ): Long {
            val safeIntervalSeconds = intervalMinutes.coerceIn(1, 60) * 60L
            return nowEpochSeconds + safeIntervalSeconds
        }
    }
}
