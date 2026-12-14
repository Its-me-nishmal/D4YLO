package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ActivityRoutineEntity::class,
        BehaviourEventEntity::class,
        AdaptationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class D4yloDatabase : RoomDatabase() {
    abstract fun d4yloDao(): D4yloDao

    companion object {
        @Volatile
        private var INSTANCE: D4yloDatabase? = null

        fun getInstance(context: Context): D4yloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    D4yloDatabase::class.java,
                    "d4ylo_companion.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
