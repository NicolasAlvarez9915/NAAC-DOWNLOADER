package com.naac.downloader.data.share

import com.naac.downloader.domain.model.CopyProgress
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class StreamingFileCopier {
    suspend fun copy(
        input: InputStream,
        output: OutputStream,
        totalBytes: Long?,
        onProgress: (CopyProgress) -> Unit,
    ): Long {
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        var bytesCopied = 0L
        onProgress(CopyProgress(bytesCopied, totalBytes))

        while (true) {
            currentCoroutineContext().ensureActive()
            val bytesRead = input.read(buffer)
            if (bytesRead < 0) break
            if (bytesRead == 0) continue

            output.write(buffer, 0, bytesRead)
            bytesCopied += bytesRead
            onProgress(CopyProgress(bytesCopied, totalBytes))
        }

        output.flush()
        return bytesCopied
    }

    private companion object {
        const val COPY_BUFFER_SIZE = 64 * 1024
    }
}
