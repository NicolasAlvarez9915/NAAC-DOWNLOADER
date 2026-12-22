package com.naac.downloader.ui.share

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileRequest
import com.naac.downloader.domain.model.SharedFileStorageKind
import com.naac.downloader.domain.model.StoredFileRecord
import com.naac.downloader.domain.repository.SharedFileStorage
import com.naac.downloader.domain.repository.StoredFileRepository
import com.naac.downloader.domain.usecase.SaveReceivedSharedFile
import com.naac.downloader.data.share.SharedFileIntentParser
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedFileFlowControllerTest {
    private lateinit var storage: BlockingStorage
    private lateinit var repository: MemoryStoredFileRepository
    private lateinit var parser: FakeParser
    private lateinit var controller: SharedFileFlowController

    @Before
    fun createController() {
        storage = BlockingStorage()
        repository = MemoryStoredFileRepository()
        parser = FakeParser()
        controller = SharedFileFlowController(
            parser = parser,
            saveReceivedSharedFile = SaveReceivedSharedFile(storage, repository),
            dispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun closeController() {
        controller.close()
    }

    @Test
    fun processesQueuedFilesInFifoWithOneSaveAtATime() = runBlocking {
        controller.receive(shareIntent("first"))
        assertEquals("first", readyFile().file.displayName)

        controller.saveToDownloads()
        assertEquals("first", storage.started.receive())

        controller.receive(shareIntent("second"))
        controller.receive(shareIntent("third"))
        assertEquals(2, controller.uiState.value.pendingCount)
        assertTrue(storage.started.tryReceive().isFailure)

        storage.release("first")
        assertEquals("second", readyFile().file.displayName)
        controller.saveToDownloads()
        assertEquals("second", storage.started.receive())

        storage.release("second")
        assertEquals("third", readyFile().file.displayName)
        controller.saveToDownloads()
        assertEquals("third", storage.started.receive())
        storage.release("third")

        controller.uiState.first { it.notice is SharedFileNotice.Saved }
        assertEquals(listOf("first", "second", "third"), repository.records.value.map { it.displayName })
    }

    @Test
    fun rejectsRequestsBeyondFivePendingItems() {
        controller.receive(shareIntent("active"))
        repeat(6) { index ->
            controller.receive(shareIntent("pending-$index"))
        }

        assertEquals(5, controller.uiState.value.pendingCount)
        assertEquals(SharedFileNotice.QueueFull, controller.uiState.value.notice)
        assertEquals("active", (controller.uiState.value.active as ActiveSharedFile.Ready).file.displayName)
    }

    @Test
    fun routesActionViewIntoTheExistingQueueOnce() = runBlocking {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://share/viewed"), "video/mp4")

        controller.receive(intent)

        val active = readyFile()
        assertEquals("viewed", active.file.displayName)
        assertEquals(1, parser.extractedRequestCount)
        assertEquals(1, parser.metadataReadCount)
    }

    private suspend fun readyFile(): ActiveSharedFile.Ready =
        controller.uiState.first { it.active is ActiveSharedFile.Ready }
            .active as ActiveSharedFile.Ready

    private fun shareIntent(id: String) =
        Intent(Intent.ACTION_SEND).setData(Uri.parse("content://share/$id"))

    private class FakeParser : SharedFileIntentParser {
        var extractedRequestCount = 0
            private set
        var metadataReadCount = 0
            private set

        override fun extractRequest(intent: Intent): SharedFileRequest {
            extractedRequestCount++
            val uri = requireNotNull(intent.data)
            return SharedFileRequest(
                sourceUri = uri.toString(),
                sharedMimeType = intent.type,
            )
        }

        override suspend fun readMetadata(request: SharedFileRequest): IncomingSharedFile {
            metadataReadCount++
            return IncomingSharedFile(
                requestId = request.id,
                sourceUri = request.sourceUri,
                displayName = request.sourceUri.substringAfterLast('/'),
                mimeType = "application/octet-stream",
                sizeBytes = 1L,
            )
        }
    }

    private class BlockingStorage : SharedFileStorage {
        val started = Channel<String>(Channel.UNLIMITED)
        private val releases = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

        override suspend fun save(
            file: IncomingSharedFile,
            destination: SharedFileDestination,
            onProgress: (CopyProgress) -> Unit,
        ): SavedSharedFile {
            started.send(file.displayName)
            releases.computeIfAbsent(file.displayName) { CompletableDeferred() }.await()
            return SavedSharedFile(
                contentUri = "content://saved/${file.displayName}",
                displayName = file.displayName,
                sizeBytes = file.sizeBytes ?: 0L,
                storageKind = SharedFileStorageKind.DOWNLOADS,
            )
        }

        override suspend fun delete(file: SavedSharedFile) = Unit

        fun release(name: String) {
            releases.computeIfAbsent(name) { CompletableDeferred() }.complete(Unit)
        }
    }

    private class MemoryStoredFileRepository : StoredFileRepository {
        val records = MutableStateFlow<List<StoredFileRecord>>(emptyList())

        override suspend fun insert(record: StoredFileRecord) {
            records.update { it + record }
        }

        override suspend fun getById(id: String): StoredFileRecord? =
            records.value.firstOrNull { it.id == id }

        override suspend fun deleteById(id: String) {
            records.update { rows -> rows.filterNot { it.id == id } }
        }

        override fun observeAll(): Flow<List<StoredFileRecord>> = records
    }
}
