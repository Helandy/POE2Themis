package com.poe2themis.presentation.analytics

import androidx.lifecycle.viewModelScope
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.mvi.NoEffect
import com.poe2themis.presentation.viewmodel.ThemisContract
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.launch

/** ViewModel экрана «Аномалии и спред». */
internal class AnalyticsViewModel(
    private val root: ThemisViewModel,
) : BaseViewModel<AnalyticsContract.State, AnalyticsContract.Event, NoEffect>(initialState = AnalyticsContract.State()) {

    init {
        viewModelScope.launch {
            root.state.collect { ui ->
                setState {
                    copy(
                        settings = ui.dashboard.settings,
                        spreadOpportunities = ui.dashboard.spreadOpportunities,
                        priceAnomalies = ui.dashboard.priceAnomalies,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        preferRussian = ui.preferRussian,
                    )
                }
            }
        }
    }

    override fun onEvent(event: AnalyticsContract.Event) {
        when (event) {
            is AnalyticsContract.Event.ChangeSettings -> root.setEvent(ThemisContract.Event.UpdateSettings(event.settings))
        }
    }

    companion object {
        /** Фабрика для composable `viewModel()`: экранный VM получает корневой [ThemisViewModel]. */
        fun factory(root: ThemisViewModel): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    AnalyticsViewModel(root) as T
            }
    }
}
