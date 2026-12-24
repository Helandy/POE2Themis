package com.poe2themis.domain.model


/** Замкнутая цепочка обменов с положительной доходностью (профиль > 1). */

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
