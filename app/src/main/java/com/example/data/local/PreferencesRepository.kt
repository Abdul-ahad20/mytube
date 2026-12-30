package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppSettings
import com.example.core.model.InterfaceMode
import com.example.core.model.QuotaSnapshot
import com.example.core.model.ThemeMode
import com.example.core.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.myTubeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mytube_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode")
        val REGION_CODE = stringPreferencesKey("region_code")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val SELECTED_INTERESTS = stringSetPreferencesKey("selected_interests")
        val QUOTA_UNITS_USED = intPreferencesKey("quota_units_used")
        val QUOTA_CACHE_HITS = intPreferencesKey("quota_cache_hits")
        val QUOTA_DATE_UTC = stringPreferencesKey("quota_date_utc")
    }

    val settingsFlow: Flow<AppSettings> = context.myTubeDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            AppSettings(
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
                }.getOrDefault(ThemeMode.DARK),
                autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                interfaceMode = runCatching {
                    InterfaceMode.valueOf(prefs[Keys.INTERFACE_MODE] ?: InterfaceMode.AUTO.name)
                }.getOrDefault(InterfaceMode.AUTO),
                regionCode = prefs[Keys.REGION_CODE] ?: "US",
                displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "MyTube Viewer",
                selectedInterests = prefs[Keys.SELECTED_INTERESTS] ?: emptySet()
            )
        }

    val quotaFlow: Flow<QuotaSnapshot> = context.myTubeDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val today = FormatUtils.todayUtcString()
            val storedDate = prefs[Keys.QUOTA_DATE_UTC] ?: today
            val isSameDay = storedDate == today
            QuotaSnapshot(
                unitsUsedToday = if (isSameDay) prefs[Keys.QUOTA_UNITS_USED] ?: 0 else 0,
                dailyLimit = 10_000,
                requestsServedFromCache = if (isSameDay) prefs[Keys.QUOTA_CACHE_HITS] ?: 0 else 0,
                lastResetDateUtc = today
            )
        }

    suspend fun getSettingsSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.myTubeDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        context.myTubeDataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.myTubeDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setInterfaceMode(mode: InterfaceMode) {
        context.myTubeDataStore.edit { it[Keys.INTERFACE_MODE] = mode.name }
    }

    suspend fun setRegionCode(region: String) {
        context.myTubeDataStore.edit { it[Keys.REGION_CODE] = region.uppercase().take(2) }
    }

    suspend fun setDisplayName(name: String) {
        val cleaned = name.trim().take(32).ifBlank { "MyTube Viewer" }
        context.myTubeDataStore.edit { it[Keys.DISPLAY_NAME] = cleaned }
    }

    suspend fun toggleInterest(categoryId: String) {
        context.myTubeDataStore.edit { prefs ->
            val current = (prefs[Keys.SELECTED_INTERESTS] ?: emptySet()).toMutableSet()
            if (!current.add(categoryId)) current.remove(categoryId)
            prefs[Keys.SELECTED_INTERESTS] = current
        }
    }

    suspend fun clearSelectedInterests() {
        context.myTubeDataStore.edit { it.remove(Keys.SELECTED_INTERESTS) }
    }

    suspend fun recordQuotaUsage(units: Int) {
        val today = FormatUtils.todayUtcString()
        context.myTubeDataStore.edit { prefs ->
            val storedDate = prefs[Keys.QUOTA_DATE_UTC] ?: today
            if (storedDate != today) {
                prefs[Keys.QUOTA_DATE_UTC] = today
                prefs[Keys.QUOTA_UNITS_USED] = units
                prefs[Keys.QUOTA_CACHE_HITS] = 0
            } else {
                prefs[Keys.QUOTA_UNITS_USED] = (prefs[Keys.QUOTA_UNITS_USED] ?: 0) + units
            }
        }
    }

    suspend fun recordCacheHit() {
        val today = FormatUtils.todayUtcString()
        context.myTubeDataStore.edit { prefs ->
            val storedDate = prefs[Keys.QUOTA_DATE_UTC] ?: today
            if (storedDate != today) {
                prefs[Keys.QUOTA_DATE_UTC] = today
                prefs[Keys.QUOTA_UNITS_USED] = 0
                prefs[Keys.QUOTA_CACHE_HITS] = 1
            } else {
                prefs[Keys.QUOTA_CACHE_HITS] = (prefs[Keys.QUOTA_CACHE_HITS] ?: 0) + 1
            }
        }
    }
}
