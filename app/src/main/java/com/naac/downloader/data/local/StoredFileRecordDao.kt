package com.naac.downloader.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StoredFileRecordDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: StoredFileRecordEntity)

    @Query("SELECT * FROM stored_file_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StoredFileRecordEntity?

    @Query("DELETE FROM stored_file_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        SELECT * FROM stored_file_records
        ORDER BY createdAtEpochMillis DESC, id ASC
        """,
    )
    fun observeAll(): Flow<List<StoredFileRecordEntity>>
}
