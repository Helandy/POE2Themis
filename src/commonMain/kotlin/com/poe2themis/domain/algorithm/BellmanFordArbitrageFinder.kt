package com.poe2themis.domain.algorithm

import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.ArbitrageEdge
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode
import kotlin.math.ln

/**
 * Detects profitable currency arbitrage cycles using the Bellman–Ford algorithm
 * on a directed currency graph with edge weights w(u -> v) = -ln(rate(u -> v)).
 *
 * A cycle with negative total weight satisfies:
 *   sum(-ln(rate_i)) < 0  <=>  prod(rate_i) > 1.
 */
class BellmanFordArbitrageFinder {

    fun findCycles(
        markets: List<MarketEntry>,
        rateMode: RateMode = RateMode.MID,
        minProfitPercent: Double = 3.0,
        maxCycleLength: Int = 3,
        maxResults: Int = 500,
    ): List<ArbitrageCycle> {
        if (markets.isEmpty() || maxCycleLength < 2) return emptyList()

        val edges = buildDirectedEdges(markets, rateMode)
        if (edges.isEmpty()) return emptyList()

        val uniqueCycles = linkedMapOf<String, ArbitrageCycle>()
        val league = markets.first().league
        val timestamp = markets.first().timestamp

        fun recordCycle(rawCycle: List<ArbitrageEdge>) {
            if (rawCycle.size !in 2..maxCycleLength) return
            val canonical = canonicalize(rawCycle)
            val signature = canonical.joinToString("|") { "${it.from}->${it.to}" }
            if (signature in uniqueCycles) return

            val multiplier = canonical.fold(1.0) { acc, step -> acc * step.rate }
            if (!multiplier.isFinite() || multiplier <= 1.0) return

            val profitPercent = (multiplier - 1.0) * 100.0
            if (profitPercent < minProfitPercent) return

            uniqueCycles[signature] = ArbitrageCycle(
                steps = canonical,
                grossMultiplier = multiplier,
                profitPercent = profitPercent,
                minStepVolume = canonical.minOf { it.bottleneckVolume },
                maxStepSpreadPercent = canonical.maxOf { it.spreadPercent },
                timestamp = timestamp,
                league = league,
                signature = signature,
            )
        }

        // Direct enumeration for 2-step and 3-step cycles guarantees that adding
        // lower-volume or longer negative cycles never hides a valid shorter cycle
        // (Bellman-Ford's single predEdge[v] tree can otherwise mask them).
        val outgoing = edges.groupBy { it.from }
        val edgeByPair = LinkedHashMap<Pair<String, String>, ArbitrageEdge>(edges.size)
        for (edge in edges) {
            val key = edge.from to edge.to
            val prev = edgeByPair[key]
            if (prev == null || edge.rate > prev.rate) {
                edgeByPair[key] = edge
            }
        }

        for (e1 in edgeByPair.values) {
            val e2 = edgeByPair[e1.to to e1.from]
            if (e2 != null && e1.rate * e2.rate > 1.0) {
                recordCycle(listOf(e1, e2))
            }
        }

        if (maxCycleLength >= 3) {
            for (e1 in edgeByPair.values) {
                val seconds = outgoing[e1.to].orEmpty()
                for (e2 in seconds) {
                    if (e2.to == e1.from) continue
                    val e3 = edgeByPair[e2.to to e1.from] ?: continue
                    if (e1.rate * e2.rate * e3.rate > 1.0) {
                        recordCycle(listOf(e1, e2, e3))
                    }
                }
            }
        }

        if (maxCycleLength >= 4) {
            runBellmanFord(edges, maxCycleLength, ::recordCycle)
        }

        return uniqueCycles.values
            .sortedWith(
                compareByDescending<ArbitrageCycle> { it.profitPercent }
                    .thenByDescending { it.minStepVolume },
            )
            .take(maxResults)
    }

    private fun runBellmanFord(
        edges: List<ArbitrageEdge>,
        maxCycleLength: Int,
        onCycle: (List<ArbitrageEdge>) -> Unit,
    ) {
        val vertices = edges
            .flatMap { listOf(it.from, it.to) }
            .distinct()
            .sorted()

        val vertexIndex = vertices.withIndex().associate { (idx, v) -> v to idx }
        val n = vertices.size
        val dist = DoubleArray(n) { 0.0 }
        val predEdge = arrayOfNulls<ArbitrageEdge>(n)
        val epsilon = 1e-12

        val weightedEdges = edges.map { edge ->
            Triple(
                vertexIndex.getValue(edge.from),
                vertexIndex.getValue(edge.to),
                WeightedEdge(edge = edge, weight = -ln(edge.rate)),
            )
        }

        repeat(n - 1) {
            var updated = false
            for ((u, v, we) in weightedEdges) {
                val candidate = dist[u] + we.weight
                if (candidate + epsilon < dist[v]) {
                    dist[v] = candidate
                    predEdge[v] = we.edge
                    updated = true
                }
            }
            if (!updated) return
        }

        for ((u, v, we) in weightedEdges) {
            val candidate = dist[u] + we.weight
            if (candidate + epsilon >= dist[v]) continue

            val candidatePred = predEdge.copyOf()
            candidatePred[v] = we.edge

            val rawCycle = extractCycle(startVertex = v, n = n, vertexIndex = vertexIndex, predEdge = candidatePred)
                ?: continue
            if (rawCycle.size in 4..maxCycleLength) {
                onCycle(rawCycle)
            }
        }
    }

    private fun buildDirectedEdges(
        markets: List<MarketEntry>,
        rateMode: RateMode,
    ): List<ArbitrageEdge> {
        val result = ArrayList<ArbitrageEdge>(markets.size * 2)
        for (entry in markets) {
            val rateAB = entry.rateAtoB(rateMode)
            if (rateAB.isFinite() && rateAB > 0.0) {
                result += ArbitrageEdge(
                    from = entry.currencyA,
                    to = entry.currencyB,
                    rate = rateAB,
                    volumeFrom = entry.volumeA,
                    volumeTo = entry.volumeB,
                    spreadPercent = entry.spreadPercentAtoB,
                    marketId = entry.marketId,
                    lowestRate = entry.lowestRateAtoB,
                    highestRate = entry.highestRateAtoB,
                    reverseLowestRate = entry.lowestRateBtoA,
                    reverseHighestRate = entry.highestRateBtoA,
                    lowestStockFrom = entry.lowestStockA,
                    highestStockFrom = entry.highestStockA,
                    lowestStockTo = entry.lowestStockB,
                    highestStockTo = entry.highestStockB,
                )
            }
            val rateBA = entry.rateBtoA(rateMode)
            if (rateBA.isFinite() && rateBA > 0.0) {
                result += ArbitrageEdge(
                    from = entry.currencyB,
                    to = entry.currencyA,
                    rate = rateBA,
                    volumeFrom = entry.volumeB,
                    volumeTo = entry.volumeA,
                    spreadPercent = entry.spreadPercentBtoA,
                    marketId = entry.marketId,
                    lowestRate = entry.lowestRateBtoA,
                    highestRate = entry.highestRateBtoA,
                    reverseLowestRate = entry.lowestRateAtoB,
                    reverseHighestRate = entry.highestRateAtoB,
                    lowestStockFrom = entry.lowestStockB,
                    highestStockFrom = entry.highestStockB,
                    lowestStockTo = entry.lowestStockA,
                    highestStockTo = entry.highestStockA,
                )
            }
        }
        return result
    }

    private fun extractCycle(
        startVertex: Int,
        n: Int,
        vertexIndex: Map<String, Int>,
        predEdge: Array<ArbitrageEdge?>,
    ): List<ArbitrageEdge>? {
        // Walk back n steps to guarantee we land inside the negative cycle.
        var current = startVertex
        repeat(n) {
            val edge = predEdge[current] ?: return null
            current = vertexIndex[edge.from] ?: return null
        }

        val cycleAnchor = current
        val reversed = mutableListOf<ArbitrageEdge>()
        var steps = 0
        do {
            val edge = predEdge[current] ?: return null
            reversed += edge
            current = vertexIndex[edge.from] ?: return null
            steps++
            if (steps > n) return null
        } while (current != cycleAnchor)

        return reversed.asReversed()
    }

    /**
     * Rotates the cycle so the lexicographically smallest `from` currency is first,
     * ensuring identical cycles discovered from different starting vertices deduplicate cleanly.
     */
    private fun canonicalize(cycle: List<ArbitrageEdge>): List<ArbitrageEdge> {
        val minIndex = cycle.indices.minByOrNull { cycle[it].from } ?: return cycle
        if (minIndex == 0) return cycle
        return cycle.subList(minIndex, cycle.size) + cycle.subList(0, minIndex)
    }

    private data class WeightedEdge(
        val edge: ArbitrageEdge,
        val weight: Double,
    )
}
