package com.poe2themis.domain.algorithm

import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.ArbitrageEdge
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode
import kotlin.math.ln

/**
 * Поиск прибыльных арбитражных циклов обмена валют с использованием прямого перебора
 * для 2/3-шаговых цепочек и алгоритма Беллмана — Форда для цепочек длиной от 4 шагов.
 *
 * Вес ребра задаётся как `w(u -> v) = -ln(rate(u -> v))`, поэтому цикл с отрицательным
 * суммарным весом удовлетворяет условию `prod(rate_i) > 1`.
 */
class BellmanFordArbitrageFinder {

    /**
     * Находит уникальные прибыльные циклы в переданном списке рыночных пар.
     *
     * По умолчанию [maxResults] не ограничивается (`Int.MAX_VALUE`), чтобы низкообъёмные
     * циклы с завышенным процентом прибыли никогда не вытесняли высокообъёмные циклы
     * при более мягком фильтре минимального объёма (монотонность фильтра).
     */
    fun findCycles(
        markets: List<MarketEntry>,
        rateMode: RateMode = RateMode.MID,
        minProfitPercent: Double = 3.0,
        maxCycleLength: Int = 3,
        maxResults: Int = Int.MAX_VALUE,
    ): List<ArbitrageCycle> {
        if (markets.isEmpty() || maxCycleLength < 2 || maxResults <= 0) return emptyList()

        val edges = buildDirectedEdges(markets, rateMode)
        if (edges.isEmpty()) return emptyList()

        val uniqueCycles = LinkedHashMap<String, ArbitrageCycle>()
        val league = markets.first().league
        val timestamp = markets.first().timestamp

        fun recordCycle(rawCycle: List<ArbitrageEdge>) {
            if (rawCycle.size !in 2..maxCycleLength) return
            val canonical = canonicalize(rawCycle)
            val signature = buildSignature(canonical)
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

        // Индексируем вершины целыми числами, чтобы избежать лишних аллокаций Pair<String, String>
        // при поиске 2/3-шаговых циклов в Wasm/JS.
        val vertexIds = HashMap<String, Int>()
        fun vertexOf(currency: String): Int =
            vertexIds.getOrPut(currency) { vertexIds.size }

        val bestEdgeByKey = LinkedHashMap<Long, ArbitrageEdge>(edges.size)
        val outgoingByVertex = HashMap<Int, ArrayList<EdgeRef>>()
        val vertexCountPlaceholder = 1L shl 32

        for (edge in edges) {
            val u = vertexOf(edge.from)
            val v = vertexOf(edge.to)
            val key = (u.toLong() * vertexCountPlaceholder) or (v.toLong() and 0xFFFF_FFFFL)
            val prev = bestEdgeByKey[key]
            if (prev == null || edge.rate > prev.rate) {
                bestEdgeByKey[key] = edge
            }
        }

        for ((key, edge) in bestEdgeByKey) {
            val u = (key ushr 32).toInt()
            val v = (key and 0xFFFF_FFFFL).toInt()
            outgoingByVertex.getOrPut(u) { ArrayList() }.add(EdgeRef(u, v, edge))
        }

        val twoStepSeen = ArrayList<EdgeRef>(bestEdgeByKey.size)
        for (list in outgoingByVertex.values) {
            twoStepSeen.addAll(list)
        }

        // 2-шаговые циклы: u -> v -> u
        for (ref1 in twoStepSeen) {
            if (ref1.to <= ref1.from) continue
            val revKey = (ref1.to.toLong() shl 32) or (ref1.from.toLong() and 0xFFFF_FFFFL)
            val e2 = bestEdgeByKey[revKey] ?: continue
            if (ref1.edge.rate * e2.rate > 1.0) {
                recordCycle(listOf(ref1.edge, e2))
            }
        }

        // 3-шаговые циклы: u -> v -> w -> u (фиксируем u как минимальный индекс для дедупликации)
        if (maxCycleLength >= 3) {
            for (ref1 in twoStepSeen) {
                val u = ref1.from
                val v = ref1.to
                if (v <= u) continue
                val secondEdges = outgoingByVertex[v] ?: continue
                for (ref2 in secondEdges) {
                    val w = ref2.to
                    if (w <= u || w == v) continue
                    val closeKey = (w.toLong() shl 32) or (u.toLong() and 0xFFFF_FFFFL)
                    val e3 = bestEdgeByKey[closeKey] ?: continue
                    if (ref1.edge.rate * ref2.edge.rate * e3.rate > 1.0) {
                        recordCycle(listOf(ref1.edge, ref2.edge, e3))
                    }
                }
            }
        }

        if (maxCycleLength >= 4) {
            runBellmanFord(edges, maxCycleLength, ::recordCycle)
        }

        val sorted = uniqueCycles.values.sortedWith(
            compareByDescending<ArbitrageCycle> { it.profitPercent }
                .thenByDescending { it.minStepVolume },
        )
        return if (maxResults == Int.MAX_VALUE || sorted.size <= maxResults) {
            sorted
        } else {
            sorted.take(maxResults)
        }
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

    private fun canonicalize(cycle: List<ArbitrageEdge>): List<ArbitrageEdge> {
        val minIndex = cycle.indices.minByOrNull { cycle[it].from } ?: return cycle
        if (minIndex == 0) return cycle
        return cycle.subList(minIndex, cycle.size) + cycle.subList(0, minIndex)
    }

    private fun buildSignature(canonical: List<ArbitrageEdge>): String = buildString {
        for (i in canonical.indices) {
            if (i > 0) append('|')
            append(canonical[i].from)
            append("->")
            append(canonical[i].to)
        }
    }

    private class EdgeRef(
        val from: Int,
        val to: Int,
        val edge: ArbitrageEdge,
    )

    private data class WeightedEdge(
        val edge: ArbitrageEdge,
        val weight: Double,
    )
}
