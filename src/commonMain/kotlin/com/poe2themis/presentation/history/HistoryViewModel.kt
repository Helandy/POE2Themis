package com.poe2themis.presentation.history

import androidx.lifecycle.viewModelScope
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.mvi.NoEffect
import com.poe2themis.presentation.viewmodel.ThemisContract
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.launch

/** ViewModel экрана «История». */
internal class HistoryViewModel(
    private val root: ThemisViewModel,
) : BaseViewModel<HistoryContract.State, HistoryContract.Event, NoEffect>(initialState = HistoryContract.State()) {

    init {
        viewModelScope.launch {
            root.state.collect { ui ->
                setState {
                    copy(
                        allLeagueMarkets = ui.dashboard.allLeagueMarkets,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        selectedHistoryMarketId = ui.dashboard.selectedHistoryMarketId,
                        selectedHistoryEntries = ui.dashboard.selectedHistoryEntries,
                        preferRussian = ui.preferRussian,
                    )
                }
            }
        }
    }

    override fun onEvent(event: HistoryContract.Event) {
        when (event) {
            is HistoryContract.Event.SelectMarket -> root.setEvent(ThemisContract.Event.SelectHistoryMarket(event.marketId))
        }
    }

    companion object {
        /** Фабрика для composable `viewModel()`: экранный VM получает корневой [ThemisViewModel]. */
        fun factory(root: ThemisViewModel): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    HistoryViewModel(root) as T
            }
    }
}
