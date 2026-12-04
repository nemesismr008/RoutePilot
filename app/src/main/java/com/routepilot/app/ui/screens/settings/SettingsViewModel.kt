package com.routepilot.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.model.DefaultNavApp
import com.routepilot.app.data.model.DistanceUnit
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.preferences.UserSettings
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.ui.theme.AppThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val repository: RoutePilotRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateThemeMode(mode)
        }
    }

    fun updateDistanceUnit(unit: DistanceUnit) {
        viewModelScope.launch {
            preferencesRepository.updateDistanceUnit(unit)
        }
    }

    fun updateDefaultNavApp(app: DefaultNavApp) {
        viewModelScope.launch {
            preferencesRepository.updateDefaultNavApp(app)
        }
    }

    fun updateTimeWindowDefault(enabled: Boolean) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = enabled,
                hideOptimize = cur.hideOptimizeButton,
                autoMarkEnabled = cur.autoMarkStopEnabled,
                autoMarkRadiusMeters = cur.autoMarkRadiusMeters,
                defaultServiceMinutes = cur.defaultServiceDurationMinutes,
                floatingOverlayEnabled = cur.floatingOverlayEnabled
            )
        }
    }

    fun updateHideOptimize(hide: Boolean) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = cur.timeWindowConstraintDefault,
                hideOptimize = hide,
                autoMarkEnabled = cur.autoMarkStopEnabled,
                autoMarkRadiusMeters = cur.autoMarkRadiusMeters,
                defaultServiceMinutes = cur.defaultServiceDurationMinutes,
                floatingOverlayEnabled = cur.floatingOverlayEnabled
            )
        }
    }

    fun updateAutoMark(enabled: Boolean) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = cur.timeWindowConstraintDefault,
                hideOptimize = cur.hideOptimizeButton,
                autoMarkEnabled = enabled,
                autoMarkRadiusMeters = cur.autoMarkRadiusMeters,
                defaultServiceMinutes = cur.defaultServiceDurationMinutes,
                floatingOverlayEnabled = cur.floatingOverlayEnabled
            )
        }
    }

    fun updateAutoMarkRadius(radiusMeters: Int) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = cur.timeWindowConstraintDefault,
                hideOptimize = cur.hideOptimizeButton,
                autoMarkEnabled = cur.autoMarkStopEnabled,
                autoMarkRadiusMeters = radiusMeters,
                defaultServiceMinutes = cur.defaultServiceDurationMinutes,
                floatingOverlayEnabled = cur.floatingOverlayEnabled
            )
        }
    }

    fun updateServiceDuration(minutes: Int) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = cur.timeWindowConstraintDefault,
                hideOptimize = cur.hideOptimizeButton,
                autoMarkEnabled = cur.autoMarkStopEnabled,
                autoMarkRadiusMeters = cur.autoMarkRadiusMeters,
                defaultServiceMinutes = minutes,
                floatingOverlayEnabled = cur.floatingOverlayEnabled
            )
        }
    }

    fun updateFloatingOverlay(enabled: Boolean) {
        viewModelScope.launch {
            val cur = settings.first()
            preferencesRepository.updateRouteSettings(
                timeWindowDefault = cur.timeWindowConstraintDefault,
                hideOptimize = cur.hideOptimizeButton,
                autoMarkEnabled = cur.autoMarkStopEnabled,
                autoMarkRadiusMeters = cur.autoMarkRadiusMeters,
                defaultServiceMinutes = cur.defaultServiceDurationMinutes,
                floatingOverlayEnabled = enabled
            )
        }
    }

    fun updateOsrmUrl(url: String) {
        viewModelScope.launch {
            preferencesRepository.updateOsrmBaseUrl(url)
            _statusMessage.value = "OSRM routing server updated"
        }
    }

    fun updateGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.updateGeminiApiKey(apiKey)
            _statusMessage.value = if (apiKey.isBlank()) {
                "AI Vision key cleared (Offline OCR mode active)"
            } else {
                "Gemini AI Vision key saved"
            }
        }
    }

    suspend fun exportBackupJson(): String {
        return repository.exportDatabaseBackup()
    }

    fun restoreBackupFromUri(context: Context, uri: Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val jsonString = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText()
                } ?: throw IllegalArgumentException("Cannot open file")
                repository.restoreDatabaseBackup(jsonString)
                _statusMessage.value = "Database backup restored successfully!"
                onComplete(true)
            }.onFailure { e ->
                _statusMessage.value = "Restore failed: ${e.localizedMessage ?: "Invalid file"}"
                onComplete(false)
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllDatabaseData()
            _statusMessage.value = "All route & contact data wiped"
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
