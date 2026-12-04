package com.routepilot.app.ui.screens.stops

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.preferences.UserSettings
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.domain.geocoding.GeocodingSuggestion
import com.routepilot.app.domain.geocoding.PhotonNominatimGeocoder
import com.routepilot.app.domain.importer.DeliverySheetImageParser
import com.routepilot.app.domain.importer.ExtractedSheetStop
import com.routepilot.app.domain.importer.ImportFormat
import com.routepilot.app.domain.importer.SheetScanMode
import com.routepilot.app.domain.importer.StopFileImporter
import com.routepilot.app.util.FormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StopEditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: RoutePilotRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val geocoder: PhotonNominatimGeocoder,
    private val importer: StopFileImporter,
    private val sheetImageParser: DeliverySheetImageParser
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _suggestions = MutableStateFlow<List<GeocodingSuggestion>>(emptyList())
    val suggestions: StateFlow<List<GeocodingSuggestion>> = _suggestions.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _importMessage = MutableStateFlow<String?>(null)
    val importMessage: StateFlow<String?> = _importMessage.asStateFlow()

    private val _isScanningSheet = MutableStateFlow(false)
    val isScanningSheet: StateFlow<Boolean> = _isScanningSheet.asStateFlow()

    private val _scannedSheetStops = MutableStateFlow<List<ExtractedSheetStop>>(emptyList())
    val scannedSheetStops: StateFlow<List<ExtractedSheetStop>> = _scannedSheetStops.asStateFlow()

    private val _sheetScanMeta = MutableStateFlow<String?>(null)
    val sheetScanMeta: StateFlow<String?> = _sheetScanMeta.asStateFlow()

    private var searchJob: Job? = null

    suspend fun loadStop(stopId: Long): StopEntity? = repository.getStopById(stopId)

    suspend fun loadContact(contactId: Long): ContactEntity? = repository.getContactById(contactId)

    fun onQueryChangedDebounced(query: String, countryCode: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _suggestions.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(350L)
            _isSearching.value = true
            _suggestions.value = geocoder.searchAddress(query, countryCode)
            _isSearching.value = false
        }
    }

    fun triggerImmediateSearch(query: String, countryCode: String) {
        searchJob?.cancel()
        viewModelScope.launch {
            _isSearching.value = true
            _suggestions.value = geocoder.searchAddress(query, countryCode)
            _isSearching.value = false
        }
    }

    fun lookupPostalOrStreet(
        street: String,
        buildingNumber: String,
        postalCode: String,
        city: String,
        countryCode: String,
        onFound: (GeocodingSuggestion) -> Unit
    ) {
        viewModelScope.launch {
            _isSearching.value = true
            val list = if (postalCode.isNotBlank() && street.isBlank()) {
                geocoder.lookupPostalCode(postalCode, countryCode)
            } else {
                geocoder.searchStreetAndBuilding(
                    street = "$street $postalCode".trim(),
                    buildingNumber = buildingNumber,
                    city = city,
                    countryCode = countryCode
                )
            }
            _isSearching.value = false
            list.firstOrNull()?.let(onFound)
        }
    }

    fun clearSuggestions() {
        _suggestions.value = emptyList()
    }

    fun parseCoordinateString(raw: String): Pair<Double, Double>? {
        return geocoder.parseCoordinatesFromText(raw)
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGpsLocation(onResult: (Double, Double, GeocodingSuggestion?) -> Unit) {
        viewModelScope.launch {
            val locMgr = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val gpsLoc = runCatching {
                locMgr?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locMgr?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: locMgr?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            }.getOrNull()

            val lat = gpsLoc?.latitude ?: 27.011369
            val lng = gpsLoc?.longitude ?: 49.623927
            val rev = geocoder.reverseGeocode(lat, lng)
            onResult(lat, lng, rev)
        }
    }

    fun saveStopOrContact(
        routeId: Long?,
        stopEntity: StopEntity,
        contactId: Long?,
        saveToAddressBook: Boolean,
        onComplete: (Long?) -> Unit
    ) {
        viewModelScope.launch {
            if (routeId != null && routeId > 0L) {
                repository.addOrUpdateStop(
                    stop = stopEntity.copy(routeId = routeId),
                    alsoSaveToAddressBook = saveToAddressBook
                )
                onComplete(routeId)
            } else {
                // Saving directly to Address Book (or Favorite stops / Home "Add current location as stop")
                repository.saveContact(
                    ContactEntity(
                        id = contactId?.takeIf { it > 0L } ?: 0L,
                        name = stopEntity.name,
                        address = stopEntity.address,
                        street = stopEntity.street,
                        buildingNumber = stopEntity.buildingNumber,
                        postalCode = stopEntity.postalCode,
                        city = stopEntity.city,
                        country = stopEntity.country,
                        countryCode = stopEntity.countryCode,
                        latitude = stopEntity.latitude,
                        longitude = stopEntity.longitude,
                        phone = stopEntity.phone,
                        email = stopEntity.email,
                        notes = stopEntity.notes,
                        groupName = stopEntity.groupName,
                        colorHex = stopEntity.pinColorHex,
                        defaultTimeWindowStart = stopEntity.timeWindowStart,
                        defaultTimeWindowEnd = stopEntity.timeWindowEnd,
                        defaultServiceDurationMinutes = stopEntity.serviceDurationMinutes
                    )
                )
                onComplete(null)
            }
        }
    }

    fun importStopsFromUri(
        uri: Uri,
        format: ImportFormat,
        createNewRouteWithImportedStops: Boolean,
        targetRouteId: Long?,
        onImported: (createdOrUpdatedRouteId: Long?, count: Int) -> Unit
    ) {
        viewModelScope.launch {
            val s = preferencesRepository.settingsFlow.first()
            val drafts = importer.importFromUri(uri, format)
            if (drafts.isEmpty()) {
                _importMessage.value = "No valid stops with coordinates found in selected file"
                return@launch
            }

            val destinationRouteId = when {
                targetRouteId != null && targetRouteId > 0L -> targetRouteId
                createNewRouteWithImportedStops -> {
                    val now = System.currentTimeMillis()
                    val title = "Imported - ${FormatUtils.formatDateTime(now, s.dateFormatPattern, s.timeFormatPattern)}"
                    repository.createOrUpdateRoute(
                        RouteEntity(
                            name = title,
                            dateMillis = now,
                            countryRegion = s.countryRegion,
                            countryCode = s.countryCode
                        )
                    )
                }
                else -> null
            }

            if (destinationRouteId != null) {
                val entities = drafts.map { d ->
                    d.toStopEntity(destinationRouteId, s.countryRegion, s.countryCode)
                }
                repository.addBatchStopsToRoute(
                    routeId = destinationRouteId,
                    stops = entities,
                    alsoSaveToAddressBook = true
                )
                onImported(destinationRouteId, drafts.size)
            } else {
                val contacts = drafts.map { d ->
                    ContactEntity(
                        name = d.name,
                        address = d.address,
                        country = s.countryRegion,
                        countryCode = s.countryCode,
                        latitude = d.latitude,
                        longitude = d.longitude,
                        phone = d.phone,
                        groupName = d.groupName,
                        notes = d.notes
                    )
                }
                repository.saveContactsBatch(contacts)
                onImported(null, drafts.size)
            }
        }
    }

    fun importStopsFromRawText(
        rawText: String,
        format: ImportFormat,
        createNewRouteWithImportedStops: Boolean,
        targetRouteId: Long?,
        onImported: (createdOrUpdatedRouteId: Long?, count: Int) -> Unit
    ) {
        viewModelScope.launch {
            val s = preferencesRepository.settingsFlow.first()
            val drafts = importer.importFromBytes(rawText.toByteArray(), format)
            if (drafts.isEmpty()) {
                _importMessage.value = "No valid stops found in text"
                return@launch
            }
            val destinationRouteId = when {
                targetRouteId != null && targetRouteId > 0L -> targetRouteId
                createNewRouteWithImportedStops -> {
                    val now = System.currentTimeMillis()
                    val title = "Imported - ${FormatUtils.formatDateTime(now, s.dateFormatPattern, s.timeFormatPattern)}"
                    repository.createOrUpdateRoute(
                        RouteEntity(
                            name = title,
                            dateMillis = now,
                            countryRegion = s.countryRegion,
                            countryCode = s.countryCode
                        )
                    )
                }
                else -> null
            }

            if (destinationRouteId != null) {
                val entities = drafts.map { d ->
                    d.toStopEntity(destinationRouteId, s.countryRegion, s.countryCode)
                }
                repository.addBatchStopsToRoute(destinationRouteId, entities, alsoSaveToAddressBook = true)
                onImported(destinationRouteId, drafts.size)
            } else {
                val contacts = drafts.map { d ->
                    ContactEntity(
                        name = d.name,
                        address = d.address,
                        country = s.countryRegion,
                        countryCode = s.countryCode,
                        latitude = d.latitude,
                        longitude = d.longitude,
                        phone = d.phone,
                        groupName = d.groupName,
                        notes = d.notes
                    )
                }
                repository.saveContactsBatch(contacts)
                onImported(null, drafts.size)
            }
        }
    }

    fun saveGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesRepository.updateGeminiApiKey(apiKey)
            _importMessage.value = if (apiKey.isBlank()) {
                "Gemini API key cleared"
            } else {
                "Gemini API key saved — Online AI Vision ready"
            }
        }
    }

    fun scanDeliverySheetImages(
        imageUris: List<Uri>,
        mode: SheetScanMode,
        mergeDuplicates: Boolean
    ) {
        if (imageUris.isEmpty()) return
        viewModelScope.launch {
            _isScanningSheet.value = true
            _scannedSheetStops.value = emptyList()
            _sheetScanMeta.value = null
            runCatching {
                val s = preferencesRepository.settingsFlow.first()
                sheetImageParser.parseDeliverySheetImages(
                    imageUris = imageUris,
                    mode = mode,
                    geminiApiKey = s.geminiApiKey,
                    mergeDuplicates = mergeDuplicates,
                    countryCode = s.countryCode
                )
            }.onSuccess { result ->
                _isScanningSheet.value = false
                if (result.stops.isEmpty()) {
                    _importMessage.value = "No customer stops found using ${result.modeUsed.label}. Try a clearer photo or switch scan mode."
                } else {
                    _sheetScanMeta.value = "${result.stops.size} stop(s) from ${result.pagesProcessed} image(s) via ${result.modeUsed.label}"
                    _scannedSheetStops.value = result.stops
                }
            }.onFailure { e ->
                _isScanningSheet.value = false
                _importMessage.value = e.localizedMessage ?: "Image scan failed"
            }
        }
    }

    fun toggleScannedStopSelection(stopId: String) {
        _scannedSheetStops.value = _scannedSheetStops.value.map {
            if (it.id == stopId) it.copy(selected = !it.selected) else it
        }
    }

    fun updateScannedStop(
        stopId: String,
        newName: String,
        newAddress: String,
        newLat: Double?,
        newLng: Double?
    ) {
        _scannedSheetStops.value = _scannedSheetStops.value.map {
            if (it.id == stopId) {
                it.copy(
                    name = newName.trim().ifBlank { it.name },
                    address = newAddress.trim(),
                    latitude = newLat,
                    longitude = newLng
                )
            } else {
                it
            }
        }
    }

    fun clearScannedSheetStops() {
        _scannedSheetStops.value = emptyList()
        _sheetScanMeta.value = null
    }

    fun importScannedSheetStops(
        createNewRouteWithImportedStops: Boolean,
        targetRouteId: Long?,
        onImported: (createdOrUpdatedRouteId: Long?, count: Int) -> Unit
    ) {
        val selected = _scannedSheetStops.value.filter {
            it.selected && it.latitude != null && it.longitude != null
        }
        if (selected.isEmpty()) {
            _importMessage.value = "No selected stops have valid coordinates to import"
            return
        }

        viewModelScope.launch {
            val s = preferencesRepository.settingsFlow.first()
            val destinationRouteId = when {
                targetRouteId != null && targetRouteId > 0L -> targetRouteId
                createNewRouteWithImportedStops -> {
                    val now = System.currentTimeMillis()
                    val title = "Sheet Scan - ${FormatUtils.formatDateTime(now, s.dateFormatPattern, s.timeFormatPattern)}"
                    repository.createOrUpdateRoute(
                        RouteEntity(
                            name = title,
                            dateMillis = now,
                            countryRegion = s.countryRegion,
                            countryCode = s.countryCode
                        )
                    )
                }
                else -> null
            }

            if (destinationRouteId != null) {
                val entities = selected.mapIndexed { idx, item ->
                    val noteParts = buildList {
                        if (item.dropSeq.isNotBlank()) add("Drop #${item.dropSeq}")
                        if (item.orderNo.isNotBlank()) add("Orders: ${item.orderNo}")
                        if (item.qty.isNotBlank()) add("Qty: ${item.qty}")
                        if (item.notes.isNotBlank()) add(item.notes)
                    }
                    StopEntity(
                        routeId = destinationRouteId,
                        orderIndex = idx,
                        name = item.name,
                        address = item.address.ifBlank { "${item.latitude}, ${item.longitude}" },
                        country = s.countryRegion,
                        countryCode = s.countryCode,
                        latitude = item.latitude!!,
                        longitude = item.longitude!!,
                        timeWindowStart = item.timeWindowStart,
                        timeWindowEnd = item.timeWindowEnd,
                        serviceDurationMinutes = s.defaultServiceDurationMinutes,
                        notes = noteParts.joinToString(" • ")
                    )
                }
                repository.addBatchStopsToRoute(
                    routeId = destinationRouteId,
                    stops = entities,
                    alsoSaveToAddressBook = true
                )
                clearScannedSheetStops()
                onImported(destinationRouteId, entities.size)
            } else {
                val contacts = selected.map { item ->
                    ContactEntity(
                        name = item.name,
                        address = item.address.ifBlank { "${item.latitude}, ${item.longitude}" },
                        country = s.countryRegion,
                        countryCode = s.countryCode,
                        latitude = item.latitude!!,
                        longitude = item.longitude!!,
                        defaultTimeWindowStart = item.timeWindowStart,
                        defaultTimeWindowEnd = item.timeWindowEnd,
                        notes = item.notes
                    )
                }
                repository.saveContactsBatch(contacts)
                clearScannedSheetStops()
                onImported(null, contacts.size)
            }
        }
    }

    fun clearImportMessage() {
        _importMessage.value = null
    }
}
