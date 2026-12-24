package com.poe2themis.presentation.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * База MVI-экрана: держит [state], раздаёт одноразовые [effect] и маршрутизирует
 * события через [setEvent] → [onEvent]. Наследнику остаётся описать начальное
 * состояние и реакцию на события.
 *
 * Начальное состояние передаётся параметром суперконструктора, а не создаётся
 * абстрактным методом: вызов `super(...)` выполняется до инициализации свойств
 * подкласса, поэтому доступ к `this.*` в `createInitialState()` давал `null`.
 */
abstract class BaseViewModel<S : UiState, E : UiEvent, F : UiEffect>(
    initialState: S,
) : ViewModel() {

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<S> = _state.asStateFlow()

    val currentState: S get() = _state.value

    protected fun setState(reducer: S.() -> S) {
        _state.update { it.reducer() }
    }

    // extraBufferCapacity = 1: setEffect не должен зависать, если экран ещё
    // не подписался на effect (эмит не блокирует вызывающий launch).
    private val _effect = MutableSharedFlow<F>(extraBufferCapacity = 1)
    val effect: SharedFlow<F> = _effect.asSharedFlow()

    protected fun setEffect(effect: F) {
        viewModelScope.launch { _effect.emit(effect) }
    }

    fun setEvent(event: E) = onEvent(event)

    protected abstract fun onEvent(event: E)
}
