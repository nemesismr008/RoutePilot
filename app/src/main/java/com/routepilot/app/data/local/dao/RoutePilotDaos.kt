package com.routepilot.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.GeocodingCacheEntity
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.RouteWithStops
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.local.entity.VisitRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RouteDao {
    @Transaction
    @Query("SELECT * FROM routes ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAllRoutesWithStops(): Flow<List<RouteWithStops>>

    @Query("SELECT * FROM routes WHERE isArchived = 0 ORDER BY dateMillis DESC")
    fun observeActiveRoutes(): Flow<List<RouteEntity>>

    @Transaction
    @Query("SELECT * FROM routes WHERE id = :routeId LIMIT 1")
    fun observeRouteWithStops(routeId: Long): Flow<RouteWithStops?>

    @Transaction
    @Query("SELECT * FROM routes WHERE id = :routeId LIMIT 1")
    suspend fun getRouteWithStops(routeId: Long): RouteWithStops?

    @Query("SELECT * FROM routes WHERE id = :routeId LIMIT 1")
    suspend fun getRouteById(routeId: Long): RouteEntity?

    @Query("SELECT * FROM routes ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllRoutesSnapshot(): List<RouteEntity>

    @Transaction
    @Query("SELECT * FROM routes WHERE dateMillis BETWEEN :startMillis AND :endMillis ORDER BY dateMillis DESC")
    fun observeRoutesInDateRange(startMillis: Long, endMillis: Long): Flow<List<RouteWithStops>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoute(route: RouteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutes(routes: List<RouteEntity>): List<Long>

    @Update
    suspend fun updateRoute(route: RouteEntity)

    @Delete
    suspend fun deleteRoute(route: RouteEntity)

    @Query("DELETE FROM routes WHERE id = :routeId")
    suspend fun deleteRouteById(routeId: Long)

    @Query("UPDATE routes SET isArchived = :archived, updatedAtMillis = :now WHERE id = :routeId")
    suspend fun setRouteArchived(routeId: Long, archived: Boolean, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM routes")
    suspend fun clearAllRoutes()
}

@Dao
interface StopDao {
    @Query("SELECT * FROM stops WHERE routeId = :routeId ORDER BY orderIndex ASC")
    fun observeStopsForRoute(routeId: Long): Flow<List<StopEntity>>

    @Query("SELECT * FROM stops WHERE routeId = :routeId ORDER BY orderIndex ASC")
    suspend fun getStopsForRoute(routeId: Long): List<StopEntity>

    @Query("SELECT * FROM stops ORDER BY routeId ASC, orderIndex ASC")
    suspend fun getAllStopsSnapshot(): List<StopEntity>

    @Query("SELECT * FROM stops WHERE id = :stopId LIMIT 1")
    suspend fun getStopById(stopId: Long): StopEntity?

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM stops WHERE routeId = :routeId")
    suspend fun getMaxOrderIndex(routeId: Long): Int

    @Query("SELECT COALESCE(MAX(displayCode), 0) FROM stops WHERE routeId = :routeId")
    suspend fun getMaxDisplayCode(routeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStop(stop: StopEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStops(stops: List<StopEntity>): List<Long>

    @Update
    suspend fun updateStop(stop: StopEntity)

    @Update
    suspend fun updateStops(stops: List<StopEntity>)

    @Delete
    suspend fun deleteStop(stop: StopEntity)

    @Query("DELETE FROM stops WHERE id = :stopId")
    suspend fun deleteStopById(stopId: Long)

    @Query("DELETE FROM stops WHERE routeId = :routeId")
    suspend fun deleteStopsForRoute(routeId: Long)

    @Query("DELETE FROM stops")
    suspend fun clearAllStops()
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM address_book_contacts ORDER BY name COLLATE NOCASE ASC")
    fun observeAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM address_book_contacts WHERE isFavorite = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeFavoriteContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM address_book_contacts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllContactsSnapshot(): List<ContactEntity>

    @Query("SELECT * FROM address_book_contacts WHERE id = :contactId LIMIT 1")
    suspend fun getContactById(contactId: Long): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<ContactEntity>): List<Long>

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    @Query("DELETE FROM address_book_contacts WHERE id IN (:ids)")
    suspend fun deleteContactsByIds(ids: List<Long>)

    @Query("UPDATE address_book_contacts SET isFavorite = :favorite WHERE id = :contactId")
    suspend fun setContactFavorite(contactId: Long, favorite: Boolean)

    @Query("DELETE FROM address_book_contacts")
    suspend fun clearAllContacts()
}

@Dao
interface VisitRecordDao {
    @Query("SELECT * FROM visit_records ORDER BY timestampMillis DESC")
    fun observeAllVisitRecords(): Flow<List<VisitRecordEntity>>

    @Query("SELECT * FROM visit_records WHERE timestampMillis BETWEEN :startMillis AND :endMillis ORDER BY timestampMillis DESC")
    fun observeVisitRecordsInRange(startMillis: Long, endMillis: Long): Flow<List<VisitRecordEntity>>

    @Query("SELECT * FROM visit_records ORDER BY timestampMillis DESC")
    suspend fun getAllVisitRecordsSnapshot(): List<VisitRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitRecord(record: VisitRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitRecords(records: List<VisitRecordEntity>)

    @Query("DELETE FROM visit_records")
    suspend fun clearAllVisitRecords()
}

@Dao
interface MessageTemplateDao {
    @Query("SELECT * FROM message_templates ORDER BY isDefault DESC, id ASC")
    fun observeTemplates(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM message_templates ORDER BY isDefault DESC, id ASC")
    suspend fun getTemplatesSnapshot(): List<MessageTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: MessageTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<MessageTemplateEntity>)

    @Update
    suspend fun updateTemplate(template: MessageTemplateEntity)

    @Delete
    suspend fun deleteTemplate(template: MessageTemplateEntity)

    @Query("DELETE FROM message_templates")
    suspend fun clearAllTemplates()
}

@Dao
interface GeocodingCacheDao {
    @Query("SELECT * FROM geocoding_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): GeocodingCacheEntity?

    @Query("SELECT * FROM geocoding_cache WHERE displayName LIKE '%' || :query || '%' ORDER BY cachedAtMillis DESC LIMIT 15")
    suspend fun searchCached(query: String): List<GeocodingCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(entry: GeocodingCacheEntity)
}
