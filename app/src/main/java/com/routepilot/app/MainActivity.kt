package com.routepilot.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.domain.geocoding.PhotonNominatimGeocoder
import com.routepilot.app.domain.importer.ImportFormat
import com.routepilot.app.domain.importer.StopFileImporter
import com.routepilot.app.ui.navigation.RoutePilotScaffold
import com.routepilot.app.ui.theme.RoutePilotTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var repository: RoutePilotRepository

    @Inject
    lateinit var geocoder: PhotonNominatimGeocoder

    @Inject
    lateinit var fileImporter: StopFileImporter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        if (savedInstanceState == null) {
            handleIncomingSharedIntent(intent)
        }
        setContent {
            val settings by preferencesRepository.settingsFlow.collectAsState(
                initial = com.routepilot.app.data.preferences.UserSettings()
            )
            RoutePilotTheme(themeMode = settings.themeMode) {
                RoutePilotScaffold(
                    startDestination = settings.initialScreen.ifBlank { "home" }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingSharedIntent(intent)
    }

    /**
     * Handles shared locations (`geo:`, `text/plain` Google Maps links) and opened `.csv`/`.kml`/`.gpx`/`.xlsx` files.
     */
    private fun handleIncomingSharedIntent(intent: Intent?) {
        if (intent == null) return
        lifecycleScope.launch {
            val settings = preferencesRepository.settingsFlow.first()
            when (intent.action) {
                Intent.ACTION_SEND -> {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                    if (sharedText.isNotBlank()) {
                        val coords = geocoder.parseCoordinatesFromText(sharedText)
                        if (coords != null) {
                            repository.saveContact(
                                ContactEntity(
                                    name = "Shared Location (${String.format("%.4f", coords.first)}, ${String.format("%.4f", coords.second)})",
                                    address = sharedText.trim(),
                                    country = settings.countryRegion,
                                    countryCode = settings.countryCode,
                                    latitude = coords.first,
                                    longitude = coords.second,
                                    notes = "Shared from external app"
                                )
                            )
                        }
                    }
                }
                Intent.ACTION_VIEW -> {
                    val dataUri = intent.data ?: return@launch
                    if (dataUri.scheme == "geo") {
                        val coords = geocoder.parseCoordinatesFromText(dataUri.toString())
                        if (coords != null) {
                            repository.saveContact(
                                ContactEntity(
                                    name = "Geo Pin (${String.format("%.4f", coords.first)}, ${String.format("%.4f", coords.second)})",
                                    address = dataUri.toString(),
                                    country = settings.countryRegion,
                                    countryCode = settings.countryCode,
                                    latitude = coords.first,
                                    longitude = coords.second
                                )
                            )
                        }
                    } else {
                        val drafts = fileImporter.importFromUri(dataUri, ImportFormat.CSV)
                        if (drafts.isNotEmpty()) {
                            val contacts = drafts.map { d ->
                                ContactEntity(
                                    name = d.name,
                                    address = d.address,
                                    country = settings.countryRegion,
                                    countryCode = settings.countryCode,
                                    latitude = d.latitude,
                                    longitude = d.longitude,
                                    phone = d.phone,
                                    groupName = d.groupName,
                                    notes = d.notes
                                )
                            }
                            repository.saveContactsBatch(contacts)
                        }
                    }
                }
            }
        }
    }
}
