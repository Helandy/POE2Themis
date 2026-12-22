package com.poe2themis.data.remote

import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.platform.createDefaultHttpClientEngine
import com.poe2themis.platform.currentEpochSeconds
import com.poe2themis.platform.resolvePageAssetUrl
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class StaticPoeNinjaCatalogDto(
    val generatedAt: Long = 0L,
    val byLeague: Map<String, List<PoeNinjaItemDto>> = emptyMap(),
    val items: List<PoeNinjaItemDto> = emptyList(),
)

@Serializable
data class PoeNinjaOverviewResponseDto(
    val items: List<PoeNinjaItemDto> = emptyList(),
)

@Serializable
data class PoeNinjaItemDto(
    val id: String = "",
    val name: String = "",
    val image: String = "",
    val category: String = "",
    val detailsId: String = "",
)

data class PoeNinjaItemMetadata(
    val id: String,
    val name: String,
    val imageUrl: String,
    val category: String,
) {
    val marketCategory: MarketCategory?
        get() = when (category.trim().lowercase()) {
            "currency" -> MarketCategory.CURRENCY
            "fragments" -> MarketCategory.FRAGMENTS
            "essences" -> MarketCategory.ESSENCE
            "delirium" -> MarketCategory.DELIRIUM
            "breach" -> MarketCategory.BREACH
            "abyss" -> MarketCategory.ABYSS
            "runes" -> MarketCategory.RUNES
            "soulcores" -> MarketCategory.SOUL_CORES
            "idols" -> MarketCategory.IDOLS
            "uncutgems" -> MarketCategory.UNCUT_GEMS
            "expedition" -> MarketCategory.EXPEDITION
            "ritual" -> MarketCategory.RITUAL
            "verisium" -> MarketCategory.CONQUERORS
            "lineagesupportgems", "gems" -> MarketCategory.GEMS
            else -> null
        }
}

class PoeNinjaCatalog(
    private val byKey: Map<String, PoeNinjaItemMetadata>,
) {
    val size: Int get() = byKey.values.distinctBy { it.id }.size

    fun find(rawId: String): PoeNinjaItemMetadata? {
        val trimmed = rawId.trim()
        if (trimmed.isEmpty()) return null

        val lowerFull = trimmed.lowercase()
        byKey[lowerFull]?.let { return it }

        val segment = trimmed.substringAfterLast('/')
        val lowerSegment = segment.lowercase()
        byKey[lowerSegment]?.let { return it }

        val normalized = normalizeKey(segment)
        byKey[normalized]?.let { return it }

        return null
    }

    companion object {
        val EMPTY = PoeNinjaCatalog(emptyMap())

        fun fromItems(items: List<PoeNinjaItemMetadata>): PoeNinjaCatalog {
            val map = linkedMapOf<String, PoeNinjaItemMetadata>()
            fun putIfMissing(key: String, value: PoeNinjaItemMetadata) {
                if (key.isNotBlank() && key !in map) {
                    map[key] = value
                }
            }

            for (item in items) {
                if (item.id.isNotBlank()) {
                    putIfMissing(item.id.lowercase(), item)
                    putIfMissing(normalizeKey(item.id), item)
                }
                if (item.name.isNotBlank()) {
                    putIfMissing(normalizeKey(item.name), item)
                }
                val fileStem = item.imageUrl
                    .substringAfterLast('/')
                    .substringBeforeLast('.')
                    .lowercase()
                if (fileStem.isNotBlank()) {
                    putIfMissing(fileStem, item)
                    putIfMissing(normalizeKey(fileStem), item)
                }
            }
            return PoeNinjaCatalog(map)
        }

        private fun normalizeKey(value: String): String = buildString(value.length) {
            for (ch in value) {
                if (ch.isLetterOrDigit()) append(ch.lowercaseChar())
            }
        }
    }
}

class PoeNinjaCatalogClient(
    engine: HttpClientEngine = createDefaultHttpClientEngine(),
) : AutoCloseable {

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    }

    private var cachedStaticDto: StaticPoeNinjaCatalogDto? = null

    /**
     * Загружает предсобранный каталог `data/poe_ninja_catalog.json` с GitHub Pages без CORS-запросов к `poe.ninja`.
     */
    suspend fun fetchCatalog(league: String): PoeNinjaCatalog {
        val dto = cachedStaticDto ?: runCatching {
            val base = resolvePageAssetUrl("data/poe_ninja_catalog.json")
            val response = httpClient.get("$base?t=${currentEpochSeconds() / 3600L}") {
                header(HttpHeaders.Accept, "application/json")
            }
            if (!response.status.isSuccess()) return PoeNinjaCatalog.EMPTY
            response.body<StaticPoeNinjaCatalogDto>()
        }.getOrNull()?.also { cachedStaticDto = it } ?: return PoeNinjaCatalog.EMPTY

        val leagueItems = dto.byLeague[league]
            ?: dto.byLeague.entries.firstOrNull { it.key.equals(league, ignoreCase = true) }?.value
            ?: dto.items.ifEmpty { dto.byLeague.values.flatten() }

        val metadata = leagueItems.mapNotNull { item ->
            if (item.name.isBlank() && item.image.isBlank()) return@mapNotNull null
            PoeNinjaItemMetadata(
                id = item.id,
                name = item.name,
                imageUrl = item.image,
                category = item.category,
            )
        }
        return PoeNinjaCatalog.fromItems(metadata)
    }

    /**
     * Загружает байты статической иконки (`icons/...`) с того же origin (GitHub Pages / локальный dev-сервер).
     */
    suspend fun fetchIconBytes(relativeAssetPath: String): ByteArray? {
        if (relativeAssetPath.isBlank()) return null
        val url = if (relativeAssetPath.startsWith("http://") || relativeAssetPath.startsWith("https://")) {
            relativeAssetPath
        } else {
            resolvePageAssetUrl(relativeAssetPath)
        }
        return runCatching {
            val response = httpClient.get(url) {
                header(HttpHeaders.Accept, "image/webp,image/png,image/*")
            }
            if (!response.status.isSuccess()) null else response.readRawBytes()
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    override fun close() {
        httpClient.close()
    }
}
