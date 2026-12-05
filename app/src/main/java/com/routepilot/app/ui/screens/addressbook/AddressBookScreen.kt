package com.routepilot.app.ui.screens.addressbook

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.ui.components.MapLibreRouteView
import com.routepilot.app.ui.theme.AddStopGreen
import com.routepilot.app.ui.theme.LightDivider
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PendingYellow
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.util.MessagingHandoff
import com.routepilot.app.util.NavigationHandoff

private val PALETTE_COLORS = listOf(
    "#2196F3", // Blue
    "#4CAF50", // Green
    "#FF9800", // Orange
    "#E91E63", // Pink
    "#9C27B0", // Purple
    "#00BCD4", // Cyan
    "#F44336"  // Red
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressBookScreen(
    viewModel: AddressBookViewModel,
    onBack: (() -> Unit)? = null,
    onNavigateToRoute: ((routeId: Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val contacts by viewModel.filteredContacts.collectAsState()
    val allRoutes by viewModel.allRoutes.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchByName by viewModel.searchByName.collectAsState()
    val searchByAddress by viewModel.searchByAddress.collectAsState()
    val searchByPhone by viewModel.searchByPhone.collectAsState()
    val favoritesOnly by viewModel.favoritesOnly.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val isMapView by viewModel.isMapView.collectAsState()
    val showCreateEditDialog by viewModel.showCreateEditDialog.collectAsState()
    val editingContact by viewModel.editingContact.collectAsState()
    val showAddToRouteDialog by viewModel.showAddToRouteDialog.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var showColorMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }

    // Voice recognition launcher
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.setSearchQuery(spoken)
            }
        }
    }

    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUserMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Address Book (${contacts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        // Map / List toggle
                        IconButton(onClick = { viewModel.toggleMapView() }) {
                            Icon(
                                imageVector = if (isMapView) Icons.AutoMirrored.Filled.List else Icons.Default.Map,
                                contentDescription = if (isMapView) "List View" else "Map View",
                                tint = PilotBlue
                            )
                        }

                        // Color dot filter
                        Box {
                            IconButton(onClick = { showColorMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.ColorLens,
                                    contentDescription = "Filter by Color",
                                    tint = PilotBlue
                                )
                            }
                            DropdownMenu(
                                expanded = showColorMenu,
                                onDismissRequest = { showColorMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Colors") },
                                    onClick = {
                                        viewModel.setSelectedColorHex(null)
                                        showColorMenu = false
                                    }
                                )
                                HorizontalDivider()
                                PALETTE_COLORS.forEach { hex ->
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                            )
                                        },
                                        text = { Text(hex) },
                                        onClick = {
                                            viewModel.setSelectedColorHex(hex)
                                            showColorMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Filter settings gear
                        IconButton(onClick = { showFilterMenu = !showFilterMenu }) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Filter Settings",
                                tint = if (showFilterMenu) PilotBlue else MaterialTheme.colorScheme.onSurfaceVariant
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
            FloatingActionButton(
                onClick = { viewModel.openCreateContactDialog() },
                containerColor = AddStopGreen,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create a new contact")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Bar & Filter Options
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    // Search Input
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Filter stops") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                )
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say contact name or address...")
                                            }
                                            voiceLauncher.launch(intent)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice Search", tint = PilotBlue)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp)
                    )

                    // Secondary filter row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Per-field search checkboxes
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterCheckbox(
                                label = "Name",
                                checked = searchByName,
                                onCheckedChange = { viewModel.toggleSearchByName() }
                            )
                            FilterCheckbox(
                                label = "Address",
                                checked = searchByAddress,
                                onCheckedChange = { viewModel.toggleSearchByAddress() }
                            )
                            FilterCheckbox(
                                label = "Phone",
                                checked = searchByPhone,
                                onCheckedChange = { viewModel.toggleSearchByPhone() }
                            )
                        }

                        // Favorites & Sort icons
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.toggleFavoritesOnly() }) {
                                Icon(
                                    imageVector = if (favoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "Favorite Filter",
                                    tint = if (favoritesOnly) PendingYellow else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort",
                                        tint = PilotBlue
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    ContactSortOrder.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = { Text(sort.label) },
                                            trailingIcon = {
                                                if (sortOrder == sort) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = PilotBlue)
                                                }
                                            },
                                            onClick = {
                                                viewModel.setSortOrder(sort)
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Multi-selection Action Bar (visible when items selected)
                    AnimatedVisibility(visible = selectedIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PilotBlue.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = selectedIds.size == contacts.size && contacts.isNotEmpty(),
                                    onCheckedChange = { checked ->
                                        if (checked) viewModel.selectAll() else viewModel.clearSelection()
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = PilotBlue)
                                )
                                Text(
                                    text = "${selectedIds.size} selected",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row {
                                Button(
                                    onClick = { viewModel.openAddToRouteDialog() },
                                    colors = ButtonDefaults.buttonColors(containerColor = PilotBlue),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = ButtonDefaults.ContentPadding
                                ) {
                                    Text("Add to Route", fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(onClick = { viewModel.deleteSelectedContacts() }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Selected", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }

            // Main Content Area: Map View or Contact List
            if (isMapView) {
                // Map View displaying pins for each contact
                val contactStops = remember(contacts) {
                    contacts.mapIndexed { idx, c ->
                        StopEntity(
                            id = c.id,
                            routeId = 0L,
                            orderIndex = idx,
                            displayCode = idx + 1,
                            name = c.name,
                            address = c.address,
                            latitude = c.latitude,
                            longitude = c.longitude,
                            phone = c.phone,
                            pinColorHex = c.colorHex,
                            notes = c.notes
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    MapLibreRouteView(
                        modifier = Modifier.fillMaxSize(),
                        stops = contactStops,
                        onStopMarkerClick = { clickedStop ->
                            val c = contacts.firstOrNull { it.id == clickedStop.id }
                            if (c != null) {
                                viewModel.toggleContactSelection(c.id)
                            }
                        }
                    )
                }
            } else {
                // Contact Cards List
                if (contacts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (searchQuery.isNotBlank()) "No contacts match search" else "No contacts in Address Book",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap + to add a contact or import from CSV",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = 6.dp,
                            bottom = 80.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(contacts, key = { it.id }) { contact ->
                            ContactCard(
                                contact = contact,
                                isSelected = selectedIds.contains(contact.id),
                                onSelectToggle = { viewModel.toggleContactSelection(contact.id) },
                                onFavoriteToggle = { viewModel.toggleFavorite(contact.id, contact.isFavorite) },
                                onNavigate = {
                                    NavigationHandoff.launchNavigation(
                                        context = context,
                                        latitude = contact.latitude,
                                        longitude = contact.longitude,
                                        label = contact.name,
                                        navApp = settings.defaultNavApp
                                    )
                                },
                                onCall = {
                                    MessagingHandoff.makePhoneCall(context, contact.phone)
                                },
                                onEdit = { viewModel.openEditContactDialog(contact) },
                                onDelete = { viewModel.deleteContact(contact) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Contact Dialog
    if (showCreateEditDialog) {
        CreateEditContactDialog(
            initialContact = editingContact,
            defaultCountryRegion = settings.countryRegion,
            defaultCountryCode = settings.countryCode,
            onDismiss = { viewModel.dismissCreateEditDialog() },
            onSave = { saved -> viewModel.saveContact(saved) }
        )
    }

    // Add To Route Dialog
    if (showAddToRouteDialog) {
        AddToRouteDialog(
            routes = allRoutes,
            selectedCount = selectedIds.size,
            onDismiss = { viewModel.dismissAddToRouteDialog() },
            onAddToExistingRoute = { routeId ->
                viewModel.addSelectedToExistingRoute(routeId)
                onNavigateToRoute?.invoke(routeId)
            },
            onCreateNewRoute = { name ->
                viewModel.createNewRouteFromSelected(name)
            }
        )
    }
}

@Composable
private fun FilterCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable { onCheckedChange(!checked) }
            .padding(end = 6.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(24.dp),
            colors = CheckboxDefaults.colors(checkedColor = PilotBlue)
        )
        Spacer(modifier = Modifier.width(2.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
    }
}

@Composable
private fun ContactCard(
    contact: ContactEntity,
    isSelected: Boolean,
    onSelectToggle: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onNavigate: () -> Unit,
    onCall: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val color = runCatching { Color(android.graphics.Color.parseColor(contact.colorHex)) }.getOrDefault(PilotBlue)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectToggle() },
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) PilotBlue.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onSelectToggle() },
                colors = CheckboxDefaults.colors(checkedColor = PilotBlue)
            )

            // Color Indicator Dot
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Contact Info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                // Name
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Address
                if (contact.address.isNotBlank()) {
                    Text(
                        text = contact.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Phone & Notes
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (contact.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onCall() }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "Call",
                                tint = PilotBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = contact.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = PilotBlue,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (contact.groupName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .background(PilotBlue.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = contact.groupName,
                                fontSize = 10.sp,
                                color = PilotBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Action Buttons matching Screenshot 3
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Star (Favorite)
                IconButton(
                    onClick = onFavoriteToggle,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (contact.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (contact.isFavorite) PendingYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Navigate (➤)
                IconButton(
                    onClick = onNavigate,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "Navigate",
                        tint = PilotBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Edit (✎)
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Country Code Badge (e.g. SA)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = contact.countryCode.ifBlank { "SA" },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Overflow menu (⋮)
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Call") },
                            leadingIcon = { Icon(Icons.Default.Call, contentDescription = null) },
                            onClick = {
                                onCall()
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                onEdit()
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) },
                            onClick = {
                                onDelete()
                                showMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateEditContactDialog(
    initialContact: ContactEntity?,
    defaultCountryRegion: String,
    defaultCountryCode: String,
    onDismiss: () -> Unit,
    onSave: (ContactEntity) -> Unit
) {
    var name by remember { mutableStateOf(initialContact?.name ?: "") }
    var address by remember { mutableStateOf(initialContact?.address ?: "") }
    var phone by remember { mutableStateOf(initialContact?.phone ?: "") }
    var email by remember { mutableStateOf(initialContact?.email ?: "") }
    var groupName by remember { mutableStateOf(initialContact?.groupName ?: "") }
    var notes by remember { mutableStateOf(initialContact?.notes ?: "") }
    var latitude by remember { mutableStateOf(initialContact?.latitude?.toString() ?: "24.7136") }
    var longitude by remember { mutableStateOf(initialContact?.longitude?.toString() ?: "46.6753") }
    var selectedColor by remember { mutableStateOf(initialContact?.colorHex ?: "#2196F3") }
    var isFavorite by remember { mutableStateOf(initialContact?.isFavorite ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialContact == null) "New Contact / Stop" else "Edit Contact")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name / Stop Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group / Tag (e.g. Zone A, VIP)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Gate Code") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Color Selector
                Text("Pin Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PALETTE_COLORS.forEach { hex ->
                        val isCurrent = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .clickable { selectedColor = hex }
                                .then(
                                    if (isCurrent) Modifier.border(2.dp, Color.Black, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val lat = latitude.toDoubleOrNull() ?: 24.7136
                    val lng = longitude.toDoubleOrNull() ?: 46.6753
                    val contact = (initialContact ?: ContactEntity(
                        name = name.trim(),
                        latitude = lat,
                        longitude = lng,
                        country = defaultCountryRegion,
                        countryCode = defaultCountryCode
                    )).copy(
                        name = name.trim(),
                        address = address.trim(),
                        latitude = lat,
                        longitude = lng,
                        phone = phone.trim(),
                        email = email.trim(),
                        groupName = groupName.trim(),
                        notes = notes.trim(),
                        colorHex = selectedColor,
                        isFavorite = isFavorite
                    )
                    onSave(contact)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AddToRouteDialog(
    routes: List<com.routepilot.app.data.local.entity.RouteEntity>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onAddToExistingRoute: (Long) -> Unit,
    onCreateNewRoute: (String) -> Unit
) {
    var modeNewRoute by remember { mutableStateOf(routes.isEmpty()) }
    var newRouteName by remember { mutableStateOf("") }
    var selectedRouteId by remember { mutableLongStateOf(routes.firstOrNull()?.id ?: -1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add $selectedCount stop(s) to route")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (routes.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { modeNewRoute = false }
                    ) {
                        RadioButton(
                            selected = !modeNewRoute,
                            onClick = { modeNewRoute = false },
                            colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = PilotBlue)
                        )
                        Text("Add to existing route", fontWeight = FontWeight.SemiBold)
                    }

                    if (!modeNewRoute) {
                        Column(modifier = Modifier.padding(start = 28.dp, bottom = 8.dp)) {
                            routes.forEach { route ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedRouteId = route.id }
                                        .padding(vertical = 4.dp)
                                ) {
                                    RadioButton(
                                        selected = selectedRouteId == route.id,
                                        onClick = { selectedRouteId = route.id },
                                        colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = PilotBlue)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(route.name, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { modeNewRoute = true }
                ) {
                    RadioButton(
                        selected = modeNewRoute,
                        onClick = { modeNewRoute = true },
                        colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = PilotBlue)
                    )
                    Text("Create a new route", fontWeight = FontWeight.SemiBold)
                }

                if (modeNewRoute) {
                    OutlinedTextField(
                        value = newRouteName,
                        onValueChange = { newRouteName = it },
                        label = { Text("Route Name (optional)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, top = 4.dp),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (modeNewRoute) {
                        onCreateNewRoute(newRouteName)
                    } else if (selectedRouteId > 0L) {
                        onAddToExistingRoute(selectedRouteId)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
