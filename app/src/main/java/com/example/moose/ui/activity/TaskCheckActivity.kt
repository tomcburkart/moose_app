package com.example.moose.ui.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.moose.service.AppBlockingAccessibilityService
import com.example.moose.ui.components.TaskCheckDialog
import com.example.moose.ui.theme.MooseTheme
import com.example.moose.ui.viewmodel.BlockingViewModel

/**
 * Activity launched by [AppBlockingAccessibilityService] when the user opens a managed
 * app during a blocked time window and the active window has tasks assigned.
 *
 * - All tasks ticked  → grants a 30-second temporary pass, re-launches the blocked app.
 * - Cancel / outside  → sends the user to the home screen.
 */
class TaskCheckActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_CRITERION_ID = "extra_criterion_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: run { finish(); return }
        val criterionId = intent.getIntExtra(EXTRA_CRITERION_ID, -1).takeIf { it != -1 }
            ?: run { finish(); return }

        enableEdgeToEdge()
        setContent {
            MooseTheme {
                val app = LocalContext.current.applicationContext as android.app.Application
                val viewModel: BlockingViewModel = viewModel(
                    factory = BlockingViewModel.factory(app, packageName, criterionId)
                )
                val tasks by viewModel.tasks.collectAsState()

                TaskCheckDialog(
                    appName = viewModel.appLabel,
                    tasks = tasks,
                    onAllTasksDone = {
                        // Grant pass first so the service ignores the upcoming window event.
                        AppBlockingAccessibilityService.grantTemporaryAccess(packageName)
                        // Re-launch the originally requested app.
                        packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(launchIntent)
                        }
                        finish()
                    },
                    onDismiss = {
                        startActivity(
                            Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }
}
