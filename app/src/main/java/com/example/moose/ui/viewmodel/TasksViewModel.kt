package com.example.moose.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppRepository
import com.example.moose.data.db.TaskFrequency
import com.example.moose.data.db.UnlockTask
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TasksViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository(application)

    val tasks: StateFlow<List<UnlockTask>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addTask(description: String, frequency: TaskFrequency) {
        if (description.isBlank()) return
        viewModelScope.launch {
            repository.addTask(UnlockTask(description = description.trim(), frequency = frequency))
        }
    }

    fun deleteTask(id: Int) {
        viewModelScope.launch {
            repository.deleteTask(id)
        }
    }
}
