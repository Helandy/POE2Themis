package com.poe2themis.presentation.settings

import com.poe2themis.presentation.viewmodel.ThemisViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel экрана «Настройки». */
internal class SettingsViewModel(
    private val root: ThemisViewModel,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(SettingsContract.State())
    val state: StateFlow<SettingsContract.State> = _state.asStateFlow()

    private val _effects = Channel<SettingsContract.Effect>(Channel.BUFFERED)
    val effects: Flow<SettingsContract.Effect> = _effects.receiveAsFlow()

    init {
        scope.launch {
            root.uiState.collect { ui ->
                _state.update { current ->
                    val next = current.copy(
                        settings = ui.dashboard.settings,
                        knownLeagues = ui.dashboard.knownLeagues,
                    )
                    if (next == current) current else next
                }
            }
        }
    }

    fun onEvent(event: SettingsContract.Event) {
        when (event) {
            is SettingsContract.Event.Save -> {
                root.updateSettings(event.settings)
                scope.launch { _effects.send(SettingsContract.Effect.Saved) }
            }
        }
    }

    override fun close() {
        scope.cancel()
    }
}
