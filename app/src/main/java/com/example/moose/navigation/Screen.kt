package com.example.moose.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Apps : Screen(
        route = "apps",
        label = "Apps",
        icon = Icons.Filled.Apps
    )

    data object Tasks : Screen(
        route = "tasks",
        label = "Tasks",
        icon = Icons.Filled.CheckCircle
    )

    data object Stats : Screen(
        route = "stats",
        label = "Stats",
        icon = Icons.Filled.BarChart
    )

    data object Settings : Screen(
        route = "settings",
        label = "Settings",
        icon = Icons.Filled.Settings
    )
}

/** Detail screen for a single managed app — not part of the bottom navigation. */
object AppDetail {
    const val routeTemplate = "app_detail/{packageName}"
    fun route(packageName: String) = "app_detail/$packageName"
}

/** Developer log screen — not part of the bottom navigation. */
object LogScreenNav {
    const val route = "dev_log"
}

val bottomNavScreens = listOf(
    Screen.Apps,
    Screen.Tasks,
    Screen.Stats,
    Screen.Settings
)
