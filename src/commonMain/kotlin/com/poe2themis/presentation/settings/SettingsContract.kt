package com.poe2themis.presentation.settings

import com.poe2themis.presentation.mvi.UiState
import com.poe2themis.presentation.mvi.UiEvent
import com.poe2themis.presentation.mvi.UiEffect
import com.poe2themis.data.settings.AppSettings

/** MVI-контракт экрана «Настройки». */
internal interface SettingsContract {

    data class State(
        val settings: AppSettings = AppSettings(),
        val knownLeagues: List<String> = listOf("Conquerors of Wraeclast"),
    ) : UiState

    sealed interface Event : UiEvent {
        data class Save(val settings: AppSettings) : Event
    }

    sealed interface Effect : UiEffect {
        data object Saved : Effect
    }
}
