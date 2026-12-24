package com.poe2themis.presentation.recommendations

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

/** ViewModel экрана «Рынок». */
internal class RecommendationsViewModel(
    private val root: ThemisViewModel,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(RecommendationsContract.State())
    val state: StateFlow<RecommendationsContract.State> = _state.asStateFlow()

    init {
        scope.launch {
            root.uiState.collect { ui ->
                _state.update { current ->
                    val next = current.copy(
                        settings = ui.dashboard.settings,
                        recommendations = ui.dashboard.recommendations,
                        pairQuotes = ui.dashboard.pairQuotes,
                        modeCycleCounts = ui.dashboard.modeCycleCounts,
                        allLeagueMarkets = ui.dashboard.allLeagueMarkets,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        loadedHoursInWindow = ui.dashboard.loadedHoursInWindow,
                        inspectedStepMarketId = ui.dashboard.inspectedStepMarketId,
                        inspectedStepHistory = ui.dashboard.inspectedStepHistory,
                        preferRussian = ui.preferRussian,
                    )
                    if (next == current) current else next
                }
            }
        }
    }

    fun onEvent(event: RecommendationsContract.Event) {
        when (event) {
            is RecommendationsContract.Event.ChangeSettings -> root.updateSettings(event.settings)
            is RecommendationsContract.Event.InspectStep -> root.inspectStepMarket(event.marketId)
            RecommendationsContract.Event.DismissStep -> root.dismissInspectedStep()
        }
    }

    override fun close() {
        scope.cancel()
    }
}
