package com.poe2themis.presentation.recommendations

import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.ArbitrageCycle
import com.poe2themis.domain.model.MarketEntry
import com.poe2themis.domain.model.PairQuoteView
import com.poe2themis.domain.model.RateMode

/** MVI-контракт экрана «Рынок». */
internal interface RecommendationsContract {

    data class State(
        val settings: AppSettings = AppSettings(),
        val recommendations: List<ArbitrageCycle> = emptyList(),
        val pairQuotes: List<PairQuoteView> = emptyList(),
        val modeCycleCounts: Map<RateMode, Int> = emptyMap(),
        val allLeagueMarkets: List<MarketEntry> = emptyList(),
        val itemMatcher: ItemNameMatcher = ItemNameMatcher(emptyList()),
        val catalog: PoeNinjaCatalog = PoeNinjaCatalog.EMPTY,
        val loadedHoursInWindow: Int = 0,
        val inspectedStepMarketId: String? = null,
        val inspectedStepHistory: List<MarketEntry> = emptyList(),
        val preferRussian: Boolean = true,
    )

    sealed interface Event {
        data class ChangeSettings(val settings: AppSettings) : Event
        data class InspectStep(val marketId: String) : Event
        data object DismissStep : Event
    }
}
