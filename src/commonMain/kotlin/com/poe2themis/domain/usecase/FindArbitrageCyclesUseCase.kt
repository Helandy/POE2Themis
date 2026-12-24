package com.poe2themis.domain.usecase

import com.poe2themis.domain.algorithm.BellmanFordArbitrageFinder
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.RateMode

/** Поиск прибыльных арбитражных циклов через [BellmanFordArbitrageFinder]. */
class FindArbitrageCyclesUseCase(
    private val finder: BellmanFordArbitrageFinder = BellmanFordArbitrageFinder(),
) {
    /** Циклы с доходностью выше `minProfitPercent` длиной не более `maxCycleLength`. */
    operator fun invoke(
        markets: List<MarketEntry>,
        rateMode: RateMode = RateMode.MID,
        minProfitPercent: Double = 3.0,
        maxCycleLength: Int = 3,
        maxResults: Int = Int.MAX_VALUE,
    ): List<ArbitrageCycle> = finder.findCycles(
        markets = markets,
        rateMode = rateMode,
        minProfitPercent = minProfitPercent,
        maxCycleLength = maxCycleLength,
        maxResults = maxResults,
    )
}
