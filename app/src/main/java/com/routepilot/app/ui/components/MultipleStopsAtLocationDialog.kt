package com.routepilot.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus

/**
 * Dedicated modal dialog displayed when the user taps a '#' pointer on the map,
 * matching Routin's "(N) MULTIPLE STOPS AT THE SAME LOCATION" dialog (Screenshot media_1794892928375_5c790494.jpg).
 */
@Composable
fun MultipleStopsAtLocationDialog(
    stops: List<StopEntity>,
    onDismiss: () -> Unit,
    onNavigateStop: (StopEntity) -> Unit,
    onCompleteStop: (StopEntity) -> Unit,
    onSkipStop: (StopEntity) -> Unit,
    onOpenAttachment: (StopEntity) -> Unit,
    onEditStop: (StopEntity) -> Unit,
    onDeleteStop: ((StopEntity) -> Unit)? = null,
    onResetStop: ((StopEntity) -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: "(N) MULTIPLE STOPS AT THE SAME LOCATION"
                Text(
                    text = "(${stops.size}) MULTIPLE STOPS AT THE SAME LOCATION",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center
                    ),
                    color = Color.Black,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                )

                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 1.dp)

                // List of stops at this coordinate
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(stops, key = { it.id }) { stop ->
                        MultipleStopItemCard(
                            stop = stop,
                            onNavigateStop = { onNavigateStop(stop) },
                            onCompleteStop = { onCompleteStop(stop) },
                            onSkipStop = { onSkipStop(stop) },
                            onOpenAttachment = { onOpenAttachment(stop) },
                            onEditStop = { onEditStop(stop) },
                            onDeleteStop = onDeleteStop?.let { { it(stop) } },
                            onResetStop = onResetStop?.let { { it(stop) } }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 1.dp)

                // Close button
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "CLOSE",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun MultipleStopItemCard(
    stop: StopEntity,
    onNavigateStop: () -> Unit,
    onCompleteStop: () -> Unit,
    onSkipStop: () -> Unit,
    onOpenAttachment: () -> Unit,
    onEditStop: () -> Unit,
    onDeleteStop: (() -> Unit)? = null,
    onResetStop: (() -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 4.dp, start = 12.dp, end = 12.dp)
        ) {
            // Sequence Number & Customer Name
            Text(
                text = "${stop.orderIndex + 1}) ${stop.name}",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = Color.Black
            )

            // Middle Info Row: Status Dot, Service Duration, ID Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status Color Indicator Dot
                val statusDotColor = when (stop.status) {
                    StopStatus.COMPLETED -> Color(0xFF43A047) // Green
                    StopStatus.SKIPPED -> Color(0xFFE53935)   // Red
                    StopStatus.PENDING -> Color(0xFF1E88E5)   // Vibrant Blue
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(color = statusDotColor, shape = CircleShape)
                )

                Spacer(modifier = Modifier.weight(1f))

                // Service duration: stopwatch icon + duration in minutes
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Service duration",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${stop.serviceDurationMinutes.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black
                )

                Spacer(modifier = Modifier.width(10.dp))

                // Stop ID badge pill: "ID <number>"
                val displayId = if (stop.displayCode > 0) stop.displayCode else stop.id
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFF1F3F4),
                    border = BorderStroke(0.5.dp, Color(0xFFDCDCDC))
                ) {
                    Text(
                        text = "ID $displayId",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 0.8.dp)

            // Action Icons Row: Paperclip, Red X, Green Check, Yellow Nav Arrow, 3-dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Attachments & Notes (Paperclip)
                IconButton(onClick = onOpenAttachment, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Attachments & Notes",
                        tint = Color(0xFF616161),
                        modifier = Modifier.size(22.dp)
                    )
                }

                // 2. Skip Stop (Red X)
                IconButton(onClick = onSkipStop, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Skip Stop",
                        tint = Color(0xFFE53935),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // 3. Mark Complete (Green Checkmark)
                IconButton(onClick = onCompleteStop, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Mark Complete",
                        tint = Color(0xFF43A047),
                        modifier = Modifier.size(26.dp)
                    )
                }

                // 4. Start Navigation (Yellow / Gold Arrow)
                IconButton(onClick = onNavigateStop, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "Navigate to Stop",
                        tint = Color(0xFFFBC02D),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // 5. More Options (Three Vertical Dots)
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More Options",
                            tint = Color(0xFF616161),
                            modifier = Modifier.size(22.dp)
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
                        if (onResetStop != null) {
                            DropdownMenuItem(
                                text = { Text("Reset to Pending") },
                                onClick = {
                                    menuExpanded = false
                                    onResetStop()
                                }
                            )
                        }
                        if (onDeleteStop != null) {
                            DropdownMenuItem(
                                text = { Text("Delete Stop", color = Color.Red) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteStop()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
