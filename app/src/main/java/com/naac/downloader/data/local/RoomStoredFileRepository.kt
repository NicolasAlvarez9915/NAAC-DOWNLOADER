package com.naac.downloader.data.local

import com.naac.downloader.domain.model.StoredFileRecord
import com.naac.downloader.domain.repository.StoredFileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomStoredFileRepository(
    private val dao: StoredFileRecordDao,
) : StoredFileRepository {
    override suspend fun insert(record: StoredFileRecord) {
        dao.insert(record.toEntity())
    }

    override suspend fun getById(id: String): StoredFileRecord? =
        dao.getById(id)?.toDomain()

    override suspend fun deleteById(id: String) {
        dao.deleteById(id)
    }

    override fun observeAll(): Flow<List<StoredFileRecord>> =
        dao.observeAll().map { records -> records.map(StoredFileRecordEntity::toDomain) }
}
