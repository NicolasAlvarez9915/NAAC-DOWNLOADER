package com.naac.downloader.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.naac.downloader.domain.model.StoredFileOrigin
import com.naac.downloader.domain.model.StoredFileRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoredFileRepositoryTest {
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
    fun insertAndGetByIdPreservesMetadata() = runBlocking {
        val record = storedFileRecord()

        repository.insert(record)

        assertEquals(record, repository.getById(record.id))
        assertNull(repository.getById("00000000-0000-0000-0000-000000000099"))
    }

    @Test
    fun observesNewestRecordsFirst() = runBlocking {
        val older = storedFileRecord(
            id = "00000000-0000-0000-0000-000000000001",
            createdAtEpochMillis = 100L,
        )
        val newer = storedFileRecord(
            id = "00000000-0000-0000-0000-000000000002",
            createdAtEpochMillis = 200L,
            origin = StoredFileOrigin.DOWNLOADED,
        )

        repository.insert(older)
        repository.insert(newer)

        assertEquals(listOf(newer, older), repository.observeAll().first())
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsUnknownStoredOrigin(): Unit = runBlocking {
        database.storedFileRecordDao().insert(
            StoredFileRecordEntity(
                id = "00000000-0000-0000-0000-000000000003",
                displayName = "unknown-origin.txt",
                mimeType = "text/plain",
                sizeBytes = 1L,
                contentUri = "content://test/files/unknown-origin",
                origin = "UNKNOWN",
                createdAtEpochMillis = 300L,
                sha256 = null,
            ),
        )

        repository.getById("00000000-0000-0000-0000-000000000003")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeFileSize() {
        storedFileRecord(sizeBytes = -1L)
    }

    private fun storedFileRecord(
        id: String = "00000000-0000-0000-0000-000000000010",
        createdAtEpochMillis: Long = 123L,
        origin: StoredFileOrigin = StoredFileOrigin.RECEIVED,
        sizeBytes: Long? = 42L,
    ) = StoredFileRecord(
        id = id,
        displayName = "shared-document.pdf",
        mimeType = "application/pdf",
        sizeBytes = sizeBytes,
        contentUri = "content://test/files/shared-document",
        origin = origin,
        createdAtEpochMillis = createdAtEpochMillis,
        sha256 = "0123456789abcdef",
    )
}
