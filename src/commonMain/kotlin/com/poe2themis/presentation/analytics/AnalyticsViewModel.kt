package com.poe2themis.presentation.analytics

import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel экрана «Аномалии и спред». */
internal class AnalyticsViewModel(
    private val root: ThemisViewModel,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(AnalyticsContract.State())
    val state: StateFlow<AnalyticsContract.State> = _state.asStateFlow()

    init {
        scope.launch {
            root.uiState.collect { ui ->
                _state.update { current ->
                    val next = current.copy(
                        settings = ui.dashboard.settings,
                        spreadOpportunities = ui.dashboard.spreadOpportunities,
                        priceAnomalies = ui.dashboard.priceAnomalies,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        preferRussian = ui.preferRussian,
                    )
                    if (next == current) current else next
                }
            }
        }
    }

    override fun close() {
        scope.cancel()
    }
}
