package com.routepilot.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.routepilot.app.data.model.DefaultNavApp

object NavigationHandoff {

    fun launchNavigation(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String = "",
        navApp: DefaultNavApp = DefaultNavApp.GOOGLE_MAPS
    ) {
        val encodedLabel = Uri.encode(label)
        val success = when (navApp) {
            DefaultNavApp.GOOGLE_MAPS -> launchGoogleMaps(context, latitude, longitude, encodedLabel)
            DefaultNavApp.WAZE -> launchWaze(context, latitude, longitude)
            DefaultNavApp.YANDEX -> launchYandex(context, latitude, longitude)
            DefaultNavApp.HERE_WEGO -> launchHereWeGo(context, latitude, longitude)
            DefaultNavApp.GENERIC_GEO -> launchGenericGeo(context, latitude, longitude, encodedLabel)
        }

        if (!success && navApp != DefaultNavApp.GENERIC_GEO) {
            // Fallback to generic geo intent
            if (!launchGenericGeo(context, latitude, longitude, encodedLabel)) {
                // Fallback to web browser Google Maps
                launchWebGoogleMaps(context, latitude, longitude)
            }
        }
    }

    private fun launchGoogleMaps(
        context: Context,
        lat: Double,
        lng: Double,
        encodedLabel: String
    ): Boolean {
        return runCatching {
            // Turn-by-turn navigation intent
            val gmmIntentUri = Uri.parse("google.navigation:q=$lat,$lng&mode=d")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mapIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapIntent)
                true
            } else {
                // Secondary format: geo uri with package
                val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
                val altIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                    setPackage("com.google.android.apps.maps")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(altIntent)
                true
            }
        }.getOrElse { false }
    }

    private fun launchWaze(context: Context, lat: Double, lng: Double): Boolean {
        return runCatching {
            val wazeUri = Uri.parse("waze://?ll=$lat,$lng&navigate=yes")
            val intent = Intent(Intent.ACTION_VIEW, wazeUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse { false }
    }

    private fun launchYandex(context: Context, lat: Double, lng: Double): Boolean {
        return runCatching {
            val yandexUri = Uri.parse("yandexnavi://build_route_on_map?lat_to=$lat&lon_to=$lng")
            val intent = Intent(Intent.ACTION_VIEW, yandexUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                // Try Yandex Maps URI
                val yandexMapsUri = Uri.parse("yandexmaps://maps.yandex.ru/?rtext=~$lat,$lng&rtt=auto")
                val alt = Intent(Intent.ACTION_VIEW, yandexMapsUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(alt)
                true
            }
        }.getOrElse { false }
    }

    private fun launchHereWeGo(context: Context, lat: Double, lng: Double): Boolean {
        return runCatching {
            val hereUri = Uri.parse("here-route://$lat,$lng")
            val intent = Intent(Intent.ACTION_VIEW, hereUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse { false }
    }

    private fun launchGenericGeo(
        context: Context,
        lat: Double,
        lng: Double,
        encodedLabel: String
    ): Boolean {
        return runCatching {
            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Navigate to destination").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrElse { false }
    }

    private fun launchWebGoogleMaps(context: Context, lat: Double, lng: Double): Boolean {
        return runCatching {
            val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
            val intent = Intent(Intent.ACTION_VIEW, webUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(context, "No navigation or browser app found", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
