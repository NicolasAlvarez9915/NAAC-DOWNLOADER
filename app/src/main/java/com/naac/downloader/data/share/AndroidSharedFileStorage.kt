package com.naac.downloader.data.share

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileNameSanitizer
import com.naac.downloader.domain.model.SharedFileStorageKind
import com.naac.downloader.domain.repository.SharedFileStorage
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

interface WritableSharedFileDestination {
    val contentUri: String
    val displayName: String
    val storageKind: SharedFileStorageKind

    fun openOutputStream(): OutputStream

    fun complete(): String

    fun delete(): Boolean
}

interface SharedFileDestinationFactory {
    fun create(
        destination: SharedFileDestination,
        requestedName: String,
        mimeType: String,
    ): WritableSharedFileDestination

    fun delete(file: SavedSharedFile): Boolean
}

class AndroidSharedFileDestinationFactory(
    private val contentResolver: ContentResolver,
) : SharedFileDestinationFactory {
    override fun create(
        destination: SharedFileDestination,
        requestedName: String,
        mimeType: String,
    ): WritableSharedFileDestination =
        when (destination) {
            SharedFileDestination.Downloads -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    throw IOException("MediaStore Downloads requires Android 10 or later")
                }
                createDownloadsDestination(requestedName, mimeType)
            }

            is SharedFileDestination.SafDocument -> {
                val uri = Uri.parse(destination.contentUri)
                if (!uri.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true)) {
                    throw IOException("The selected destination is not a content URI")
                }
                SafDocumentDestination(uri, requestedName, contentResolver)
            }
        }

    override fun delete(file: SavedSharedFile): Boolean {
        val uri = Uri.parse(file.contentUri)
        return when (file.storageKind) {
            SharedFileStorageKind.DOWNLOADS ->
                contentResolver.delete(uri, null, null) > 0

            SharedFileStorageKind.SAF_DOCUMENT ->
                DocumentsContract.deleteDocument(contentResolver, uri)
        }
    }

    private fun createDownloadsDestination(
        requestedName: String,
        mimeType: String,
    ): WritableSharedFileDestination {
        val displayName = chooseUnusedDownloadsName(requestedName)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                DOWNLOADS_RELATIVE_PATH,
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values,
        ) ?: throw IOException("Unable to create a Downloads item")
        return MediaStoreDownloadsDestination(uri, displayName, contentResolver)
    }

    private fun chooseUnusedDownloadsName(requestedName: String): String {
        val existingNames = mutableSetOf<String>()
        contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(DOWNLOADS_RELATIVE_PATH),
            null,
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            if (nameIndex >= 0) {
                while (cursor.moveToNext()) {
                    existingNames += cursor.getString(nameIndex)
                }
            }
        }

        if (requestedName !in existingNames) return requestedName
        var suffix = 1
        var candidate: String
        do {
            candidate = requestedName.withSuffix(suffix)
            suffix++
        } while (candidate in existingNames)
        return candidate
    }

    private fun String.withSuffix(suffix: Int): String {
        val extensionIndex = lastIndexOf('.')
        return if (extensionIndex > 0) {
            "${substring(0, extensionIndex)} ($suffix)${substring(extensionIndex)}"
        } else {
            "$this ($suffix)"
        }
    }

    private class MediaStoreDownloadsDestination(
        private val uri: Uri,
        override val displayName: String,
        private val contentResolver: ContentResolver,
    ) : WritableSharedFileDestination {
        override val contentUri: String = uri.toString()
        override val storageKind = SharedFileStorageKind.DOWNLOADS

        override fun openOutputStream(): OutputStream =
            contentResolver.openOutputStream(uri, "w")
                ?: throw FileNotFoundException("Unable to open the Downloads item")

        override fun complete(): String {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            if (contentResolver.update(uri, values, null, null) != 1) {
                throw IOException("Unable to publish the Downloads item")
            }
            val actualName = contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
            }
            return actualName?.takeIf(String::isNotBlank) ?: displayName
        }

        override fun delete(): Boolean =
            contentResolver.delete(uri, null, null) > 0
    }

    private class SafDocumentDestination(
        private val uri: Uri,
        override val displayName: String,
        private val contentResolver: ContentResolver,
    ) : WritableSharedFileDestination {
        override val contentUri: String = uri.toString()
        override val storageKind = SharedFileStorageKind.SAF_DOCUMENT

        override fun openOutputStream(): OutputStream =
            contentResolver.openOutputStream(uri, "w")
                ?: throw FileNotFoundException("Unable to open the selected document")

        override fun complete(): String {
            val actualName = contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
            }
            return actualName?.takeIf(String::isNotBlank) ?: displayName
        }

        override fun delete(): Boolean =
            DocumentsContract.deleteDocument(contentResolver, uri)
    }

    private companion object {
        val DOWNLOADS_RELATIVE_PATH = "${Environment.DIRECTORY_DOWNLOADS}/"
    }
}

class AndroidSharedFileStorage(
    private val contentAccess: SharedContentAccess,
    private val destinationFactory: SharedFileDestinationFactory,
    private val copier: StreamingFileCopier = StreamingFileCopier(),
) : SharedFileStorage {
    override suspend fun save(
        file: IncomingSharedFile,
        destination: SharedFileDestination,
        onProgress: (CopyProgress) -> Unit,
    ): SavedSharedFile {
        var target: WritableSharedFileDestination? = null
        try {
            return withContext(Dispatchers.IO) {
                val writableTarget = destinationFactory.create(
                    destination = destination,
                    requestedName = SharedFileNameSanitizer.sanitize(file.displayName),
                    mimeType = file.mimeType,
                )
                target = writableTarget

                val input = contentAccess.openInputStream(Uri.parse(file.sourceUri))
                    ?: throw SharedFileException(
                        SharedFileFailureReason.UNREADABLE_CONTENT,
                    )
                val bytesCopied = input.use { source ->
                    writableTarget.openOutputStream().use { output ->
                        copier.copy(
                            input = source,
                            output = output,
                            totalBytes = file.sizeBytes,
                            onProgress = onProgress,
                        )
                    }
                }
                val finalName = writableTarget.complete()
                SavedSharedFile(
                    contentUri = writableTarget.contentUri,
                    displayName = finalName,
                    sizeBytes = bytesCopied,
                    storageKind = writableTarget.storageKind,
                )
            }
        } catch (failure: Exception) {
            val cleanupFailed = target?.let { cleanupPartialDestination(it, failure) } ?: false
            if (failure is CancellationException) {
                throw failure
            }
            val sharedFailure = failure as? SharedFileException
            throw SharedFileException(
                reason = sharedFailure?.reason ?: SharedFileFailureReason.COPY_FAILED,
                cause = failure,
                cleanupFailed = cleanupFailed || sharedFailure?.cleanupFailed == true,
            )
        }
    }

    override suspend fun delete(file: SavedSharedFile) {
        withContext(Dispatchers.IO) {
            if (!destinationFactory.delete(file)) {
                throw IOException("Unable to remove the saved destination")
            }
        }
    }

    private suspend fun cleanupPartialDestination(
        destination: WritableSharedFileDestination,
        originalFailure: Exception,
    ): Boolean {
        return try {
            withContext(NonCancellable + Dispatchers.IO) {
                if (destination.delete()) {
                    false
                } else {
                    originalFailure.addSuppressed(IOException("Partial destination remains"))
                    true
                }
            }
        } catch (cleanupFailure: Exception) {
            originalFailure.addSuppressed(cleanupFailure)
            true
        }
    }

}
