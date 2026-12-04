package com.routepilot.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.routepilot.app.data.local.RoutePilotDatabase
import com.routepilot.app.data.local.dao.ContactDao
import com.routepilot.app.data.local.dao.GeocodingCacheDao
import com.routepilot.app.data.local.dao.MessageTemplateDao
import com.routepilot.app.data.local.dao.RouteDao
import com.routepilot.app.data.local.dao.StopDao
import com.routepilot.app.data.local.dao.VisitRecordDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RoutePilotDatabase {
        return Room.databaseBuilder(
            context,
            RoutePilotDatabase::class.java,
            RoutePilotDatabase.DATABASE_NAME
        )
            .addMigrations(
                RoutePilotDatabase.MIGRATION_1_2,
                RoutePilotDatabase.MIGRATION_2_3
            )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    // Seed default driver message templates on initial DB creation
                    db.execSQL(
                        """
                        INSERT INTO message_templates (title, body, channel, isDefault) VALUES
                        ('On the way (ETA)', 'Hello {name}, your delivery to {address} is on the way. Estimated arrival: {eta}.', 'ALL', 1),
                        ('Arrived at location', 'Hello {name}, I have arrived at {address} with your delivery.', 'ALL', 0),
                        ('Delivered / POD', 'Hello {name}, your order at {address} has been delivered. Notes: {notes}', 'ALL', 0),
                        ('Unable to reach', 'Hello {name}, we attempted delivery at {address} but could not reach you. Please reply to reschedule.', 'ALL', 0)
                        """.trimIndent()
                    )
                }
            })
            .fallbackToDestructiveMigration()
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }

    @Provides
    fun provideRouteDao(db: RoutePilotDatabase): RouteDao = db.routeDao()

    @Provides
    fun provideStopDao(db: RoutePilotDatabase): StopDao = db.stopDao()

    @Provides
    fun provideContactDao(db: RoutePilotDatabase): ContactDao = db.contactDao()

    @Provides
    fun provideVisitRecordDao(db: RoutePilotDatabase): VisitRecordDao = db.visitRecordDao()

    @Provides
    fun provideMessageTemplateDao(db: RoutePilotDatabase): MessageTemplateDao = db.messageTemplateDao()

    @Provides
    fun provideGeocodingCacheDao(db: RoutePilotDatabase): GeocodingCacheDao = db.geocodingCacheDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "RoutePilotAndroid/1.0 (https://routepilot.local)")
                    .build()
                chain.proceed(request)
            }
            .build()
    }
}
