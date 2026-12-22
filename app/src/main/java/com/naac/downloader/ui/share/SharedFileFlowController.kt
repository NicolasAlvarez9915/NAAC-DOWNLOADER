package com.naac.downloader.ui.share

import android.content.Intent
import com.naac.downloader.data.share.SharedFileIntentParser
import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination
import com.naac.downloader.domain.model.SharedFileException
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileRequest
import com.naac.downloader.domain.usecase.SaveReceivedSharedFile
import java.io.IOException
import java.util.ArrayDeque
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart

sealed interface ActiveSharedFile {
    val requestId: String

    data class Loading(
        override val requestId: String,
    ) : ActiveSharedFile

    data class Ready(
        val file: IncomingSharedFile,
    ) : ActiveSharedFile {
        override val requestId: String = file.requestId
    }

    data class Saving(
        val file: IncomingSharedFile,
        val progress: CopyProgress,
    ) : ActiveSharedFile {
        override val requestId: String = file.requestId
    }
}

sealed interface SharedFileNotice {
    data class Saved(val file: SavedSharedFile) : SharedFileNotice

    data class Failed(
        val reason: SharedFileFailureReason,
        val cleanupFailed: Boolean = false,
    ) : SharedFileNotice

    data class Cancelled(val cleanupFailed: Boolean) : SharedFileNotice

    data object QueueFull : SharedFileNotice

    data object DestinationPickerCancelled : SharedFileNotice

    data object Skipped : SharedFileNotice
}

data class SharedFileUiState(
    val active: ActiveSharedFile? = null,
    val pendingCount: Int = 0,
    val notice: SharedFileNotice? = null,
)

class SharedFileFlowController(
    private val parser: SharedFileIntentParser,
    private val saveReceivedSharedFile: SaveReceivedSharedFile,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : AutoCloseable {
    private val lock = Any()
    private val pendingRequests = ArrayDeque<SharedFileRequest>()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutableUiState = MutableStateFlow(SharedFileUiState())

    private var activeRequest: SharedFileRequest? = null
    private var saveJob: Job? = null
    private var closed = false

    val uiState: StateFlow<SharedFileUiState> = mutableUiState.asStateFlow()

    fun receive(intent: Intent) {
        val request = try {
            parser.extractRequest(intent)
        } catch (failure: SharedFileException) {
            synchronized(lock) {
                if (!closed) {
                    mutableUiState.value = mutableUiState.value.copy(
                        notice = SharedFileNotice.Failed(failure.reason),
                    )
                }
            }
            return
        }

        synchronized(lock) {
            if (closed) return
            if (pendingRequests.size >= MAX_PENDING_REQUESTS) {
                mutableUiState.value = mutableUiState.value.copy(
                    notice = SharedFileNotice.QueueFull,
                )
                return
            }
            pendingRequests.addLast(request)
            mutableUiState.value = mutableUiState.value.copy(
                pendingCount = pendingRequests.size,
            )
            startNextRequestLocked()
        }
    }

    fun saveToDownloads() {
        saveCurrent(SharedFileDestination.Downloads)
    }

    fun saveToSafDocument(contentUri: String) {
        saveCurrent(SharedFileDestination.SafDocument(contentUri))
    }

    fun cancelCurrentSave() {
        synchronized(lock) {
            saveJob?.cancel()
        }
    }

    fun skipCurrentFile() {
        val requestId = synchronized(lock) {
            val ready = mutableUiState.value.active as? ActiveSharedFile.Ready
                ?: return
            ready.requestId
        }
        finishActive(requestId, SharedFileNotice.Skipped)
    }

    fun onDestinationPickerCancelled() {
        synchronized(lock) {
            if (mutableUiState.value.active is ActiveSharedFile.Ready) {
                mutableUiState.value = mutableUiState.value.copy(
                    notice = SharedFileNotice.DestinationPickerCancelled,
                )
            }
        }
    }

    fun dismissNotice() {
        synchronized(lock) {
            mutableUiState.value = mutableUiState.value.copy(notice = null)
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            pendingRequests.clear()
            activeRequest = null
            mutableUiState.value = SharedFileUiState()
        }
        scope.cancel()
    }

    private fun startNextRequestLocked() {
        if (closed || activeRequest != null) return
        val request = pendingRequests.pollFirst() ?: run {
            mutableUiState.value = mutableUiState.value.copy(pendingCount = 0)
            return
        }
        activeRequest = request
        mutableUiState.value = mutableUiState.value.copy(
            active = ActiveSharedFile.Loading(request.id),
            pendingCount = pendingRequests.size,
        )

        scope.launch {
            try {
                val file = parser.readMetadata(request)
                synchronized(lock) {
                    if (!closed && activeRequest?.id == request.id) {
                        mutableUiState.value = mutableUiState.value.copy(
                            active = ActiveSharedFile.Ready(file),
                            pendingCount = pendingRequests.size,
                        )
                    }
                }
            } catch (failure: SharedFileException) {
                finishActive(
                    request.id,
                    SharedFileNotice.Failed(failure.reason, failure.cleanupFailed),
                )
            } catch (failure: CancellationException) {
                if (!closed) {
                    finishActive(
                        request.id,
                        SharedFileNotice.Cancelled(failure.suppressed.isNotEmpty()),
                    )
                }
            } catch (failure: IOException) {
                finishActive(
                    request.id,
                    SharedFileNotice.Failed(SharedFileFailureReason.UNREADABLE_CONTENT),
                )
            } catch (failure: SecurityException) {
                finishActive(
                    request.id,
                    SharedFileNotice.Failed(SharedFileFailureReason.UNREADABLE_CONTENT),
                )
            }
        }
    }

    private fun saveCurrent(destination: SharedFileDestination) {
        synchronized(lock) {
            val active = mutableUiState.value.active as? ActiveSharedFile.Ready ?: return
            val request = activeRequest ?: return
            val file = active.file
            mutableUiState.value = mutableUiState.value.copy(
                active = ActiveSharedFile.Saving(
                    file = file,
                    progress = CopyProgress(bytesCopied = 0L, totalBytes = file.sizeBytes),
                ),
            )

            val job = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    val savedFile = saveReceivedSharedFile(
                        file = file,
                        destination = destination,
                    ) { progress ->
                        synchronized(lock) {
                            if (!closed && activeRequest?.id == request.id) {
                                mutableUiState.value = mutableUiState.value.copy(
                                    active = ActiveSharedFile.Saving(file, progress),
                                    pendingCount = pendingRequests.size,
                                )
                            }
                        }
                    }
                    finishActive(request.id, SharedFileNotice.Saved(savedFile))
                } catch (failure: SharedFileException) {
                    finishActive(
                        request.id,
                        SharedFileNotice.Failed(failure.reason, failure.cleanupFailed),
                    )
                } catch (failure: CancellationException) {
                    if (!closed) {
                        finishActive(
                            request.id,
                            SharedFileNotice.Cancelled(failure.suppressed.isNotEmpty()),
                        )
                    }
                }
            }
            saveJob = job
            job.start()
        }
    }

    private fun finishActive(requestId: String, notice: SharedFileNotice) {
        synchronized(lock) {
            if (closed || activeRequest?.id != requestId) return
            activeRequest = null
            saveJob = null
            mutableUiState.value = mutableUiState.value.copy(
                active = null,
                pendingCount = pendingRequests.size,
                notice = notice,
            )
            startNextRequestLocked()
        }
    }

    private companion object {
        const val MAX_PENDING_REQUESTS = 5
    }
}
