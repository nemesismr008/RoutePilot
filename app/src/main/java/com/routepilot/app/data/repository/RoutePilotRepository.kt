package com.routepilot.app.data.repository

import androidx.room.withTransaction
import com.routepilot.app.data.local.RoutePilotDatabase
import com.routepilot.app.data.local.dao.ContactDao
import com.routepilot.app.data.local.dao.GeocodingCacheDao
import com.routepilot.app.data.local.dao.MessageTemplateDao
import com.routepilot.app.data.local.dao.RouteDao
import com.routepilot.app.data.local.dao.StopDao
import com.routepilot.app.data.local.dao.VisitRecordDao
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.DatabaseBackupPayload
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.local.entity.VisitRecordEntity
import com.routepilot.app.data.model.StopOrderSnapshotItem
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.domain.routing.DistanceRoutingEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoutePilotRepository @Inject constructor(
    private val database: RoutePilotDatabase,
    private val routeDao: RouteDao,
    private val stopDao: StopDao,
    private val contactDao: ContactDao,
    private val visitRecordDao: VisitRecordDao,
    private val messageTemplateDao: MessageTemplateDao,
    private val geocodingCacheDao: GeocodingCacheDao,
    private val routingEngine: DistanceRoutingEngine
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAllRoutesWithStops(): Flow<List<RouteWithStops>> =
        routeDao.observeAllRoutesWithStops()

    fun observeActiveRoutes(): Flow<List<RouteEntity>> =
        routeDao.observeActiveRoutes()

    fun observeRouteWithStops(routeId: Long): Flow<RouteWithStops?> =
        routeDao.observeRouteWithStops(routeId)

    suspend fun getRouteWithStops(routeId: Long): RouteWithStops? =
        routeDao.getRouteWithStops(routeId)

    suspend fun getStopById(stopId: Long): StopEntity? =
        stopDao.getStopById(stopId)

    fun observeAllContacts(): Flow<List<ContactEntity>> =
        contactDao.observeAllContacts()

    fun observeFavoriteContacts(): Flow<List<ContactEntity>> =
        contactDao.observeFavoriteContacts()

    suspend fun getContactById(contactId: Long): ContactEntity? =
        contactDao.getContactById(contactId)

    fun observeAllVisitRecords(): Flow<List<VisitRecordEntity>> =
        visitRecordDao.observeAllVisitRecords()

    fun observeTemplates(): Flow<List<MessageTemplateEntity>> =
        messageTemplateDao.observeTemplates()

    suspend fun createOrUpdateRoute(route: RouteEntity): Long {
        val now = System.currentTimeMillis()
        return if (route.id == 0L) {
            routeDao.insertRoute(route.copy(createdAtMillis = now, updatedAtMillis = now))
        } else {
            routeDao.updateRoute(route.copy(updatedAtMillis = now))
            recalculateAndPersistRouteMetrics(route.id)
            route.id
        }
    }

    suspend fun setRouteArchived(routeId: Long, archived: Boolean) {
        routeDao.setRouteArchived(routeId, archived)
    }

    suspend fun deleteRoute(routeId: Long) {
        routeDao.deleteRouteById(routeId)
    }

    /**
     * Duplicates a route to a target date, or generates recurring copies (DAILY, WEEKLY, MONTHLY).
     */
    suspend fun duplicateRoute(
        sourceRouteId: Long,
        newNamePrefix: String? = null,
        targetDateMillis: Long,
        recurringPattern: String = "NONE",
        occurrences: Int = 1
    ): List<Long> = database.withTransaction {
        val source = routeDao.getRouteWithStops(sourceRouteId) ?: return@withTransaction emptyList()
        val orderedStops = source.orderedStops
        val createdIds = mutableListOf<Long>()
        val count = occurrences.coerceIn(1, 30)

        for (i in 0 until count) {
            val offsetMillis = when (recurringPattern) {
                "DAILY" -> TimeUnit.DAYS.toMillis(i.toLong())
                "WEEKLY" -> TimeUnit.DAYS.toMillis(i.toLong() * 7L)
                "MONTHLY" -> TimeUnit.DAYS.toMillis(i.toLong() * 30L)
                else -> 0L
            }
            val copyDate = targetDateMillis + offsetMillis
            val suffix = if (count > 1) " (#${i + 1})" else ""
            val copyName = (newNamePrefix?.takeIf { it.isNotBlank() } ?: "${source.route.name} (Copy)") + suffix

            val newRouteId = routeDao.insertRoute(
                source.route.copy(
                    id = 0L,
                    name = copyName,
                    dateMillis = copyDate,
                    isArchived = false,
                    recurringPattern = recurringPattern,
                    completedDistanceMeters = 0.0,
                    previousStopOrderSnapshotJson = null,
                    createdAtMillis = System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            val copiedStops = orderedStops.mapIndexed { index, stop ->
                stop.copy(
                    id = 0L,
                    routeId = newRouteId,
                    orderIndex = index,
                    status = StopStatus.PENDING,
                    actualCollectedAmount = 0.0,
                    completedAtMillis = null,
                    signatureUri = null,
                    failureReason = ""
                )
            }
            stopDao.insertStops(copiedStops)
            recalculateAndPersistRouteMetrics(newRouteId)
            createdIds.add(newRouteId)
        }
        createdIds
    }

    suspend fun addOrUpdateStop(
        stop: StopEntity,
        alsoSaveToAddressBook: Boolean = false
    ): Long = database.withTransaction {
        val stopId = if (stop.id == 0L) {
            val nextOrder = stopDao.getMaxOrderIndex(stop.routeId) + 1
            val nextCode = stopDao.getMaxDisplayCode(stop.routeId) + 1
            stopDao.insertStop(
                stop.copy(
                    orderIndex = nextOrder,
                    displayCode = nextCode
                )
            )
        } else {
            stopDao.updateStop(stop)
            stop.id
        }

        if (alsoSaveToAddressBook && stop.name.isNotBlank()) {
            contactDao.insertContact(
                ContactEntity(
                    name = stop.name,
                    address = stop.address,
                    street = stop.street,
                    buildingNumber = stop.buildingNumber,
                    postalCode = stop.postalCode,
                    city = stop.city,
                    country = stop.country,
                    countryCode = stop.countryCode,
                    latitude = stop.latitude,
                    longitude = stop.longitude,
                    phone = stop.phone,
                    email = stop.email,
                    notes = stop.notes,
                    groupName = stop.groupName,
                    colorHex = stop.pinColorHex,
                    defaultTimeWindowStart = stop.timeWindowStart,
                    defaultTimeWindowEnd = stop.timeWindowEnd,
                    defaultServiceDurationMinutes = stop.serviceDurationMinutes
                )
            )
        }

        val route = routeDao.getRouteById(stop.routeId)
        if (route != null) {
            routeDao.updateRoute(route.copy(isOptimized = false, streetPolylineJson = null))
        }
        recalculateAndPersistRouteMetrics(stop.routeId)
        stopId
    }

    suspend fun addBatchStopsToRoute(
        routeId: Long,
        stops: List<StopEntity>,
        alsoSaveToAddressBook: Boolean = true
    ) = database.withTransaction {
        var nextOrder = stopDao.getMaxOrderIndex(routeId) + 1
        var nextCode = stopDao.getMaxDisplayCode(routeId) + 1
        val prepared = stops.map { raw ->
            raw.copy(
                id = 0L,
                routeId = routeId,
                orderIndex = nextOrder++,
                displayCode = nextCode++
            )
        }
        stopDao.insertStops(prepared)
        if (alsoSaveToAddressBook) {
            val contacts = prepared.map { s ->
                ContactEntity(
                    name = s.name,
                    address = s.address,
                    street = s.street,
                    buildingNumber = s.buildingNumber,
                    postalCode = s.postalCode,
                    city = s.city,
                    country = s.country,
                    countryCode = s.countryCode,
                    latitude = s.latitude,
                    longitude = s.longitude,
                    phone = s.phone,
                    email = s.email,
                    notes = s.notes,
                    groupName = s.groupName,
                    colorHex = s.pinColorHex
                )
            }
            contactDao.insertContacts(contacts)
        }
        val route = routeDao.getRouteById(routeId)
        if (route != null) {
            routeDao.updateRoute(route.copy(isOptimized = false, streetPolylineJson = null))
        }
        recalculateAndPersistRouteMetrics(routeId)
    }

    suspend fun deleteStop(routeId: Long, stopId: Long) = database.withTransaction {
        stopDao.deleteStopById(stopId)
        val route = routeDao.getRouteById(routeId)
        if (route != null) {
            routeDao.updateRoute(route.copy(isOptimized = false, streetPolylineJson = null))
        }
        recalculateAndPersistRouteMetrics(routeId)
    }

    /**
     * Manual drag / up / down reorder of stops while preserving all stops and recalculating leg readouts.
     */
    suspend fun moveStop(routeId: Long, fromIndex: Int, toIndex: Int) = database.withTransaction {
        val stops = stopDao.getStopsForRoute(routeId).sortedBy { it.orderIndex }.toMutableList()
        if (fromIndex !in stops.indices || toIndex !in stops.indices || fromIndex == toIndex) return@withTransaction
        val item = stops.removeAt(fromIndex)
        stops.add(toIndex, item)
        val reindexed = stops.mapIndexed { idx, s -> s.copy(orderIndex = idx) }
        stopDao.updateStops(reindexed)
        val route = routeDao.getRouteById(routeId)
        if (route != null) {
            routeDao.updateRoute(route.copy(isOptimized = false, streetPolylineJson = null))
        }
        recalculateAndPersistRouteMetrics(routeId)
    }

    suspend fun setStopAsRouteStart(routeId: Long, stopId: Long) = database.withTransaction {
        val stops = stopDao.getStopsForRoute(routeId).sortedBy { it.orderIndex }.toMutableList()
        val index = stops.indexOfFirst { it.id == stopId }
        if (index > 0) {
            val stop = stops.removeAt(index)
            stops.add(0, stop)
            stopDao.updateStops(stops.mapIndexed { i, s -> s.copy(orderIndex = i) })
            recalculateAndPersistRouteMetrics(routeId)
        }
    }

    suspend fun setStopAsRouteEnd(routeId: Long, stopId: Long) = database.withTransaction {
        val stops = stopDao.getStopsForRoute(routeId).sortedBy { it.orderIndex }.toMutableList()
        val index = stops.indexOfFirst { it.id == stopId }
        if (index != -1 && index < stops.lastIndex) {
            val stop = stops.removeAt(index)
            stops.add(stop)
            stopDao.updateStops(stops.mapIndexed { i, s -> s.copy(orderIndex = i) })
            recalculateAndPersistRouteMetrics(routeId)
        }
    }

    /**
     * Marks a stop as COMPLETED, SKIPPED, or PENDING, records a VisitRecordEntity, and returns the next pending stop.
     */
    suspend fun updateStopStatus(
        stopId: Long,
        status: StopStatus,
        actualCollectedAmount: Double? = null,
        notes: String? = null,
        photoUrisJson: String? = null,
        signatureUri: String? = null,
        recipientName: String? = null,
        failureReason: String? = null
    ): StopEntity? = database.withTransaction {
        val existing = stopDao.getStopById(stopId) ?: return@withTransaction null
        val route = routeDao.getRouteById(existing.routeId) ?: return@withTransaction null
        val now = System.currentTimeMillis()

        val updatedStop = existing.copy(
            status = status,
            actualCollectedAmount = actualCollectedAmount ?: if (status == StopStatus.COMPLETED && existing.actualCollectedAmount == 0.0) {
                existing.plannedCollectionAmount
            } else {
                existing.actualCollectedAmount
            },
            notes = notes ?: existing.notes,
            photoUrisJson = photoUrisJson ?: existing.photoUrisJson,
            signatureUri = signatureUri ?: existing.signatureUri,
            recipientName = recipientName ?: existing.recipientName,
            failureReason = failureReason ?: existing.failureReason,
            completedAtMillis = if (status == StopStatus.PENDING) null else now
        )
        stopDao.updateStop(updatedStop)

        if (status != StopStatus.PENDING) {
            visitRecordDao.insertVisitRecord(
                VisitRecordEntity(
                    routeId = route.id,
                    routeName = route.name,
                    stopId = updatedStop.id,
                    contactId = updatedStop.contactId,
                    stopName = updatedStop.name,
                    address = updatedStop.address,
                    latitude = updatedStop.latitude,
                    longitude = updatedStop.longitude,
                    status = status,
                    plannedAmount = updatedStop.plannedCollectionAmount,
                    collectedAmount = updatedStop.actualCollectedAmount,
                    notes = updatedStop.notes,
                    photoUrisJson = updatedStop.photoUrisJson,
                    signatureUri = updatedStop.signatureUri,
                    timestampMillis = now
                )
            )
        }

        recalculateAndPersistRouteMetrics(route.id)

        // Offer the next pending stop in order
        stopDao.getStopsForRoute(route.id)
            .sortedBy { it.orderIndex }
            .firstOrNull { it.status == StopStatus.PENDING && it.id != stopId }
    }

    suspend fun recalculateAndPersistRouteMetrics(
        routeId: Long,
        tryOnlineOsrm: Boolean = false,
        osrmBaseUrl: String = "https://router.project-osrm.org"
    ) = database.withTransaction {
        val route = routeDao.getRouteById(routeId) ?: return@withTransaction
        val orderedStops = stopDao.getStopsForRoute(routeId).sortedBy { it.orderIndex }
        val calc = routingEngine.recalculateRouteMetrics(
            route = route,
            orderedStops = orderedStops,
            osrmBaseUrl = osrmBaseUrl,
            tryOnlineOsrm = tryOnlineOsrm
        )
        stopDao.updateStops(calc.updatedStops)
        routeDao.updateRoute(
            route.copy(
                plannedDistanceMeters = calc.totalPlannedDistanceMeters,
                completedDistanceMeters = calc.totalCompletedDistanceMeters,
                plannedDurationSeconds = calc.totalPlannedDurationSeconds,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Saves the current stop order snapshot before optimization and applies the new optimized order.
     */
    suspend fun applyOptimizedStopOrder(
        route: RouteEntity,
        optimizedStopIds: List<Long>,
        streetPolylineJson: String? = null,
        tryOnlineOsrm: Boolean = true,
        osrmBaseUrl: String = "https://router.project-osrm.org"
    ) = database.withTransaction {
        val currentStops = stopDao.getStopsForRoute(route.id).sortedBy { it.orderIndex }
        if (currentStops.isEmpty()) return@withTransaction

        val snapshot = currentStops.map {
            StopOrderSnapshotItem(
                stopId = it.id,
                orderIndex = it.orderIndex,
                legDistanceMeters = it.legDistanceMeters,
                cumulativeDistanceMeters = it.cumulativeDistanceMeters,
                legDurationSeconds = it.legDurationSeconds,
                etaTime = it.etaTime
            )
        }
        val snapshotJson = json.encodeToString(snapshot)

        val stopById = currentStops.associateBy { it.id }
        val reordered = buildList {
            optimizedStopIds.forEach { id ->
                stopById[id]?.let { add(it) }
            }
            // Safety invariant: NEVER drop a stop even if caller omitted an ID
            currentStops.forEach { stop ->
                if (none { it.id == stop.id }) add(stop)
            }
        }.mapIndexed { idx, s -> s.copy(orderIndex = idx) }

        stopDao.updateStops(reordered)
        val calc = routingEngine.recalculateRouteMetrics(
            route = route,
            orderedStops = reordered,
            osrmBaseUrl = osrmBaseUrl,
            tryOnlineOsrm = tryOnlineOsrm
        )
        stopDao.updateStops(calc.updatedStops)
        val finalStreetPolyline = streetPolylineJson ?: calc.streetPolylineJson
        routeDao.updateRoute(
            route.copy(
                isOptimized = true,
                streetPolylineJson = finalStreetPolyline,
                previousStopOrderSnapshotJson = snapshotJson,
                plannedDistanceMeters = calc.totalPlannedDistanceMeters,
                completedDistanceMeters = calc.totalCompletedDistanceMeters,
                plannedDurationSeconds = calc.totalPlannedDurationSeconds,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Restores the exact stop order and leg metrics prior to the last optimization.
     */
    suspend fun undoLastOptimization(routeId: Long): Boolean = database.withTransaction {
        val route = routeDao.getRouteById(routeId) ?: return@withTransaction false
        val snapshotJson = route.previousStopOrderSnapshotJson ?: return@withTransaction false
        val snapshot = runCatching {
            json.decodeFromString<List<StopOrderSnapshotItem>>(snapshotJson)
        }.getOrNull() ?: return@withTransaction false

        val currentStops = stopDao.getStopsForRoute(routeId)
        val snapshotById = snapshot.associateBy { it.stopId }

        val restored = currentStops.map { stop ->
            val snap = snapshotById[stop.id]
            if (snap != null) {
                stop.copy(
                    orderIndex = snap.orderIndex,
                    legDistanceMeters = snap.legDistanceMeters,
                    cumulativeDistanceMeters = snap.cumulativeDistanceMeters,
                    legDurationSeconds = snap.legDurationSeconds,
                    etaTime = snap.etaTime
                )
            } else {
                stop
            }
        }.sortedBy { it.orderIndex }

        stopDao.updateStops(restored)
        routeDao.updateRoute(
            route.copy(
                previousStopOrderSnapshotJson = null,
                isOptimized = false,
                streetPolylineJson = null
            )
        )
        recalculateAndPersistRouteMetrics(routeId)
        true
    }

    suspend fun clearCompletedStops(routeId: Long) = database.withTransaction {
        val completed = stopDao.getStopsForRoute(routeId).filter { it.status == StopStatus.COMPLETED }
        completed.forEach { stopDao.deleteStopById(it.id) }
        val remaining = stopDao.getStopsForRoute(routeId).sortedBy { it.orderIndex }
        stopDao.updateStops(remaining.mapIndexed { idx, s -> s.copy(orderIndex = idx) })
        val route = routeDao.getRouteById(routeId)
        if (route != null) {
            routeDao.updateRoute(route.copy(isOptimized = false, streetPolylineJson = null))
        }
        recalculateAndPersistRouteMetrics(routeId)
    }

    suspend fun clearAllStops(routeId: Long) = database.withTransaction {
        stopDao.deleteStopsForRoute(routeId)
        val route = routeDao.getRouteById(routeId)
        if (route != null) {
            routeDao.updateRoute(
                route.copy(
                    plannedDistanceMeters = 0.0,
                    completedDistanceMeters = 0.0,
                    plannedDurationSeconds = 0L,
                    isOptimized = false,
                    streetPolylineJson = null,
                    previousStopOrderSnapshotJson = null,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    // Address Book Contact Operations
    suspend fun saveContact(contact: ContactEntity): Long {
        return if (contact.id == 0L) {
            contactDao.insertContact(contact)
        } else {
            contactDao.updateContact(contact)
            contact.id
        }
    }

    suspend fun saveContactsBatch(contacts: List<ContactEntity>): List<Long> {
        return contactDao.insertContacts(contacts)
    }

    suspend fun toggleContactFavorite(contactId: Long, favorite: Boolean) {
        contactDao.setContactFavorite(contactId, favorite)
    }

    suspend fun deleteContact(contact: ContactEntity) {
        contactDao.deleteContact(contact)
    }

    suspend fun deleteContactsByIds(ids: List<Long>) {
        contactDao.deleteContactsByIds(ids)
    }

    suspend fun addContactsToRoute(routeId: Long, contactIds: List<Long>) = database.withTransaction {
        val allContacts = contactDao.getAllContactsSnapshot().associateBy { it.id }
        var nextOrder = stopDao.getMaxOrderIndex(routeId) + 1
        var nextCode = stopDao.getMaxDisplayCode(routeId) + 1
        val newStops = contactIds.mapNotNull { id ->
            val c = allContacts[id] ?: return@mapNotNull null
            StopEntity(
                routeId = routeId,
                orderIndex = nextOrder++,
                displayCode = nextCode++,
                name = c.name,
                address = c.address,
                street = c.street,
                buildingNumber = c.buildingNumber,
                postalCode = c.postalCode,
                city = c.city,
                country = c.country,
                countryCode = c.countryCode,
                latitude = c.latitude,
                longitude = c.longitude,
                timeWindowStart = c.defaultTimeWindowStart,
                timeWindowEnd = c.defaultTimeWindowEnd,
                serviceDurationMinutes = c.defaultServiceDurationMinutes,
                phone = c.phone,
                email = c.email,
                groupName = c.groupName,
                pinColorHex = c.colorHex,
                notes = c.notes,
                contactId = c.id
            )
        }
        if (newStops.isNotEmpty()) {
            stopDao.insertStops(newStops)
            recalculateAndPersistRouteMetrics(routeId)
        }
    }

    // Message Templates
    suspend fun saveMessageTemplate(template: MessageTemplateEntity) {
        if (template.id == 0L) {
            messageTemplateDao.insertTemplate(template)
        } else {
            messageTemplateDao.updateTemplate(template)
        }
    }

    suspend fun getTemplatesSnapshot(): List<MessageTemplateEntity> =
        messageTemplateDao.getTemplatesSnapshot()

    suspend fun deleteMessageTemplate(template: MessageTemplateEntity) {
        messageTemplateDao.deleteTemplate(template)
    }

    // Database Backup & Restore
    suspend fun exportDatabaseBackup(): String {
        val payload = DatabaseBackupPayload(
            version = 1,
            exportedAtMillis = System.currentTimeMillis(),
            routes = routeDao.getAllRoutesSnapshot(),
            stops = stopDao.getAllStopsSnapshot(),
            contacts = contactDao.getAllContactsSnapshot(),
            visits = visitRecordDao.getAllVisitRecordsSnapshot(),
            templates = messageTemplateDao.getTemplatesSnapshot()
        )
        return json.encodeToString(payload)
    }

    suspend fun restoreDatabaseBackup(backupJson: String): Boolean = database.withTransaction {
        val payload = json.decodeFromString<DatabaseBackupPayload>(backupJson)
        // Clear all tables
        stopDao.clearAllStops()
        routeDao.clearAllRoutes()
        contactDao.clearAllContacts()
        visitRecordDao.clearAllVisitRecords()
        messageTemplateDao.clearAllTemplates()

        // Insert restored items
        if (payload.routes.isNotEmpty()) routeDao.insertRoutes(payload.routes)
        if (payload.stops.isNotEmpty()) stopDao.insertStops(payload.stops)
        if (payload.contacts.isNotEmpty()) contactDao.insertContacts(payload.contacts)
        if (payload.visits.isNotEmpty()) visitRecordDao.insertVisitRecords(payload.visits)
        if (payload.templates.isNotEmpty()) messageTemplateDao.insertTemplates(payload.templates)
        true
    }

    suspend fun clearAllDatabaseData() = database.withTransaction {
        stopDao.clearAllStops()
        routeDao.clearAllRoutes()
        contactDao.clearAllContacts()
        visitRecordDao.clearAllVisitRecords()
        messageTemplateDao.clearAllTemplates()
    }
}
