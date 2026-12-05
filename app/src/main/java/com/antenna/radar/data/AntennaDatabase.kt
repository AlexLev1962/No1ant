package com.antenna.radar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.antenna.radar.model.AntennaPaper

@Database(entities = [AntennaPaper::class], version = 1, exportSchema = false)
abstract class AntennaDatabase : RoomDatabase() {
    abstract fun paperDao(): PaperDao

    companion object {
        @Volatile
        private var INSTANCE: AntennaDatabase? = null

        fun getInstance(context: Context): AntennaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AntennaDatabase::class.java,
                    "antenna_radar.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
