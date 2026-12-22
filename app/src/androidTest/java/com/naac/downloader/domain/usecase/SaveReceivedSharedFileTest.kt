package com.naac.downloader.domain.usecase

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.naac.downloader.data.local.NaacDatabase
import com.naac.downloader.data.local.RoomStoredFileRepository
import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileStorageKind
import com.naac.downloader.domain.model.StoredFileOrigin
import com.naac.downloader.domain.repository.SharedFileStorage
import com.naac.downloader.domain.repository.StoredFileRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SaveReceivedSharedFileTest {
    private lateinit var database: NaacDatabase
    private lateinit var repository: RoomStoredFileRepository

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            NaacDatabase::class.java,
        ).build()
        repository = RoomStoredFileRepository(database.storedFileRecordDao())
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertsRecordOnlyAfterStorageCompletes() = runBlocking {
        val storage = DeferredStorage()
        val useCase = SaveReceivedSharedFile(storage, repository)
        val save = async {
            useCase(sharedFile, SharedFileDestination.Downloads) {}
        }

        storage.started.await()
        assertTrue(repository.observeAll().first().isEmpty())
        storage.result.complete(savedFile)
        save.await()

        val record = repository.observeAll().first().single()
        assertEquals(StoredFileOrigin.RECEIVED, record.origin)
        assertEquals(savedFile.contentUri, record.contentUri)
        assertEquals(savedFile.sizeBytes, record.sizeBytes)
    }

    @Test
    fun copyFailureDoesNotInsertRecord() = runBlocking {
        val useCase = SaveReceivedSharedFile(
            FailingStorage(),
            repository,
        )

        try {
            useCase(sharedFile, SharedFileDestination.Downloads) {}
            throw AssertionError("Expected the copy failure to reach the caller")
        } catch (expected: SharedFileException) {
            assertEquals(SharedFileFailureReason.COPY_FAILED, expected.reason)
        }

        assertTrue(repository.observeAll().first().isEmpty())
    }

    @Test
    fun removesCompletedFileWhenRoomInsertFails() = runBlocking {
        val storage = SuccessfulStorage()
        val useCase = SaveReceivedSharedFile(storage, FailingRecordRepository())

        try {
            useCase(sharedFile, SharedFileDestination.Downloads) {}
            throw AssertionError("Expected the Room failure to reach the caller")
        } catch (failure: SharedFileException) {
            assertEquals(SharedFileFailureReason.SAVE_FAILED, failure.reason)
        }

        assertTrue(storage.destinationDeleted)
    }

    private class DeferredStorage : SharedFileStorage {
        val started = CompletableDeferred<Unit>()
        val result = CompletableDeferred<SavedSharedFile>()

        override suspend fun save(
            file: IncomingSharedFile,
            destination: SharedFileDestination,
            onProgress: (CopyProgress) -> Unit,
        ): SavedSharedFile {
            started.complete(Unit)
            return result.await()
        }

        override suspend fun delete(file: SavedSharedFile) = Unit
    }

    private class FailingStorage : SharedFileStorage {
        override suspend fun save(
            file: IncomingSharedFile,
            destination: SharedFileDestination,
            onProgress: (CopyProgress) -> Unit,
        ): SavedSharedFile {
            throw SharedFileException(SharedFileFailureReason.COPY_FAILED)
        }

        override suspend fun delete(file: SavedSharedFile) = Unit
    }

    private class SuccessfulStorage : SharedFileStorage {
        var destinationDeleted = false
            private set

        override suspend fun save(
            file: IncomingSharedFile,
            destination: SharedFileDestination,
            onProgress: (CopyProgress) -> Unit,
        ): SavedSharedFile = savedFile

        override suspend fun delete(file: SavedSharedFile) {
            destinationDeleted = true
        }
    }

    private class FailingRecordRepository : StoredFileRepository {
        override suspend fun insert(record: com.naac.downloader.domain.model.StoredFileRecord) {
            throw IllegalStateException("synthetic Room failure")
        }

        override suspend fun getById(id: String) = null

        override suspend fun deleteById(id: String) = Unit

        override fun observeAll(): Flow<List<com.naac.downloader.domain.model.StoredFileRecord>> =
            flowOf(emptyList())
    }

    private companion object {
        val sharedFile = IncomingSharedFile(
            requestId = "request-1",
            sourceUri = "content://source/shared",
            displayName = "shared.pdf",
            mimeType = "application/pdf",
            sizeBytes = 128L,
        )

        val savedFile = SavedSharedFile(
            contentUri = "content://destination/recorded",
            displayName = "shared.pdf",
            sizeBytes = 128L,
            storageKind = SharedFileStorageKind.DOWNLOADS,
        )
    }
}
