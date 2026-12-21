package com.naac.downloader.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.naac.downloader.domain.model.StoredFileOrigin
import com.naac.downloader.domain.model.StoredFileRecord

@Entity(tableName = "stored_file_records")
data class StoredFileRecordEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val contentUri: String,
    val origin: String,
    val createdAtEpochMillis: Long,
    val sha256: String?,
) {
    init {
        require(displayName.isNotBlank()) { "Display name must not be blank" }
        require(contentUri.isNotBlank()) { "Content URI must not be blank" }
        require(sizeBytes == null || sizeBytes >= 0) { "File size must not be negative" }
    }
}

internal fun StoredFileRecord.toEntity() = StoredFileRecordEntity(
    id = id,
    displayName = displayName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    contentUri = contentUri,
    origin = origin.name,
    createdAtEpochMillis = createdAtEpochMillis,
    sha256 = sha256,
)

internal fun StoredFileRecordEntity.toDomain() = StoredFileRecord(
    id = id,
    displayName = displayName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    contentUri = contentUri,
    origin = StoredFileOrigin.fromStorageValue(origin),
    createdAtEpochMillis = createdAtEpochMillis,
    sha256 = sha256,
)
