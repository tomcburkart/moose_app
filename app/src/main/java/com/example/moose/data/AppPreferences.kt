package com.example.moose.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

/**
 * DataStore-backed storage for the set of package names the user has marked as "managed".
 */
class AppPreferences(private val context: Context) {

    private val managedAppsKey = stringSetPreferencesKey("managed_apps")
    private val onboardingCompleteKey = booleanPreferencesKey("onboarding_complete")

    /** Emits the current set of managed package names. */
    val managedApps: Flow<Set<String>> = context.dataStore.data
        .map { prefs -> prefs[managedAppsKey] ?: emptySet() }

    /**
     * Emits true once the user has acknowledged the onboarding screen at least once.
     * Stored persistently so the screen is never shown again after that.
     */
    val onboardingComplete: Flow<Boolean> = context.dataStore.data
        .map { prefs -> prefs[onboardingCompleteKey] ?: false }

    /** Adds or removes [packageName] from the managed set. */
    suspend fun toggleManagedApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[managedAppsKey] ?: emptySet()
            prefs[managedAppsKey] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    /** Marks the onboarding screen as permanently acknowledged. */
    suspend fun setOnboardingComplete() {
        context.dataStore.edit { prefs -> prefs[onboardingCompleteKey] = true }
    }

    /** Unconditionally removes [packageName] from the managed set (e.g. when an app is uninstalled). */
    suspend fun removeManagedApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[managedAppsKey] ?: emptySet()
            if (packageName in current) prefs[managedAppsKey] = current - packageName
        }
    }
}
