package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BridgeLinkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BridgeDatabase : RoomDatabase() {

    abstract fun bridgeLinkDao(): BridgeLinkDao

    companion object {
        @Volatile
        private var INSTANCE: BridgeDatabase? = null

        fun getInstance(context: Context): BridgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BridgeDatabase::class.java,
                    "apple_maps_bridge.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
