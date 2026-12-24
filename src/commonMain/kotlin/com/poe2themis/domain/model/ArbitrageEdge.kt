package com.poe2themis.domain.model


/** Одно ребро арбитражной цепочки: направление обмена, курс и объёмы. */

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
