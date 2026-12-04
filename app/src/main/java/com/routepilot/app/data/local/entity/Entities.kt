package com.routepilot.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.routepilot.app.data.model.OptimizeMethod
import com.routepilot.app.data.model.RouteEndpointMode
import com.routepilot.app.data.model.StopPriority
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.model.TravelMode
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "routes",
    indices = [
        Index(value = ["dateMillis"]),
        Index(value = ["isArchived"])
    ]
)
data class RouteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val dateMillis: Long,
    val startTime: String = "08:00",
    val countryRegion: String = "Saudi Arabia",
    val countryCode: String = "SA",
    val startMode: RouteEndpointMode = RouteEndpointMode.MY_LOCATION,
    val startAddress: String = "My Location",
    val startLat: Double? = null,
    val startLng: Double? = null,
    val startStopId: Long? = null,
    val endMode: RouteEndpointMode = RouteEndpointMode.AUTO_SELECT,
    val endAddress: String = "Auto Select",
    val endLat: Double? = null,
    val endLng: Double? = null,
    val endStopId: Long? = null,
    val backToStart: Boolean = false,
    val timeWindowConstraintEnabled: Boolean = false,
    val travelMode: TravelMode = TravelMode.CAR,
    val useFerry: Boolean = true,
    val useTolls: Boolean = true,
    val useHighways: Boolean = true,
    val allowUTurn: Boolean = true,
    val optimizeMethod: OptimizeMethod = OptimizeMethod.BY_DISTANCE,
    val trafficDensityPercent: Int = 30,
    val isArchived: Boolean = false,
    val recurringPattern: String = "NONE",
    val plannedDistanceMeters: Double = 0.0,
    val completedDistanceMeters: Double = 0.0,
    val plannedDurationSeconds: Long = 0L,
    val previousStopOrderSnapshotJson: String? = null,
    val streetPolylineJson: String? = null,
    val isOptimized: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "stops",
    foreignKeys = [
        ForeignKey(
            entity = RouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["routeId", "orderIndex"]),
        Index(value = ["status"])
    ]
)
data class StopEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routeId: Long,
    val orderIndex: Int,
    val displayCode: Int = 1,
    val name: String,
    val address: String = "",
    val street: String = "",
    val buildingNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Saudi Arabia",
    val countryCode: String = "SA",
    val latitude: Double,
    val longitude: Double,
    val timeWindowStart: String? = null,
    val timeWindowEnd: String? = null,
    val serviceDurationMinutes: Int = 1,
    val priority: StopPriority = StopPriority.NORMAL,
    val plannedCollectionAmount: Double = 0.0,
    val actualCollectedAmount: Double = 0.0,
    val placementZone: String = "",
    val placementShelf: String = "",
    val placementSlot: String = "",
    val phone: String = "",
    val email: String = "",
    val groupName: String = "",
    val pinColorHex: String = "#2196F3",
    val notes: String = "",
    val photoUrisJson: String = "[]",
    val signatureUri: String? = null,
    val recipientName: String = "",
    val failureReason: String = "",
    val status: StopStatus = StopStatus.PENDING,
    val completedAtMillis: Long? = null,
    val legDistanceMeters: Double = 0.0,
    val cumulativeDistanceMeters: Double = 0.0,
    val legDurationSeconds: Long = 0L,
    val etaTime: String? = null,
    val contactId: Long? = null
) {
    val formattedPlacement: String
        get() = listOf(
            placementZone.takeIf { it.isNotBlank() }?.let { "Zone $it" },
            placementShelf.takeIf { it.isNotBlank() }?.let { "Shelf $it" },
            placementSlot.takeIf { it.isNotBlank() }?.let { "Slot $it" }
        ).filterNotNull().joinToString(" • ")
}

data class RouteWithStops(
    @Embedded val route: RouteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routeId"
    )
    val stops: List<StopEntity>
) {
    val orderedStops: List<StopEntity>
        get() = stops.sortedBy { it.orderIndex }

    val completedCount: Int
        get() = stops.count { it.status == StopStatus.COMPLETED }

    val skippedCount: Int
        get() = stops.count { it.status == StopStatus.SKIPPED }

    val pendingCount: Int
        get() = stops.count { it.status == StopStatus.PENDING }

    val totalPlannedCollection: Double
        get() = stops.sumOf { it.plannedCollectionAmount }

    val totalActualCollection: Double
        get() = stops.sumOf { it.actualCollectedAmount }
}

@Serializable
@Entity(
    tableName = "address_book_contacts",
    indices = [
        Index(value = ["name"]),
        Index(value = ["isFavorite"]),
        Index(value = ["groupName"])
    ]
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val address: String = "",
    val street: String = "",
    val buildingNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "Saudi Arabia",
    val countryCode: String = "SA",
    val latitude: Double,
    val longitude: Double,
    val phone: String = "",
    val email: String = "",
    val photoUri: String? = null,
    val notes: String = "",
    val groupName: String = "",
    val colorHex: String = "#2196F3",
    val defaultTimeWindowStart: String? = null,
    val defaultTimeWindowEnd: String? = null,
    val defaultServiceDurationMinutes: Int = 1,
    val isFavorite: Boolean = false,
    val visitCount: Int = 0,
    val lastVisitedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "visit_records",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["routeId"])
    ]
)
data class VisitRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routeId: Long,
    val routeName: String,
    val stopId: Long,
    val contactId: Long? = null,
    val stopName: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val status: StopStatus,
    val plannedAmount: Double = 0.0,
    val collectedAmount: Double = 0.0,
    val notes: String = "",
    val photoUrisJson: String = "[]",
    val signatureUri: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "message_templates")
data class MessageTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val body: String,
    val channel: String = "ALL",
    val isDefault: Boolean = false
)

@Serializable
@Entity(tableName = "geocoding_cache")
data class GeocodingCacheEntity(
    @PrimaryKey
    val cacheKey: String,
    val displayName: String,
    val street: String = "",
    val houseNumber: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "",
    val countryCode: String = "",
    val latitude: Double,
    val longitude: Double,
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class DatabaseBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val routes: List<RouteEntity> = emptyList(),
    val stops: List<StopEntity> = emptyList(),
    val contacts: List<ContactEntity> = emptyList(),
    val visits: List<VisitRecordEntity> = emptyList(),
    val templates: List<MessageTemplateEntity> = emptyList()
)
