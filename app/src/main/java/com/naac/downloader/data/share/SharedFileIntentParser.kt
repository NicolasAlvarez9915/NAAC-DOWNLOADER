package com.naac.downloader.data.share

import android.content.ClipData
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Parcelable
import android.provider.OpenableColumns
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SharedFileNameSanitizer
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileRequest
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SharedContentMetadata(
    val displayName: String?,
    val sizeBytes: Long?,
)

interface SharedContentAccess {
    fun queryMetadata(uri: Uri): SharedContentMetadata?

    fun getType(uri: Uri): String?

    fun openInputStream(uri: Uri): InputStream?
}

class AndroidSharedContentAccess(
    private val contentResolver: ContentResolver,
) : SharedContentAccess {
    override fun queryMetadata(uri: Uri): SharedContentMetadata? =
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                SharedContentMetadata(
                    displayName = nameIndex.takeIf { it >= 0 }?.let(cursor::getString),
                    sizeBytes = sizeIndex
                        .takeIf { it >= 0 && !cursor.isNull(it) }
                        ?.let(cursor::getLong)
                        ?.takeIf { it >= 0 },
                )
            }
        }

    override fun getType(uri: Uri): String? = contentResolver.getType(uri)

    override fun openInputStream(uri: Uri): InputStream? =
        contentResolver.openInputStream(uri)
}

interface SharedFileIntentParser {
    fun extractRequest(intent: Intent): SharedFileRequest

    suspend fun readMetadata(request: SharedFileRequest): IncomingSharedFile
}

class AndroidSharedFileIntentParser(
    private val contentAccess: SharedContentAccess,
) : SharedFileIntentParser {
    override fun extractRequest(intent: Intent): SharedFileRequest {
        val sourceUri = when (intent.action) {
            Intent.ACTION_SEND -> streamUri(intent)
                ?.takeIf(::isContentUri)
                ?: firstContentUri(intent.clipData)

            Intent.ACTION_VIEW -> intent.data
                ?.takeIf(::isContentUri)
                ?: firstContentUri(intent.clipData)

            else -> throw SharedFileException(SharedFileFailureReason.UNSUPPORTED_ACTION)
        } ?: throw SharedFileException(SharedFileFailureReason.MISSING_CONTENT_URI)

        return SharedFileRequest(
            id = UUID.randomUUID().toString(),
            sourceUri = sourceUri.toString(),
            sharedMimeType = intent.type,
        )
    }

    override suspend fun readMetadata(request: SharedFileRequest): IncomingSharedFile =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(request.sourceUri)
            try {
                val metadata = contentAccess.queryMetadata(uri)
                val mimeType = usableMimeType(contentAccess.getType(uri))
                    ?: usableMimeType(request.sharedMimeType)
                    ?: OCTET_STREAM_MIME
                val name = metadata?.displayName
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?.let(SharedFileNameSanitizer::sanitize)
                    ?: DEFAULT_SHARED_FILE_NAME
                val input = contentAccess.openInputStream(uri)
                    ?: throw SharedFileException(SharedFileFailureReason.UNREADABLE_CONTENT)
                input.use { }

                IncomingSharedFile(
                    requestId = request.id,
                    sourceUri = request.sourceUri,
                    displayName = name,
                    mimeType = mimeType,
                    sizeBytes = metadata?.sizeBytes?.takeIf { it >= 0 },
                )
            } catch (failure: SharedFileException) {
                throw failure
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: IOException) {
                throw SharedFileException(
                    reason = SharedFileFailureReason.UNREADABLE_CONTENT,
                    cause = failure,
                )
            } catch (failure: SecurityException) {
                throw SharedFileException(
                    reason = SharedFileFailureReason.UNREADABLE_CONTENT,
                    cause = failure,
                )
            } catch (failure: IllegalArgumentException) {
                throw SharedFileException(
                    reason = SharedFileFailureReason.UNREADABLE_CONTENT,
                    cause = failure,
                )
            } catch (failure: RuntimeException) {
                throw SharedFileException(
                    reason = SharedFileFailureReason.UNREADABLE_CONTENT,
                    cause = failure,
                )
            }
        }

    private fun streamUri(intent: Intent): Uri? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            }
            @Suppress("DEPRECATION")
            val extra = intent.getParcelableExtra<Parcelable>(Intent.EXTRA_STREAM)
            return extra as? Uri
    }

    private fun firstContentUri(clipData: ClipData?): Uri? {
        if (clipData == null) return null
        for (index in 0 until clipData.itemCount) {
            clipData.getItemAt(index).uri?.takeIf(::isContentUri)?.let { return it }
        }
        return null
    }

    private fun isContentUri(uri: Uri): Boolean =
        uri.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true)

    private fun usableMimeType(mimeType: String?): String? =
        mimeType
            ?.trim()
            ?.takeIf { value ->
                val slashIndex = value.indexOf('/')
                slashIndex > 0 &&
                    slashIndex < value.lastIndex &&
                    !value.contains('*') &&
                    value.none(Char::isWhitespace)
            }

    private companion object {
        const val DEFAULT_SHARED_FILE_NAME = "archivo-compartido"
        const val OCTET_STREAM_MIME = "application/octet-stream"
    }
}
