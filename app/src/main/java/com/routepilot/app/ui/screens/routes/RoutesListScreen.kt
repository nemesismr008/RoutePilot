package com.routepilot.app.ui.screens.routes

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.model.TravelMode
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.util.FormatUtils
import java.util.concurrent.TimeUnit

private enum class RouteArchiveFilter(val label: String) {
    ACTIVE("Active"),
    ARCHIVED("Archived"),
    ALL("All")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutesListScreen(
    viewModel: RoutesViewModel,
    onOpenRouteDetail: (Long) -> Unit,
    onCreateNewRoute: () -> Unit,
    onEditRoute: (Long) -> Unit
) {
    val context = LocalContext.current
    val routesWithStops by viewModel.allRoutesWithStops.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var archiveFilter by rememberSaveable { mutableStateOf(RouteArchiveFilter.ACTIVE) }
    var showFilterBar by rememberSaveable { mutableStateOf(false) }
    var showTopOverflowMenu by remember { mutableStateOf(false) }
    var duplicateTargetRoute by remember { mutableStateOf<RouteWithStops?>(null) }

    val filteredRoutes = remember(routesWithStops, searchQuery, archiveFilter) {
        routesWithStops.filter { item ->
            val matchesArchive = when (archiveFilter) {
                RouteArchiveFilter.ACTIVE -> !item.route.isArchived
                RouteArchiveFilter.ARCHIVED -> item.route.isArchived
                RouteArchiveFilter.ALL -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                item.route.name.contains(searchQuery, ignoreCase = true) ||
                item.route.countryRegion.contains(searchQuery, ignoreCase = true) ||
                item.stops.any {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                        it.address.contains(searchQuery, ignoreCase = true)
                }
            matchesArchive && matchesSearch
        }
    }

    val totalFilteredDistance = remember(filteredRoutes) {
        filteredRoutes.sumOf { it.route.plannedDistanceMeters }
    }
    val totalFilteredStops = remember(filteredRoutes) {
        filteredRoutes.sumOf { it.stops.size }
    }

    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Routes (${filteredRoutes.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val summaryText = buildString {
                                    appendLine("Route Pilot — Routes Summary (${filteredRoutes.size})")
                                    filteredRoutes.forEach { r ->
                                        val dateStr = FormatUtils.formatDate(
                                            r.route.dateMillis,
                                            settings.dateFormatPattern
                                        )
                                        val distStr = FormatUtils.formatDistance(
                                            r.route.plannedDistanceMeters,
                                            settings.distanceUnit
                                        )
                                        appendLine("• ${r.route.name} ($dateStr ${r.route.startTime}) — ${r.stops.size} stops, $distStr")
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, summaryText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share routes"))
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share routes",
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
        floatingActionButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = PilotBlue,
                    shadowElevation = 3.dp,
                    modifier = Modifier.clickable(onClick = onCreateNewRoute)
                ) {
                    Text(
                        text = "Create a new route",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                FloatingActionButton(
                    onClick = onCreateNewRoute,
                    containerColor = PilotBlue,
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Create a new route"
                    )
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
            // Search & Filter Bar matching Screenshot 8
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter routes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = { showFilterBar = !showFilterBar }) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filter options",
                                tint = if (archiveFilter != RouteArchiveFilter.ACTIVE) PilotBlue else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box {
                            IconButton(onClick = { showTopOverflowMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More route options"
                                )
                            }
                            DropdownMenu(
                                expanded = showTopOverflowMenu,
                                onDismissRequest = { showTopOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Show Active Routes") },
                                    onClick = {
                                        archiveFilter = RouteArchiveFilter.ACTIVE
                                        showTopOverflowMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Show Archived Routes") },
                                    onClick = {
                                        archiveFilter = RouteArchiveFilter.ARCHIVED
                                        showTopOverflowMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Show All Routes") },
                                    onClick = {
                                        archiveFilter = RouteArchiveFilter.ALL
                                        showTopOverflowMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Summary header with stop count and total distance
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredRoutes.size} routes • $totalFilteredStops total stops",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total: ${FormatUtils.formatDistance(totalFilteredDistance, settings.distanceUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PilotBlue
                        )
                    }

                    if (showFilterBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RouteArchiveFilter.entries.forEach { mode ->
                                FilterChip(
                                    selected = archiveFilter == mode,
                                    onClick = { archiveFilter = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredRoutes.isEmpty()) {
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
                        Icon(
                            imageVector = Icons.Outlined.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) "No routes match \"$searchQuery\"" else "No routes yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap the + button below to create a new route or import stops from CSV/KML/GPX/Excel.",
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
                    items(filteredRoutes, key = { it.route.id }) { item ->
                        RouteCardItem(
                            item = item,
                            datePattern = settings.dateFormatPattern,
                            distanceUnit = settings.distanceUnit,
                            onClick = { onOpenRouteDetail(item.route.id) },
                            onEdit = { onEditRoute(item.route.id) },
                            onDuplicate = { duplicateTargetRoute = item },
                            onToggleArchive = {
                                viewModel.toggleArchiveRoute(item.route.id, !item.route.isArchived)
                            },
                            onRecalculate = {
                                viewModel.recalculateRouteDistances(item.route.id)
                            },
                            onDelete = {
                                viewModel.deleteRoute(item.route.id)
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(76.dp))
                    }
                }
            }
        }
    }

    duplicateTargetRoute?.let { target ->
        DuplicateRouteDialog(
            source = target,
            datePattern = settings.dateFormatPattern,
            onDismiss = { duplicateTargetRoute = null },
            onConfirm = { newName, dateMillis, recurring, count ->
                viewModel.duplicateRoute(
                    sourceRouteId = target.route.id,
                    newNamePrefix = newName,
                    targetDateMillis = dateMillis,
                    recurringPattern = recurring,
                    occurrences = count
                )
                duplicateTargetRoute = null
            }
        )
    }
}

@Composable
private fun RouteCardItem(
    item: RouteWithStops,
    datePattern: String,
    distanceUnit: com.routepilot.app.data.model.DistanceUnit,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleArchive: () -> Unit,
    onRecalculate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val route = item.route

    val modeIcon = when (route.travelMode) {
        TravelMode.CAR -> Icons.Default.DirectionsCar
        TravelMode.BICYCLE -> Icons.AutoMirrored.Outlined.DirectionsBike
        TravelMode.MOTORCYCLE -> Icons.Default.TwoWheeler
        TravelMode.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = route.travelMode.label,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = route.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${FormatUtils.formatDate(route.dateMillis, datePattern)} ${route.startTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (route.plannedDistanceMeters > 0.0) {
                        Text(
                            text = "• ${FormatUtils.formatDistance(route.plannedDistanceMeters, distanceUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PilotBlue
                        )
                    }
                    if (route.isArchived) {
                        Text(
                            text = "• ARCHIVED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Green circular stop count badge matching Screenshot 8
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ActionGreen),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.stops.size.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                Text(
                    text = route.countryRegion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            var showDeleteConfirmDialog by remember { mutableStateOf(false) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Direct prominent Delete / Remove button
                IconButton(
                    onClick = { showDeleteConfirmDialog = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Route",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Route menu",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Route Options") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate / Recurring Copy") },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Recalculate Distances") },
                            onClick = {
                                menuExpanded = false
                                onRecalculate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (route.isArchived) "Unarchive" else "Archive") },
                            onClick = {
                                menuExpanded = false
                                onToggleArchive()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Route", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                showDeleteConfirmDialog = true
                            }
                        )
                    }
                }
            }

            if (showDeleteConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = false },
                    title = { Text("Delete Route") },
                    text = {
                        Text("Are you sure you want to delete '${route.name}' and all its ${item.stops.size} stops? This action cannot be undone.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showDeleteConfirmDialog = false
                                onDelete()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("DELETE")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmDialog = false }) {
                            Text("CANCEL")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DuplicateRouteDialog(
    source: RouteWithStops,
    datePattern: String,
    onDismiss: () -> Unit,
    onConfirm: (newName: String, targetDateMillis: Long, recurringPattern: String, occurrences: Int) -> Unit
) {
    var routeName by remember { mutableStateOf("${source.route.name} (Copy)") }
    var daysAhead by remember { mutableIntStateOf(1) }
    var recurringPattern by remember { mutableStateOf("NONE") }
    var occurrences by remember { mutableIntStateOf(1) }

    val targetDateMillis = remember(daysAhead) {
        System.currentTimeMillis() + TimeUnit.DAYS.toMillis(daysAhead.toLong())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Duplicate Route") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = routeName,
                    onValueChange = { routeName = it },
                    label = { Text("New Route Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Target Date: ${FormatUtils.formatDate(targetDateMillis, datePattern)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Today", 1 to "+1d", 7 to "+7d", 30 to "+30d").forEach { (offset, label) ->
                        FilterChip(
                            selected = daysAhead == offset,
                            onClick = { daysAhead = offset },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = "Recurring Schedule",
                    style = MaterialTheme.typography.labelLarge
                )
                listOf(
                    "NONE" to "Single copy",
                    "DAILY" to "Daily recurring",
                    "WEEKLY" to "Weekly recurring",
                    "MONTHLY" to "Monthly recurring"
                ).forEach { (code, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                recurringPattern = code
                                if (code == "NONE") occurrences = 1 else if (occurrences < 2) occurrences = 3
                            }
                    ) {
                        RadioButton(
                            selected = recurringPattern == code,
                            onClick = {
                                recurringPattern = code
                                if (code == "NONE") occurrences = 1 else if (occurrences < 2) occurrences = 3
                            }
                        )
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (recurringPattern != "NONE") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Copies:", style = MaterialTheme.typography.bodyMedium)
                        listOf(2, 3, 5, 7).forEach { count ->
                            FilterChip(
                                selected = occurrences == count,
                                onClick = { occurrences = count },
                                label = { Text("$count") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        routeName,
                        targetDateMillis,
                        recurringPattern,
                        if (recurringPattern == "NONE") 1 else occurrences
                    )
                }
            ) {
                Text("DUPLICATE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        }
    )
}
