package com.naac.downloader.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StoredFileRecordEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class NaacDatabase : RoomDatabase() {
    abstract fun storedFileRecordDao(): StoredFileRecordDao

    companion object {
        private const val DATABASE_NAME = "naac-downloader.db"

        @Volatile
        private var instance: NaacDatabase? = null

        fun getInstance(context: Context): NaacDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NaacDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
