package com.example.moose

import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.moose.data.AppRepository
import com.example.moose.navigation.AppDetail
import com.example.moose.navigation.LogScreenNav
import com.example.moose.navigation.Screen
import com.example.moose.navigation.bottomNavScreens
import com.example.moose.service.AppBlockingAccessibilityService
import com.example.moose.ui.screens.AppDetailScreen
import com.example.moose.ui.screens.AppsScreen
import com.example.moose.ui.screens.OnboardingScreen
import com.example.moose.ui.screens.LogScreen
import com.example.moose.ui.screens.SettingsScreen
import com.example.moose.ui.screens.StatsScreen
import com.example.moose.ui.screens.TasksScreen
import com.example.moose.ui.theme.MooseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    /**
     * Backed by Compose snapshot state so re-composition happens automatically.
     * Updated every [onResume] so we react if the user enables/disables the service.
     */
    private var accessibilityEnabled by mutableStateOf(false)

    /**
     * Persisted in DataStore — true once the user has tapped either onboarding button at
     * least once. This prevents the onboarding screen from appearing on every app restart.
     */
    private var onboardingComplete by mutableStateOf(false)

    private lateinit var repository: AppRepository

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { repository.pruneLogs() }
    }

    override fun onResume() {
        super.onResume()
        accessibilityEnabled = isAccessibilityServiceEnabled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = AppRepository(applicationContext)

        // Read the persisted onboarding flag synchronously before the first frame so there
        // is no flash of the wrong screen. DataStore's backing file is typically loaded
        // within a few milliseconds — well within the ANR threshold.
        onboardingComplete = runBlocking { repository.onboardingComplete.first() }

        enableEdgeToEdge()
        setContent {
            MooseTheme {
                // Show onboarding only if the service is not yet enabled AND the user has
                // never acknowledged the onboarding screen before.
                if (!accessibilityEnabled && !onboardingComplete) {
                    OnboardingScreen(
                        onDone = {
                            onboardingComplete = true
                            lifecycleScope.launch { repository.setOnboardingComplete() }
                        }
                    )
                    return@MooseTheme
                }

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                val showBottomBar = bottomNavScreens.any {
                    currentDestination?.hierarchy?.any { dest -> dest.route == it.route } == true
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar {
                                bottomNavScreens.forEach { destination ->
                                    NavigationBarItem(
                                        icon = {
                                            Icon(
                                                imageVector = destination.icon,
                                                contentDescription = destination.label
                                            )
                                        },
                                        label = { Text(destination.label) },
                                        selected = currentDestination?.hierarchy?.any {
                                            it.route == destination.route
                                        } == true,
                                        onClick = {
                                            navController.navigate(destination.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Apps.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Screen.Apps.route) {
                            AppsScreen(
                                onAppClick = { packageName ->
                                    navController.navigate(AppDetail.route(Uri.encode(packageName)))
                                }
                            )
                        }
                        composable(Screen.Tasks.route) {
                            TasksScreen()
                        }
                        composable(Screen.Stats.route) {
                            StatsScreen()
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                onNavigateToLog = { navController.navigate(LogScreenNav.route) }
                            )
                        }
                        composable(AppDetail.routeTemplate) { backStackEntry ->
                            val encoded = backStackEntry.arguments?.getString("packageName") ?: ""
                            val packageName = Uri.decode(encoded)
                            AppDetailScreen(
                                packageName = packageName,
                                onNavigateUp = { navController.navigateUp() }
                            )
                        }
                        composable(LogScreenNav.route) {
                            LogScreen(
                                onNavigateUp = { navController.navigateUp() }
                            )
                        }
                    }
                }
            }
        }
    }

    /** Returns true if [AppBlockingAccessibilityService] is listed in the system's enabled services. */
    private fun isAccessibilityServiceEnabled(): Boolean {
        val serviceName =
            "${packageName}/${AppBlockingAccessibilityService::class.java.canonicalName}"
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(serviceName, ignoreCase = true) }
    }
}

