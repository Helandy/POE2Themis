package com.poe2themis.presentation.recommendations

import androidx.lifecycle.viewModelScope
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.mvi.NoEffect
import com.poe2themis.presentation.viewmodel.ThemisContract
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.launch

/** ViewModel экрана «Рынок». */
internal class RecommendationsViewModel(
    private val root: ThemisViewModel,
) : BaseViewModel<RecommendationsContract.State, RecommendationsContract.Event, NoEffect>(initialState = RecommendationsContract.State()) {

    init {
        viewModelScope.launch {
            root.state.collect { ui ->
                setState {
                    copy(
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
                }
            }
        }
    }

    override fun onEvent(event: RecommendationsContract.Event) {
        when (event) {
            is RecommendationsContract.Event.ChangeSettings -> root.setEvent(ThemisContract.Event.UpdateSettings(event.settings))
            is RecommendationsContract.Event.InspectStep -> root.setEvent(ThemisContract.Event.InspectStepMarket(event.marketId))
            RecommendationsContract.Event.DismissStep -> root.setEvent(ThemisContract.Event.DismissInspectedStep)
        }
    }

    companion object {
        /** Фабрика для composable `viewModel()`: экранный VM получает корневой [ThemisViewModel]. */
        fun factory(root: ThemisViewModel): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    RecommendationsViewModel(root) as T
            }
    }
}
