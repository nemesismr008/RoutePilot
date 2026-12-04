package com.routepilot.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.util.NavigationHandoff
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class RouteNotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: RoutePilotRepository

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val stopId = intent.getLongExtra(EXTRA_STOP_ID, -1L)
        val routeId = intent.getLongExtra(EXTRA_ROUTE_ID, -1L)

        when (action) {
            ACTION_COMPLETE_STOP -> {
                if (stopId > 0L) {
                    receiverScope.launch {
                        val nextStop = repository.updateStopStatus(stopId, StopStatus.COMPLETED)
                        // Signal service to refresh
                        val updateIntent = Intent(context, LiveRouteForegroundService::class.java).apply {
                            this.action = LiveRouteForegroundService.ACTION_REFRESH
                            putExtra(EXTRA_ROUTE_ID, routeId)
                        }
                        runCatching { context.startService(updateIntent) }

                        // Offer navigation to next stop if available
                        if (nextStop != null) {
                            val settings = preferencesRepository.settingsFlow.first()
                            NavigationHandoff.launchNavigation(
                                context = context,
                                latitude = nextStop.latitude,
                                longitude = nextStop.longitude,
                                label = nextStop.name,
                                navApp = settings.defaultNavApp
                            )
                        }
                    }
                }
            }

            ACTION_SKIP_STOP -> {
                if (stopId > 0L) {
                    receiverScope.launch {
                        repository.updateStopStatus(stopId, StopStatus.SKIPPED)
                        val updateIntent = Intent(context, LiveRouteForegroundService::class.java).apply {
                            this.action = LiveRouteForegroundService.ACTION_REFRESH
                            putExtra(EXTRA_ROUTE_ID, routeId)
                        }
                        runCatching { context.startService(updateIntent) }
                    }
                }
            }

            ACTION_NAVIGATE_NEXT -> {
                val lat = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
                val lng = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)
                val name = intent.getStringExtra(EXTRA_STOP_NAME) ?: "Destination"
                if (lat != 0.0 && lng != 0.0) {
                    receiverScope.launch {
                        val settings = preferencesRepository.settingsFlow.first()
                        NavigationHandoff.launchNavigation(
                            context = context,
                            latitude = lat,
                            longitude = lng,
                            label = name,
                            navApp = settings.defaultNavApp
                        )
                    }
                }
            }

            ACTION_STOP_LIVE_ROUTE -> {
                val stopServiceIntent = Intent(context, LiveRouteForegroundService::class.java).apply {
                    this.action = LiveRouteForegroundService.ACTION_STOP
                }
                context.startService(stopServiceIntent)
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE_STOP = "com.routepilot.app.ACTION_COMPLETE_STOP"
        const val ACTION_SKIP_STOP = "com.routepilot.app.ACTION_SKIP_STOP"
        const val ACTION_NAVIGATE_NEXT = "com.routepilot.app.ACTION_NAVIGATE_NEXT"
        const val ACTION_STOP_LIVE_ROUTE = "com.routepilot.app.ACTION_STOP_LIVE_ROUTE"

        const val EXTRA_ROUTE_ID = "extra_route_id"
        const val EXTRA_STOP_ID = "extra_stop_id"
        const val EXTRA_STOP_NAME = "extra_stop_name"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
    }
}
