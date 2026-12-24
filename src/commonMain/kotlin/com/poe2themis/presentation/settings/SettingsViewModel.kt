package com.poe2themis.presentation.settings

import androidx.lifecycle.viewModelScope
import com.poe2themis.presentation.mvi.BaseViewModel
import com.poe2themis.presentation.viewmodel.ThemisContract
import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.launch

/** ViewModel экрана «Настройки». */
internal class SettingsViewModel(
    private val root: ThemisViewModel,
) : BaseViewModel<SettingsContract.State, SettingsContract.Event, SettingsContract.Effect>(initialState = SettingsContract.State()) {

    init {
        viewModelScope.launch {
            root.state.collect { ui ->
                setState {
                    copy(
                        settings = ui.dashboard.settings,
                        knownLeagues = ui.dashboard.knownLeagues,
                    )
                }
            }
        }
    }

    override fun onEvent(event: SettingsContract.Event) {
        when (event) {
            is SettingsContract.Event.Save -> {
                root.setEvent(ThemisContract.Event.UpdateSettings(event.settings))
                setEffect(SettingsContract.Effect.Saved)
            }
        }
    }

    companion object {
        /** Фабрика для composable `viewModel()`: экранный VM получает корневой [ThemisViewModel]. */
        fun factory(root: ThemisViewModel): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: kotlin.reflect.KClass<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T =
                    SettingsViewModel(root) as T
            }
    }
}
