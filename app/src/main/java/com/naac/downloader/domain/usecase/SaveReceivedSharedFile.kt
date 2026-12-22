package com.naac.downloader.domain.usecase

import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.StoredFileOrigin
import com.naac.downloader.domain.model.StoredFileRecord
import com.naac.downloader.domain.repository.SharedFileStorage
import com.naac.downloader.domain.repository.StoredFileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class SaveReceivedSharedFile(
    private val storage: SharedFileStorage,
    private val storedFileRepository: StoredFileRepository,
) {
    suspend operator fun invoke(
        file: IncomingSharedFile,
        destination: SharedFileDestination,
        onProgress: (CopyProgress) -> Unit,
    ): SavedSharedFile {
        val savedFile = storage.save(file, destination, onProgress)
        val record = StoredFileRecord(
            displayName = savedFile.displayName,
            mimeType = file.mimeType,
            sizeBytes = savedFile.sizeBytes,
            contentUri = savedFile.contentUri,
            origin = StoredFileOrigin.RECEIVED,
        )

        try {
            currentCoroutineContext().ensureActive()
            storedFileRepository.insert(record)
            currentCoroutineContext().ensureActive()
            return savedFile
        } catch (failure: Exception) {
            val cleanupFailures = mutableListOf<Exception>()
            withContext(NonCancellable) {
                try {
                    storedFileRepository.deleteById(record.id)
                } catch (cleanupFailure: Exception) {
                    cleanupFailures += cleanupFailure
                }
                try {
                    storage.delete(savedFile)
                } catch (cleanupFailure: Exception) {
                    cleanupFailures += cleanupFailure
                }
            }
            cleanupFailures.forEach(failure::addSuppressed)
            if (failure is CancellationException) {
                throw failure
            }
            throw SharedFileException(
                reason = SharedFileFailureReason.SAVE_FAILED,
                cause = failure,
                cleanupFailed = cleanupFailures.isNotEmpty(),
            )
        }
    }
}
