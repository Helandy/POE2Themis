package com.poe2themis.data.catalog

import kotlinx.serialization.Serializable

/**
 * Форма JSON `item_catalog.json` (встроенный каталог EN/RU названий предметов).
 * Это DTO на границе data-слоя: домен работает только с [com.poe2themis.domain.catalog.CatalogItem],
 * преобразование выполняет [BundledCatalogMapper].
 */
@Serializable
data class BundledCatalogDto(
    val items: List<CatalogItemDto> = emptyList(),
)

@Serializable
data class CatalogItemDto(
    val id: String = "",
    val nameEn: String = "",
    val nameRu: String = "",
    val categoryId: String = "",
    val categoryEn: String = "",
    val categoryRu: String = "",
    val imageUrl: String = "",
    val localIcon: String = "",
    val goldFee: Int = 0,
    val aliases: List<String> = emptyList(),
)
