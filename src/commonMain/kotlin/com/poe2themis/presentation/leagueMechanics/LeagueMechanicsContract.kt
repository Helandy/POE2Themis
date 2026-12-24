package com.poe2themis.presentation.leagueMechanics

import com.poe2themis.presentation.mvi.UiState
import com.poe2themis.presentation.mvi.UiEvent
import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.MarketEntry

/** MVI-контракт экрана «Лиг механики». */
internal interface LeagueMechanicsContract {

    data class State(
        val settings: AppSettings = AppSettings(),
        val allLeagueMarkets: List<MarketEntry> = emptyList(),
        val itemMatcher: ItemNameMatcher = ItemNameMatcher(emptyList()),
        val catalog: PoeNinjaCatalog = PoeNinjaCatalog.EMPTY,
        val preferRussian: Boolean = true,
    ) : UiState

    sealed interface Event : UiEvent
}
