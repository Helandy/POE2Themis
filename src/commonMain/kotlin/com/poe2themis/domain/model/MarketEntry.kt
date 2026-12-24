package com.poe2themis.domain.model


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

    /**
     * Единственное место отсечения диапазона для одночасового окна: ужимает
     * обе границы на [fraction] от размаха (`low + span * f`, `high - span * f`).
     * Для окна 24 часа аналогичную роль играют перцентили P10/P90 в
     * [com.poe2themis.domain.usecase.AggregateMarketsByMarketUseCase], а при
     * нехватке часов агрегатор применяет это же ужимание — поэтому все
     * потребители (цепочки, пары, спред) всегда видят обрезанные границы.
     */
    fun withTrimmedRange(fraction: Double = TRIM_FRACTION): MarketEntry {
        val safeFraction = fraction.coerceIn(0.0, 0.4)
        if (safeFraction <= 0.0) return this
        val (lowAB, highAB) = trimmedBounds(lowestRateAtoB, highestRateAtoB, safeFraction)
        val (lowBA, highBA) = trimmedBounds(lowestRateBtoA, highestRateBtoA, safeFraction)
        return copy(
            lowestRateAtoB = lowAB,
            highestRateAtoB = highAB,
            lowestRateBtoA = lowBA,
            highestRateBtoA = highBA,
        )
    }

    fun trimmedAggressive(low: Double, high: Double): Double {
        if (high <= 0.0 || !high.isFinite()) return 0.0
        if (low <= 0.0 || !low.isFinite() || high <= low) return high
        return high - (high - low) * 0.10
    }

    private fun geometricMid(low: Double, high: Double): Double {
        if (low <= 0.0 || high <= 0.0 || !low.isFinite() || !high.isFinite()) return 0.0
        return kotlin.math.sqrt(low * high)
    }

    companion object {
        /** Единая доля отсечения диапазона: 10% с каждой стороны. */
        const val TRIM_FRACTION = 0.10

        /** Ужимает пару границ на [fraction] от размаха; невалидные/вырожденные границы не трогает. */
        fun trimmedBounds(low: Double, high: Double, fraction: Double): Pair<Double, Double> {
            if (!low.isFinite() || !high.isFinite() || low <= 0.0 || high <= low) return low to high
            val span = high - low
            return (low + span * fraction) to (high - span * fraction)
        }
    }

    private fun computeSpreadPercent(low: Double, high: Double): Double {
        val mid = geometricMid(low, high)
        if (mid <= 0.0) return 0.0
        return ((high - low) / mid) * 100.0
    }
}
