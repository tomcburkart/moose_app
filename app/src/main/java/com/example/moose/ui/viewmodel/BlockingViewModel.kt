package com.example.moose.ui.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.moose.data.AppRepository
import com.example.moose.data.db.UnlockTask
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Lightweight ViewModel used by [com.example.moose.ui.activity.TaskCheckActivity].
 * Exposes the tasks assigned to the specific active [criterionId].
 */
class BlockingViewModel(
    application: Application,
    packageName: String,
    criterionId: Int
) : AndroidViewModel(application) {

    private val repository = AppRepository(application)

    val appLabel: String = try {
        application.packageManager
            .getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            .let { application.packageManager.getApplicationLabel(it).toString() }
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }

    val tasks: StateFlow<List<UnlockTask>> =
        repository.tasksForCriterion(criterionId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    companion object {
        fun factory(app: Application, packageName: String, criterionId: Int): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    BlockingViewModel(app, packageName, criterionId) as T
            }
    }
}
