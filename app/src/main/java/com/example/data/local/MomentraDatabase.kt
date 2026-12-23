package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        MediaChunkEntity::class,
        ClipEntity::class,
        TimelineSegmentEntity::class,
        CaptionCueEntity::class,
        CaptionPresetEntity::class,
        ExportEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MomentraDatabase : RoomDatabase() {
    abstract fun momentraDao(): MomentraDao

    companion object {
        @Volatile
        private var INSTANCE: MomentraDatabase? = null

        fun getInstance(context: Context): MomentraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MomentraDatabase::class.java,
                    "momentra_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
