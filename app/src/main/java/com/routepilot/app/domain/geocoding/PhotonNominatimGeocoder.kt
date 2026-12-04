package com.routepilot.app.domain.geocoding

import android.content.Context
import android.location.Geocoder
import com.routepilot.app.data.local.dao.GeocodingCacheDao
import com.routepilot.app.data.local.entity.GeocodingCacheEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class GeocodingSuggestion(
    val displayName: String,
    val name: String,
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "",
    val countryCode: String = "",
    val latitude: Double,
    val longitude: Double
)

@Singleton
class PhotonNominatimGeocoder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val cacheDao: GeocodingCacheDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Parses raw text, clipboard strings, geo: URIs, or Google Maps links into (lat, lng).
     */
    fun parseCoordinatesFromText(raw: String): Pair<Double, Double>? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // Pattern 1: @lat,lng or q=lat,lng or ll=lat,lng in URLs
        val urlRegex = Regex("""(?:@|q=|ll=|center=|geo:)(-?\d{1,2}\.\d+)\s*[,;]\s*(-?\d{1,3}\.\d+)""")
        urlRegex.find(text)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lng = match.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                return lat to lng
            }
        }

        // Pattern 2: Direct "lat, lng" or "lat;lng" or "lat lng"
        val directRegex = Regex("""(-?\d{1,2}\.\d+)\s*[,;\s]\s*(-?\d{1,3}\.\d+)""")
        directRegex.find(text)?.let { match ->
            val lat = match.groupValues[1].toDoubleOrNull()
            val lng = match.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                return lat to lng
            }
        }
        return null
    }

    suspend fun searchAddress(
        query: String,
        countryCode: String? = null
    ): List<GeocodingSuggestion> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        // 1. Check if the user typed or pasted raw coordinates
        parseCoordinatesFromText(trimmed)?.let { (lat, lng) ->
            return@withContext listOf(
                GeocodingSuggestion(
                    displayName = "Coordinates ($lat, $lng)",
                    name = "Pinned Coordinate",
                    latitude = lat,
                    longitude = lng,
                    countryCode = countryCode ?: ""
                )
            )
        }

        // 2. Check Room local cache first
        val cached = cacheDao.searchCached(trimmed).map {
            GeocodingSuggestion(
                displayName = it.displayName,
                name = it.displayName.substringBefore(","),
                street = it.street,
                houseNumber = it.houseNumber,
                postalCode = it.postalCode,
                city = it.city,
                country = it.country,
                countryCode = it.countryCode,
                latitude = it.latitude,
                longitude = it.longitude
            )
        }

        // 3. Query Photon API (Komoot OSM geocoder)
        val photonResults = fetchFromPhoton(trimmed)
        if (photonResults.isNotEmpty()) {
            photonResults.forEach { s ->
                cacheDao.insertCache(
                    GeocodingCacheEntity(
                        cacheKey = "q:${s.displayName.lowercase(Locale.ROOT)}",
                        displayName = s.displayName,
                        street = s.street,
                        houseNumber = s.houseNumber,
                        postalCode = s.postalCode,
                        city = s.city,
                        country = s.country,
                        countryCode = s.countryCode,
                        latitude = s.latitude,
                        longitude = s.longitude
                    )
                )
            }
            return@withContext photonResults
        }

        // 4. Fallback to Nominatim API
        val nominatimResults = fetchFromNominatim(trimmed, countryCode)
        if (nominatimResults.isNotEmpty()) {
            nominatimResults.forEach { s ->
                cacheDao.insertCache(
                    GeocodingCacheEntity(
                        cacheKey = "q:${s.displayName.lowercase(Locale.ROOT)}",
                        displayName = s.displayName,
                        street = s.street,
                        houseNumber = s.houseNumber,
                        postalCode = s.postalCode,
                        city = s.city,
                        country = s.country,
                        countryCode = s.countryCode,
                        latitude = s.latitude,
                        longitude = s.longitude
                    )
                )
            }
            return@withContext nominatimResults
        }

        // 5. Offline fallback: Android platform Geocoder or cached Room entries
        val platformResults = runCatching {
            @Suppress("DEPRECATION")
            val list = Geocoder(context, Locale.getDefault()).getFromLocationName(trimmed, 5)
            list?.map { addr ->
                val line = (0..addr.maxAddressLineIndex).joinToString(", ") { addr.getAddressLine(it) }
                GeocodingSuggestion(
                    displayName = line.ifBlank { trimmed },
                    name = addr.featureName ?: trimmed,
                    street = addr.thoroughfare ?: "",
                    houseNumber = addr.subThoroughfare ?: "",
                    postalCode = addr.postalCode ?: "",
                    city = addr.locality ?: "",
                    country = addr.countryName ?: "",
                    countryCode = addr.countryCode ?: (countryCode ?: ""),
                    latitude = addr.latitude,
                    longitude = addr.longitude
                )
            } ?: emptyList()
        }.getOrDefault(emptyList())

        if (platformResults.isNotEmpty()) platformResults else cached
    }

    suspend fun lookupPostalCode(
        postalCode: String,
        countryCode: String
    ): List<GeocodingSuggestion> {
        return searchAddress("$postalCode $countryCode", countryCode)
    }

    suspend fun searchStreetAndBuilding(
        street: String,
        buildingNumber: String,
        city: String,
        countryCode: String
    ): List<GeocodingSuggestion> {
        val combined = listOf(buildingNumber, street, city)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        return searchAddress(combined, countryCode)
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): GeocodingSuggestion? = withContext(Dispatchers.IO) {
        val key = String.format(Locale.US, "rev:%.4f,%.4f", lat, lng)
        cacheDao.getByKey(key)?.let { cached ->
            return@withContext GeocodingSuggestion(
                displayName = cached.displayName,
                name = cached.displayName.substringBefore(","),
                street = cached.street,
                houseNumber = cached.houseNumber,
                postalCode = cached.postalCode,
                city = cached.city,
                country = cached.country,
                countryCode = cached.countryCode,
                latitude = cached.latitude,
                longitude = cached.longitude
            )
        }

        val url = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f",
            lat,
            lng
        )
        runCatching {
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val obj = json.parseToJsonElement(body).jsonObject
                val displayName = obj["display_name"]?.jsonPrimitive?.content ?: return@use null
                val addressObj = obj["address"]?.jsonObject
                val road = addressObj?.get("road")?.jsonPrimitive?.content ?: ""
                val house = addressObj?.get("house_number")?.jsonPrimitive?.content ?: ""
                val postcode = addressObj?.get("postcode")?.jsonPrimitive?.content ?: ""
                val city = addressObj?.get("city")?.jsonPrimitive?.content
                    ?: addressObj?.get("town")?.jsonPrimitive?.content
                    ?: addressObj?.get("suburb")?.jsonPrimitive?.content
                    ?: ""
                val country = addressObj?.get("country")?.jsonPrimitive?.content ?: ""
                val cc = addressObj?.get("country_code")?.jsonPrimitive?.content?.uppercase(Locale.US) ?: ""
                val suggestion = GeocodingSuggestion(
                    displayName = displayName,
                    name = displayName.substringBefore(","),
                    street = road,
                    houseNumber = house,
                    postalCode = postcode,
                    city = city,
                    country = country,
                    countryCode = cc,
                    latitude = lat,
                    longitude = lng
                )
                cacheDao.insertCache(
                    GeocodingCacheEntity(
                        cacheKey = key,
                        displayName = displayName,
                        street = road,
                        houseNumber = house,
                        postalCode = postcode,
                        city = city,
                        country = country,
                        countryCode = cc,
                        latitude = lat,
                        longitude = lng
                    )
                )
                suggestion
            }
        }.getOrNull()
    }

    private fun fetchFromPhoton(query: String): List<GeocodingSuggestion> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://photon.komoot.io/api/?q=$encoded&limit=6"
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string() ?: return@use emptyList()
                val root = json.parseToJsonElement(body).jsonObject
                val features = root["features"]?.jsonArray ?: return@use emptyList()
                features.mapNotNull { el ->
                    val feat = el.jsonObject
                    val geom = feat["geometry"]?.jsonObject ?: return@mapNotNull null
                    val coords = geom["coordinates"]?.jsonArray ?: return@mapNotNull null
                    val lon = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    val lat = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    val props = feat["properties"]?.jsonObject
                    val name = props?.get("name")?.jsonPrimitive?.content ?: ""
                    val street = props?.get("street")?.jsonPrimitive?.content ?: ""
                    val houseNumber = props?.get("housenumber")?.jsonPrimitive?.content ?: ""
                    val postcode = props?.get("postcode")?.jsonPrimitive?.content ?: ""
                    val city = props?.get("city")?.jsonPrimitive?.content ?: ""
                    val country = props?.get("country")?.jsonPrimitive?.content ?: ""
                    val countryCode = props?.get("countrycode")?.jsonPrimitive?.content?.uppercase(Locale.US) ?: ""
                    val display = listOf(name, houseNumber, street, city, postcode, country)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(", ")
                        .ifBlank { "$lat, $lon" }
                    GeocodingSuggestion(
                        displayName = display,
                        name = name.ifBlank { street.ifBlank { display.substringBefore(",") } },
                        street = street,
                        houseNumber = houseNumber,
                        postalCode = postcode,
                        city = city,
                        country = country,
                        countryCode = countryCode,
                        latitude = lat,
                        longitude = lon
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchFromNominatim(query: String, countryCode: String?): List<GeocodingSuggestion> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val ccParam = if (!countryCode.isNullOrBlank()) "&countrycodes=${countryCode.lowercase(Locale.US)}" else ""
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=6&q=$encoded$ccParam"
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string() ?: return@use emptyList()
                val arr = json.parseToJsonElement(body).jsonArray
                arr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val lat = obj["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
                    val lon = obj["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
                    val display = obj["display_name"]?.jsonPrimitive?.content ?: "$lat, $lon"
                    val addr = obj["address"]?.jsonObject
                    val road = addr?.get("road")?.jsonPrimitive?.content ?: ""
                    val house = addr?.get("house_number")?.jsonPrimitive?.content ?: ""
                    val postcode = addr?.get("postcode")?.jsonPrimitive?.content ?: ""
                    val city = addr?.get("city")?.jsonPrimitive?.content
                        ?: addr?.get("town")?.jsonPrimitive?.content
                        ?: ""
                    val country = addr?.get("country")?.jsonPrimitive?.content ?: ""
                    val cc = addr?.get("country_code")?.jsonPrimitive?.content?.uppercase(Locale.US) ?: ""
                    GeocodingSuggestion(
                        displayName = display,
                        name = display.substringBefore(","),
                        street = road,
                        houseNumber = house,
                        postalCode = postcode,
                        city = city,
                        country = country,
                        countryCode = cc,
                        latitude = lat,
                        longitude = lon
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
