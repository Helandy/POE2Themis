package com.poe2themis.domain.model

import kotlinx.serialization.Serializable

/**
 * Formats GGG internal currency IDs like "Metadata/Items/Currency/CurrencyRerollRare"
 * or shorthand keys like "divine" / "chaos" into compact readable labels.
 */
object CurrencyNames {
    private val knownAliases = mapOf(
        // Short keys
        "divine" to "Божественная сфера",
        "chaos" to "Сфера хаоса",
        "exalted" to "Сфера возвышения",
        "exalt" to "Сфера возвышения",
        "alchemy" to "Сфера алхимии",
        "regal" to "Сфера царей",
        "annul" to "Сфера отмены",
        "chance" to "Сфера удачи",
        "vaals" to "Сфера Ваал",
        "vaal" to "Сфера Ваал",
        "mirror" to "Зеркало Каландры",
        "gold" to "Золото",
        // PoE 2 internal metadata IDs (segment after last '/')
        "currencyaddmodtorare" to "Сфера возвышения",
        "currencyaddmodtorare2" to "Большая сфера возвышения",
        "currencyaddmodtorare3" to "Безупречная сфера возвышения",
        "currencyaddmodtoraregreat" to "Большая сфера возвышения",
        "currencyaddmodtorareperfect" to "Безупречная сфера возвышения",
        "currencyaddmodtomagic" to "Сфера усиления",
        "currencyaddmodtomagic2" to "Большая сфера усиления",
        "currencyaddmodtomagic3" to "Безупречная сфера усиления",
        "currencyaddskillgemsocket3" to "Малая сфера златокузнеца",
        "currencyaddskillgemsocket4" to "Большая сфера златокузнеца",
        "currencyaddskillgemsocket5" to "Безупречная сфера златокузнеца",
        "currencyafflictionshard" to "Осколок симулякра",
        "currencybreachshard" to "Осколок разлома",
        "abysspinnaclekey" to "Ключ Бездны",
        "breachpinnaclekey" to "Ключ Разлома",
        "ezomytekey" to "Ключ эзомитов",
        "karuikey" to "Ключ каруи",
        "marakethkey" to "Ключ маракетов",
        "conquerorsbloodmoon" to "Кровавая луна завоевателей",
        "currencyrerollrare" to "Сфера хаоса",
        "currencyrerollrare2" to "Большая сфера хаоса",
        "currencyrerollrare3" to "Безупречная сфера хаоса",
        "currencyrerollraregreat" to "Великая сфера хаоса",
        "currencyrerollrareperfect" to "Безупречная сфера хаоса",
        "currencymodvalues" to "Божественная сфера",
        "currencyupgradetorare" to "Сфера алхимии",
        "currencyupgrademagictorare" to "Сфера царей",
        "currencyupgrademagictoraregreat" to "Великая сфера царей",
        "currencyupgrademagictorareperfect" to "Безупречная сфера царей",
        "currencyremovemod" to "Сфера отмены",
        "currencycorrupt" to "Сфера Ваал",
        "currencyduplicate" to "Зеркало Каландры",
        "currencyupgradetomagic" to "Сфера превращения",
        "currencyaddmodtomagic" to "Сфера усиления",
        "currencyrerollmagic" to "Сфера перемен",
        "currencyupgradetounique" to "Сфера удачи",
        "currencyweaponquality" to "Точильный камень",
        "currencyarmourquality" to "Деталь доспеха",
        "currencyflaskquality" to "Стекольная масса",
        "currencygemquality" to "Призма камнереза",
        "currencyjewellersorb" to "Малая сфера златокузнеца",
        "currencyjewellersorbgreat" to "Большая сфера златокузнеца",
        "currencyjewellersorbperfect" to "Безупречная сфера златокузнеца",
        "currencyfracture" to "Раскалывающая сфера",
        "currencyscour" to "Сфера очищения",
        "currencystrip" to "Сфера очищения",
        "currencyrecombinator" to "Рекомбинатор",
        "currencyregret" to "Сфера раскаяния",
    )

    private val wordTranslations = mapOf(
        "lesser" to "малая",
        "greater" to "большая",
        "perfect" to "безупречная",
        "grand" to "великая",
        "unique" to "уникальный",
        "intelligence" to "интеллекта",
        "dexterity" to "ловкости",
        "strength" to "силы",
        "fire" to "огня",
        "cold" to "холода",
        "lightning" to "молнии",
        "chaos" to "хаоса",
        "physical" to "физическая",
        "life" to "здоровья",
        "mana" to "маны",
        "iron" to "железа",
        "speed" to "скорости",
        "vision" to "зрения",
        "mind" to "разума",
        "body" to "тела",
        "stone" to "камня",
        "glacial" to "ледниковая",
        "desert" to "пустыни",
        "storm" to "бури",
        "boar" to "вепря",
        "fox" to "лисы",
        "owl" to "совы",
        "wolf" to "волка",
        "bear" to "медведя",
        "stag" to "оленя",
        "ox" to "быка",
        "snake" to "змеи",
        "cat" to "кошки",
        "rabbit" to "кролика",
        "primate" to "примата",
        "haste" to "спешки",
        "greed" to "жадности",
        "fear" to "страха",
        "despair" to "отчаяния",
        "paranoia" to "паранойи",
        "envy" to "зависти",
        "suffering" to "страдания",
        "disgust" to "отвращения",
        "guilt" to "вины",
        "ire" to "гнева",
        "isolation" to "изоляции",
        "sorrow" to "печали",
        "wrath" to "ярости",
        "flesh" to "плоти",
        "bone" to "кости",
        "blood" to "крови",
        "shadow" to "тени",
        "light" to "света",
        "dark" to "тьмы",
        "ancient" to "древняя",
        "cracked" to "треснувший",
        "flawed" to "с изъяном",
        "minor" to "малый",
        "major" to "большой",
        "verisium" to "веризия",
        "metal" to "металл",
        "alloy" to "сплав",
        "special" to "особая",
        "timelost" to "древняя",
        "armour" to "доспехи",
        "weapon" to "оружие",
        "jewel" to "самоцвет",
        "jewellery" to "украшения",
        "waystone" to "путевой камень",
        "breach" to "разлом",
        "high" to "высш.",
        "low" to "низш.",
        "tier" to "ранг",
        "mod" to "мод",
    )

    private val patternAliases = listOf(
        Regex("^SkillGemUncut(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Неогранённый камень умения ур. ${m.groupValues[1]}"
        },
        Regex("^ReservationGemUncut(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Неогранённый камень духа ур. ${m.groupValues[1]}"
        },
        Regex("^SupportGemUncut(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Неогранённый камень поддержки ур. ${m.groupValues[1]}"
        },
        Regex("^EndgameDistilledEmotion(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Жидкая эмоция ур. ${m.groupValues[1]}"
        },
        Regex("^DistilledEmotionTimeLost(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Древняя жидкая эмоция ур. ${m.groupValues[1]}"
        },
        Regex("^DistilledEmotion(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Жидкая эмоция ур. ${m.groupValues[1]}"
        },
        Regex("^RuneSpecial(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Особая руна №${m.groupValues[1]}"
        },
        Regex("^CurrencyArcaneFlux(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Чародейский флюкс ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^ConquerorsReforge(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Перековка завоевателей: ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^AbyssalBenchTicket(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Знак Бездны: ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^VerisiumAlloy(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Сплав веризия ур. ${m.groupValues[1]}"
        },
        Regex("^VerisiumMetalUnique(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Уник. металл веризия ур. ${m.groupValues[1]}"
        },
        Regex("^VerisiumMetal(\\d+)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Металл веризия ур. ${m.groupValues[1]}"
        },
        Regex("^Talisman(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Талисман ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?SoulCore(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Ядро души ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Rune(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Руна ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Essence(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Сущность ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Catalyst(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Катализатор ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Omen(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Предзнаменование ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Idol(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Идол ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Fragment(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Фрагмент ${translateWords(m.groupValues[1])}".trim()
        },
        Regex("^(?:Currency)?Splinter(.*)$", RegexOption.IGNORE_CASE) to { m: MatchResult ->
            "Осколок ${translateWords(m.groupValues[1])}".trim()
        },
    )

    fun displayName(rawId: String): String {
        val trimmed = rawId.trim()
        val lowerTrimmed = trimmed.lowercase()
        knownAliases[lowerTrimmed]?.let { return it }

        val segment = trimmed.substringAfterLast('/')
        val lowerSegment = segment.lowercase()
        knownAliases[lowerSegment]?.let { return it }

        for ((regex, formatter) in patternAliases) {
            val match = regex.matchEntire(segment)
            if (match != null) return formatter(match)
        }

        return translateWords(segment).replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    private fun translateWords(segment: String): String {
        val humanized = humanize(segment)
        return humanized
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                wordTranslations[word.lowercase()] ?: word
            }
    }

    private fun humanize(segment: String): String {
        val cleaned = segment
            .removePrefix("Currency")
            .removePrefix("Item")
            .ifBlank { segment }

        return cleaned
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace(Regex("([A-Za-z])(\\d+)"), "$1 $2")
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

enum class MarketCategory(val label: String) {
    ALL("Все"),
    CURRENCY("Валюта"),
    ESSENCE("Сущности"),
    DELIRIUM("Делириум"),
    BREACH("Разлом"),
    ABYSS("Бездна"),
    TEMPLE("Храм Атзири"),
    FRAGMENTS("Фрагменты"),
    RUNES("Руны"),
    RITUAL("Ритуал"),
    SOUL_CORES("Ядра душ"),
    IDOLS("Идолы"),
    UNCUT_GEMS("Неогранённые камни"),
    EXPEDITION("Экспедиция"),
    GEMS("Камни"),
    CONQUERORS("Завоеватели"),
}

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

@Serializable
enum class RateMode(val label: String, val description: String) {
    CONSERVATIVE("Консервативный", "Наихудший курс из диапазона (меньше ложных сигналов)"),
    MID("Средний", "Геометрическое среднее между мин. и макс. (рекомендуется)"),
    AGGRESSIVE("Агрессивный", "Лучший курс из диапазона (больше сигналов, выше риск)"),
}

@Serializable
enum class TimeWindow(val label: String, val hours: Int) {
    HOUR_1("1 час", 1),
    HOURS_24("24 часа", 24),
}

data class PairQuoteView(
    val entry: MarketEntry,
    val itemCurrency: String,
    val quoteCurrency: String,
    val buyPrice: Double,
    val sellPrice: Double,
    val profitPercent: Double,
    val absoluteDiff: Double,
    val itemVolume: Long,
    val quoteVolume: Long,
)

data class MarketEntry(
    val league: String,
    val marketId: String,
    val currencyA: String,
    val currencyB: String,
    val volumeA: Long,
    val volumeB: Long,
    val lowestStockA: Long,
    val lowestStockB: Long,
    val highestStockA: Long,
    val highestStockB: Long,
    /** Rate for converting 1 unit of A -> how many units of B (lowest bound). */
    val lowestRateAtoB: Double,
    /** Rate for converting 1 unit of A -> how many units of B (highest bound). */
    val highestRateAtoB: Double,
    /** Rate for converting 1 unit of B -> how many units of A (lowest bound). */
    val lowestRateBtoA: Double,
    /** Rate for converting 1 unit of B -> how many units of A (highest bound). */
    val highestRateBtoA: Double,
    val timestamp: Long,
) {
    val minVolume: Long get() = minOf(volumeA, volumeB)
    val totalVolume: Long get() = volumeA + volumeB

    val midRateAtoB: Double
        get() = geometricMid(lowestRateAtoB, highestRateAtoB)

    val midRateBtoA: Double
        get() = geometricMid(lowestRateBtoA, highestRateBtoA)

    val spreadPercentAtoB: Double
        get() = computeSpreadPercent(lowestRateAtoB, highestRateAtoB)

    val spreadPercentBtoA: Double
        get() = computeSpreadPercent(lowestRateBtoA, highestRateBtoA)

    val maxSpreadPercent: Double
        get() = maxOf(spreadPercentAtoB, spreadPercentBtoA)

    fun rateAtoB(mode: RateMode): Double = when (mode) {
        RateMode.CONSERVATIVE -> lowestRateAtoB
        RateMode.MID -> midRateAtoB
        RateMode.AGGRESSIVE -> trimmedAggressive(lowestRateAtoB, highestRateAtoB)
    }

    fun rateBtoA(mode: RateMode): Double = when (mode) {
        RateMode.CONSERVATIVE -> lowestRateBtoA
        RateMode.MID -> midRateBtoA
        RateMode.AGGRESSIVE -> trimmedAggressive(lowestRateBtoA, highestRateBtoA)
    }

    private fun trimmedAggressive(low: Double, high: Double): Double {
        if (high <= 0.0 || !high.isFinite()) return 0.0
        if (low <= 0.0 || !low.isFinite() || high <= low) return high
        return high - (high - low) * 0.10
    }

    private fun geometricMid(low: Double, high: Double): Double {
        if (low <= 0.0 || high <= 0.0 || !low.isFinite() || !high.isFinite()) return 0.0
        return kotlin.math.sqrt(low * high)
    }

    private fun computeSpreadPercent(low: Double, high: Double): Double {
        val mid = geometricMid(low, high)
        if (mid <= 0.0) return 0.0
        return ((high - low) / mid) * 100.0
    }
}

data class MarketSnapshot(
    val timestamp: Long,
    val nextChangeId: Long,
    val league: String,
    val markets: List<MarketEntry>,
)

data class ArbitrageEdge(
    val from: String,
    val to: String,
    val rate: Double,
    val volumeFrom: Long,
    val volumeTo: Long,
    val spreadPercent: Double,
    val marketId: String,
    val lowestRate: Double = rate,
    val highestRate: Double = rate,
    val reverseLowestRate: Double = if (rate > 0.0 && rate.isFinite()) 1.0 / rate else 0.0,
    val reverseHighestRate: Double = if (rate > 0.0 && rate.isFinite()) 1.0 / rate else 0.0,
    val lowestStockFrom: Long = 0L,
    val highestStockFrom: Long = 0L,
    val lowestStockTo: Long = 0L,
    val highestStockTo: Long = 0L,
) {
    val bottleneckVolume: Long get() = minOf(volumeFrom, volumeTo)
}

data class ArbitrageCycle(
    val steps: List<ArbitrageEdge>,
    val grossMultiplier: Double,
    val profitPercent: Double,
    val minStepVolume: Long,
    val maxStepSpreadPercent: Double,
    val timestamp: Long,
    val league: String,
    val signature: String,
) {
    val chainLabel: String
        get() = buildString {
            steps.forEach { step ->
                append(CurrencyNames.displayName(step.from))
                append(" → ")
            }
            if (steps.isNotEmpty()) {
                append(CurrencyNames.displayName(steps.first().from))
            }
        }
}

data class SpreadOpportunity(
    val entry: MarketEntry,
    val spreadPercent: Double,
    val midRateAtoB: Double,
)

data class PriceAnomaly(
    val entry: MarketEntry,
    val currentRateAtoB: Double,
    val baselineRateAtoB: Double,
    val deviationPercent: Double,
    val sampleCount: Int,
)

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Syncing(val message: String) : SyncStatus
    data class Success(
        val timestamp: Long,
        val league: String,
        val totalMarkets: Int,
        val filteredMarkets: Int,
        val cyclesFound: Int,
    ) : SyncStatus
    data class Error(val message: String) : SyncStatus
}
