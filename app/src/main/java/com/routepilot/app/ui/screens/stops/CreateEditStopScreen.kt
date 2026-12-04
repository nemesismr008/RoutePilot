package com.routepilot.app.ui.screens.stops

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopPriority
import com.routepilot.app.ui.components.MapLibreRouteView
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.util.SupportedCountries
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditStopScreen(
    viewModel: StopEditorViewModel,
    routeId: Long? = null,
    stopId: Long? = null,
    contactId: Long? = null,
    useCurrentLocation: Boolean = false,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onSaved: (Long?) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()

    var initialized by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var stopName by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var street by rememberSaveable { mutableStateOf("") }
    var buildingNumber by rememberSaveable { mutableStateOf("") }
    var postalCode by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf(settings.countryRegion) }
    var countryCode by rememberSaveable { mutableStateOf(settings.countryCode) }
    var city by rememberSaveable { mutableStateOf("") }
    var latText by rememberSaveable { mutableStateOf("27.01136915") }
    var lngText by rememberSaveable { mutableStateOf("49.62392751") }
    var latitude by rememberSaveable { mutableDoubleStateOf(27.01136915) }
    var longitude by rememberSaveable { mutableDoubleStateOf(49.62392751) }

    var moreExpanded by rememberSaveable { mutableStateOf(false) }
    var timeWindowStart by rememberSaveable { mutableStateOf("") }
    var timeWindowEnd by rememberSaveable { mutableStateOf("") }
    var serviceDurationText by rememberSaveable { mutableStateOf(settings.defaultServiceDurationMinutes.toString()) }
    var priority by rememberSaveable { mutableStateOf(StopPriority.NORMAL) }
    var collectionAmountText by rememberSaveable { mutableStateOf("") }
    var placementZone by rememberSaveable { mutableStateOf("") }
    var placementShelf by rememberSaveable { mutableStateOf("") }
    var placementSlot by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var groupName by rememberSaveable { mutableStateOf("") }
    var pinColorHex by rememberSaveable { mutableStateOf("#2196F3") }
    var notes by rememberSaveable { mutableStateOf("") }
    var alsoSaveToAddressBook by rememberSaveable { mutableStateOf(routeId != null && routeId > 0L) }

    var showCountryDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.fetchCurrentGpsLocation { lat, lng, rev ->
            latitude = lat
            longitude = lng
            latText = String.format(Locale.US, "%.8f", lat)
            lngText = String.format(Locale.US, "%.8f", lng)
            if (rev != null) {
                if (stopName.isBlank()) stopName = rev.name
                address = rev.displayName
                city = rev.city
                street = rev.street
                buildingNumber = rev.houseNumber
                postalCode = rev.postalCode
            } else if (stopName.isBlank()) {
                stopName = "My Location Stop"
            }
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                searchQuery = spoken
                viewModel.triggerImmediateSearch(spoken, countryCode)
            }
        }
    }

    LaunchedEffect(stopId, contactId, useCurrentLocation, settings) {
        if (!initialized) {
            country = settings.countryRegion
            countryCode = settings.countryCode
            serviceDurationText = settings.defaultServiceDurationMinutes.toString()

            if (stopId != null && stopId > 0L) {
                viewModel.loadStop(stopId)?.let { s ->
                    stopName = s.name
                    address = s.address
                    street = s.street
                    buildingNumber = s.buildingNumber
                    postalCode = s.postalCode
                    country = s.country
                    countryCode = s.countryCode
                    city = s.city
                    latitude = s.latitude
                    longitude = s.longitude
                    latText = String.format(Locale.US, "%.8f", s.latitude)
                    lngText = String.format(Locale.US, "%.8f", s.longitude)
                    timeWindowStart = s.timeWindowStart.orEmpty()
                    timeWindowEnd = s.timeWindowEnd.orEmpty()
                    serviceDurationText = s.serviceDurationMinutes.toString()
                    priority = s.priority
                    if (s.plannedCollectionAmount > 0.0) {
                        collectionAmountText = s.plannedCollectionAmount.toString()
                    }
                    placementZone = s.placementZone
                    placementShelf = s.placementShelf
                    placementSlot = s.placementSlot
                    phone = s.phone
                    email = s.email
                    groupName = s.groupName
                    pinColorHex = s.pinColorHex
                    notes = s.notes
                }
            } else if (contactId != null && contactId > 0L) {
                viewModel.loadContact(contactId)?.let { c ->
                    stopName = c.name
                    address = c.address
                    street = c.street
                    buildingNumber = c.buildingNumber
                    postalCode = c.postalCode
                    country = c.country
                    countryCode = c.countryCode
                    city = c.city
                    latitude = c.latitude
                    longitude = c.longitude
                    latText = String.format(Locale.US, "%.8f", c.latitude)
                    lngText = String.format(Locale.US, "%.8f", c.longitude)
                    phone = c.phone
                    email = c.email
                    groupName = c.groupName
                    pinColorHex = c.colorHex
                    notes = c.notes
                    timeWindowStart = c.defaultTimeWindowStart.orEmpty()
                    timeWindowEnd = c.defaultTimeWindowEnd.orEmpty()
                    serviceDurationText = c.defaultServiceDurationMinutes.toString()
                }
            } else if (useCurrentLocation) {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            initialized = true
        }
    }

    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = if ((stopId != null && stopId > 0L) || (contactId != null && contactId > 0L)) {
                                "Edit stop"
                            } else {
                                "Create a new stop"
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenScanner) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan package label or QR",
                                tint = PilotBlue
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("CANCEL")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val finalLat = latText.replace(',', '.').toDoubleOrNull() ?: latitude
                            val finalLng = lngText.replace(',', '.').toDoubleOrNull() ?: longitude
                            val finalName = stopName.trim().ifBlank {
                                address.trim().ifBlank {
                                    "Stop (${String.format(Locale.US, "%.5f", finalLat)}, ${String.format(Locale.US, "%.5f", finalLng)})"
                                }
                            }
                            val entity = StopEntity(
                                id = stopId?.takeIf { it > 0L } ?: 0L,
                                routeId = routeId?.takeIf { it > 0L } ?: 0L,
                                orderIndex = 0,
                                name = finalName,
                                address = address.trim().ifBlank { searchQuery.trim() },
                                street = street.trim(),
                                buildingNumber = buildingNumber.trim(),
                                postalCode = postalCode.trim(),
                                city = city.trim(),
                                country = country,
                                countryCode = countryCode,
                                latitude = finalLat,
                                longitude = finalLng,
                                timeWindowStart = timeWindowStart.trim().takeIf { it.isNotEmpty() },
                                timeWindowEnd = timeWindowEnd.trim().takeIf { it.isNotEmpty() },
                                serviceDurationMinutes = serviceDurationText.toIntOrNull()?.coerceAtLeast(0) ?: 1,
                                priority = priority,
                                plannedCollectionAmount = collectionAmountText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                placementZone = placementZone.trim(),
                                placementShelf = placementShelf.trim(),
                                placementSlot = placementSlot.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                groupName = groupName.trim(),
                                pinColorHex = pinColorHex,
                                notes = notes.trim()
                            )
                            viewModel.saveStopOrContact(
                                routeId = routeId?.takeIf { it > 0L },
                                stopEntity = entity,
                                contactId = contactId?.takeIf { it > 0L },
                                saveToAddressBook = alsoSaveToAddressBook,
                                onComplete = onSaved
                            )
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PilotBlue),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("SAVE", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Form Section matching Screenshot 6
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Search Address row with Search + Voice Mic icons
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                viewModel.onQueryChangedDebounced(it, countryCode)
                            },
                            placeholder = {
                                Text("Search Address (House Number, Street/Avenue)")
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { viewModel.triggerImmediateSearch(searchQuery, countryCode) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Search address"
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                )
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak address or stop name")
                                            }
                                            runCatching { voiceSearchLauncher.launch(speechIntent) }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice input"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isSearching) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (suggestions.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column {
                                    suggestions.forEach { s ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (stopName.isBlank()) stopName = s.name
                                                    address = s.displayName
                                                    street = s.street
                                                    buildingNumber = s.houseNumber
                                                    postalCode = s.postalCode
                                                    city = s.city
                                                    if (s.country.isNotBlank()) country = s.country
                                                    if (s.countryCode.isNotBlank()) countryCode = s.countryCode
                                                    latitude = s.latitude
                                                    longitude = s.longitude
                                                    latText = String.format(Locale.US, "%.8f", s.latitude)
                                                    lngText = String.format(Locale.US, "%.8f", s.longitude)
                                                    viewModel.clearSuggestions()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = s.name,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = s.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                // Stop Name *
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    OutlinedTextField(
                        value = stopName,
                        onValueChange = { stopName = it },
                        placeholder = { Text("Stop Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Country > | City row (Screenshot 6)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clickable { showCountryDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = country, style = MaterialTheme.typography.bodyLarge)
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Select country"
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            placeholder = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Latitude | Longitude | Orange MORE button row (Screenshot 6)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = {
                                latText = it
                                it.replace(',', '.').toDoubleOrNull()?.let { d -> latitude = d }
                            },
                            label = { Text("Latitude") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = {
                                lngText = it
                                it.replace(',', '.').toDoubleOrNull()?.let { d -> longitude = d }
                            },
                            label = { Text("Longitude") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = { moreExpanded = !moreExpanded },
                        colors = ButtonDefaults.buttonColors(containerColor = OptimizeOrange),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text(
                            text = "MORE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Expand more fields",
                            tint = Color.White
                        )
                    }
                }

                // Expandable MORE Section: Street + Building + Postal Code, Time Window, Service Duration, Priority, Collection, Placement, Contact, Notes
                AnimatedVisibility(visible = moreExpanded) {
                    Card(
                        shape = RoundedCornerShape(6.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Street, Building & Postal Code Lookup",
                                style = MaterialTheme.typography.labelLarge,
                                color = PilotBlue
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = street,
                                    onValueChange = { street = it },
                                    label = { Text("Street") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.3f)
                                )
                                OutlinedTextField(
                                    value = buildingNumber,
                                    onValueChange = { buildingNumber = it },
                                    label = { Text("Bldg #") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f)
                                )
                                OutlinedTextField(
                                    value = postalCode,
                                    onValueChange = { postalCode = it },
                                    label = { Text("Postal") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.lookupPostalOrStreet(
                                        street = street,
                                        buildingNumber = buildingNumber,
                                        postalCode = postalCode,
                                        city = city,
                                        countryCode = countryCode
                                    ) { found ->
                                        if (stopName.isBlank()) stopName = found.name
                                        address = found.displayName
                                        latitude = found.latitude
                                        longitude = found.longitude
                                        latText = String.format(Locale.US, "%.8f", found.latitude)
                                        lngText = String.format(Locale.US, "%.8f", found.longitude)
                                    }
                                }
                            ) {
                                Text("Lookup Coordinates from Street / Postal Code")
                            }

                            HorizontalDivider()
                            Text(
                                text = "Time Window, Service Duration, Priority & Collection",
                                style = MaterialTheme.typography.labelLarge,
                                color = PilotBlue
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = timeWindowStart,
                                    onValueChange = { timeWindowStart = it },
                                    label = { Text("From (09:00)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = timeWindowEnd,
                                    onValueChange = { timeWindowEnd = it },
                                    label = { Text("To (17:00)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = serviceDurationText,
                                    onValueChange = { serviceDurationText = it },
                                    label = { Text("Service (m)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StopPriority.entries.forEach { p ->
                                    FilterChip(
                                        selected = priority == p,
                                        onClick = { priority = p },
                                        label = { Text(p.label) }
                                    )
                                }
                                OutlinedTextField(
                                    value = collectionAmountText,
                                    onValueChange = { collectionAmountText = it },
                                    label = { Text("Collection ($)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider()
                            Text(
                                text = "Vehicle Parcel Placement (Surfaced on Arrival)",
                                style = MaterialTheme.typography.labelLarge,
                                color = OptimizeOrange
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = placementZone,
                                    onValueChange = { placementZone = it },
                                    label = { Text("Zone (Front/Rear)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = placementShelf,
                                    onValueChange = { placementShelf = it },
                                    label = { Text("Shelf (Top/Floor)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = placementSlot,
                                    onValueChange = { placementSlot = it },
                                    label = { Text("Slot (A1)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider()
                            Text(
                                text = "Contact, Group, Pin Color & Notes",
                                style = MaterialTheme.typography.labelLarge,
                                color = PilotBlue
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Phone") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Email") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = groupName,
                                    onValueChange = { groupName = it },
                                    label = { Text("Group") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Pin Color:", style = MaterialTheme.typography.bodySmall)
                                listOf(
                                    "#2196F3" to Color(0xFF2196F3),
                                    "#1DB954" to Color(0xFF1DB954),
                                    "#FF7A00" to Color(0xFFFF7A00),
                                    "#E53935" to Color(0xFFE53935),
                                    "#8E24AA" to Color(0xFF8E24AA)
                                ).forEach { (hex, c) ->
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (pinColorHex == hex) 2.5.dp else 0.dp,
                                                color = Color.Black,
                                                shape = CircleShape
                                            )
                                            .clickable { pinColorHex = hex }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Delivery Notes / Gate Code") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (routeId != null && routeId > 0L) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable {
                                        alsoSaveToAddressBook = !alsoSaveToAddressBook
                                    }
                                ) {
                                    Checkbox(
                                        checked = alsoSaveToAddressBook,
                                        onCheckedChange = { alsoSaveToAddressBook = it }
                                    )
                                    Text(
                                        text = "Also save stop to Address Book",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Interactive Map Area matching Screenshot 6 ("Paste coordinate" + center black pin + zoom/layer controls)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                MapLibreRouteView(
                    stops = emptyList(),
                    centerLat = latitude,
                    centerLng = longitude,
                    showCenterCrosshairPin = true,
                    showPasteCoordinateButton = true,
                    onMapCameraMoved = { newLat, newLng ->
                        latitude = newLat
                        longitude = newLng
                        latText = String.format(Locale.US, "%.8f", newLat)
                        lngText = String.format(Locale.US, "%.8f", newLng)
                    },
                    onMapLongClick = { newLat, newLng ->
                        latitude = newLat
                        longitude = newLng
                        latText = String.format(Locale.US, "%.8f", newLat)
                        lngText = String.format(Locale.US, "%.8f", newLng)
                    },
                    onPasteCoordinateClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        viewModel.parseCoordinateString(clipText)?.let { (pLat, pLng) ->
                            latitude = pLat
                            longitude = pLng
                            latText = String.format(Locale.US, "%.8f", pLat)
                            lngText = String.format(Locale.US, "%.8f", pLng)
                        }
                    },
                    onMyLocationClick = {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            }
        }
    }

    if (showCountryDialog) {
        AlertDialog(
            onDismissRequest = { showCountryDialog = false },
            title = { Text("Select Country") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SupportedCountries.forEach { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    country = c.name
                                    countryCode = c.code
                                    showCountryDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = countryCode == c.code,
                                onClick = {
                                    country = c.name
                                    countryCode = c.code
                                    showCountryDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${c.name} (${c.code})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
