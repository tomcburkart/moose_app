package com.example.moose.ui.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-scoped toggle for the developer-info overlay.
 * Intentionally a plain singleton (not a ViewModel) so any screen can read it
 * without needing a shared owner.
 */
object DevInfoState {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    fun toggle() {
        _enabled.value = !_enabled.value
    }
}
