package com.routepilot.app.ui.screens.stops

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.routepilot.app.domain.importer.ExtractedSheetStop
import com.routepilot.app.domain.importer.ImportFormat
import com.routepilot.app.domain.importer.SheetScanMode
import com.routepilot.app.domain.importer.StopFileImporter
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PilotBlue
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportStopsScreen(
    viewModel: StopEditorViewModel,
    targetRouteId: Long? = null,
    onBack: () -> Unit,
    onImportComplete: (routeId: Long?) -> Unit
) {
    val context = LocalContext.current
    val importMessage by viewModel.importMessage.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val isScanningSheet by viewModel.isScanningSheet.collectAsState()
    val scannedSheetStops by viewModel.scannedSheetStops.collectAsState()
    val sheetScanMeta by viewModel.sheetScanMeta.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(importMessage) {
        importMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearImportMessage()
        }
    }

    var selectedFormat by rememberSaveable { mutableStateOf(ImportFormat.CSV) }
    var createNewRoute by rememberSaveable { mutableStateOf(true) }
    var mergeDuplicates by rememberSaveable { mutableStateOf(true) }
    var activeScanMode by rememberSaveable { mutableStateOf(SheetScanMode.OFFLINE_OCR) }
    var showHowToUseDialog by remember { mutableStateOf(false) }
    var showAiApiKeyDialog by remember { mutableStateOf(false) }
    var showAiInstructionsDialog by remember { mutableStateOf(false) }
    var pastedGoogleMapsText by rememberSaveable { mutableStateOf("") }
    var editingScannedStop by remember { mutableStateOf<ExtractedSheetStop?>(null) }
    var tempCameraFile by remember { mutableStateOf<File?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importStopsFromUri(
                uri = uri,
                format = selectedFormat,
                createNewRouteWithImportedStops = createNewRoute,
                targetRouteId = targetRouteId,
                onImported = { routeId, _ ->
                    onImportComplete(routeId)
                }
            )
        }
    }

    val multiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.scanDeliverySheetImages(
                imageUris = uris,
                mode = activeScanMode,
                mergeDuplicates = mergeDuplicates
            )
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = tempCameraFile
        if (success && file != null) {
            viewModel.scanDeliverySheetImages(
                imageUris = listOf(Uri.fromFile(file)),
                mode = activeScanMode,
                mergeDuplicates = mergeDuplicates
            )
        }
    }

    fun launchSheetCamera() {
        val file = File(context.cacheDir, "delivery_sheet_${System.currentTimeMillis()}.jpg")
        tempCameraFile = file
        val photoUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        cameraLauncher.launch(photoUri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSheetCamera()
        } else {
            Toast.makeText(context, "Camera permission is required to scan delivery sheets", Toast.LENGTH_SHORT).show()
        }
    }

    fun startImageScan(mode: SheetScanMode, useCamera: Boolean) {
        if (mode == SheetScanMode.ONLINE_AI_VISION && settings.geminiApiKey.isBlank()) {
            showAiApiKeyDialog = true
            return
        }
        activeScanMode = mode
        if (useCamera) {
            val hasCam = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCam) {
                launchSheetCamera()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        } else {
            multiImagePickerLauncher.launch("image/*")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = { Text("Import stops") },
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
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Radio Format Selector matching Screenshot 4: KML | GPX | CSV | Excel / Google Maps
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.Center,
                        verticalArrangement = Arrangement.Center
                    ) {
                        listOf(
                            ImportFormat.KML,
                            ImportFormat.GPX,
                            ImportFormat.CSV,
                            ImportFormat.EXCEL
                        ).forEach { format ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { selectedFormat = format }
                                    .padding(horizontal = 6.dp)
                            ) {
                                RadioButton(
                                    selected = selectedFormat == format,
                                    onClick = { selectedFormat = format }
                                )
                                Text(text = format.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { selectedFormat = ImportFormat.GOOGLE_MAPS }
                    ) {
                        RadioButton(
                            selected = selectedFormat == ImportFormat.GOOGLE_MAPS,
                            onClick = { selectedFormat = ImportFormat.GOOGLE_MAPS }
                        )
                        Text(
                            text = ImportFormat.GOOGLE_MAPS.label,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Instruction Card matching Screenshot 4
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val descriptionText = when (selectedFormat) {
                        ImportFormat.CSV ->
                            "You can use a CSV file to import your stops to Route Pilot. " +
                                "A CSV is a semicolon or comma-separated values file, which can be edited using spreadsheet software like Excel. " +
                                "Please send the sample file below to yourself and add your data (latitude and longitude required) to the file and then import. " +
                                "Please do not modify header line and be careful about the required fields."
                        ImportFormat.EXCEL ->
                            "Import stops directly from an Excel spreadsheet (.xlsx or .xls) using columns: Name, Address, Latitude, Longitude, Phone, Group, Notes."
                        ImportFormat.KML ->
                            "Import <Placemark> coordinates and names from a KML or KMZ file exported from Google Earth or Google My Maps."
                        ImportFormat.GPX ->
                            "Import <wpt>, <rtept>, or <trkpt> waypoints from any GPX file."
                        ImportFormat.GOOGLE_MAPS ->
                            "Import starred places exported from Google Takeout (Saved Places.json / KML / CSV) or paste Google Maps share links / coordinates below."
                    }

                    Text(
                        text = descriptionText,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (selectedFormat == ImportFormat.CSV || selectedFormat == ImportFormat.EXCEL) {
                        Text(
                            text = "Share the sample CSV file",
                            style = MaterialTheme.typography.titleSmall,
                            color = PilotBlue,
                            modifier = Modifier.clickable {
                                shareSampleCsvFile(context)
                            }
                        )
                    }

                    if (selectedFormat == ImportFormat.GOOGLE_MAPS) {
                        OutlinedTextField(
                            value = pastedGoogleMapsText,
                            onValueChange = { pastedGoogleMapsText = it },
                            label = { Text("Or paste Google Maps links / coordinates (one per line)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        if (pastedGoogleMapsText.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.importStopsFromRawText(
                                        rawText = pastedGoogleMapsText,
                                        format = ImportFormat.GOOGLE_MAPS,
                                        createNewRouteWithImportedStops = createNewRoute,
                                        targetRouteId = targetRouteId,
                                        onImported = { routeId, _ ->
                                            onImportComplete(routeId)
                                        }
                                    )
                                }
                            ) {
                                Text("IMPORT PASTED GOOGLE MAPS STOPS")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // "How to use?" link matching Screenshot 4
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { showHowToUseDialog = true }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = "How to use",
                    tint = PilotBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "How to use?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PilotBlue
                )
            }

            // Checkbox: "Create a new route with imported stops" (Screenshot 4)
            if (targetRouteId == null || targetRouteId <= 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .clickable { createNewRoute = !createNewRoute },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = createNewRoute,
                        onCheckedChange = { createNewRoute = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Create a new route with imported stops",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            // Primary "SELECT FILE ( CSV )" Button (Screenshot 4)
            Button(
                onClick = {
                    filePickerLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
            ) {
                Text(
                    text = "SELECT FILE ( ${selectedFormat.label.uppercase()} )",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }

            // Quick test button to load the sample CSV stops directly
            TextButton(
                onClick = {
                    viewModel.importStopsFromRawText(
                        rawText = StopFileImporter.SAMPLE_CSV_CONTENT,
                        format = ImportFormat.CSV,
                        createNewRouteWithImportedStops = createNewRoute,
                        targetRouteId = targetRouteId,
                        onImported = { routeId, _ ->
                            onImportComplete(routeId)
                        }
                    )
                }
            ) {
                Text("Load Sample CSV Stops (Central Park & Time Square)")
            }

            HorizontalDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // Shared Merge Duplicate Customers Toggle for Image Scan
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Scan Delivery Sheet Image",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mergeDuplicates = !mergeDuplicates },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Merge duplicate customers",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "Combines same Drop Seq / Name / Location into 1 stop",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = mergeDuplicates,
                            onCheckedChange = { mergeDuplicates = it }
                        )
                    }
                    if (isScanningSheet) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Scanning via ${activeScanMode.label}...",
                            style = MaterialTheme.typography.labelMedium,
                            color = PilotBlue
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // OPTION 1: Offline Smart OCR (100% Free, No Internet, No API Key)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Option 1: Offline Smart OCR",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Surface(
                            color = PilotBlue.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "No Internet Needed",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PilotBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Runs directly on your phone. Extracts English customer names, Lat/Lng coordinates, and time windows without internet or API key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { startImageScan(SheetScanMode.OFFLINE_OCR, useCamera = false) },
                            enabled = !isScanningSheet,
                            colors = ButtonDefaults.buttonColors(containerColor = PilotBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PICK IMAGE(S)", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { startImageScan(SheetScanMode.OFFLINE_OCR, useCamera = true) },
                            enabled = !isScanningSheet,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CAMERA", maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // OPTION 2: Online Public OCR (Keyless Cloud Table OCR)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Option 2: Online Public OCR",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Surface(
                            color = OptimizeOrange.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "No Key Needed • Online",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = OptimizeOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Uses a free public cloud table-OCR service (OCR.space Engine 2) to extract English customer names & coordinates. No API key required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { startImageScan(SheetScanMode.ONLINE_PUBLIC_OCR, useCamera = false) },
                            enabled = !isScanningSheet,
                            colors = ButtonDefaults.buttonColors(containerColor = OptimizeOrange),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ONLINE IMAGE(S)", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { startImageScan(SheetScanMode.ONLINE_PUBLIC_OCR, useCamera = true) },
                            enabled = !isScanningSheet,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CAMERA", maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // OPTION 3: Online AI Vision (Personal Gemini API — Highest Accuracy)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val hasKey = settings.geminiApiKey.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Option 3: Personal Gemini AI",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Surface(
                            color = if (hasKey) ActionGreen.copy(alpha = 0.14f) else OptimizeOrange.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (hasKey) "API Key Ready ✓" else "API Key Needed",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (hasKey) ActionGreen else OptimizeOrange,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Uses Google Gemini AI Vision to read complex tables, mixed English/Arabic sheets, or any company format with near-100% accuracy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Required API Key & Instructions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAiInstructionsDialog = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("How to get API Key?")
                        }

                        TextButton(onClick = { showAiApiKeyDialog = true }) {
                            Text(
                                text = if (hasKey) "Edit API Key" else "Paste API Key",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { startImageScan(SheetScanMode.ONLINE_AI_VISION, useCamera = false) },
                            enabled = !isScanningSheet,
                            colors = ButtonDefaults.buttonColors(containerColor = ActionGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI IMAGE(S)", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { startImageScan(SheetScanMode.ONLINE_AI_VISION, useCamera = true) },
                            enabled = !isScanningSheet,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI CAMERA", maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Step-by-step Instructions Dialog for Online AI Vision API Key
    if (showAiInstructionsDialog) {
        AlertDialog(
            onDismissRequest = { showAiInstructionsDialog = false },
            title = { Text("How to Get Your Free Gemini API Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Online AI Vision uses your own free Google Gemini API key and automatically selects the best available Gemini model for your key:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("1. Tap 'Open Google AI Studio' below and sign in with your Google account.", style = MaterialTheme.typography.bodyMedium)
                    Text("2. Tap 'Create API key' (select any project or create a new one).", style = MaterialTheme.typography.bodyMedium)
                    Text("3. Copy the generated API key.", style = MaterialTheme.typography.bodyMedium)
                    Text("4. Return here, tap 'Paste API Key', paste it, and tap Save.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAiInstructionsDialog = false
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://aistudio.google.com/apikey")
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                ) {
                    Text("OPEN GOOGLE AI STUDIO")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showAiInstructionsDialog = false
                        showAiApiKeyDialog = true
                    }) {
                        Text("PASTE KEY")
                    }
                    TextButton(onClick = { showAiInstructionsDialog = false }) {
                        Text("CLOSE")
                    }
                }
            }
        )
    }

    // Inline Gemini API Key Setup Dialog
    if (showAiApiKeyDialog) {
        var keyInput by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
        AlertDialog(
            onDismissRequest = { showAiApiKeyDialog = false },
            title = { Text("Gemini API Key (Online AI)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste your Google AI Studio Gemini API key below. Your key is stored only on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveGeminiApiKey(keyInput)
                        showAiApiKeyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGreen)
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showAiApiKeyDialog = false
                        showAiInstructionsDialog = true
                    }) {
                        Text("GET KEY GUIDE")
                    }
                    TextButton(onClick = { showAiApiKeyDialog = false }) {
                        Text("CANCEL")
                    }
                }
            }
        )
    }

    if (showHowToUseDialog) {
        AlertDialog(
            onDismissRequest = { showHowToUseDialog = false },
            title = { Text("Sample CSV Format") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Use semicolon (;) or comma (,) separated columns with this exact header:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = StopFileImporter.SAMPLE_CSV_CONTENT.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHowToUseDialog = false }) {
                    Text("GOT IT")
                }
            }
        )
    }

    // Preview & Verify Extracted Delivery Sheet Stops Dialog
    if (scannedSheetStops.isNotEmpty()) {
        val selectedCount = scannedSheetStops.count { it.selected && it.latitude != null && it.longitude != null }
        AlertDialog(
            onDismissRequest = { viewModel.clearScannedSheetStops() },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Extracted Stops (${scannedSheetStops.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    sheetScanMeta?.let { meta ->
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = PilotBlue
                        )
                    }
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(scannedSheetStops, key = { it.id }) { item ->
                        val hasCoords = item.latitude != null && item.longitude != null
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleScannedStopSelection(item.id) }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.selected,
                                    onCheckedChange = { viewModel.toggleScannedStopSelection(item.id) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (item.dropSeq.isNotBlank()) {
                                            Surface(
                                                color = PilotBlue,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "#${item.dropSeq}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (item.mergedCount > 1) {
                                            Surface(
                                                color = OptimizeOrange.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "Merged ×${item.mergedCount}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = OptimizeOrange,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (hasCoords) {
                                        Text(
                                            text = "${String.format(java.util.Locale.US, "%.5f", item.latitude)}, ${String.format(java.util.Locale.US, "%.5f", item.longitude)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ActionGreen
                                        )
                                    } else {
                                        Text(
                                            text = item.address.ifBlank { "Missing coordinates — tap Edit to add" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }

                                    if (!item.timeWindowStart.isNullOrBlank() && !item.timeWindowEnd.isNullOrBlank()) {
                                        Text(
                                            text = "Window: ${item.timeWindowStart} – ${item.timeWindowEnd}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (item.orderNo.isNotBlank()) {
                                        Text(
                                            text = "Orders: ${item.orderNo}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { editingScannedStop = item }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit extracted stop",
                                        modifier = Modifier.size(18.dp)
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
                        viewModel.importScannedSheetStops(
                            createNewRouteWithImportedStops = createNewRoute,
                            targetRouteId = targetRouteId,
                            onImported = { routeId, _ ->
                                onImportComplete(routeId)
                            }
                        )
                    },
                    enabled = selectedCount > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = ActionGreen)
                ) {
                    Text("IMPORT ($selectedCount)")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearScannedSheetStops() }) {
                    Text("CANCEL")
                }
            }
        )
    }

    // Inline Edit Dialog for a scanned stop
    editingScannedStop?.let { target ->
        var nameInput by remember(target.id) { mutableStateOf(target.name) }
        var addressInput by remember(target.id) { mutableStateOf(target.address) }
        var latInput by remember(target.id) { mutableStateOf(target.latitude?.toString().orEmpty()) }
        var lngInput by remember(target.id) { mutableStateOf(target.longitude?.toString().orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingScannedStop = null },
            title = { Text("Edit Extracted Stop") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Customer Name (English)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        label = { Text("Address (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latInput,
                            onValueChange = { latInput = it },
                            label = { Text("Latitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngInput,
                            onValueChange = { lngInput = it },
                            label = { Text("Longitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateScannedStop(
                        stopId = target.id,
                        newName = nameInput,
                        newAddress = addressInput,
                        newLat = latInput.trim().toDoubleOrNull(),
                        newLng = lngInput.trim().toDoubleOrNull()
                    )
                    editingScannedStop = null
                }) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingScannedStop = null }) {
                    Text("CANCEL")
                }
            }
        )
    }
}

private fun shareSampleCsvFile(context: android.content.Context) {
    runCatching {
        val sampleFile = File(context.cacheDir, "sample_stops.csv")
        sampleFile.writeText(StopFileImporter.SAMPLE_CSV_CONTENT)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            sampleFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Route Pilot Sample Stops CSV")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share sample CSV file"))
    }
}
