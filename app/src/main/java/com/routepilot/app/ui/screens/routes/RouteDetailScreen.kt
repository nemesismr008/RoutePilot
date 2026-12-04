package com.routepilot.app.ui.screens.routes

import android.app.Activity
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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.DistanceUnit
import com.routepilot.app.data.model.StopPriority
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.ui.components.MapLibreRouteView
import com.routepilot.app.ui.components.MultipleStopsAtLocationDialog
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.NavigateGold
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.ui.theme.SkipRed
import com.routepilot.app.util.FormatUtils

private enum class RouteWorkspaceTab {
    LIST,
    CHECK,
    MAP
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailScreen(
    routeId: Long,
    viewModel: RoutesViewModel,
    onBack: () -> Unit,
    onEditRoute: (Long) -> Unit,
    onAddStopToRoute: (routeId: Long, useCurrentLocation: Boolean) -> Unit,
    onEditStop: (routeId: Long, stopId: Long) -> Unit,
    onOpenOptimize: (Long) -> Unit,
    onOpenImportForRoute: (Long) -> Unit,
    onOpenScannerForRoute: (Long) -> Unit,
    onOpenProofOfDelivery: (routeId: Long, stopId: Long) -> Unit,
    onLaunchNavigationForStop: (StopEntity) -> Unit,
    onContactCustomerForStop: (StopEntity) -> Unit,
    onToggleLiveRouteService: (routeId: Long, start: Boolean) -> Unit
) {
    val context = LocalContext.current
    val routeWithStops by remember(routeId) { viewModel.observeRoute(routeId) }
        .collectAsState(initial = null)
    val settings by viewModel.settings.collectAsState()
    val allContacts by viewModel.allContacts.collectAsState()
    val nextStopPrompt by viewModel.nextStopPrompt.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    var activeTab by rememberSaveable { mutableStateOf(RouteWorkspaceTab.LIST) }
    var searchAddressQuery by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf<StopStatus?>(null) }
    var showStatusFilterRow by rememberSaveable { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showAddStopMenu by remember { mutableStateOf(false) }
    var showPickFromAddressBookDialog by remember { mutableStateOf(false) }
    var isMapSheetExpanded by rememberSaveable { mutableStateOf(false) }
    var stopToDelete by remember { mutableStateOf<StopEntity?>(null) }
    var showDeleteRouteDialog by remember { mutableStateOf(false) }
    var showClearCompletedDialog by remember { mutableStateOf(false) }
    var showClearAllStopsDialog by remember { mutableStateOf(false) }
    var attachmentModalStop by remember { mutableStateOf<StopEntity?>(null) }
    var multipleStopsDialogList by remember { mutableStateOf<List<StopEntity>?>(null) }
    var pendingLongClickLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusTarget by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusTriggerKey by remember { mutableLongStateOf(0L) }
    val savedCamera = remember(routeId) { viewModel.getSavedMapCamera(routeId) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                searchAddressQuery = spoken
            }
        }
    }

    val currentData = routeWithStops
    val route = currentData?.route
    val orderedStops = currentData?.orderedStops ?: emptyList()

    val visibleStops = remember(orderedStops, searchAddressQuery, statusFilter, activeTab) {
        orderedStops.filter { stop ->
            val matchesStatus = when {
                statusFilter != null -> stop.status == statusFilter
                activeTab == RouteWorkspaceTab.CHECK -> true
                else -> true
            }
            val matchesQuery = searchAddressQuery.isBlank() ||
                stop.name.contains(searchAddressQuery, ignoreCase = true) ||
                stop.address.contains(searchAddressQuery, ignoreCase = true) ||
                stop.notes.contains(searchAddressQuery, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    val isLiveTrackingActive = settings.activeLiveRouteId == routeId

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${orderedStops.size} / ${route?.name ?: "Route"}",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        Box {
                            IconButton(onClick = { showTopMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Route menu",
                                    tint = OptimizeOrange
                                )
                            }
                            DropdownMenu(
                                expanded = showTopMenu,
                                onDismissRequest = { showTopMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isLiveTrackingActive) "Stop Live GPS Tracking"
                                            else "Start Live GPS Tracking & Auto-Mark"
                                        )
                                    },
                                    onClick = {
                                        showTopMenu = false
                                        onToggleLiveRouteService(routeId, !isLiveTrackingActive)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Route Options") },
                                    onClick = {
                                        showTopMenu = false
                                        onEditRoute(routeId)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Recalculate Distances (OSRM / Local)") },
                                    onClick = {
                                        showTopMenu = false
                                        viewModel.recalculateRouteDistances(routeId, tryOnlineOsrm = true)
                                    }
                                )
                                if (route?.previousStopOrderSnapshotJson != null) {
                                    DropdownMenuItem(
                                        text = { Text("Undo Last Optimization") },
                                        onClick = {
                                            showTopMenu = false
                                            viewModel.undoOptimization(routeId)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Import Stops into Route") },
                                    onClick = {
                                        showTopMenu = false
                                        onOpenImportForRoute(routeId)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear Completed Stops") },
                                    onClick = {
                                        showTopMenu = false
                                        showClearCompletedDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete All Stops") },
                                    onClick = {
                                        showTopMenu = false
                                        showClearAllStopsDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Route", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showTopMenu = false
                                        showDeleteRouteDialog = true
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Undo Optimization Banner when available
                AnimatedVisibility(visible = route?.previousStopOrderSnapshotJson != null) {
                    Surface(
                        color = PilotBlueDarkColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Route order was optimized",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            TextButton(
                                onClick = { viewModel.undoOptimization(routeId) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("UNDO", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Grey Summary Strip `< STOPS (26) [Filter] 08:00 >` matching Screenshot 11
                Surface(
                    color = Color(0xFF78828C),
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "STOPS (${visibleStops.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filter stops by status",
                                tint = if (statusFilter != null) NavigateGold else Color.White,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { showStatusFilterRow = !showStatusFilterRow }
                            )
                            val totalDistText = FormatUtils.formatDistance(
                                route?.plannedDistanceMeters ?: 0.0,
                                settings.distanceUnit
                            )
                            Text(
                                text = "${route?.startTime ?: "08:00"} • $totalDistText",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Bottom Control Bar: Orange OPTIMIZE | [List | Check | Map] | Green + Button (Screenshots 11 & 13)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (!settings.hideOptimizeButton) {
                            Button(
                                onClick = { onOpenOptimize(routeId) },
                                colors = ButtonDefaults.buttonColors(containerColor = OptimizeOrange),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "OPTIMIZE",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(80.dp))
                        }

                        // 3-Way View Toggle: [ ☰ List | ✓ Check | 🗺 Map ]
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, PilotBlue, RoundedCornerShape(6.dp))
                        ) {
                            WorkspaceToggleSegment(
                                selected = activeTab == RouteWorkspaceTab.LIST,
                                icon = Icons.AutoMirrored.Filled.List,
                                contentDescription = "List view",
                                onClick = { activeTab = RouteWorkspaceTab.LIST }
                            )
                            WorkspaceToggleSegment(
                                selected = activeTab == RouteWorkspaceTab.CHECK,
                                icon = Icons.Default.Check,
                                contentDescription = "Execution check view",
                                onClick = { activeTab = RouteWorkspaceTab.CHECK }
                            )
                            WorkspaceToggleSegment(
                                selected = activeTab == RouteWorkspaceTab.MAP,
                                icon = Icons.Default.Map,
                                contentDescription = "Map view",
                                onClick = { activeTab = RouteWorkspaceTab.MAP }
                            )
                        }

                        // Green + Add Stop Button with Multi-Method Menu
                        Box {
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable { showAddStopMenu = true },
                                shape = RoundedCornerShape(6.dp),
                                color = ActionGreen,
                                shadowElevation = 2.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add stop",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showAddStopMenu,
                                onDismissRequest = { showAddStopMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Create a new stop") },
                                    onClick = {
                                        showAddStopMenu = false
                                        onAddStopToRoute(routeId, false)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add (current location as) stop") },
                                    onClick = {
                                        showAddStopMenu = false
                                        onAddStopToRoute(routeId, true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pick from Address Book (${allContacts.size})") },
                                    onClick = {
                                        showAddStopMenu = false
                                        showPickFromAddressBookDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan Package Label / QR") },
                                    onClick = {
                                        showAddStopMenu = false
                                        onOpenScannerForRoute(routeId)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import CSV / XLS / KML / GPX") },
                                    onClick = {
                                        showAddStopMenu = false
                                        onOpenImportForRoute(routeId)
                                    }
                                )
                            }
                        }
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
            // Top Search Address bar with voice mic matching Screenshots 11 & 13
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchAddressQuery,
                            onValueChange = { searchAddressQuery = it },
                            placeholder = {
                                Text(
                                    "Search Address (House Number, Street/Avenue)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search"
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (searchAddressQuery.isNotBlank()) {
                                        TextButton(
                                            onClick = {
                                                // Quick-add typed address or coordinates straight into route
                                                val parts = searchAddressQuery.split(",")
                                                val parsedLat = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
                                                val parsedLng = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
                                                viewModel.quickAddStopFromSearch(
                                                    routeId = routeId,
                                                    name = searchAddressQuery.trim(),
                                                    address = searchAddressQuery.trim(),
                                                    lat = parsedLat ?: 24.7136,
                                                    lng = parsedLng ?: 46.6753,
                                                    country = route?.countryRegion ?: settings.countryRegion,
                                                    countryCode = route?.countryCode ?: settings.countryCode
                                                )
                                                searchAddressQuery = ""
                                            }
                                        ) {
                                            Text("+Add", color = ActionGreen, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                )
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak stop name or address")
                                            }
                                            runCatching { voiceSearchLauncher.launch(speechIntent) }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice search",
                                            tint = Color.Black
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                    }

                    if (showStatusFilterRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { statusFilter = null },
                                label = { Text("All (${orderedStops.size})") }
                            )
                            FilterChip(
                                selected = statusFilter == StopStatus.PENDING,
                                onClick = { statusFilter = StopStatus.PENDING },
                                label = { Text("Remaining (${currentData?.pendingCount ?: 0})") }
                            )
                            FilterChip(
                                selected = statusFilter == StopStatus.COMPLETED,
                                onClick = { statusFilter = StopStatus.COMPLETED },
                                label = { Text("Done (${currentData?.completedCount ?: 0})") }
                            )
                            FilterChip(
                                selected = statusFilter == StopStatus.SKIPPED,
                                onClick = { statusFilter = StopStatus.SKIPPED },
                                label = { Text("Skipped (${currentData?.skippedCount ?: 0})") }
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                RouteWorkspaceTab.MAP -> {
                    val defaultCenterLat = orderedStops.firstOrNull()?.latitude ?: 24.7136
                    val defaultCenterLng = orderedStops.firstOrNull()?.longitude ?: 46.6753

                    val sheetHeightFraction by animateFloatAsState(
                        targetValue = if (isMapSheetExpanded) 0.82f else 0.22f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "mapSheetHeight"
                    )

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Base Map View: Default map view removes customer connected lines!
                        // Street line only appears when route is optimized, following streets via OSRM.
                        MapLibreRouteView(
                            stops = visibleStops,
                            isOptimized = route?.isOptimized ?: false,
                            streetPolylineJson = route?.streetPolylineJson,
                            centerLat = defaultCenterLat,
                            centerLng = defaultCenterLng,
                            initialCameraLat = savedCamera?.latitude,
                            initialCameraLng = savedCamera?.longitude,
                            initialCameraZoom = savedCamera?.zoom,
                            initialCameraBearing = savedCamera?.bearing ?: 0.0,
                            initialCameraTilt = savedCamera?.tilt ?: 0.0,
                            focusTarget = focusTarget,
                            focusTriggerKey = focusTriggerKey,
                            showAddCurrentLocationButton = true,
                            onCameraPositionChanged = { lat, lng, zoom, bearing, tilt ->
                                viewModel.saveMapCamera(routeId, lat, lng, zoom, bearing, tilt)
                            },
                            onMapLongClick = { lat, lng ->
                                pendingLongClickLocation = lat to lng
                            },
                            onStopMarkerClick = { clickedStop ->
                                attachmentModalStop = clickedStop
                            },
                            onMultipleStopsMarkerClick = { clusterStops ->
                                multipleStopsDialogList = clusterStops
                            },
                            onAddCurrentLocationStopClick = {
                                onAddStopToRoute(routeId, true)
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Floating Map HUD Progress Pill (top-left)
                        if (orderedStops.isNotEmpty()) {
                            val doneCount = orderedStops.count { it.status == StopStatus.COMPLETED }
                            val remCount = orderedStops.count { it.status == StopStatus.PENDING }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 10.dp, top = 10.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (remCount == 0) ActionGreen else PilotBlue)
                                    )
                                    Text(
                                        text = "$doneCount/${orderedStops.size} Done • $remCount Left",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Customer List Card sliding up/down over the app
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(sheetHeightFraction)
                                .align(Alignment.BottomCenter)
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        if (delta < -15f) isMapSheetExpanded = true
                                        else if (delta > 15f) isMapSheetExpanded = false
                                    }
                                ),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 12.dp
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Slide Up / Down Drag Handle & Toggle Bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isMapSheetExpanded = !isMapSheetExpanded }
                                        .padding(top = 8.dp, bottom = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color.Gray.copy(alpha = 0.5f))
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isMapSheetExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                                contentDescription = if (isMapSheetExpanded) "Slide down for map" else "Slide up for customer list",
                                                tint = PilotBlue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = if (isMapSheetExpanded) "SLIDE DOWN TO VIEW FULL MAP" else "SLIDE UP TO VIEW CUSTOMER LIST (${visibleStops.size})",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = PilotBlue
                                            )
                                        }
                                    }
                                }

                                if (isMapSheetExpanded) {
                                    // Expanded: Full customer list with reordering, quick actions, and delete
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsIndexed(visibleStops, key = { _, s -> s.id }) { index, stop ->
                                            StopCardRow(
                                                sequenceNumber = stop.orderIndex + 1,
                                                stop = stop,
                                                totalStops = orderedStops.size,
                                                distanceUnit = settings.distanceUnit,
                                                onOpenAttachmentSheet = { attachmentModalStop = stop },
                                                onMarkSkipped = {
                                                    val next = if (stop.status == StopStatus.SKIPPED) StopStatus.PENDING else StopStatus.SKIPPED
                                                    viewModel.markStopStatus(stop, next)
                                                },
                                                onMarkCompleted = {
                                                    val next = if (stop.status == StopStatus.COMPLETED) StopStatus.PENDING else StopStatus.COMPLETED
                                                    viewModel.markStopStatus(stop, next)
                                                },
                                                onLaunchNavigation = { onLaunchNavigationForStop(stop) },
                                                onEditStop = { onEditStop(routeId, stop.id) },
                                                onOpenPod = { onOpenProofOfDelivery(routeId, stop.id) },
                                                onContactCustomer = { onContactCustomerForStop(stop) },
                                                onMoveUp = {
                                                    if (stop.orderIndex > 0) {
                                                        viewModel.moveStopOrder(routeId, stop.orderIndex, stop.orderIndex - 1)
                                                    }
                                                },
                                                onMoveDown = {
                                                    if (stop.orderIndex < orderedStops.lastIndex) {
                                                        viewModel.moveStopOrder(routeId, stop.orderIndex, stop.orderIndex + 1)
                                                    }
                                                },
                                                onSetAsStart = { viewModel.setStopAsStart(routeId, stop.id) },
                                                onSetAsEnd = { viewModel.setStopAsEnd(routeId, stop.id) },
                                                onDelete = { stopToDelete = stop }
                                            )
                                        }
                                        item {
                                            Spacer(modifier = Modifier.height(28.dp))
                                        }
                                    }
                                } else {
                                    // Collapsed Peek: Shows the immediate next customer stop card preview with 1-tap navigation!
                                    val nextPending = visibleStops.firstOrNull { it.status == StopStatus.PENDING } ?: visibleStops.firstOrNull()
                                    if (nextPending != null) {
                                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                            StopCardRow(
                                                sequenceNumber = nextPending.orderIndex + 1,
                                                stop = nextPending,
                                                totalStops = orderedStops.size,
                                                distanceUnit = settings.distanceUnit,
                                                onOpenAttachmentSheet = { attachmentModalStop = nextPending },
                                                onMarkSkipped = {
                                                    val next = if (nextPending.status == StopStatus.SKIPPED) StopStatus.PENDING else StopStatus.SKIPPED
                                                    viewModel.markStopStatus(nextPending, next)
                                                },
                                                onMarkCompleted = {
                                                    val next = if (nextPending.status == StopStatus.COMPLETED) StopStatus.PENDING else StopStatus.COMPLETED
                                                    viewModel.markStopStatus(nextPending, next)
                                                },
                                                onLaunchNavigation = { onLaunchNavigationForStop(nextPending) },
                                                onEditStop = { onEditStop(routeId, nextPending.id) },
                                                onOpenPod = { onOpenProofOfDelivery(routeId, nextPending.id) },
                                                onContactCustomer = { onContactCustomerForStop(nextPending) },
                                                onMoveUp = {
                                                    if (nextPending.orderIndex > 0) {
                                                        viewModel.moveStopOrder(routeId, nextPending.orderIndex, nextPending.orderIndex - 1)
                                                    }
                                                },
                                                onMoveDown = {
                                                    if (nextPending.orderIndex < orderedStops.lastIndex) {
                                                        viewModel.moveStopOrder(routeId, nextPending.orderIndex, nextPending.orderIndex + 1)
                                                    }
                                                },
                                                onSetAsStart = { viewModel.setStopAsStart(routeId, nextPending.id) },
                                                onSetAsEnd = { viewModel.setStopAsEnd(routeId, nextPending.id) },
                                                onDelete = { stopToDelete = nextPending }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                RouteWorkspaceTab.CHECK -> {
                    RouteExecutionCheckView(
                        routeWithStops = currentData,
                        distanceUnit = settings.distanceUnit,
                        onCompleteStop = { stop ->
                            viewModel.markStopStatus(stop, StopStatus.COMPLETED)
                        },
                        onSkipStop = { stop ->
                            viewModel.markStopStatus(stop, StopStatus.SKIPPED)
                        },
                        onResetStop = { stop ->
                            viewModel.markStopStatus(stop, StopStatus.PENDING)
                        },
                        onNavigateStop = onLaunchNavigationForStop,
                        onOpenPod = { stop -> onOpenProofOfDelivery(routeId, stop.id) }
                    )
                }

                RouteWorkspaceTab.LIST -> {
                    if (visibleStops.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No stops in this route yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Tap the green + button below to add stops by address, map pin, QR scan, Address Book, or CSV/Excel/KML/GPX import.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(visibleStops, key = { _, s -> s.id }) { index, stop ->
                                StopCardRow(
                                    sequenceNumber = stop.orderIndex + 1,
                                    stop = stop,
                                    totalStops = orderedStops.size,
                                    distanceUnit = settings.distanceUnit,
                                    onOpenAttachmentSheet = { attachmentModalStop = stop },
                                    onMarkSkipped = {
                                        val next = if (stop.status == StopStatus.SKIPPED) StopStatus.PENDING else StopStatus.SKIPPED
                                        viewModel.markStopStatus(stop, next)
                                    },
                                    onMarkCompleted = {
                                        val next = if (stop.status == StopStatus.COMPLETED) StopStatus.PENDING else StopStatus.COMPLETED
                                        viewModel.markStopStatus(stop, next)
                                    },
                                    onLaunchNavigation = { onLaunchNavigationForStop(stop) },
                                    onEditStop = { onEditStop(routeId, stop.id) },
                                    onOpenPod = { onOpenProofOfDelivery(routeId, stop.id) },
                                    onContactCustomer = { onContactCustomerForStop(stop) },
                                    onMoveUp = {
                                        if (stop.orderIndex > 0) {
                                            viewModel.moveStopOrder(routeId, stop.orderIndex, stop.orderIndex - 1)
                                        }
                                    },
                                    onMoveDown = {
                                        if (stop.orderIndex < orderedStops.lastIndex) {
                                            viewModel.moveStopOrder(routeId, stop.orderIndex, stop.orderIndex + 1)
                                        }
                                    },
                                    onSetAsStart = { viewModel.setStopAsStart(routeId, stop.id) },
                                    onSetAsEnd = { viewModel.setStopAsEnd(routeId, stop.id) },
                                    onDelete = { stopToDelete = stop }
                                )
                            }
                            item {
                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Immediate "Next Stop" offer dialog after completing a stop (Spec requirement: "On completing a stop, immediately offer the next one")
    nextStopPrompt?.let { nextStop ->
        AlertDialog(
            onDismissRequest = { viewModel.clearNextStopPrompt() },
            title = { Text("Next Stop Ready (#${nextStop.orderIndex + 1})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = nextStop.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (nextStop.address.isNotBlank()) {
                        Text(
                            text = nextStop.address,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Leg distance: ${FormatUtils.formatDistance(nextStop.legDistanceMeters, settings.distanceUnit)} • ETA ${nextStop.etaTime ?: "--:--"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PilotBlue
                    )
                    if (nextStop.formattedPlacement.isNotBlank()) {
                        Surface(
                            color = OptimizeOrange.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Parcel Location: ${nextStop.formattedPlacement}",
                                style = MaterialTheme.typography.labelMedium,
                                color = OptimizeOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearNextStopPrompt()
                        onLaunchNavigationForStop(nextStop)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGreen)
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("NAVIGATE TO NEXT")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            focusTarget = nextStop.latitude to nextStop.longitude
                            focusTriggerKey++
                            activeTab = RouteWorkspaceTab.MAP
                            isMapSheetExpanded = false
                            viewModel.clearNextStopPrompt()
                        }
                    ) {
                        Text("SHOW ON MAP")
                    }
                    TextButton(onClick = { viewModel.clearNextStopPrompt() }) {
                        Text("STAY HERE")
                    }
                }
            }
        )
    }

    // Rich Stop Quick-Action Modal (opened when tapping a map pin or `📎` button)
    attachmentModalStop?.let { stop ->
        val statusColor = when (stop.status) {
            StopStatus.COMPLETED -> ActionGreen
            StopStatus.SKIPPED -> SkipRed
            StopStatus.PENDING -> PilotBlue
        }
        AlertDialog(
            onDismissRequest = { attachmentModalStop = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${stop.orderIndex + 1}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = stop.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = stop.status.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stop.address.isNotBlank()) {
                        Text(
                            text = stop.address,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = "+${FormatUtils.formatDistance(stop.legDistanceMeters, settings.distanceUnit)} • ETA ${stop.etaTime ?: "--:--"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PilotBlue
                    )
                    if (stop.phone.isNotBlank()) {
                        Text(
                            text = "Phone: ${stop.phone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (stop.formattedPlacement.isNotBlank()) {
                        Surface(
                            color = OptimizeOrange.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Vehicle Placement: ${stop.formattedPlacement}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = OptimizeOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (stop.plannedCollectionAmount > 0.0 || stop.actualCollectedAmount > 0.0) {
                        Text(
                            text = "Collection: Planned ${FormatUtils.formatCurrency(stop.plannedCollectionAmount)} / Collected ${FormatUtils.formatCurrency(stop.actualCollectedAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ActionGreen
                        )
                    }
                    if (!stop.timeWindowStart.isNullOrBlank() || !stop.timeWindowEnd.isNullOrBlank()) {
                        Text(
                            text = "Time Window: ${stop.timeWindowStart ?: "--:--"} – ${stop.timeWindowEnd ?: "--:--"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (stop.notes.isNotBlank()) {
                        Text(
                            text = "Notes: ${stop.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    // 1-Tap Quick Actions right on Map (without leaving current camera position!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val next = if (stop.status == StopStatus.COMPLETED) StopStatus.PENDING else StopStatus.COMPLETED
                                attachmentModalStop = null
                                viewModel.markStopStatus(stop, next)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (stop.status == StopStatus.COMPLETED) "UNDO" else "DONE",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val next = if (stop.status == StopStatus.SKIPPED) StopStatus.PENDING else StopStatus.SKIPPED
                                attachmentModalStop = null
                                viewModel.markStopStatus(stop, next)
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = SkipRed, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (stop.status == StopStatus.SKIPPED) "RESET" else "SKIP",
                                color = SkipRed,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                attachmentModalStop = null
                                onLaunchNavigationForStop(stop)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavigateGold),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "NAVIGATE",
                                color = Color.Black,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                attachmentModalStop = null
                                onContactCustomerForStop(stop)
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "CONTACT",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val s = stop
                        attachmentModalStop = null
                        onOpenProofOfDelivery(routeId, s.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                ) {
                    Text("PROOF OF DELIVERY")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val s = stop
                            attachmentModalStop = null
                            onEditStop(routeId, s.id)
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("EDIT")
                    }
                    TextButton(onClick = { attachmentModalStop = null }) {
                        Text("CLOSE")
                    }
                }
            }
        )
    }

    // Routin-style Multiple Stops At Same Location Dialog (opened when '#' pin is tapped)
    multipleStopsDialogList?.let { clusterStops ->
        MultipleStopsAtLocationDialog(
            stops = clusterStops,
            onDismiss = { multipleStopsDialogList = null },
            onNavigateStop = { stop ->
                multipleStopsDialogList = null
                onLaunchNavigationForStop(stop)
            },
            onCompleteStop = { stop ->
                viewModel.markStopStatus(stop, StopStatus.COMPLETED)
            },
            onSkipStop = { stop ->
                viewModel.markStopStatus(stop, StopStatus.SKIPPED)
            },
            onResetStop = { stop ->
                viewModel.markStopStatus(stop, StopStatus.PENDING)
            },
            onOpenAttachment = { stop ->
                multipleStopsDialogList = null
                attachmentModalStop = stop
            },
            onEditStop = { stop ->
                multipleStopsDialogList = null
                onEditStop(routeId, stop.id)
            },
            onDeleteStop = { stop ->
                viewModel.deleteStop(routeId, stop.id)
                val remaining = multipleStopsDialogList?.filter { it.id != stop.id }
                multipleStopsDialogList = if (remaining.isNullOrEmpty()) null else remaining
            }
        )
    }

    // Confirmation Dialog on Map Long-Click (Hold Tap)
    pendingLongClickLocation?.let { (lat, lng) ->
        val latStr = String.format(java.util.Locale.US, "%.5f", lat)
        val lngStr = String.format(java.util.Locale.US, "%.5f", lng)
        AlertDialog(
            onDismissRequest = { pendingLongClickLocation = null },
            title = {
                Text(
                    text = "Add stop to route?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Do you want to add this location to the active route?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Coordinates: $latStr, $lngStr",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.Gray)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.quickAddStopFromSearch(
                            routeId = routeId,
                            name = "Stop ($latStr, $lngStr)",
                            address = "$latStr, $lngStr",
                            lat = lat,
                            lng = lng,
                            country = route?.countryRegion ?: settings.countryRegion,
                            countryCode = route?.countryCode ?: settings.countryCode
                        )
                        pendingLongClickLocation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                ) {
                    Text("Add to route")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLongClickLocation = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Pick Stops from Address Book Dialog
    if (showPickFromAddressBookDialog) {
        val selectedIds = remember { mutableStateListOf<Long>() }
        AlertDialog(
            onDismissRequest = { showPickFromAddressBookDialog = false },
            title = { Text("Pick from Address Book (${allContacts.size})") },
            text = {
                if (allContacts.isEmpty()) {
                    Text("Your Address Book is empty. Add contacts in the Address Book tab or import stops first.")
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        itemsIndexed(allContacts) { _, contact ->
                            val checked = contact.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(contact.id)
                                        else selectedIds.add(contact.id)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) selectedIds.add(contact.id)
                                        else selectedIds.remove(contact.id)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, style = MaterialTheme.typography.bodyLarge)
                                    if (contact.address.isNotBlank()) {
                                        Text(
                                            contact.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            viewModel.addContactsToRoute(routeId, selectedIds.toList())
                        }
                        showPickFromAddressBookDialog = false
                    }
                ) {
                    Text("ADD (${selectedIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPickFromAddressBookDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }

    // Confirmation dialog for deleting a stop
    stopToDelete?.let { stop ->
        AlertDialog(
            onDismissRequest = { stopToDelete = null },
            title = { Text("Delete Stop") },
            text = {
                Text("Are you sure you want to delete stop #${stop.orderIndex + 1} '${stop.name}' from this route?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = stop.id
                        stopToDelete = null
                        viewModel.deleteStop(routeId, id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("DELETE")
                }
            },
            dismissButton = {
                TextButton(onClick = { stopToDelete = null }) {
                    Text("CANCEL")
                }
            }
        )
    }

    // Confirmation dialog for deleting entire route
    if (showDeleteRouteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteRouteDialog = false },
            title = { Text("Delete Route") },
            text = {
                Text("Are you sure you want to delete '${route?.name}' and all its ${orderedStops.size} stops? This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteRouteDialog = false
                        viewModel.deleteRoute(routeId, onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("DELETE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteRouteDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }

    // Confirmation dialog for clearing completed stops
    if (showClearCompletedDialog) {
        val completedCount = orderedStops.count { it.status == StopStatus.COMPLETED }
        AlertDialog(
            onDismissRequest = { showClearCompletedDialog = false },
            title = { Text("Clear Completed Stops") },
            text = {
                Text("Are you sure you want to delete all $completedCount completed stops from this route?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCompletedDialog = false
                        viewModel.clearCompletedStops(routeId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("CLEAR")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCompletedDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }

    // Confirmation dialog for deleting all stops in route
    if (showClearAllStopsDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllStopsDialog = false },
            title = { Text("Delete All Stops") },
            text = {
                Text("Are you sure you want to delete all ${orderedStops.size} stops from this route?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllStopsDialog = false
                        viewModel.clearAllStops(routeId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("DELETE ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllStopsDialog = false }) {
                    Text("CANCEL")
                }
            }
        )
    }
}

private val PilotBlueDarkColor = Color(0xFF1565C0)

@Composable
private fun WorkspaceToggleSegment(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(if (selected) PilotBlue.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) PilotBlue else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Stop Card matching Screenshot 13 with numbered blue teardrop pin, stop name, per-leg & cumulative distance readouts,
 * timer icon + service duration, ID pill badge, parcel placement badge, and 5-button action bar.
 */
@Composable
private fun StopCardRow(
    sequenceNumber: Int,
    stop: StopEntity,
    totalStops: Int,
    distanceUnit: DistanceUnit,
    onOpenAttachmentSheet: () -> Unit,
    onMarkSkipped: () -> Unit,
    onMarkCompleted: () -> Unit,
    onLaunchNavigation: () -> Unit,
    onEditStop: () -> Unit,
    onOpenPod: () -> Unit,
    onContactCustomer: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSetAsStart: () -> Unit,
    onSetAsEnd: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val pinColor = when (stop.status) {
        StopStatus.PENDING -> PilotBlue
        StopStatus.COMPLETED -> ActionGreen
        StopStatus.SKIPPED -> SkipRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Top Row: Numbered Blue Pin Badge + Stop Name + Reorder Up/Down arrows
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(pinColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sequenceNumber.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (stop.status == StopStatus.COMPLETED) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stop.address.isNotBlank()) {
                        Text(
                            text = stop.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Manual drag/step reorder buttons
                IconButton(
                    onClick = onMoveUp,
                    enabled = sequenceNumber > 1,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Move up",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = sequenceNumber < totalStops,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Move down",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Middle Row: Per-leg & cumulative distance readout, ETA, Priority, Placement, Service timer `⏱ 1`, and `ID #` pill (Screenshot 13)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val legText = FormatUtils.formatDistance(stop.legDistanceMeters, distanceUnit)
                    val cumText = FormatUtils.formatDistance(stop.cumulativeDistanceMeters, distanceUnit)
                    Text(
                        text = "+$legText (Σ $cumText)",
                        style = MaterialTheme.typography.labelMedium,
                        color = PilotBlue
                    )
                    stop.etaTime?.let { eta ->
                        Text(
                            text = "• ETA $eta",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (stop.priority != StopPriority.NORMAL) {
                        Surface(
                            color = SkipRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = stop.priority.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = SkipRed,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Service duration",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stop.serviceDurationMinutes.toString(),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "ID ${stop.displayCode}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (stop.formattedPlacement.isNotBlank() || stop.plannedCollectionAmount > 0.0) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stop.formattedPlacement.isNotBlank()) {
                        Surface(
                            color = OptimizeOrange.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = stop.formattedPlacement,
                                style = MaterialTheme.typography.labelSmall,
                                color = OptimizeOrange,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (stop.plannedCollectionAmount > 0.0) {
                        Surface(
                            color = ActionGreen.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "Collect: ${FormatUtils.formatCurrency(stop.plannedCollectionAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ActionGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // Bottom 5-Action Bar matching Screenshot 13: [ 📎 | ✕ | ✓ | ➤ | ⋮ ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenAttachmentSheet) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Attachments & placement",
                        tint = Color(0xFF757575)
                    )
                }

                IconButton(onClick = onMarkSkipped) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Mark skipped/failed",
                        tint = if (stop.status == StopStatus.SKIPPED) SkipRed else SkipRed.copy(alpha = 0.75f)
                    )
                }

                IconButton(onClick = onMarkCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Mark completed",
                        tint = if (stop.status == StopStatus.COMPLETED) ActionGreen else ActionGreen.copy(alpha = 0.85f)
                    )
                }

                IconButton(onClick = onLaunchNavigation) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "Navigate to stop",
                        tint = NavigateGold
                    )
                }

                // Explicit direct Delete / Remove button
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete stop",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Stop menu",
                            tint = Color(0xFF616161)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Stop Details") },
                            onClick = {
                                menuExpanded = false
                                onEditStop()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Proof of Delivery (Photo / Signature / Collect)") },
                            onClick = {
                                menuExpanded = false
                                onOpenPod()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Contact Customer (SMS / WhatsApp / Telegram)") },
                            onClick = {
                                menuExpanded = false
                                onContactCustomer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set as Starting Stop") },
                            onClick = {
                                menuExpanded = false
                                onSetAsStart()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set as Ending Stop") },
                            onClick = {
                                menuExpanded = false
                                onSetAsEnd()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Stop", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteExecutionCheckView(
    routeWithStops: com.routepilot.app.data.local.entity.RouteWithStops?,
    distanceUnit: DistanceUnit,
    onCompleteStop: (StopEntity) -> Unit,
    onSkipStop: (StopEntity) -> Unit,
    onResetStop: (StopEntity) -> Unit,
    onNavigateStop: (StopEntity) -> Unit,
    onOpenPod: (StopEntity) -> Unit
) {
    if (routeWithStops == null) return
    val stops = routeWithStops.orderedStops
    val total = stops.size
    val done = routeWithStops.completedCount
    val skipped = routeWithStops.skippedCount
    val pending = routeWithStops.pendingCount
    val progress = if (total > 0) (done + skipped).toFloat() / total.toFloat() else 0f
    val nextPending = stops.firstOrNull { it.status == StopStatus.PENDING }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Route Execution Summary", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = ActionGreen
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Done: $done", color = ActionGreen, style = MaterialTheme.typography.labelLarge)
                        Text("Skipped: $skipped", color = SkipRed, style = MaterialTheme.typography.labelLarge)
                        Text("Remaining: $pending", color = PilotBlue, style = MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Planned: ${FormatUtils.formatDistance(routeWithStops.route.plannedDistanceMeters, distanceUnit)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Completed: ${FormatUtils.formatDistance(routeWithStops.route.completedDistanceMeters, distanceUnit)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (routeWithStops.totalPlannedCollection > 0.0 || routeWithStops.totalActualCollection > 0.0) {
                        Text(
                            "Collections: ${FormatUtils.formatCurrency(routeWithStops.totalActualCollection)} / ${FormatUtils.formatCurrency(routeWithStops.totalPlannedCollection)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        nextPending?.let { current ->
            item {
                Card(
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = PilotBlue.copy(alpha = 0.1f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CURRENT NEXT STOP (#${current.orderIndex + 1})",
                            style = MaterialTheme.typography.labelLarge,
                            color = PilotBlue
                        )
                        Text(current.name, style = MaterialTheme.typography.titleMedium)
                        if (current.address.isNotBlank()) {
                            Text(current.address, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (current.formattedPlacement.isNotBlank()) {
                            Text(
                                text = "Parcel Placement: ${current.formattedPlacement}",
                                style = MaterialTheme.typography.labelLarge,
                                color = OptimizeOrange
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigateStop(current) },
                                colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                            ) {
                                Text("NAVIGATE")
                            }
                            Button(
                                onClick = { onCompleteStop(current) },
                                colors = ButtonDefaults.buttonColors(containerColor = ActionGreen)
                            ) {
                                Text("COMPLETE")
                            }
                            TextButton(onClick = { onOpenPod(current) }) {
                                Text("POD")
                            }
                            TextButton(onClick = { onSkipStop(current) }) {
                                Text("SKIP", color = SkipRed)
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(stops, key = { _, s -> s.id }) { idx, s ->
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#${idx + 1} ${s.name}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Status: ${s.status.label} • +${FormatUtils.formatDistance(s.legDistanceMeters, distanceUnit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (s.status != StopStatus.PENDING) {
                        TextButton(onClick = { onResetStop(s) }) {
                            Text("RESET")
                        }
                    } else {
                        TextButton(onClick = { onCompleteStop(s) }) {
                            Text("DONE", color = ActionGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
