package com.example.moose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppRepository
import com.example.moose.data.db.LogEntryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LogViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)

    val logs: StateFlow<List<LogEntryEntity>> = repository
        .getRecentLogs(limit = 500)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }
}
