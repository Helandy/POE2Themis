package com.poe2themis.presentation.analytics

import com.poe2themis.presentation.mvi.UiState
import com.poe2themis.presentation.mvi.UiEvent
import com.poe2themis.data.remote.PoeNinjaCatalog
import com.poe2themis.data.settings.AppSettings
import com.poe2themis.domain.catalog.ItemNameMatcher
import com.poe2themis.domain.model.PriceAnomaly
import com.poe2themis.domain.model.SpreadOpportunity

/** MVI-контракт экрана «Аномалии и спред». */
internal interface AnalyticsContract {

    data class State(
        val settings: AppSettings = AppSettings(),
        val spreadOpportunities: List<SpreadOpportunity> = emptyList(),
        val priceAnomalies: List<PriceAnomaly> = emptyList(),
        val itemMatcher: ItemNameMatcher = ItemNameMatcher(emptyList()),
        val catalog: PoeNinjaCatalog = PoeNinjaCatalog.EMPTY,
        val preferRussian: Boolean = true,
    ) : UiState

    sealed interface Event : UiEvent {
        data class ChangeSettings(val settings: AppSettings) : Event
    }
}
