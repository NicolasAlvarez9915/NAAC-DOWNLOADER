package com.naac.downloader.data.share

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileStorageKind
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidSharedFileStorageTest {
    @Test
    fun writesAndPublishesDownloadsItemWithoutOverwritingSource() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val payload = ByteArray(4096) { index -> (index % 251).toByte() }
        val sourceName = "naac-task004-${UUID.randomUUID()}.bin"
        val sourceUri = createPendingSource(resolver, payload, sourceName)
        var savedFile: SavedSharedFile? = null

        try {
            publishSource(resolver, sourceUri)
            val storage = AndroidSharedFileStorage(
                contentAccess = AndroidSharedContentAccess(resolver),
                destinationFactory = AndroidSharedFileDestinationFactory(resolver),
            )

            val result = storage.save(
                file = sharedFile(sourceUri.toString(), payload.size.toLong())
                    .copy(displayName = sourceName),
                destination = SharedFileDestination.Downloads,
                onProgress = {},
            )
            savedFile = result

            assertTrue(result.displayName != sourceName)
            val savedBytes = resolver.openInputStream(Uri.parse(result.contentUri))!!
                .use(InputStream::readBytes)
            assertArrayEquals(payload, savedBytes)
            assertEquals(payload.size.toLong(), result.sizeBytes)
            assertEquals(0, pendingValue(resolver, Uri.parse(result.contentUri)))
            assertArrayEquals(payload, resolver.openInputStream(sourceUri)!!.use(InputStream::readBytes))
        } finally {
            savedFile?.let { resolver.delete(Uri.parse(it.contentUri), null, null) }
            resolver.delete(sourceUri, null, null)
        }
    }

    @Test
    fun removesPartialDestinationAfterReadFailure() = runBlocking {
        val destination = FakeWritableDestination()
        val storage = AndroidSharedFileStorage(
            contentAccess = FakeSharedContentAccess(
                inputStream = object : InputStream() {
                    override fun read(): Int = throw IOException("synthetic read failure")

                    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                        throw IOException("synthetic read failure")
                },
            ),
            destinationFactory = FakeDestinationFactory(destination),
        )

        try {
            storage.save(
                file = sharedFile("content://source/shared", 1L),
                destination = SharedFileDestination.Downloads,
                onProgress = {},
            )
            throw AssertionError("Expected read failure")
        } catch (failure: SharedFileException) {
            assertEquals(SharedFileFailureReason.COPY_FAILED, failure.reason)
        }

        assertTrue(destination.deleted)
    }

    @Test
    fun removesPartialDestinationAfterWriteFailure() = runBlocking {
        val destination = FakeWritableDestination(failOnWrite = true)
        val storage = AndroidSharedFileStorage(
            contentAccess = FakeSharedContentAccess(
                inputStream = ByteArrayInputStream(byteArrayOf(1, 2, 3)),
            ),
            destinationFactory = FakeDestinationFactory(destination),
        )

        try {
            storage.save(
                file = sharedFile("content://source/shared", 3L),
                destination = SharedFileDestination.Downloads,
                onProgress = {},
            )
            throw AssertionError("Expected write failure")
        } catch (failure: SharedFileException) {
            assertEquals(SharedFileFailureReason.COPY_FAILED, failure.reason)
        }

        assertTrue(destination.deleted)
    }

    @Test
    fun cancellationRemovesPartialDestination() = runBlocking {
        val destination = FakeWritableDestination()
        val storage = AndroidSharedFileStorage(
            contentAccess = FakeSharedContentAccess(
                inputStream = ByteArrayInputStream(ByteArray(128 * 1024)),
            ),
            destinationFactory = FakeDestinationFactory(destination),
        )
        val parentJob = Job()
        val scope = CoroutineScope(parentJob + Dispatchers.Unconfined)
        val saveJob = scope.launch {
            storage.save(
                file = sharedFile("content://source/shared", null),
                destination = SharedFileDestination.Downloads,
            ) { progress ->
                if (progress.bytesCopied > 0) parentJob.cancel()
            }
        }

        saveJob.join()

        assertTrue(saveJob.isCancelled)
        assertTrue(destination.deleted)
    }

    private fun createPendingSource(
        resolver: ContentResolver,
        payload: ByteArray,
        displayName: String,
    ): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw AssertionError("Could not create synthetic source")
        resolver.openOutputStream(uri, "w")!!.use { it.write(payload) }
        return uri
    }

    private fun publishSource(resolver: ContentResolver, uri: Uri) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        check(resolver.update(uri, values, null, null) == 1)
    }

    private fun pendingValue(resolver: ContentResolver, uri: Uri): Int {
        return resolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.IS_PENDING),
            null,
            null,
            null,
        )!!.use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }
    }

    private fun sharedFile(uri: String, size: Long?) = IncomingSharedFile(
        requestId = "test-request",
        sourceUri = uri,
        displayName = "shared.bin",
        mimeType = "application/octet-stream",
        sizeBytes = size,
    )

    private class FakeSharedContentAccess(
        private val inputStream: InputStream,
    ) : SharedContentAccess {
        override fun queryMetadata(uri: Uri): SharedContentMetadata? = null

        override fun getType(uri: Uri): String? = null

        override fun openInputStream(uri: Uri): InputStream = inputStream
    }

    private class FakeDestinationFactory(
        private val destination: FakeWritableDestination,
    ) : SharedFileDestinationFactory {
        override fun create(
            destination: SharedFileDestination,
            requestedName: String,
            mimeType: String,
        ): WritableSharedFileDestination = this.destination

        override fun delete(file: SavedSharedFile): Boolean = destination.delete()
    }

    private class FakeWritableDestination(
        private val failOnWrite: Boolean = false,
    ) : WritableSharedFileDestination {
        private val output = ByteArrayOutputStream()

        override val contentUri = "content://destination/partial"
        override val displayName = "shared.bin"
        override val storageKind = SharedFileStorageKind.DOWNLOADS
        var deleted = false
            private set

        override fun openOutputStream(): OutputStream =
            if (failOnWrite) {
                object : OutputStream() {
                    override fun write(value: Int) {
                        throw IOException("synthetic write failure")
                    }

                    override fun write(buffer: ByteArray, offset: Int, length: Int) {
                        throw IOException("synthetic write failure")
                    }
                }
            } else {
                output
            }

        override fun complete(): String = displayName

        override fun delete(): Boolean {
            deleted = true
            return true
        }
    }
}
