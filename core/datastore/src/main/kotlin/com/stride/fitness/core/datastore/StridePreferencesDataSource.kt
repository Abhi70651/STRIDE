package com.stride.fitness.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Raw, storage-level view of app preferences. The :data layer maps these to domain types. */
data class StoredPreferences(
    val themeName: String?,
    val weeklyDistanceGoalM: Double?,
    val lastActivityTypeName: String?,
)

/** Small key-value preferences that do not belong in the relational database. */
@Singleton
class StridePreferencesDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val preferences: Flow<StoredPreferences> = dataStore.data
        // A read error (e.g. disk I/O) falls back to defaults rather than crashing the app.
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            StoredPreferences(
                themeName = prefs[Keys.THEME],
                weeklyDistanceGoalM = prefs[Keys.WEEKLY_DISTANCE_GOAL_M],
                lastActivityTypeName = prefs[Keys.LAST_ACTIVITY_TYPE],
            )
        }
        .distinctUntilChanged()

    suspend fun setThemeName(name: String) {
        dataStore.edit { it[Keys.THEME] = name }
    }

    suspend fun setWeeklyDistanceGoal(metres: Double?) {
        dataStore.edit {
            if (metres == null) it.remove(Keys.WEEKLY_DISTANCE_GOAL_M) else it[Keys.WEEKLY_DISTANCE_GOAL_M] = metres
        }
    }

    suspend fun setLastActivityTypeName(name: String) {
        dataStore.edit { it[Keys.LAST_ACTIVITY_TYPE] = name }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val WEEKLY_DISTANCE_GOAL_M = doublePreferencesKey("weekly_distance_goal_m")
        val LAST_ACTIVITY_TYPE = stringPreferencesKey("last_activity_type")
    }
}
