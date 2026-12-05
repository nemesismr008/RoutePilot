package com.routepilot.app.ui.screens.pod

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PilotBlue
import com.routepilot.app.ui.theme.SkipRed
import com.routepilot.app.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProofOfDeliveryScreen(
    routeId: Long,
    stopId: Long,
    repository: RoutePilotRepository,
    onBack: () -> Unit,
    onCompletePod: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stop by remember { mutableStateOf<StopEntity?>(null) }
    var recipientName by remember { mutableStateOf("") }
    var collectedAmountText by remember { mutableStateOf("") }
    var deliveryNotes by remember { mutableStateOf("") }
    var capturedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var tempPhotoFile by remember { mutableStateOf<File?>(null) }

    // Signature path points
    val signaturePoints = remember { mutableStateListOf<List<Offset>>() }
    var currentPath by remember { mutableStateOf<List<Offset>>(emptyList()) }

    LaunchedEffect(stopId) {
        val s = repository.getStopById(stopId)
        stop = s
        if (s != null) {
            recipientName = s.recipientName
            collectedAmountText = if (s.actualCollectedAmount > 0) {
                s.actualCollectedAmount.toString()
            } else if (s.plannedCollectionAmount > 0) {
                s.plannedCollectionAmount.toString()
            } else {
                ""
            }
            deliveryNotes = s.notes
            if (capturedPhotoUri == null && s.photoUrisJson.isNotBlank() && s.photoUrisJson != "[]") {
                val firstUri = s.photoUrisJson
                    .removePrefix("[")
                    .removeSuffix("]")
                    .split(",")
                    .firstOrNull()
                    ?.trim()
                    ?.removeSurrounding("\"")
                if (!firstUri.isNullOrBlank()) {
                    runCatching { capturedPhotoUri = Uri.parse(firstUri) }
                }
            }
        }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = tempPhotoFile
        if (success && file != null) {
            scope.launch {
                compressPodPhotoInPlace(file)
                capturedPhotoUri = Uri.fromFile(file)
            }
        }
    }

    fun launchCameraCapture() {
        val file = File(context.filesDir, "pod_photo_${System.currentTimeMillis()}.jpg")
        tempPhotoFile = file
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
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Camera permission is required to capture delivery photo", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Proof of Delivery",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stop Header Info
            stop?.let { s ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "#${s.orderIndex + 1} • ${s.name}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (s.address.isNotBlank()) {
                            Text(
                                text = s.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (s.formattedPlacement.isNotBlank()) {
                            Surface(
                                color = OptimizeOrange.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "Parcel Location: ${s.formattedPlacement}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OptimizeOrange,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (s.plannedCollectionAmount > 0) {
                            Text(
                                text = "Planned Collection: ${FormatUtils.formatCurrency(s.plannedCollectionAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PilotBlue
                            )
                        }
                    }
                }
            }

            // Recipient & Amount Inputs
            OutlinedTextField(
                value = recipientName,
                onValueChange = { recipientName = it },
                label = { Text("Recipient Name / Received By") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = collectedAmountText,
                onValueChange = { collectedAmountText = it },
                label = { Text("Actual Amount Collected") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Camera Photo Capture with Thumbnail Preview
            Text("Delivery Photo Proof", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (capturedPhotoUri != null) "Photo attached ✓" else "No photo taken",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (capturedPhotoUri != null) FontWeight.Bold else FontWeight.Normal,
                                color = if (capturedPhotoUri != null) ActionGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (capturedPhotoUri != null) {
                                Text(
                                    text = "Saved locally for records & reports",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PilotBlue)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (capturedPhotoUri != null) "Retake" else "Take Photo")
                        }
                    }

                    capturedPhotoUri?.path?.let { path ->
                        val previewBitmap by produceState<Bitmap?>(initialValue = null, key1 = path) {
                            value = decodeSampledBitmap(path, reqWidth = 800, reqHeight = 600)
                        }
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Delivery proof photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            }

            // Recipient Signature Pad
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Recipient Signature", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (signaturePoints.isNotEmpty() || currentPath.isNotEmpty()) {
                    TextButton(onClick = {
                        signaturePoints.clear()
                        currentPath = emptyList()
                    }) {
                        Text("Clear", color = Color.Red, fontSize = 12.sp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentPath = listOf(offset)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPath = currentPath + change.position
                            },
                            onDragEnd = {
                                if (currentPath.isNotEmpty()) {
                                    signaturePoints.add(currentPath)
                                    currentPath = emptyList()
                                }
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    for (path in signaturePoints) {
                        for (i in 0 until path.size - 1) {
                            drawLine(
                                color = Color.Black,
                                start = path[i],
                                end = path[i + 1],
                                strokeWidth = 4f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    for (i in 0 until currentPath.size - 1) {
                        drawLine(
                            color = Color.Black,
                            start = currentPath[i],
                            end = currentPath[i + 1],
                            strokeWidth = 4f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                if (signaturePoints.isEmpty() && currentPath.isEmpty()) {
                    Text(
                        text = "Sign here with finger",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.LightGray,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // Quick Delivery Note Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Handed to customer", "Left at door", "Left at reception", "No answer").forEach { preset ->
                    AssistChip(
                        onClick = {
                            deliveryNotes = if (deliveryNotes.isBlank()) preset else "$deliveryNotes; $preset"
                        },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Notes / Delivery comments
            OutlinedTextField(
                value = deliveryNotes,
                onValueChange = { deliveryNotes = it },
                label = { Text("Delivery Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Button(
                onClick = {
                    val s = stop
                    if (s != null) {
                        scope.launch {
                            val signaturePath = saveSignatureBitmap(context, signaturePoints)
                            val amount = collectedAmountText.toDoubleOrNull() ?: s.plannedCollectionAmount
                            val photosJson = capturedPhotoUri?.let { "[\"$it\"]" } ?: s.photoUrisJson

                            repository.updateStopStatus(
                                stopId = s.id,
                                status = StopStatus.COMPLETED,
                                actualCollectedAmount = amount,
                                notes = deliveryNotes,
                                photoUrisJson = photosJson,
                                signatureUri = signaturePath,
                                recipientName = recipientName
                            )
                            onCompletePod()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ActionGreen),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("CONFIRM DELIVERY", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val s = stop
                    if (s != null) {
                        scope.launch {
                            repository.updateStopStatus(
                                stopId = s.id,
                                status = StopStatus.SKIPPED,
                                notes = deliveryNotes,
                                failureReason = deliveryNotes.ifBlank { "Delivery skipped / recipient unavailable" }
                            )
                            onCompletePod()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SkipRed)
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = SkipRed)
                Spacer(modifier = Modifier.width(8.dp))
                Text("MARK AS FAILED / SKIPPED", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private suspend fun saveSignatureBitmap(
    context: Context,
    signaturePoints: List<List<Offset>>
): String? = withContext(Dispatchers.IO) {
    if (signaturePoints.isEmpty()) return@withContext null
    runCatching {
        val width = 600
        val height = 300
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val paint = Paint().apply {
            color = android.graphics.Color.BLACK
            strokeWidth = 6f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }

        for (path in signaturePoints) {
            val p = Path()
            path.firstOrNull()?.let { first ->
                p.moveTo(first.x, first.y)
                for (i in 1 until path.size) {
                    p.lineTo(path[i].x, path[i].y)
                }
                canvas.drawPath(p, paint)
            }
        }

        val file = File(context.filesDir, "sig_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file.absolutePath
    }.getOrNull()
}

private suspend fun compressPodPhotoInPlace(
    file: File,
    maxDimension: Int = 1280,
    jpegQuality: Int = 82
) = withContext(Dispatchers.IO) {
    runCatching {
        if (!file.exists()) return@withContext
        val decoded = decodeSampledBitmap(file.absolutePath, maxDimension, maxDimension) ?: return@withContext
        val scale = minOf(
            1f,
            maxDimension.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
        )
        val finalBitmap = if (scale < 0.99f) {
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        FileOutputStream(file).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        }
        finalBitmap.recycle()
    }
}

private suspend fun decodeSampledBitmap(
    path: String,
    reqWidth: Int,
    reqHeight: Int
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var inSampleSize = 1
        while (bounds.outHeight / (inSampleSize * 2) >= reqHeight &&
            bounds.outWidth / (inSampleSize * 2) >= reqWidth
        ) {
            inSampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()
}
