package com.routepilot.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.location.Location
import android.location.LocationManager

object LocationUtils {

    /**
     * Finds the most recent, valid Location fix across all enabled and available providers
     * (GPS, Network, Fused, Passive).
     */
    fun getBestLocation(locationManager: LocationManager?): Location? {
        if (locationManager == null) return null
        var bestLocation: Location? = null
        val providers = runCatching { locationManager.allProviders }.getOrDefault(emptyList())

        for (provider in providers) {
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestLocation == null || loc.time > bestLocation.time) {
                bestLocation = loc
            }
        }
        return bestLocation
    }

    /**
     * Creates an authentic Google Maps-style live location puck marker:
     * - Outer soft pulsating accuracy halo
     * - High-contrast white border ring
     * - Vibrant Google Maps navigation blue (#1A73E8) core
     * - Pinpoint white center highlight
     */
    fun createUserLocationPuckBitmap(sizePx: Int = 124, densityDpi: Int = 480): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            density = if (densityDpi > 0) densityDpi else 480
        }
        val canvas = Canvas(bitmap)
        val center = sizePx / 2f

        // 1. Soft blue outer accuracy glow
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(55, 26, 115, 232)
        }
        canvas.drawCircle(center, center, center * 0.95f, haloPaint)

        // 2. Crisp drop shadow / border
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(45, 0, 0, 0)
        }
        canvas.drawCircle(center, center + 3f, center * 0.65f, shadowPaint)

        // 3. Crisp white boundary ring
        val whiteRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        canvas.drawCircle(center, center, center * 0.62f, whiteRingPaint)

        // 4. Vibrant Navigation Core Blue (#1A73E8)
        val blueCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#1A73E8")
        }
        canvas.drawCircle(center, center, center * 0.46f, blueCorePaint)

        // 5. Pinpoint white specular center
        val centerPinpoint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        canvas.drawCircle(center, center, center * 0.16f, centerPinpoint)

        return bitmap
    }
}
