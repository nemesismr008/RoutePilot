package com.routepilot.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.routepilot.app.data.model.DefaultNavApp
import com.routepilot.app.data.model.DistanceUnit
import com.routepilot.app.ui.theme.AppThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "route_pilot_settings")

@Serializable
data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val countryRegion: String = "Saudi Arabia",
    val countryCode: String = "SA",
    val language: String = "English",
    val distanceUnit: DistanceUnit = DistanceUnit.KILOMETERS,
    val dateFormatPattern: String = "dd.MM.yyyy",
    val timeFormatPattern: String = "HH:mm",
    val initialScreen: String = "home",
    val defaultNavApp: DefaultNavApp = DefaultNavApp.GOOGLE_MAPS,
    val timeWindowConstraintDefault: Boolean = false,
    val hideOptimizeButton: Boolean = false,
    val autoMarkStopEnabled: Boolean = true,
    val autoMarkRadiusMeters: Int = 80,
    val defaultServiceDurationMinutes: Int = 1,
    val searchByName: Boolean = true,
    val searchByAddress: Boolean = true,
    val searchByPhone: Boolean = true,
    val osrmBaseUrl: String = "https://router.project-osrm.org",
    val backupReminderEnabled: Boolean = false,
    val activeLiveRouteId: Long = -1L,
    val floatingOverlayEnabled: Boolean = true,
    val geminiApiKey: String = ""
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COUNTRY_REGION = stringPreferencesKey("country_region")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val LANGUAGE = stringPreferencesKey("language")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val INITIAL_SCREEN = stringPreferencesKey("initial_screen")
        val DEFAULT_NAV_APP = stringPreferencesKey("default_nav_app")
        val TIME_WINDOW_DEFAULT = booleanPreferencesKey("time_window_default")
        val HIDE_OPTIMIZE = booleanPreferencesKey("hide_optimize")
        val AUTO_MARK_ENABLED = booleanPreferencesKey("auto_mark_enabled")
        val AUTO_MARK_RADIUS = intPreferencesKey("auto_mark_radius")
        val DEFAULT_SERVICE_MIN = intPreferencesKey("default_service_min")
        val SEARCH_BY_NAME = booleanPreferencesKey("search_by_name")
        val SEARCH_BY_ADDRESS = booleanPreferencesKey("search_by_address")
        val SEARCH_BY_PHONE = booleanPreferencesKey("search_by_phone")
        val OSRM_BASE_URL = stringPreferencesKey("osrm_base_url")
        val BACKUP_REMINDER = booleanPreferencesKey("backup_reminder")
        val ACTIVE_LIVE_ROUTE_ID = longPreferencesKey("active_live_route_id")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.FOLLOW_SYSTEM,
            countryRegion = prefs[Keys.COUNTRY_REGION] ?: "Saudi Arabia",
            countryCode = prefs[Keys.COUNTRY_CODE] ?: "SA",
            language = prefs[Keys.LANGUAGE] ?: "English",
            distanceUnit = prefs[Keys.DISTANCE_UNIT]?.let {
                runCatching { DistanceUnit.valueOf(it) }.getOrNull()
            } ?: DistanceUnit.KILOMETERS,
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd.MM.yyyy",
            timeFormatPattern = prefs[Keys.TIME_FORMAT] ?: "HH:mm",
            initialScreen = prefs[Keys.INITIAL_SCREEN] ?: "home",
            defaultNavApp = prefs[Keys.DEFAULT_NAV_APP]?.let {
                runCatching { DefaultNavApp.valueOf(it) }.getOrNull()
            } ?: DefaultNavApp.GOOGLE_MAPS,
            timeWindowConstraintDefault = prefs[Keys.TIME_WINDOW_DEFAULT] ?: false,
            hideOptimizeButton = prefs[Keys.HIDE_OPTIMIZE] ?: false,
            autoMarkStopEnabled = prefs[Keys.AUTO_MARK_ENABLED] ?: true,
            autoMarkRadiusMeters = prefs[Keys.AUTO_MARK_RADIUS] ?: 80,
            defaultServiceDurationMinutes = prefs[Keys.DEFAULT_SERVICE_MIN] ?: 1,
            searchByName = prefs[Keys.SEARCH_BY_NAME] ?: true,
            searchByAddress = prefs[Keys.SEARCH_BY_ADDRESS] ?: true,
            searchByPhone = prefs[Keys.SEARCH_BY_PHONE] ?: true,
            osrmBaseUrl = prefs[Keys.OSRM_BASE_URL] ?: "https://router.project-osrm.org",
            backupReminderEnabled = prefs[Keys.BACKUP_REMINDER] ?: false,
            activeLiveRouteId = prefs[Keys.ACTIVE_LIVE_ROUTE_ID] ?: -1L,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: ""
        )
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateCountry(regionName: String, isoCode: String) {
        context.dataStore.edit {
            it[Keys.COUNTRY_REGION] = regionName
            it[Keys.COUNTRY_CODE] = isoCode
        }
    }

    suspend fun updateDistanceUnit(unit: DistanceUnit) {
        context.dataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun updateDateTimeFormat(dateFormat: String, timeFormat: String) {
        context.dataStore.edit {
            it[Keys.DATE_FORMAT] = dateFormat
            it[Keys.TIME_FORMAT] = timeFormat
        }
    }

    suspend fun updateInitialScreen(screenRoute: String) {
        context.dataStore.edit { it[Keys.INITIAL_SCREEN] = screenRoute }
    }

    suspend fun updateDefaultNavApp(navApp: DefaultNavApp) {
        context.dataStore.edit { it[Keys.DEFAULT_NAV_APP] = navApp.name }
    }

    suspend fun updateRouteSettings(
        timeWindowDefault: Boolean,
        hideOptimize: Boolean,
        autoMarkEnabled: Boolean,
        autoMarkRadiusMeters: Int,
        defaultServiceMinutes: Int,
        floatingOverlayEnabled: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.TIME_WINDOW_DEFAULT] = timeWindowDefault
            it[Keys.HIDE_OPTIMIZE] = hideOptimize
            it[Keys.AUTO_MARK_ENABLED] = autoMarkEnabled
            it[Keys.AUTO_MARK_RADIUS] = autoMarkRadiusMeters.coerceIn(15, 1000)
            it[Keys.DEFAULT_SERVICE_MIN] = defaultServiceMinutes.coerceIn(0, 240)
            it[Keys.FLOATING_OVERLAY_ENABLED] = floatingOverlayEnabled
        }
    }

    suspend fun updateAddressBookSearchToggles(
        byName: Boolean,
        byAddress: Boolean,
        byPhone: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.SEARCH_BY_NAME] = byName
            it[Keys.SEARCH_BY_ADDRESS] = byAddress
            it[Keys.SEARCH_BY_PHONE] = byPhone
        }
    }

    suspend fun updateOsrmBaseUrl(url: String) {
        context.dataStore.edit {
            it[Keys.OSRM_BASE_URL] = url.trim().removeSuffix("/").ifBlank {
                "https://router.project-osrm.org"
            }
        }
    }

    suspend fun updateBackupReminder(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKUP_REMINDER] = enabled }
    }

    suspend fun setActiveLiveRouteId(routeId: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_LIVE_ROUTE_ID] = routeId }
    }

    suspend fun updateGeminiApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = apiKey.trim() }
    }

    suspend fun restoreFullSettings(settings: UserSettings) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = settings.themeMode.name
            it[Keys.COUNTRY_REGION] = settings.countryRegion
            it[Keys.COUNTRY_CODE] = settings.countryCode
            it[Keys.LANGUAGE] = settings.language
            it[Keys.DISTANCE_UNIT] = settings.distanceUnit.name
            it[Keys.DATE_FORMAT] = settings.dateFormatPattern
            it[Keys.TIME_FORMAT] = settings.timeFormatPattern
            it[Keys.INITIAL_SCREEN] = settings.initialScreen
            it[Keys.DEFAULT_NAV_APP] = settings.defaultNavApp.name
            it[Keys.TIME_WINDOW_DEFAULT] = settings.timeWindowConstraintDefault
            it[Keys.HIDE_OPTIMIZE] = settings.hideOptimizeButton
            it[Keys.AUTO_MARK_ENABLED] = settings.autoMarkStopEnabled
            it[Keys.AUTO_MARK_RADIUS] = settings.autoMarkRadiusMeters
            it[Keys.DEFAULT_SERVICE_MIN] = settings.defaultServiceDurationMinutes
            it[Keys.SEARCH_BY_NAME] = settings.searchByName
            it[Keys.SEARCH_BY_ADDRESS] = settings.searchByAddress
            it[Keys.SEARCH_BY_PHONE] = settings.searchByPhone
            it[Keys.OSRM_BASE_URL] = settings.osrmBaseUrl
            it[Keys.BACKUP_REMINDER] = settings.backupReminderEnabled
            it[Keys.FLOATING_OVERLAY_ENABLED] = settings.floatingOverlayEnabled
            it[Keys.GEMINI_API_KEY] = settings.geminiApiKey
        }
    }
}
