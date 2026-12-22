package com.poe2themis.domain.catalog

import com.poe2themis.domain.model.MarketCategory
import com.poe2themis.platform.loadBundledCatalogJsonOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BundledCatalogDto(
    val items: List<CatalogItem> = emptyList(),
)

@Serializable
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

/**
 * Matches raw GGG Currency Exchange API item identifiers (e.g.
 * `Metadata/Items/Currency/CurrencyAddModToRare`, `SkillGemUncut15`, `TalismanBoar`)
 * against the bundled EN/RU catalog loaded from `item_catalog.json`.
 */
class ItemNameMatcher(
    val items: List<CatalogItem>,
) {
    private val exactIndex = LinkedHashMap<String, CatalogItem>()
    private val normalizedIndex = LinkedHashMap<String, CatalogItem>()
    private val tokenEntries: List<IndexedTokens>
    private val lookupCache = HashMap<String, CatalogItem?>()

    init {
        for (item in items) {
            val keys = buildList {
                add(item.id)
                add(item.nameEn)
                add(item.nameRu)
                addAll(item.aliases)
                if (item.localIcon.isNotBlank()) {
                    add(item.localIcon.substringBeforeLast('.').substringBeforeLast('_'))
                }
            }
            for (rawKey in keys) {
                val trimmed = rawKey.trim()
                if (trimmed.isEmpty()) continue
                val lower = trimmed.lowercase()
                if (lower !in exactIndex) exactIndex[lower] = item
                val norm = normalize(trimmed)
                if (norm.isNotEmpty() && norm !in normalizedIndex) {
                    normalizedIndex[norm] = item
                }
            }
        }

        tokenEntries = items.map { item ->
            val enTokens = tokenize(item.nameEn)
            val idTokens = tokenize(item.id)
            val allTokens = enTokens + idTokens + item.aliases.flatMap { tokenize(it) }
            val numbers = extractNumbers(item.nameEn + " " + item.id)
            IndexedTokens(item = item, tokens = allTokens.toSet(), numbers = numbers)
        }
    }

    fun match(rawId: String): CatalogItem? {
        val trimmed = rawId.trim()
        if (trimmed.isEmpty()) return null
        if (lookupCache.containsKey(trimmed)) return lookupCache[trimmed]

        val resolved = resolveInternal(trimmed)
        if (resolved != null) {
            lookupCache[trimmed] = resolved
        }
        return resolved
    }

    /**
     * Returns an exact matched item's local icon, or a family-representative icon
     * from the bundled catalog (e.g. a distilled emotion icon for `DistilledEmotionTimeLost6`,
     * a rune icon for `RuneSpecial24`, etc.).
     */
    fun resolveIconFile(rawId: String): String? {
        match(rawId)?.localIcon?.takeIf { it.isNotBlank() }?.let { return it }

        val segment = rawId.substringAfterLast('/').lowercase()
        val familyHint = when {
            "distilledemotion" in segment && "timelost" in segment -> "timelost"
            "distilledemotion" in segment -> "distilled"
            "skillgemuncut" in segment -> "uncutskillgem"
            "supportgemuncut" in segment -> "uncutsupportgem"
            "reservationgemuncut" in segment -> "uncutspiritgem"
            "rune" in segment -> "rune"
            "soulcore" in segment -> "soulcore"
            "verisium" in segment -> "verisium"
            "essence" in segment -> "essence"
            "catalyst" in segment -> "catalyst"
            "omen" in segment -> "omen"
            "idol" in segment || "talisman" in segment -> "idol"
            "abyss" in segment -> "abyss"
            "breach" in segment -> "breach"
            else -> null
        } ?: return null

        return items.firstOrNull { item ->
            item.localIcon.isNotBlank() &&
                (familyHint in item.id.lowercase() ||
                    familyHint in item.nameEn.lowercase() ||
                    familyHint in item.localIcon.lowercase())
        }?.localIcon
    }

    private fun resolveInternal(rawId: String): CatalogItem? {
        // 1. Exact key / alias match
        exactIndex[rawId.lowercase()]?.let { return it }

        val segment = rawId.substringAfterLast('/')
        exactIndex[segment.lowercase()]?.let { return it }

        // 2. Normalized alphanumeric match
        val normSegment = normalize(segment)
        normalizedIndex[normSegment]?.let { return it }

        // 3. Prefix-stripped match (Currency*, Item*)
        val stripped = segment
            .removePrefix("Currency")
            .removePrefix("Item")
        if (stripped != segment && stripped.isNotBlank()) {
            exactIndex[stripped.lowercase()]?.let { return it }
            normalizedIndex[normalize(stripped)]?.let { return it }
        }

        // 4. Token similarity with strict number matching (prevents Level 15 matching Level 16)
        val queryTokens = tokenize(stripped)
        if (queryTokens.isEmpty()) return null
        val queryNumbers = extractNumbers(segment)

        var bestItem: CatalogItem? = null
        var bestScore = 0.0

        for (candidate in tokenEntries) {
            if (queryNumbers.isNotEmpty() && candidate.numbers.isNotEmpty() && queryNumbers != candidate.numbers) {
                continue
            }
            if (queryNumbers.isNotEmpty() && candidate.numbers.isEmpty()) {
                continue
            }

            val overlap = queryTokens.count { it in candidate.tokens }
            if (overlap == 0) continue

            val unionSize = queryTokens.size + candidate.tokens.size - overlap
            val jaccard = overlap.toDouble() / unionSize.toDouble()
            val recall = overlap.toDouble() / queryTokens.size.toDouble()
            val score = (recall * 0.65) + (jaccard * 0.35)

            if (score > bestScore) {
                bestScore = score
                bestItem = candidate.item
            }
        }

        return if (bestScore >= 0.62) bestItem else null
    }

    private data class IndexedTokens(
        val item: CatalogItem,
        val tokens: Set<String>,
        val numbers: Set<String>,
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val splitCamelRegex = Regex("([a-z])([A-Z])")
        private val splitAlphaNumRegex = Regex("([A-Za-z])(\\d+)")
        private val nonAlphaNumRegex = Regex("[^a-zA-Z0-9]+")
        private val numberRegex = Regex("\\d+")
        private val stopWords = setOf("of", "the", "a", "an", "to", "in", "on", "for", "and", "orb", "level", "currency", "item")

        fun fromJson(rawJson: String): ItemNameMatcher {
            if (rawJson.isBlank()) return ItemNameMatcher(emptyList())
            val dto = runCatching {
                json.decodeFromString<BundledCatalogDto>(rawJson)
            }.getOrDefault(BundledCatalogDto())
            return ItemNameMatcher(dto.items.filter { it.id != "sep" && it.nameEn.isNotBlank() })
        }

        fun loadBundled(): ItemNameMatcher {
            val raw = loadBundledCatalogJsonOrNull() ?: return ItemNameMatcher(emptyList())
            return fromJson(raw)
        }

        internal fun normalize(value: String): String = buildString(value.length) {
            for (ch in value) {
                if (ch.isLetterOrDigit()) append(ch.lowercaseChar())
            }
        }

        internal fun tokenize(value: String): List<String> {
            val expanded = value
                .replace(splitCamelRegex, "$1 $2")
                .replace(splitAlphaNumRegex, "$1 $2")
                .replace(nonAlphaNumRegex, " ")
                .lowercase()
            return expanded
                .split(' ')
                .filter { it.isNotBlank() && it !in stopWords }
        }

        internal fun extractNumbers(value: String): Set<String> =
            numberRegex.findAll(value).map { it.value }.toSet()
    }
}
