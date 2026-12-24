package com.poe2themis.presentation.history

import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.MarketEntry

/** MVI-контракт экрана «История». */
internal interface HistoryContract {

    data class State(
        val allLeagueMarkets: List<MarketEntry> = emptyList(),
        val itemMatcher: ItemNameMatcher = ItemNameMatcher(emptyList()),
        val catalog: PoeNinjaCatalog = PoeNinjaCatalog.EMPTY,
        val selectedHistoryMarketId: String? = null,
        val selectedHistoryEntries: List<MarketEntry> = emptyList(),
        val preferRussian: Boolean = true,
    )

    sealed interface Event {
        data class SelectMarket(val marketId: String) : Event
    }
}
