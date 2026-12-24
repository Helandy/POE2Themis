package com.poe2themis.domain.model


/** Классификация валют по внутреннему ID в категории рынка. */

object CurrencyCategories {
    fun categoriesOf(rawId: String): Set<MarketCategory> {
        val id = rawId.trim().lowercase()
        val segment = id.substringAfterLast('/')
        val result = mutableSetOf<MarketCategory>()

        if ("uncut" in segment) result += MarketCategory.UNCUT_GEMS
        if ("gem" in segment && "uncut" !in segment) result += MarketCategory.GEMS
        if ("essence" in segment) result += MarketCategory.ESSENCE
        if ("distilled" in segment || "emotion" in segment || "delirium" in segment || "simulacrum" in segment) {
            result += MarketCategory.DELIRIUM
        }
        if ("breach" in segment || "catalyst" in segment || "chayula" in segment) result += MarketCategory.BREACH
        if ("abyss" in segment) result += MarketCategory.ABYSS
        if ("atziri" in segment || "temple" in segment) result += MarketCategory.TEMPLE
        if ("fragment" in segment || "splinter" in segment || "reliquary" in segment || "key" in segment || "crest" in segment || "crisis" in segment) {
            result += MarketCategory.FRAGMENTS
        }
        if ("rune" in segment) result += MarketCategory.RUNES
        if ("omen" in segment || "ritual" in segment || "audience" in segment) result += MarketCategory.RITUAL
        if ("soulcore" in segment || "soul_core" in segment) result += MarketCategory.SOUL_CORES
        if ("idol" in segment || "talisman" in segment) result += MarketCategory.IDOLS
        if ("expedition" in segment || "artifact" in segment || "logbook" in segment || "exoticcoin" in segment || "coin" in segment) {
            result += MarketCategory.EXPEDITION
        }
        if ("verisium" in segment || "conqueror" in segment || "alloy" in segment || "crimsoniron" in segment || "hide" in segment) {
            result += MarketCategory.CONQUERORS
        }

        if (result.isEmpty() ||
            segment.startsWith("currency") ||
            segment in setOf("chaos", "divine", "exalt", "exalted", "alchemy", "regal", "annul", "chance", "vaal", "vaals", "mirror", "gold")
        ) {
            if (result.isEmpty()) result += MarketCategory.CURRENCY
        }

        return result
    }

    fun matchesCycle(cycle: ArbitrageCycle, category: MarketCategory): Boolean {
        if (category == MarketCategory.ALL) return true
        return cycle.steps.any { step ->
            category in categoriesOf(step.from) || category in categoriesOf(step.to)
        }
    }
}
