package com.yourteam.nextstop.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        BusEntity::class,
        RouteEntity::class,
        InvitedDriverEntity::class,
        CollegeConfigEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NextStopDatabase : RoomDatabase() {
    abstract fun nextStopDao(): NextStopDao

    companion object {
        @Volatile
        private var INSTANCE: NextStopDatabase? = null

        fun getInstance(context: Context): NextStopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NextStopDatabase::class.java,
                    "nextstop_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
