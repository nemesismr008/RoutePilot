package com.routepilot.app.ui.screens.help

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.routepilot.app.ui.theme.PilotBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text("Help & Driver Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
            HelpCard(
                icon = Icons.AutoMirrored.Filled.AltRoute,
                title = "1. Route Optimization & TSP",
                description = "Route Pilot runs a local 2-Opt and Or-Opt optimization engine. You can choose starting points (My Location, Fixed Address, First Stop) and ending points (Auto Best End, Back to Start). Supports up to 300 stops in seconds with instant Undo."
            )

            HelpCard(
                icon = Icons.Default.CloudDownload,
                title = "2. Stop Entry & Multi-format Import",
                description = "Add stops via address geocoding, street + building number, map long-press, camera barcode/QR scanner, or import files in CSV (Name;Address;Latitude;Longitude;Phone;Group;Notes), KML, GPX, or Excel formats."
            )

            HelpCard(
                icon = Icons.Default.Navigation,
                title = "3. Navigation App Handoff",
                description = "Seamlessly launch turn-by-turn navigation in Google Maps, Waze, Yandex, or HERE WeGo. When completing a stop, Route Pilot immediately prompts you with navigation to the next stop."
            )

            HelpCard(
                icon = Icons.Default.GpsFixed,
                title = "4. Live Route & Auto-Mark",
                description = "Start Live GPS Tracking from the route menu. Route Pilot tracks your vehicle location in the background and automatically marks stops as completed when you arrive within your configured radius (default 80 meters)."
            )

            HelpCard(
                icon = Icons.Default.CameraAlt,
                title = "5. Proof of Delivery (POD)",
                description = "Attach package delivery photos, collect recipient finger signatures directly on screen, and log cash collection amounts into immutable visit history records."
            )

            HelpCard(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = "6. Customer Messaging",
                description = "Send pre-formatted notification templates ('On my way', 'Arrived') with dynamic tokens ({name}, {address}, {eta}) via WhatsApp, WhatsApp Business, Telegram, or SMS."
            )

            HelpCard(
                icon = Icons.Default.Speed,
                title = "7. Free & Unlimited Parity",
                description = "Route Pilot is completely free, offline-first, and contains zero ads, zero paywalls, zero login gates, and zero credit limits."
            )
        }
    }
}

@Composable
private fun HelpCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = PilotBlue, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
