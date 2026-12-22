package com.naac.downloader.domain.repository

import com.naac.downloader.domain.model.StoredFileRecord
import kotlinx.coroutines.flow.Flow

interface StoredFileRepository {
    suspend fun insert(record: StoredFileRecord)

    suspend fun getById(id: String): StoredFileRecord?

    suspend fun deleteById(id: String)

    fun observeAll(): Flow<List<StoredFileRecord>>
}
