package com.poe2themis.presentation.history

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

/** ViewModel экрана «История». */
internal class HistoryViewModel(
    private val root: ThemisViewModel,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(HistoryContract.State())
    val state: StateFlow<HistoryContract.State> = _state.asStateFlow()

    init {
        scope.launch {
            root.uiState.collect { ui ->
                _state.update { current ->
                    val next = current.copy(
                        allLeagueMarkets = ui.dashboard.allLeagueMarkets,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        selectedHistoryMarketId = ui.dashboard.selectedHistoryMarketId,
                        selectedHistoryEntries = ui.dashboard.selectedHistoryEntries,
                        preferRussian = ui.preferRussian,
                    )
                    if (next == current) current else next
                }
            }
        }
    }

    fun onEvent(event: HistoryContract.Event) {
        when (event) {
            is HistoryContract.Event.SelectMarket -> root.selectHistoryMarket(event.marketId)
        }
    }

    override fun close() {
        scope.cancel()
    }
}
