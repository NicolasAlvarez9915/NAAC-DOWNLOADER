package com.naac.downloader.domain.model

import java.util.UUID

enum class StoredFileOrigin {
    RECEIVED,
    DOWNLOADED;

    companion object {
        fun fromStorageValue(value: String): StoredFileOrigin = when (value) {
            RECEIVED.name -> RECEIVED
            DOWNLOADED.name -> DOWNLOADED
            else -> throw IllegalStateException("Stored file record has an unsupported origin")
        }
    }
}

data class StoredFileRecord(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val contentUri: String,
    val origin: StoredFileOrigin,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val sha256: String? = null,
) {
    init {
        require(displayName.isNotBlank()) { "Display name must not be blank" }
        require(contentUri.isNotBlank()) { "Content URI must not be blank" }
        require(sizeBytes == null || sizeBytes >= 0) { "File size must not be negative" }
    }
}
