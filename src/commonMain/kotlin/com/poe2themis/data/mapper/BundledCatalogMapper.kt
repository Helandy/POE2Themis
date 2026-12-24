package com.poe2themis.data.mapper

import com.poe2themis.data.catalog.BundledCatalogDto
import com.poe2themis.data.catalog.CatalogItemDto
import com.poe2themis.domain.catalog.CatalogItem

/** Преобразование DTO встроенного каталога в доменную модель. */
fun CatalogItemDto.toDomain(): CatalogItem = CatalogItem(
    id = id,
    nameEn = nameEn,
    nameRu = nameRu,
    categoryId = categoryId,
    categoryEn = categoryEn,
    categoryRu = categoryRu,
    imageUrl = imageUrl,
    localIcon = localIcon,
    goldFee = goldFee,
    aliases = aliases,
)

fun BundledCatalogDto.toDomain(): List<CatalogItem> = items
    .filter { it.id != "sep" && it.nameEn.isNotBlank() }
    .map(CatalogItemDto::toDomain)
