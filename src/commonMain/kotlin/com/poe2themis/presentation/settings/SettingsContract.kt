package com.poe2themis.presentation.settings

import com.poe2themis.data.settings.AppSettings

/** MVI-контракт экрана «Настройки». */
internal interface SettingsContract {

    data class State(
        val settings: AppSettings = AppSettings(),
        val knownLeagues: List<String> = listOf("Conquerors of Wraeclast"),
    )

    sealed interface Event {
        data class Save(val settings: AppSettings) : Event
    }

    sealed interface Effect {
        data object Saved : Effect
    }
}
