package com.routepilot.app.ui.screens.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.preferences.UserSettings
import com.routepilot.app.data.repository.RoutePilotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SavedMapCamera(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val bearing: Double = 0.0,
    val tilt: Double = 0.0
)

@HiltViewModel
class RoutesViewModel @Inject constructor(
    val repository: RoutePilotRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val allRoutesWithStops: StateFlow<List<RouteWithStops>> =
        repository.observeAllRoutesWithStops()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allContacts: StateFlow<List<ContactEntity>> =
        repository.observeAllContacts()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messageTemplates: StateFlow<List<MessageTemplateEntity>> =
        repository.observeTemplates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> =
        preferencesRepository.settingsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _nextStopPrompt = MutableStateFlow<StopEntity?>(null)
    val nextStopPrompt: StateFlow<StopEntity?> = _nextStopPrompt.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val savedMapCameras = mutableMapOf<Long, SavedMapCamera>()

    fun getSavedMapCamera(routeId: Long): SavedMapCamera? = savedMapCameras[routeId]

    fun saveMapCamera(
        routeId: Long,
        latitude: Double,
        longitude: Double,
        zoom: Double,
        bearing: Double = 0.0,
        tilt: Double = 0.0
    ) {
        savedMapCameras[routeId] = SavedMapCamera(
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            bearing = bearing,
            tilt = tilt
        )
    }

    fun observeRoute(routeId: Long) = repository.observeRouteWithStops(routeId)

    fun clearNextStopPrompt() {
        _nextStopPrompt.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveRoute(route: RouteEntity, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.createOrUpdateRoute(route)
            onSaved(id)
        }
    }

    fun duplicateRoute(
        sourceRouteId: Long,
        newNamePrefix: String?,
        targetDateMillis: Long,
        recurringPattern: String,
        occurrences: Int
    ) {
        viewModelScope.launch {
            val created = repository.duplicateRoute(
                sourceRouteId = sourceRouteId,
                newNamePrefix = newNamePrefix,
                targetDateMillis = targetDateMillis,
                recurringPattern = recurringPattern,
                occurrences = occurrences
            )
            _statusMessage.value = "Created ${created.size} route copy(ies)"
        }
    }

    fun toggleArchiveRoute(routeId: Long, archived: Boolean) {
        viewModelScope.launch {
            repository.setRouteArchived(routeId, archived)
            _statusMessage.value = if (archived) "Route archived" else "Route restored from archive"
        }
    }

    fun deleteRoute(routeId: Long, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.deleteRoute(routeId)
            onDeleted?.invoke()
        }
    }

    fun recalculateRouteDistances(routeId: Long, tryOnlineOsrm: Boolean = true) {
        viewModelScope.launch {
            val osrmUrl = preferencesRepository.settingsFlow.first().osrmBaseUrl
            repository.recalculateAndPersistRouteMetrics(
                routeId = routeId,
                tryOnlineOsrm = tryOnlineOsrm,
                osrmBaseUrl = osrmUrl
            )
            _statusMessage.value = "Route distances and ETAs updated"
        }
    }

    fun markStopStatus(
        stop: StopEntity,
        status: StopStatus,
        collectedAmount: Double? = null,
        notes: String? = null,
        failureReason: String? = null
    ) {
        viewModelScope.launch {
            val nextStop = repository.updateStopStatus(
                stopId = stop.id,
                status = status,
                actualCollectedAmount = collectedAmount,
                notes = notes,
                failureReason = failureReason
            )
            if (status == StopStatus.COMPLETED && nextStop != null) {
                _nextStopPrompt.value = nextStop
            }
        }
    }

    fun moveStopOrder(routeId: Long, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.moveStop(routeId, fromIndex, toIndex)
        }
    }

    fun setStopAsStart(routeId: Long, stopId: Long) {
        viewModelScope.launch {
            repository.setStopAsRouteStart(routeId, stopId)
            _statusMessage.value = "Moved stop to start of route"
        }
    }

    fun setStopAsEnd(routeId: Long, stopId: Long) {
        viewModelScope.launch {
            repository.setStopAsRouteEnd(routeId, stopId)
            _statusMessage.value = "Moved stop to end of route"
        }
    }

    fun deleteStop(routeId: Long, stopId: Long) {
        viewModelScope.launch {
            repository.deleteStop(routeId, stopId)
            _statusMessage.value = "Stop deleted"
        }
    }

    fun clearCompletedStops(routeId: Long) {
        viewModelScope.launch {
            repository.clearCompletedStops(routeId)
            _statusMessage.value = "Cleared completed stops"
        }
    }

    fun clearAllStops(routeId: Long) {
        viewModelScope.launch {
            repository.clearAllStops(routeId)
            _statusMessage.value = "All stops removed from route"
        }
    }

    fun undoOptimization(routeId: Long) {
        viewModelScope.launch {
            val restored = repository.undoLastOptimization(routeId)
            if (restored) {
                _statusMessage.value = "Restored stop order before optimization"
            }
        }
    }

    fun addContactsToRoute(routeId: Long, contactIds: List<Long>) {
        viewModelScope.launch {
            repository.addContactsToRoute(routeId, contactIds)
            _statusMessage.value = "Added ${contactIds.size} stop(s) from Address Book"
        }
    }

    fun quickAddStopFromSearch(
        routeId: Long,
        name: String,
        address: String,
        lat: Double,
        lng: Double,
        country: String,
        countryCode: String
    ) {
        viewModelScope.launch {
            val defaultServiceMin = preferencesRepository.settingsFlow.first().defaultServiceDurationMinutes
            repository.addOrUpdateStop(
                StopEntity(
                    routeId = routeId,
                    orderIndex = 0,
                    name = name.ifBlank { address.ifBlank { "Stop ($lat, $lng)" } },
                    address = address,
                    country = country,
                    countryCode = countryCode,
                    latitude = lat,
                    longitude = lng,
                    serviceDurationMinutes = defaultServiceMin
                ),
                alsoSaveToAddressBook = true
            )
            _statusMessage.value = "Added stop: $name"
        }
    }
}
