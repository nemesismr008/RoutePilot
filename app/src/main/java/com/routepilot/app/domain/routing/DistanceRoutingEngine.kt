package com.routepilot.app.domain.routing

import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.model.TravelMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class LegCalculationResult(
    val updatedStops: List<StopEntity>,
    val totalPlannedDistanceMeters: Double,
    val totalCompletedDistanceMeters: Double,
    val totalPlannedDurationSeconds: Long,
    val streetPolylineJson: String? = null
)

@Singleton
class DistanceRoutingEngine @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        /**
         * Computes haversine great-circle distance in meters between two WGS84 coordinates.
         */
        fun haversineMeters(
            lat1: Double,
            lon1: Double,
            lat2: Double,
            lon2: Double
        ): Double {
            val earthRadius = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadius * c
        }
    }

    /**
     * Estimates road distance in meters using a circuity factor adjusted by road avoidance flags.
     */
    fun estimateRoadDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        route: RouteEntity
    ): Double {
        val straight = haversineMeters(lat1, lon1, lat2, lon2)
        if (straight < 2.0) return 0.0
        var circuity = when (route.travelMode) {
            TravelMode.CAR, TravelMode.MOTORCYCLE -> 1.28
            TravelMode.BICYCLE -> 1.20
            TravelMode.WALKING -> 1.14
        }
        if (!route.useHighways) circuity += 0.07
        if (!route.useTolls) circuity += 0.04
        if (!route.allowUTurn) circuity += 0.02
        return straight * circuity
    }

    /**
     * Estimates leg travel duration in seconds, factoring in travel mode and traffic density (0-100%).
     */
    fun estimateDurationSeconds(
        distanceMeters: Double,
        route: RouteEntity
    ): Long {
        if (distanceMeters <= 1.0) return 0L
        val baseSpeedMps = (route.travelMode.speedKmh * 1000.0) / 3600.0
        val trafficFactor = if (route.travelMode == TravelMode.CAR || route.travelMode == TravelMode.MOTORCYCLE) {
            1.0 + (route.trafficDensityPercent.coerceIn(0, 100) / 100.0) * 0.65
        } else {
            1.0
        }
        return ((distanceMeters / baseSpeedMps) * trafficFactor).roundToLong()
    }

    /**
     * Recalculates per-leg distance, cumulative distance, leg duration, and ETA for all ordered stops.
     * Uses OSRM when tryOnlineOsrm=true and falls back seamlessly to local road-circuity calculation.
     */
    suspend fun recalculateRouteMetrics(
        route: RouteEntity,
        orderedStops: List<StopEntity>,
        osrmBaseUrl: String = "https://router.project-osrm.org",
        tryOnlineOsrm: Boolean = false
    ): LegCalculationResult = withContext(Dispatchers.Default) {
        if (orderedStops.isEmpty()) {
            return@withContext LegCalculationResult(
                updatedStops = emptyList(),
                totalPlannedDistanceMeters = 0.0,
                totalCompletedDistanceMeters = 0.0,
                totalPlannedDurationSeconds = 0L
            )
        }

        val osrmData = if (tryOnlineOsrm && orderedStops.size in 2..80) {
            fetchOsrmDataOrNull(route, orderedStops, osrmBaseUrl)
        } else {
            null
        }
        val osrmLegs = osrmData?.legs

        var cumulativeDistance = 0.0
        var completedDistance = 0.0
        var cumulativeSeconds = 0L
        val startMinutesOfDay = parseTimeMinutes(route.startTime) ?: (8 * 60)

        var prevLat = route.startLat ?: orderedStops.first().latitude
        var prevLng = route.startLng ?: orderedStops.first().longitude

        val updated = orderedStops.mapIndexed { index, stop ->
            val legMeters: Double
            val legSeconds: Long

            if (index == 0 && (route.startLat == null || route.startLng == null)) {
                legMeters = 0.0
                legSeconds = 0L
            } else if (osrmLegs != null && index > 0 && index - 1 < osrmLegs.size) {
                val pair = osrmLegs[index - 1]
                legMeters = pair.first
                val trafficScale = 1.0 + (route.trafficDensityPercent.coerceIn(0, 100) / 100.0) * 0.45
                legSeconds = (pair.second * trafficScale).roundToLong()
            } else {
                legMeters = estimateRoadDistanceMeters(prevLat, prevLng, stop.latitude, stop.longitude, route)
                legSeconds = estimateDurationSeconds(legMeters, route)
            }

            cumulativeDistance += legMeters
            if (stop.status == StopStatus.COMPLETED) {
                completedDistance += legMeters
            }
            cumulativeSeconds += legSeconds

            val arrivalMinutes = (startMinutesOfDay + (cumulativeSeconds / 60).toInt()) % (24 * 60)
            val etaFormatted = String.format(
                Locale.US,
                "%02d:%02d",
                arrivalMinutes / 60,
                arrivalMinutes % 60
            )

            // Add service duration at this stop before departing for next stop
            cumulativeSeconds += (stop.serviceDurationMinutes.coerceAtLeast(0) * 60L)
            prevLat = stop.latitude
            prevLng = stop.longitude

            stop.copy(
                orderIndex = index,
                legDistanceMeters = legMeters,
                cumulativeDistanceMeters = cumulativeDistance,
                legDurationSeconds = legSeconds,
                etaTime = etaFormatted
            )
        }

        LegCalculationResult(
            updatedStops = updated,
            totalPlannedDistanceMeters = cumulativeDistance,
            totalCompletedDistanceMeters = completedDistance,
            totalPlannedDurationSeconds = cumulativeSeconds,
            streetPolylineJson = osrmData?.streetPolylineJson
        )
    }

    private data class OsrmData(
        val legs: List<Pair<Double, Double>>,
        val streetPolylineJson: String?
    )

    private suspend fun fetchOsrmDataOrNull(
        route: RouteEntity,
        stops: List<StopEntity>,
        baseUrl: String
    ): OsrmData? = withContext(Dispatchers.IO) {
        runCatching {
            val coords = stops.joinToString(";") { "${it.longitude},${it.latitude}" }
            val profile = route.travelMode.osrmProfile
            val cleanBase = baseUrl.trim().removeSuffix("/")
            val url = "$cleanBase/route/v1/$profile/$coords?overview=full&geometries=geojson&steps=false"
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val root = json.parseToJsonElement(body).jsonObject
                val routesArr = root["routes"]?.jsonArray ?: return@use null
                val firstRoute = routesArr.firstOrNull()?.jsonObject ?: return@use null
                val legsArr = firstRoute["legs"]?.jsonArray ?: return@use null
                val legs = legsArr.map { legEl ->
                    val obj = legEl.jsonObject
                    val dist = obj["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    val dur = obj["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    dist to dur
                }
                val geometryJson = firstRoute["geometry"]?.toString()
                OsrmData(legs = legs, streetPolylineJson = geometryJson)
            }
        }.getOrNull()
    }

    fun parseTimeMinutes(hhMm: String?): Int? {
        if (hhMm.isNullOrBlank()) return null
        val parts = hhMm.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].take(2).toIntOrNull() ?: return null
        return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
    }
}
