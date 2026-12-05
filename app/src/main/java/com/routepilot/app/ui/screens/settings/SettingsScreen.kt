package com.routepilot.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.routepilot.app.BuildConfig
import com.routepilot.app.R
import com.routepilot.app.data.model.DefaultNavApp
import com.routepilot.app.data.model.DistanceUnit
import com.routepilot.app.ui.theme.AppThemeMode
import com.routepilot.app.ui.theme.PilotBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onNavigateToBackupRestore: () -> Unit,
    onNavigateToTemplates: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showDistanceDialog by remember { mutableStateOf(false) }
    var showNavAppDialog by remember { mutableStateOf(false) }
    var showOsrmDialog by remember { mutableStateOf(false) }
    var showGeminiKeyDialog by remember { mutableStateOf(false) }
    var aboutTapCount by remember { mutableIntStateOf(0) }
    var lastAboutTapMillis by remember { mutableLongStateOf(0L) }
    var showCreatorCreditDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text("Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // General Group
            SettingsSectionHeader("General")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    SettingsTile(
                        icon = Icons.Default.DarkMode,
                        title = "App Theme",
                        subtitle = settings.themeMode.label,
                        onClick = { showThemeDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsTile(
                        icon = Icons.Default.Speed,
                        title = "Distance Unit",
                        subtitle = "${settings.distanceUnit.label} (${settings.distanceUnit.shortLabel})",
                        onClick = { showDistanceDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsTile(
                        icon = Icons.Default.Navigation,
                        title = "Default Navigation App",
                        subtitle = settings.defaultNavApp.label,
                        onClick = { showNavAppDialog = true }
                    )
                }
            }

            // Route & Optimization Group
            SettingsSectionHeader("Route & Stop Rules")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    SettingsSwitchTile(
                        title = "Time Window Constraints by Default",
                        subtitle = "Prioritize stops with urgent delivery time windows",
                        checked = settings.timeWindowConstraintDefault,
                        onCheckedChange = { viewModel.updateTimeWindowDefault(it) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchTile(
                        title = "Hide Optimize Button",
                        subtitle = "Disable one-touch optimization on detail screen",
                        checked = settings.hideOptimizeButton,
                        onCheckedChange = { viewModel.updateHideOptimize(it) }
                    )
                }
            }

            // Automation & Live Route
            SettingsSectionHeader("Live Route & Automation")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    SettingsSwitchTile(
                        title = "Auto-Mark Stop on Arrival",
                        subtitle = "Automatically complete stop when inside radius",
                        checked = settings.autoMarkStopEnabled,
                        onCheckedChange = { viewModel.updateAutoMark(it) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Auto-Mark Radius: ${settings.autoMarkRadiusMeters} meters",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = settings.autoMarkRadiusMeters.toFloat(),
                        onValueChange = { viewModel.updateAutoMarkRadius(it.toInt()) },
                        valueRange = 20f..300f,
                        steps = 13,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    SettingsSwitchTile(
                        title = "Floating Info Overlay",
                        subtitle = "Show draggable mini button over other apps during live route",
                        checked = settings.floatingOverlayEnabled,
                        onCheckedChange = { viewModel.updateFloatingOverlay(it) }
                    )
                }
            }

            // Routing & AI Scanner
            SettingsSectionHeader("Routing & AI Scanner")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    SettingsTile(
                        icon = Icons.AutoMirrored.Filled.AltRoute,
                        title = "OSRM Routing Base URL",
                        subtitle = settings.osrmBaseUrl,
                        onClick = { showOsrmDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsTile(
                        icon = Icons.Default.Public,
                        title = "Delivery Sheet AI Scanner (Optional)",
                        subtitle = if (settings.geminiApiKey.isBlank()) {
                            "Offline Smart OCR active • Tap to add Gemini API key"
                        } else {
                            "Hybrid AI Vision + Offline OCR active (Key configured)"
                        },
                        onClick = { showGeminiKeyDialog = true }
                    )
                }
            }

            // Data & Communication
            SettingsSectionHeader("Data & Templates")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    SettingsTile(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Message Templates",
                        subtitle = "SMS, WhatsApp, and Telegram dispatch templates",
                        onClick = onNavigateToTemplates
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsTile(
                        icon = Icons.Default.Backup,
                        title = "Backup & Restore Database",
                        subtitle = "Export or import full database snapshot (JSON)",
                        onClick = onNavigateToBackupRestore
                    )
                }
            }

            // About
            SettingsSectionHeader("About")
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                SettingsTile(
                    icon = Icons.Default.Info,
                    title = "Route Pilot Build",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} (Clean-Room Rebuild) • Free Parity",
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastAboutTapMillis > 2500L) {
                            aboutTapCount = 1
                        } else {
                            aboutTapCount += 1
                        }
                        lastAboutTapMillis = now
                        if (aboutTapCount >= 7) {
                            aboutTapCount = 0
                            showCreatorCreditDialog = true
                        }
                    }
                )
            }
        }
    }

    // Theme Selection Dialog
    if (showThemeDialog) {
        RadioSelectionDialog(
            title = "Choose App Theme",
            options = AppThemeMode.entries.map { it.label },
            selectedIndex = AppThemeMode.entries.indexOf(settings.themeMode),
            onDismiss = { showThemeDialog = false },
            onSelect = { idx ->
                viewModel.updateThemeMode(AppThemeMode.entries[idx])
                showThemeDialog = false
            }
        )
    }

    // Distance Unit Dialog
    if (showDistanceDialog) {
        RadioSelectionDialog(
            title = "Choose Distance Unit",
            options = DistanceUnit.entries.map { "${it.label} (${it.shortLabel})" },
            selectedIndex = DistanceUnit.entries.indexOf(settings.distanceUnit),
            onDismiss = { showDistanceDialog = false },
            onSelect = { idx ->
                viewModel.updateDistanceUnit(DistanceUnit.entries[idx])
                showDistanceDialog = false
            }
        )
    }

    // Nav App Dialog
    if (showNavAppDialog) {
        RadioSelectionDialog(
            title = "Choose Default Navigation App",
            options = DefaultNavApp.entries.map { it.label },
            selectedIndex = DefaultNavApp.entries.indexOf(settings.defaultNavApp),
            onDismiss = { showNavAppDialog = false },
            onSelect = { idx ->
                viewModel.updateDefaultNavApp(DefaultNavApp.entries[idx])
                showNavAppDialog = false
            }
        )
    }

    // OSRM Base URL Dialog
    if (showOsrmDialog) {
        var urlInput by remember { mutableStateOf(settings.osrmBaseUrl) }
        AlertDialog(
            onDismissRequest = { showOsrmDialog = false },
            title = { Text("OSRM Server URL") },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateOsrmUrl(urlInput)
                    showOsrmDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOsrmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Optional Gemini AI Vision Key Dialog for Delivery Sheet Image Import
    if (showGeminiKeyDialog) {
        var keyInput by remember { mutableStateOf(settings.geminiApiKey) }
        AlertDialog(
            onDismissRequest = { showGeminiKeyDialog = false },
            title = { Text("Delivery Sheet AI Scanner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Optional: Paste a Gemini API key for AI Vision table extraction on any company's layout. Leave blank to use 100% free Offline Smart OCR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateGeminiApiKey(keyInput)
                    showGeminiKeyDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (settings.geminiApiKey.isNotBlank()) {
                        TextButton(onClick = {
                            viewModel.updateGeminiApiKey("")
                            showGeminiKeyDialog = false
                        }) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showGeminiKeyDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    // Hidden Easter Egg Credit Card (triggered by 7 taps on Route Pilot Build)
    if (showCreatorCreditDialog) {
        CreatorCreditDialog(
            onDismiss = { showCreatorCreditDialog = false },
            onOpenFacebook = {
                val fbIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.facebook.com/jn.jamal.khan/")
                )
                runCatching { context.startActivity(fbIntent) }
            }
        )
    }
}

@Composable
private fun CreatorCreditDialog(
    onDismiss: () -> Unit,
    onOpenFacebook: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Gradient header banner + overlapping circular profile photo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        PilotBlue,
                                        Color(0xFF0D47A1)
                                    )
                                )
                            )
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Image(
                        painter = painterResource(id = R.drawable.creator_jamal),
                        contentDescription = "Md Jamal Uddin",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .border(3.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Md Jamal Uddin",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Verified Creator",
                        tint = PilotBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    color = PilotBlue.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Route Pilot • App Creator",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PilotBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sleek Facebook tag pill (hides full URL, opens profile on tap)
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .clickable(onClick = onOpenFacebook),
                    color = Color(0xFF1877F2),
                    shape = RoundedCornerShape(50.dp),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "f",
                                color = Color(0xFF1877F2),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                        Text(
                            text = "Facebook • @jn.jamal.khan",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "Close",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = PilotBlue,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun SettingsTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = PilotBlue)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun SettingsSwitchTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = PilotBlue)
        )
    }
}

@Composable
private fun RadioSelectionDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { idx, option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(idx) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedIndex == idx,
                            onClick = { onSelect(idx) },
                            colors = RadioButtonDefaults.colors(selectedColor = PilotBlue)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(option, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
