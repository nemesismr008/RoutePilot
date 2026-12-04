package com.routepilot.app.ui.screens.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.routepilot.app.ui.theme.ActionGreen
import com.routepilot.app.ui.theme.CountryCodeTeal
import com.routepilot.app.ui.theme.NavigateGold
import com.routepilot.app.ui.theme.OptimizeOrange
import com.routepilot.app.ui.theme.PilotBlue

data class HomeActionItem(
    val title: String,
    val icon: ImageVector,
    val iconTint: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onCreateRoute: () -> Unit,
    onAddCurrentLocationStop: () -> Unit,
    onOpenFavoriteStops: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenImportStops: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val context = LocalContext.current

    // Matches Screenshot 1 ("Routin" Home) with "Subscriptions and Credits" omitted per FREE PARITY rule
    val actions = listOf(
        HomeActionItem(
            title = "Create a new route",
            icon = Icons.Outlined.Route,
            iconTint = PilotBlue,
            onClick = onCreateRoute
        ),
        HomeActionItem(
            title = "Add (current location as) stop",
            icon = Icons.Outlined.AddLocationAlt,
            iconTint = PilotBlue,
            onClick = onAddCurrentLocationStop
        ),
        HomeActionItem(
            title = "Favorite stops",
            icon = Icons.Outlined.Star,
            iconTint = NavigateGold,
            onClick = onOpenFavoriteStops
        ),
        HomeActionItem(
            title = "Reports",
            icon = Icons.Outlined.Assessment,
            iconTint = OptimizeOrange,
            onClick = onOpenReports
        ),
        HomeActionItem(
            title = "Import stops",
            icon = Icons.Outlined.FileDownload,
            iconTint = PilotBlue,
            onClick = onOpenImportStops
        ),
        HomeActionItem(
            title = "Send feedback to support team",
            icon = Icons.Outlined.RateReview,
            iconTint = CountryCodeTeal,
            onClick = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:support@routepilot.local?subject=Route%20Pilot%20Feedback")
                }
                runCatching { context.startActivity(intent) }
            }
        ),
        HomeActionItem(
            title = "Backup & Restore",
            icon = Icons.Outlined.Sync,
            iconTint = ActionGreen,
            onClick = onOpenBackupRestore
        ),
        HomeActionItem(
            title = "Settings",
            icon = Icons.Outlined.Settings,
            iconTint = Color(0xFF7986CB),
            onClick = onOpenSettings
        ),
        HomeActionItem(
            title = "Help",
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            iconTint = PilotBlue,
            onClick = onOpenHelp
        ),
        HomeActionItem(
            title = "Share this app",
            icon = Icons.Outlined.Share,
            iconTint = CountryCodeTeal,
            onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Route Pilot — Multi-stop route planner & delivery optimizer for Android"
                    )
                }
                runCatching {
                    context.startActivity(Intent.createChooser(shareIntent, "Share Route Pilot"))
                }
            }
        )
    )

    Scaffold(
        topBar = {
            Surface(shadowElevation = 2.dp) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Route Pilot",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = item.onClick),
                    shape = RoundedCornerShape(6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = item.iconTint,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
