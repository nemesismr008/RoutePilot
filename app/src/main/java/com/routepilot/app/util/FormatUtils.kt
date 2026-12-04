package com.routepilot.app.util

import com.routepilot.app.data.model.DistanceUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {

    fun formatDistance(
        meters: Double,
        unit: DistanceUnit = DistanceUnit.KILOMETERS,
        includeUnit: Boolean = true
    ): String {
        val value = when (unit) {
            DistanceUnit.KILOMETERS -> meters / 1000.0
            DistanceUnit.MILES -> meters / 1609.344
        }
        val formatted = String.format(Locale.US, "%.2f", value)
        return if (includeUnit) "$formatted ${unit.shortLabel}" else formatted
    }

    fun formatDate(millis: Long, pattern: String = "dd.MM.yyyy"): String {
        return runCatching {
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
        }.getOrElse {
            SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date(millis))
        }
    }

    fun formatDateTime(
        millis: Long,
        datePattern: String = "dd.MM.yyyy",
        timePattern: String = "HH:mm"
    ): String {
        return runCatching {
            SimpleDateFormat("$datePattern $timePattern", Locale.getDefault()).format(Date(millis))
        }.getOrElse {
            SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US).format(Date(millis))
        }
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0m"
        val totalMinutes = (seconds / 60).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun formatCurrency(amount: Double): String {
        return String.format(Locale.US, "%.2f", amount)
    }
}

data class CountryOption(
    val name: String,
    val code: String,
    val defaultLat: Double,
    val defaultLng: Double
)

val SupportedCountries = listOf(
    CountryOption("Saudi Arabia", "SA", 24.7136, 46.6753),
    CountryOption("United Arab Emirates", "AE", 25.2048, 55.2708),
    CountryOption("Turkey", "TR", 39.9334, 32.8597),
    CountryOption("United States", "US", 40.7128, -74.0060),
    CountryOption("United Kingdom", "GB", 51.5072, -0.1276),
    CountryOption("Germany", "DE", 52.5200, 13.4050),
    CountryOption("France", "FR", 48.8566, 2.3522),
    CountryOption("Egypt", "EG", 30.0444, 31.2357),
    CountryOption("Kuwait", "KW", 29.3759, 47.9774),
    CountryOption("Qatar", "QA", 25.2854, 51.5310),
    CountryOption("Bahrain", "BH", 26.2285, 50.5860),
    CountryOption("Oman", "OM", 23.5880, 58.3829),
    CountryOption("Jordan", "JO", 31.9539, 35.9106),
    CountryOption("India", "IN", 28.6139, 77.2090),
    CountryOption("Canada", "CA", 43.6532, -79.3832),
    CountryOption("Australia", "AU", -33.8688, 151.2093)
)
