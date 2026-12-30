package com.sortbox.sms.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SmsMessageEntity::class,
        SenderOverrideEntity::class,
        TokenFeedbackEntity::class,
        ThreadMetaEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(SortboxConverters::class)
abstract class SortboxDatabase : RoomDatabase() {
    abstract fun smsDao(): SmsDao

    companion object {
        @Volatile
        private var INSTANCE: SortboxDatabase? = null

        fun getInstance(context: Context): SortboxDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SortboxDatabase::class.java,
                    "sortbox_offline.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
