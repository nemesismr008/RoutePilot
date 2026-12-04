package com.routepilot.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.routepilot.app.data.local.dao.ContactDao
import com.routepilot.app.data.local.dao.GeocodingCacheDao
import com.routepilot.app.data.local.dao.MessageTemplateDao
import com.routepilot.app.data.local.dao.RouteDao
import com.routepilot.app.data.local.dao.StopDao
import com.routepilot.app.data.local.dao.VisitRecordDao
import com.routepilot.app.data.local.entity.ContactEntity
import com.routepilot.app.data.local.entity.GeocodingCacheEntity
import com.routepilot.app.data.local.entity.MessageTemplateEntity
import com.routepilot.app.data.local.entity.RouteEntity
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.data.local.entity.VisitRecordEntity
import com.routepilot.app.data.model.OptimizeMethod
import com.routepilot.app.data.model.RouteEndpointMode
import com.routepilot.app.data.model.StopPriority
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.model.TravelMode

class RoutePilotConverters {
    @TypeConverter
    fun fromEndpointMode(value: RouteEndpointMode): String = value.name

    @TypeConverter
    fun toEndpointMode(value: String): RouteEndpointMode =
        runCatching { RouteEndpointMode.valueOf(value) }.getOrDefault(RouteEndpointMode.MY_LOCATION)

    @TypeConverter
    fun fromTravelMode(value: TravelMode): String = value.name

    @TypeConverter
    fun toTravelMode(value: String): TravelMode =
        runCatching { TravelMode.valueOf(value) }.getOrDefault(TravelMode.CAR)

    @TypeConverter
    fun fromOptimizeMethod(value: OptimizeMethod): String = value.name

    @TypeConverter
    fun toOptimizeMethod(value: String): OptimizeMethod =
        runCatching { OptimizeMethod.valueOf(value) }.getOrDefault(OptimizeMethod.BY_DISTANCE)

    @TypeConverter
    fun fromStopPriority(value: StopPriority): String = value.name

    @TypeConverter
    fun toStopPriority(value: String): StopPriority =
        runCatching { StopPriority.valueOf(value) }.getOrDefault(StopPriority.NORMAL)

    @TypeConverter
    fun fromStopStatus(value: StopStatus): String = value.name

    @TypeConverter
    fun toStopStatus(value: String): StopStatus =
        runCatching { StopStatus.valueOf(value) }.getOrDefault(StopStatus.PENDING)
}

@Database(
    entities = [
        RouteEntity::class,
        StopEntity::class,
        ContactEntity::class,
        VisitRecordEntity::class,
        MessageTemplateEntity::class,
        GeocodingCacheEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(RoutePilotConverters::class)
abstract class RoutePilotDatabase : RoomDatabase() {
    abstract fun routeDao(): RouteDao
    abstract fun stopDao(): StopDao
    abstract fun contactDao(): ContactDao
    abstract fun visitRecordDao(): VisitRecordDao
    abstract fun messageTemplateDao(): MessageTemplateDao
    abstract fun geocodingCacheDao(): GeocodingCacheDao

    companion object {
        const val DATABASE_NAME = "route_pilot.db"

        // Migration stubs for forward-compatible schema evolution
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routes ADD COLUMN streetPolylineJson TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE routes ADD COLUMN isOptimized INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for v2 -> v3 schema additions
            }
        }
    }
}
