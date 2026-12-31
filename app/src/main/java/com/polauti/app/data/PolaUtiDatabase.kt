package com.polauti.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PolaUtiDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var instance: PolaUtiDatabase? = null

        fun getInstance(context: Context): PolaUtiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PolaUtiDatabase::class.java,
                    "pola_uti.db",
                ).build().also { instance = it }
            }
        }
    }
}
