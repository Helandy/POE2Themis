package com.poe2themis.domain.catalog

import com.poe2themis.domain.model.MarketCategory

/** Доменная запись встроенного каталога предметов (без зависимости от формата JSON). */
data class CatalogItem(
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
) {
    val marketCategory: MarketCategory?
        get() = when (categoryId.trim().lowercase()) {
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
            "verisium", "conquerors", "forgemarks" -> MarketCategory.CONQUERORS
            "atziristemple", "vaal" -> MarketCategory.TEMPLE
            "lineagesupportgems", "gems" -> MarketCategory.GEMS
            "talismans" -> MarketCategory.IDOLS
            else -> null
        }

    fun displayName(preferRussian: Boolean): String =
        if (preferRussian && nameRu.isNotBlank()) nameRu else nameEn.ifBlank { nameRu }
}
