package com.naac.downloader.data.share

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naac.downloader.domain.model.CopyProgress
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StreamingFileCopierTest {
    private val copier = StreamingFileCopier()

    @Test
    fun copiesLargeInputInBoundedChunksAndReportsProgress() = runBlocking {
        val totalBytes = 2L * 1024 * 1024
        val output = ByteArrayOutputStream()
        val progress = mutableListOf<CopyProgress>()

        val copied = copier.copy(
            input = GeneratedInputStream(totalBytes),
            output = output,
            totalBytes = totalBytes,
            onProgress = progress::add,
        )

        assertEquals(totalBytes, copied)
        assertEquals(totalBytes.toInt(), output.size())
        assertEquals(totalBytes, progress.last().bytesCopied)
        assertTrue(
            progress.zipWithNext().all { (previous, next) ->
                next.bytesCopied - previous.bytesCopied <= 64 * 1024
            },
        )
    }

    @Test(expected = IOException::class)
    fun surfacesReadFailure(): Unit = runBlocking {
        copier.copy(
            input = object : InputStream() {
                override fun read(): Int = throw IOException("synthetic read failure")

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    throw IOException("synthetic read failure")
            },
            output = ByteArrayOutputStream(),
            totalBytes = null,
            onProgress = {},
        )
    }

    @Test(expected = IOException::class)
    fun surfacesWriteFailure(): Unit = runBlocking {
        copier.copy(
            input = GeneratedInputStream(10L),
            output = object : OutputStream() {
                override fun write(value: Int) {
                    throw IOException("synthetic write failure")
                }

                override fun write(buffer: ByteArray, offset: Int, length: Int) {
                    throw IOException("synthetic write failure")
                }
            },
            totalBytes = 10L,
            onProgress = {},
        )
    }

    @Test
    fun stopsCopyingWhenCancelled() = runBlocking {
        val parentJob = Job()
        val scope = CoroutineScope(parentJob + Dispatchers.Unconfined)
        val copyJob = scope.launch {
            copier.copy(
                input = GeneratedInputStream(Long.MAX_VALUE),
                output = ByteArrayOutputStream(),
                totalBytes = null,
            ) { progress ->
                if (progress.bytesCopied > 0) parentJob.cancel()
            }
        }

        copyJob.join()

        assertTrue(copyJob.isCancelled)
    }

    private class GeneratedInputStream(
        private var remaining: Long,
    ) : InputStream() {
        private var nextByte = 0

        override fun read(): Int {
            if (remaining <= 0) return -1
            remaining--
            val value = nextByte
            nextByte = (nextByte + 1) and 0xFF
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining <= 0) return -1
            val count = minOf(length.toLong(), remaining).toInt()
            for (index in 0 until count) {
                buffer[offset + index] = nextByte.toByte()
                nextByte = (nextByte + 1) and 0xFF
            }
            remaining -= count
            return count
        }
    }
}
