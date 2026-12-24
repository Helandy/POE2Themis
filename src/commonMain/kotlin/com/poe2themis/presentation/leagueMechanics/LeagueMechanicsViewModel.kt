package com.poe2themis.presentation.leagueMechanics

import androidx.lifecycle.viewModelScope
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.mvi.NoEffect
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.launch

/** ViewModel экрана «Лиг механики». */
internal class LeagueMechanicsViewModel(
    private val root: ThemisViewModel,
) : BaseViewModel<LeagueMechanicsContract.State, LeagueMechanicsContract.Event, NoEffect>(initialState = LeagueMechanicsContract.State()) {

    init {
        viewModelScope.launch {
            root.state.collect { ui ->
                setState {
                    copy(
                        settings = ui.dashboard.settings,
                        allLeagueMarkets = ui.dashboard.allLeagueMarkets,
                        itemMatcher = ui.dashboard.itemMatcher,
                        catalog = ui.dashboard.catalog,
                        preferRussian = ui.preferRussian,
                    )
                }
            }
        }
    }

    override fun onEvent(event: LeagueMechanicsContract.Event) = Unit

    companion object {
        /** Фабрика для composable `viewModel()`: экранный VM получает корневой [ThemisViewModel]. */
        fun factory(root: ThemisViewModel): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    LeagueMechanicsViewModel(root) as T
            }
    }
}
