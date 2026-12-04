package com.routepilot.app.ui.screens.routes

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.model.RouteEndpointMode
import com.routepilot.app.data.model.TravelMode
import com.routepilot.app.ui.theme.OptionHighlightYellow
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.ui.theme.PilotBlueDark
import com.routepilot.app.util.FormatUtils
import com.routepilot.app.util.SupportedCountries

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditRouteScreen(
    viewModel: RoutesViewModel,
    editRouteId: Long? = null,
    onBack: () -> Unit,
    onRouteSaved: (Long) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val existingRouteFlow = remember(editRouteId) {
        if (editRouteId != null && editRouteId > 0L) viewModel.observeRoute(editRouteId) else null
    }
    val existingRouteWithStops by (existingRouteFlow?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) })

    var initialized by rememberSaveable { mutableStateOf(false) }
    var routeName by rememberSaveable { mutableStateOf("") }
    var dateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var countryRegion by rememberSaveable { mutableStateOf(settings.countryRegion) }
    var countryCode by rememberSaveable { mutableStateOf(settings.countryCode) }
    var startMode by rememberSaveable { mutableStateOf(RouteEndpointMode.MY_LOCATION) }
    var startAddress by rememberSaveable { mutableStateOf("My Location") }
    var endMode by rememberSaveable { mutableStateOf(RouteEndpointMode.AUTO_SELECT) }
    var endAddress by rememberSaveable { mutableStateOf("Auto Select") }
    var startTime by rememberSaveable { mutableStateOf("08:00") }
    var timeWindowEnabled by rememberSaveable { mutableStateOf(settings.timeWindowConstraintDefault) }
    var travelMode by rememberSaveable { mutableStateOf(TravelMode.CAR) }
    var useFerry by rememberSaveable { mutableStateOf(true) }
    var useTolls by rememberSaveable { mutableStateOf(true) }
    var useHighways by rememberSaveable { mutableStateOf(true) }
    var allowUTurn by rememberSaveable { mutableStateOf(true) }
    var optionsExpanded by rememberSaveable { mutableStateOf(true) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCountryDialog by remember { mutableStateOf(false) }
    var showStartLocationDialog by remember { mutableStateOf(false) }
    var showEndLocationDialog by remember { mutableStateOf(false) }
    var showTimeWindowHelpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(existingRouteWithStops, settings) {
        if (!initialized) {
            val r = existingRouteWithStops?.route
            if (r != null) {
                routeName = r.name
                dateMillis = r.dateMillis
                countryRegion = r.countryRegion
                countryCode = r.countryCode
                startMode = r.startMode
                startAddress = r.startAddress
                endMode = r.endMode
                endAddress = r.endAddress
                startTime = r.startTime
                timeWindowEnabled = r.timeWindowConstraintEnabled
                travelMode = r.travelMode
                useFerry = r.useFerry
                useTolls = r.useTolls
                useHighways = r.useHighways
                allowUTurn = r.allowUTurn
                initialized = true
            } else if (editRouteId == null || editRouteId <= 0L) {
                countryRegion = settings.countryRegion
                countryCode = settings.countryCode
                timeWindowEnabled = settings.timeWindowConstraintDefault
                initialized = true
            }
        }
    }

    val defaultDateTitle = FormatUtils.formatDate(dateMillis, settings.dateFormatPattern)

    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = if (editRouteId != null && editRouteId > 0L) "Edit route" else "Create a new route"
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        val base = existingRouteWithStops?.route ?: RouteEntity(
                            name = "",
                            dateMillis = dateMillis
                        )
                        val entity = base.copy(
                            name = routeName.trim().ifBlank { defaultDateTitle },
                            dateMillis = dateMillis,
                            countryRegion = countryRegion,
                            countryCode = countryCode,
                            startMode = startMode,
                            startAddress = startAddress,
                            endMode = endMode,
                            endAddress = endAddress,
                            backToStart = endMode == RouteEndpointMode.BACK_TO_START,
                            startTime = startTime.ifBlank { "08:00" },
                            timeWindowConstraintEnabled = timeWindowEnabled,
                            travelMode = travelMode,
                            useFerry = useFerry,
                            useTolls = useTolls,
                            useHighways = useHighways,
                            allowUTurn = allowUTurn
                        )
                        viewModel.saveRoute(entity, onRouteSaved)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .height(48.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                ) {
                    Text(
                        text = if (editRouteId != null && editRouteId > 0L) "SAVE" else "CREATE",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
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
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Main Route Info Card (Screenshot 2)
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Route Name", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = routeName,
                        onValueChange = { routeName = it },
                        placeholder = { Text(defaultDateTitle) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(0.45f)) {
                            Text("Date", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            SelectorBox(
                                text = defaultDateTitle,
                                showArrow = false,
                                onClick = { showDatePicker = true }
                            )
                        }
                        Column(modifier = Modifier.weight(0.55f)) {
                            Text("Country / Region", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            SelectorBox(
                                text = countryRegion,
                                showArrow = true,
                                onClick = { showCountryDialog = true }
                            )
                        }
                    }

                    Text("Route start location", style = MaterialTheme.typography.labelLarge)
                    SelectorBox(
                        text = startAddress,
                        showArrow = true,
                        onClick = { showStartLocationDialog = true }
                    )

                    Text("Route end location", style = MaterialTheme.typography.labelLarge)
                    SelectorBox(
                        text = endAddress,
                        showArrow = true,
                        onClick = { showEndLocationDialog = true }
                    )
                }
            }

            // Options Card (Screenshot 2 — completely ungated, no subscription banner!)
            Card(
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { optionsExpanded = !optionsExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Options",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Icon(
                            imageVector = if (optionsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle options"
                        )
                    }

                    if (optionsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(OptionHighlightYellow)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(0.45f)) {
                                    Text(
                                        text = "Start time",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.Black
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = startTime,
                                            onValueChange = { startTime = it },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(0.55f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Time window constraint",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.Black
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                            contentDescription = "Time window info",
                                            tint = PilotBlue,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { showTimeWindowHelpDialog = true }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .clickable { timeWindowEnabled = !timeWindowEnabled }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            Checkbox(
                                                checked = timeWindowEnabled,
                                                onCheckedChange = { timeWindowEnabled = it }
                                            )
                                            Text(
                                                text = "Enable",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Mode (${travelMode.label})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.Black
                            )

                            // 4-Way Travel Mode Selector (Car, Bicycle, Motorcycle, Walking)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, PilotBlue, RoundedCornerShape(6.dp))
                                    .background(Color.White)
                            ) {
                                TravelMode.entries.forEach { mode ->
                                    val selected = travelMode == mode
                                    val icon = when (mode) {
                                        TravelMode.CAR -> Icons.Default.DirectionsCar
                                        TravelMode.BICYCLE -> Icons.AutoMirrored.Outlined.DirectionsBike
                                        TravelMode.MOTORCYCLE -> Icons.Default.TwoWheeler
                                        TravelMode.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(if (selected) PilotBlue else Color.White)
                                            .clickable { travelMode = mode }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = mode.label,
                                            tint = if (selected) Color.White else Color.Black,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            // 2x2 Grid of Routing Checkboxes (Screenshot 2)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OptionCheckboxCard(
                                    label = "Use ferry",
                                    checked = useFerry,
                                    onCheckedChange = { useFerry = it },
                                    modifier = Modifier.weight(1f)
                                )
                                OptionCheckboxCard(
                                    label = "Use tolls",
                                    checked = useTolls,
                                    onCheckedChange = { useTolls = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OptionCheckboxCard(
                                    label = "Use highways",
                                    checked = useHighways,
                                    onCheckedChange = { useHighways = it },
                                    modifier = Modifier.weight(1f)
                                )
                                OptionCheckboxCard(
                                    label = "Allow U-turn",
                                    checked = allowUTurn,
                                    onCheckedChange = { allowUTurn = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showCountryDialog) {
        AlertDialog(
            onDismissRequest = { showCountryDialog = false },
            title = { Text("Select Country / Region") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    SupportedCountries.forEach { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    countryRegion = country.name
                                    countryCode = country.code
                                    showCountryDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = countryCode == country.code,
                                onClick = {
                                    countryRegion = country.name
                                    countryCode = country.code
                                    showCountryDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${country.name} (${country.code})")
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

    if (showStartLocationDialog) {
        EndpointSelectorDialog(
            title = "Route start location",
            options = listOf(
                RouteEndpointMode.MY_LOCATION to "My Location",
                RouteEndpointMode.EXISTING_STOP to "First Stop in Route",
                RouteEndpointMode.FIXED_ADDRESS to "Custom Fixed Start Address"
            ),
            currentMode = startMode,
            currentCustomAddress = startAddress,
            onDismiss = { showStartLocationDialog = false },
            onSelect = { mode, label ->
                startMode = mode
                startAddress = label
                showStartLocationDialog = false
            }
        )
    }

    if (showEndLocationDialog) {
        EndpointSelectorDialog(
            title = "Route end location",
            options = listOf(
                RouteEndpointMode.AUTO_SELECT to "Auto Select (Best End)",
                RouteEndpointMode.BACK_TO_START to "Back to the starting stop (Round Trip)",
                RouteEndpointMode.EXISTING_STOP to "Last Stop in Route",
                RouteEndpointMode.FIXED_ADDRESS to "Custom Fixed End Address"
            ),
            currentMode = endMode,
            currentCustomAddress = endAddress,
            onDismiss = { showEndLocationDialog = false },
            onSelect = { mode, label ->
                endMode = mode
                endAddress = label
                showEndLocationDialog = false
            }
        )
    }

    if (showTimeWindowHelpDialog) {
        AlertDialog(
            onDismissRequest = { showTimeWindowHelpDialog = false },
            title = { Text("Time Window Constraint") },
            text = {
                Text(
                    "When enabled, the Route Pilot optimizer schedules stops within their earliest/latest arrival time windows and prioritizes time-constrained deliveries."
                )
            },
            confirmButton = {
                TextButton(onClick = { showTimeWindowHelpDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun SelectorBox(
    text: String,
    showArrow: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = PilotBlueDark
            )
            if (showArrow) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OptionCheckboxCard(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(4.dp),
        color = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Black
            )
        }
    }
}

@Composable
private fun EndpointSelectorDialog(
    title: String,
    options: List<Pair<RouteEndpointMode, String>>,
    currentMode: RouteEndpointMode,
    currentCustomAddress: String,
    onDismiss: () -> Unit,
    onSelect: (RouteEndpointMode, String) -> Unit
) {
    var selectedMode by remember { mutableStateOf(currentMode) }
    var customAddress by remember {
        mutableStateOf(if (currentMode == RouteEndpointMode.FIXED_ADDRESS) currentCustomAddress else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMode = mode }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode }
                        )
                        Text(label)
                    }
                }
                if (selectedMode == RouteEndpointMode.FIXED_ADDRESS) {
                    OutlinedTextField(
                        value = customAddress,
                        onValueChange = { customAddress = it },
                        label = { Text("Enter Address or Lat,Lng") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val label = if (selectedMode == RouteEndpointMode.FIXED_ADDRESS) {
                        customAddress.ifBlank { "Fixed Address" }
                    } else {
                        options.firstOrNull { it.first == selectedMode }?.second ?: selectedMode.label
                    }
                    onSelect(selectedMode, label)
                }
            ) {
                Text("SELECT")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        }
    )
}
