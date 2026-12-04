package com.routepilot.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class RouteEndpointMode(val label: String) {
    MY_LOCATION("My Location"),
    AUTO_SELECT("Auto Select"),
    BACK_TO_START("Back to the starting stop"),
    FIXED_ADDRESS("Fixed Address"),
    EXISTING_STOP("Existing Stop")
}

@Serializable
enum class TravelMode(val label: String, val osrmProfile: String, val speedKmh: Double) {
    CAR("Car", "driving", 45.0),
    BICYCLE("Bicycle", "bike", 18.0),
    MOTORCYCLE("Motorcycle", "driving", 50.0),
    WALKING("Walking", "foot", 5.0)
}

@Serializable
enum class OptimizeMethod(val label: String) {
    BY_DISTANCE("By distance"),
    BY_DURATION("By duration")
}

@Serializable
enum class StopPriority(val label: String, val weight: Int) {
    NORMAL("Normal", 0),
    HIGH("High", 1),
    CRITICAL("First / Critical", 2)
}

@Serializable
enum class StopStatus(val label: String) {
    PENDING("Pending"),
    COMPLETED("Completed"),
    SKIPPED("Skipped / Failed")
}

@Serializable
enum class DistanceUnit(val label: String, val shortLabel: String) {
    KILOMETERS("Kilometers", "km"),
    MILES("Miles", "mi")
}

@Serializable
enum class DefaultNavApp(val label: String, val packageName: String?) {
    GOOGLE_MAPS("Google Maps", "com.google.android.apps.maps"),
    WAZE("Waze", "com.waze"),
    YANDEX("Yandex Navi / Maps", "ru.yandex.yandexnavi"),
    HERE_WEGO("HERE WeGo", "com.here.app.maps"),
    GENERIC_GEO("Always Ask (System Chooser)", null)
}

@Serializable
enum class MessagingChannel(val label: String, val packageName: String?) {
    SMS("SMS", null),
    WHATSAPP("WhatsApp", "com.whatsapp"),
    WHATSAPP_BUSINESS("WhatsApp Business", "com.whatsapp.w4b"),
    TELEGRAM("Telegram", "org.telegram.messenger")
}

@Serializable
data class StopOrderSnapshotItem(
    val stopId: Long,
    val orderIndex: Int,
    val legDistanceMeters: Double,
    val cumulativeDistanceMeters: Double,
    val legDurationSeconds: Long,
    val etaTime: String?
)
