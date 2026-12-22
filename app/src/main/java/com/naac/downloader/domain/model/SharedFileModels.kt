package com.naac.downloader.domain.model

import java.io.IOException
import java.util.UUID

data class SharedFileRequest(
    val id: String = UUID.randomUUID().toString(),
    val sourceUri: String,
    val sharedMimeType: String?,
)

data class IncomingSharedFile(
    val requestId: String,
    val sourceUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long?,
)

data class CopyProgress(
    val bytesCopied: Long,
    val totalBytes: Long?,
)

enum class SharedFileFailureReason {
    UNSUPPORTED_ACTION,
    MISSING_CONTENT_URI,
    UNREADABLE_CONTENT,
    COPY_FAILED,
    SAVE_FAILED,
}

class SharedFileException(
    val reason: SharedFileFailureReason,
    cause: Throwable? = null,
    val cleanupFailed: Boolean = false,
) : IOException(cause)

enum class SharedFileStorageKind {
    DOWNLOADS,
    SAF_DOCUMENT,
}

sealed interface SharedFileDestination {
    data object Downloads : SharedFileDestination

    data class SafDocument(val contentUri: String) : SharedFileDestination
}

data class SavedSharedFile(
    val contentUri: String,
    val displayName: String,
    val sizeBytes: Long,
    val storageKind: SharedFileStorageKind,
)
