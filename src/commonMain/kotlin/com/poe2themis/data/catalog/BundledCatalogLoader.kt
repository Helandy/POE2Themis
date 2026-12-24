package com.poe2themis.data.catalog

import com.poe2themis.data.mapper.toDomain
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.platform.loadBundledCatalogJsonOrNull
import kotlinx.serialization.json.Json

/**
 * Загрузка и парсинг встроенного каталога `item_catalog.json`.
 * Вся работа с JSON и платформой сосредоточена здесь (data-слой),
 * а [ItemNameMatcher] в домене остаётся чистой функцией над [com.poe2themis.domain.catalog.CatalogItem].
 */
object BundledCatalogLoader {

    private val json = Json { ignoreUnknownKeys = true }

    fun loadBundled(): ItemNameMatcher {
        val raw = loadBundledCatalogJsonOrNull() ?: return ItemNameMatcher(emptyList())
        return fromJson(raw)
    }

    fun fromJson(rawJson: String): ItemNameMatcher {
        if (rawJson.isBlank()) return ItemNameMatcher(emptyList())
        val dto = runCatching {
            json.decodeFromString<BundledCatalogDto>(rawJson)
        }.getOrDefault(BundledCatalogDto())
        return ItemNameMatcher(dto.toDomain())
    }
}
