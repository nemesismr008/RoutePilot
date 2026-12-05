package com.routepilot.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.routepilot.app.MainActivity
import com.routepilot.app.R
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.preferences.UserPreferencesRepository
import com.routepilot.app.data.preferences.UserSettings
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.domain.routing.DistanceRoutingEngine
import com.routepilot.app.util.FormatUtils
import com.routepilot.app.util.NavigationHandoff
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LiveRouteForegroundService : LifecycleService(), LocationListener {

    @Inject
    lateinit var repository: RoutePilotRepository

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    private var activeRouteId: Long = -1L
    private var currentRouteData: RouteWithStops? = null
    private var currentStop: StopEntity? = null
    private var cachedSettings: UserSettings = UserSettings()

    private var locationManager: LocationManager? = null
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        val action = intent?.action ?: ACTION_START
        val routeId = intent?.getLongExtra(EXTRA_ROUTE_ID, -1L) ?: -1L

        when (action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                if (routeId > 0L) {
                    activeRouteId = routeId
                    startForegroundWithInitialNotification()
                    loadRouteAndStartTracking(routeId)
                } else {
                    stopSelf()
                }
            }

            ACTION_REFRESH -> {
                if (activeRouteId > 0L) {
                    refreshRouteData(activeRouteId)
                }
            }
        }

        return START_STICKY
    }

    private fun startForegroundWithInitialNotification() {
        val initialNotification = buildNotification(
            title = "Route Pilot Active",
            content = "Acquiring live route and GPS location...",
            subtext = "Live Tracking",
            currentStop = null
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }
    }

    private fun loadRouteAndStartTracking(routeId: Long) {
        lifecycleScope.launch {
            cachedSettings = preferencesRepository.settingsFlow.first()
            preferencesRepository.setActiveLiveRouteId(routeId)

            val data = repository.getRouteWithStops(routeId)
            if (data == null || data.stops.isEmpty()) {
                stopSelf()
                return@launch
            }
            currentRouteData = data
            currentStop = data.orderedStops.firstOrNull { it.status == StopStatus.PENDING }

            updateServiceNotification()
            startLocationUpdates()
            initFloatingOverlay()
        }
    }

    private fun refreshRouteData(routeId: Long) {
        lifecycleScope.launch {
            val data = repository.getRouteWithStops(routeId) ?: return@launch
            currentRouteData = data
            currentStop = data.orderedStops.firstOrNull { it.status == StopStatus.PENDING }
            updateServiceNotification()
            updateOverlayContent()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!cachedSettings.autoMarkStopEnabled) return
        runCatching {
            locationManager?.let { lm ->
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 8000L, 15f, this)
                } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 15000L, 30f, this)
                }
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        val stop = currentStop ?: return
        val distanceMeters = DistanceRoutingEngine.haversineMeters(
            location.latitude,
            location.longitude,
            stop.latitude,
            stop.longitude
        )

        // Check if entered auto-mark radius
        if (cachedSettings.autoMarkStopEnabled && distanceMeters <= cachedSettings.autoMarkRadiusMeters) {
            onArrivedAtStop(stop)
        }
    }

    private fun onArrivedAtStop(stop: StopEntity) {
        lifecycleScope.launch {
            vibrateAlert()
            val nextStop = repository.updateStopStatus(stop.id, StopStatus.COMPLETED)
            currentStop = nextStop
            updateServiceNotification()
            updateOverlayContent()
        }
    }

    private fun vibrateAlert() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(300L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                v?.vibrate(300L)
            }
        }
    }

    private fun updateServiceNotification() {
        val route = currentRouteData?.route
        val stop = currentStop
        val pendingCount = currentRouteData?.stops?.count { it.status == StopStatus.PENDING } ?: 0
        val totalCount = currentRouteData?.stops?.size ?: 0

        val title = route?.name ?: "Route Pilot"
        val content = if (stop != null) {
            "#${stop.orderIndex + 1} ${stop.name} • ${stop.address.take(40)}"
        } else {
            "All $totalCount stops completed! Great job!"
        }
        val subtext = "$pendingCount remaining of $totalCount"

        val notification = buildNotification(title, content, subtext, stop)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        title: String,
        content: String,
        subtext: String,
        currentStop: StopEntity?
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setSubText(subtext)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)

        if (currentStop != null) {
            // Action 1: Navigate Next
            val navIntent = Intent(this, RouteNotificationActionReceiver::class.java).apply {
                action = RouteNotificationActionReceiver.ACTION_NAVIGATE_NEXT
                putExtra(RouteNotificationActionReceiver.EXTRA_LATITUDE, currentStop.latitude)
                putExtra(RouteNotificationActionReceiver.EXTRA_LONGITUDE, currentStop.longitude)
                putExtra(RouteNotificationActionReceiver.EXTRA_STOP_NAME, currentStop.name)
            }
            val navPendingIntent = PendingIntent.getBroadcast(
                this,
                1,
                navIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "NAVIGATE", navPendingIntent)

            // Action 2: Mark Complete
            val completeIntent = Intent(this, RouteNotificationActionReceiver::class.java).apply {
                action = RouteNotificationActionReceiver.ACTION_COMPLETE_STOP
                putExtra(RouteNotificationActionReceiver.EXTRA_ROUTE_ID, activeRouteId)
                putExtra(RouteNotificationActionReceiver.EXTRA_STOP_ID, currentStop.id)
            }
            val completePendingIntent = PendingIntent.getBroadcast(
                this,
                2,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "COMPLETE", completePendingIntent)

            // Action 3: Skip
            val skipIntent = Intent(this, RouteNotificationActionReceiver::class.java).apply {
                action = RouteNotificationActionReceiver.ACTION_SKIP_STOP
                putExtra(RouteNotificationActionReceiver.EXTRA_ROUTE_ID, activeRouteId)
                putExtra(RouteNotificationActionReceiver.EXTRA_STOP_ID, currentStop.id)
            }
            val skipPendingIntent = PendingIntent.getBroadcast(
                this,
                3,
                skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "SKIP", skipPendingIntent)
        }

        // Action 4: Stop Service
        val stopIntent = Intent(this, RouteNotificationActionReceiver::class.java).apply {
            action = RouteNotificationActionReceiver.ACTION_STOP_LIVE_ROUTE
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            4,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "EXIT", stopPendingIntent)

        return builder.build()
    }

    // --- Floating Overlay Button (SYSTEM_ALERT_WINDOW) ---
    private fun initFloatingOverlay() {
        if (!cachedSettings.floatingOverlayEnabled || !Settings.canDrawOverlays(this)) {
            return
        }
        removeFloatingOverlay()

        val wm = windowManager ?: return
        val overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 350
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }

        // Mini pill / circle button
        val miniPill = FrameLayout(this).apply {
            val pillSize = (48 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(pillSize, pillSize)
            setBackgroundColor(Color.parseColor("#1976D2")) // PilotBlue
            elevation = 16f
        }

        val pillText = TextView(this).apply {
            text = "RP"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        miniPill.addView(pillText)

        // Expanded card (initially hidden)
        val expandedCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(24, 20, 24, 20)
            elevation = 20f
            visibility = View.GONE
        }

        val titleTv = TextView(this).apply {
            id = View.generateViewId()
            textSize = 14f
            setTextColor(Color.BLACK)
            text = currentStop?.let { "#${it.orderIndex + 1} ${it.name}" } ?: "Route Completed"
        }
        val addressTv = TextView(this).apply {
            id = View.generateViewId()
            textSize = 12f
            setTextColor(Color.GRAY)
            text = currentStop?.address ?: ""
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 0)
        }

        val navBtn = TextView(this).apply {
            text = "NAV"
            setTextColor(Color.parseColor("#1976D2"))
            textSize = 12f
            setPadding(16, 8, 16, 8)
            setOnClickListener {
                currentStop?.let { s ->
                    NavigationHandoff.launchNavigation(
                        this@LiveRouteForegroundService,
                        s.latitude,
                        s.longitude,
                        s.name,
                        cachedSettings.defaultNavApp
                    )
                }
            }
        }

        val doneBtn = TextView(this).apply {
            text = "DONE"
            setTextColor(Color.parseColor("#388E3C"))
            textSize = 12f
            setPadding(16, 8, 16, 8)
            setOnClickListener {
                currentStop?.let { s -> onArrivedAtStop(s) }
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.GRAY)
            textSize = 14f
            setPadding(16, 8, 16, 8)
            setOnClickListener {
                expandedCard.visibility = View.GONE
                miniPill.visibility = View.VISIBLE
            }
        }

        buttonRow.addView(navBtn)
        buttonRow.addView(doneBtn)
        buttonRow.addView(closeBtn)

        expandedCard.addView(titleTv)
        expandedCard.addView(addressTv)
        expandedCard.addView(buttonRow)

        rootLayout.addView(miniPill)
        rootLayout.addView(expandedCard)

        // Touch drag handling on mini pill
        miniPill.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var isClick = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = overlayParams.x
                        initialY = overlayParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isClick = true
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
                            isClick = false
                        }
                        overlayParams.x = initialX + dx
                        overlayParams.y = initialY + dy
                        wm.updateViewLayout(rootLayout, overlayParams)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (isClick) {
                            miniPill.visibility = View.GONE
                            expandedCard.visibility = View.VISIBLE
                        }
                        return true
                    }
                }
                return false
            }
        })

        runCatching {
            wm.addView(rootLayout, overlayParams)
            overlayView = rootLayout
        }
    }

    private fun updateOverlayContent() {
        val root = overlayView as? LinearLayout ?: return
        val expandedCard = root.getChildAt(1) as? LinearLayout ?: return
        val titleTv = expandedCard.getChildAt(0) as? TextView
        val addressTv = expandedCard.getChildAt(1) as? TextView

        titleTv?.text = currentStop?.let { "#${it.orderIndex + 1} ${it.name}" } ?: "Route Completed"
        addressTv?.text = currentStop?.address ?: ""
    }

    private fun removeFloatingOverlay() {
        overlayView?.let { v ->
            runCatching { windowManager?.removeView(v) }
            overlayView = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Route Pilot Live Navigation",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows active turn-by-turn stop details, completion status, and next destination"
                enableLights(true)
                lightColor = Color.BLUE
                enableVibration(true)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        locationManager?.removeUpdates(this)
        removeFloatingOverlay()
        lifecycleScope.launch {
            preferencesRepository.setActiveLiveRouteId(-1L)
        }
    }

    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    companion object {
        const val NOTIFICATION_ID = 9101
        const val CHANNEL_ID = "route_pilot_live_route_channel"

        const val ACTION_START = "com.routepilot.app.START_LIVE_ROUTE"
        const val ACTION_STOP = "com.routepilot.app.STOP_LIVE_ROUTE"
        const val ACTION_REFRESH = "com.routepilot.app.REFRESH_LIVE_ROUTE"

        const val EXTRA_ROUTE_ID = "extra_route_id"

        fun start(context: Context, routeId: Long) {
            val intent = Intent(context, LiveRouteForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROUTE_ID, routeId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LiveRouteForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
