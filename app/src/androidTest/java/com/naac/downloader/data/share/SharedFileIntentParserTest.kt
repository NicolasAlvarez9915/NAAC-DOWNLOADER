package com.naac.downloader.data.share

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naac.downloader.domain.model.SharedFileException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.InputStream

@RunWith(AndroidJUnit4::class)
class SharedFileIntentParserTest {
    private val sourceUri = Uri.parse("content://test.shared/files/report")

    @Test
    fun readsUriAndProviderMetadataFromExtraStream() = runBlocking {
        val parser = AndroidSharedFileIntentParser(
            FakeSharedContentAccess(
                metadata = SharedContentMetadata("report.pdf", 42L),
                mimeType = "application/pdf",
            ),
        )
        val intent = Intent(Intent.ACTION_SEND)
            .setType("application/octet-stream")
            .putExtra(Intent.EXTRA_STREAM, sourceUri)

        val request = parser.extractRequest(intent)
        val file = parser.readMetadata(request)

        assertEquals(sourceUri.toString(), file.sourceUri)
        assertEquals("report.pdf", file.displayName)
        assertEquals("application/pdf", file.mimeType)
        assertEquals(42L, file.sizeBytes)
    }

    @Test
    fun readsActionViewUriFromIntentData() = runBlocking {
        val parser = AndroidSharedFileIntentParser(
            FakeSharedContentAccess(
                metadata = SharedContentMetadata("video.mp4", 128L),
                mimeType = "video/mp4",
            ),
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(sourceUri, "video/mp4")

        val file = parser.readMetadata(parser.extractRequest(intent))

        assertEquals(sourceUri.toString(), file.sourceUri)
        assertEquals("video.mp4", file.displayName)
        assertEquals("video/mp4", file.mimeType)
    }

    @Test
    fun actionViewUsesClipDataWhenDataIsNotAContentUri() {
        val parser = AndroidSharedFileIntentParser(FakeSharedContentAccess())
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("https://example.invalid/video.mp4"), "video/mp4")
        intent.clipData = ClipData.newRawUri("shared file", sourceUri)

        val request = parser.extractRequest(intent)

        assertEquals(sourceUri.toString(), request.sourceUri)
    }

    @Test(expected = SharedFileException::class)
    fun rejectsActionViewWithNonContentUri() {
        val parser = AndroidSharedFileIntentParser(FakeSharedContentAccess())

        parser.extractRequest(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse("file:///private/video.mp4"), "video/mp4"),
        )
    }

    @Test
    fun usesFirstValidClipUriWhenExtraStreamIsNotContent() {
        val parser = AndroidSharedFileIntentParser(FakeSharedContentAccess())
        val clipData = ClipData.newRawUri("share", Uri.parse("file:///private/report"))
        clipData.addItem(ClipData.Item(sourceUri))
        val intent = Intent(Intent.ACTION_SEND)
            .putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///private/other"))
        intent.clipData = clipData

        val request = parser.extractRequest(intent)

        assertEquals(sourceUri.toString(), request.sourceUri)
    }

    @Test(expected = SharedFileException::class)
    fun rejectsTextOnlyShareWithoutReadingAnything() {
        val parser = AndroidSharedFileIntentParser(FakeSharedContentAccess())
        parser.extractRequest(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "https://example.invalid"),
        )
    }

    @Test
    fun usesSafeDefaultsWhenProviderOmitsMetadata() = runBlocking {
        val parser = AndroidSharedFileIntentParser(
            FakeSharedContentAccess(metadata = null, mimeType = null),
        )
        val request = parser.extractRequest(
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, sourceUri),
        )

        val file = parser.readMetadata(request)

        assertEquals("archivo-compartido", file.displayName)
        assertEquals("application/octet-stream", file.mimeType)
        assertEquals(null, file.sizeBytes)
    }

    @Test
    fun sanitizesPathSeparatorsInProviderFileName() = runBlocking {
        val parser = AndroidSharedFileIntentParser(
            FakeSharedContentAccess(
                metadata = SharedContentMetadata("../report.pdf", 42L),
            ),
        )
        val request = parser.extractRequest(
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, sourceUri),
        )

        assertEquals("_report.pdf", parser.readMetadata(request).displayName)
    }

    @Test(expected = SharedFileException::class)
    fun rejectsUriThatCannotBeOpened(): Unit = runBlocking {
        val parser = AndroidSharedFileIntentParser(
            FakeSharedContentAccess(openable = false),
        )
        val request = parser.extractRequest(
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, sourceUri),
        )

        parser.readMetadata(request)
    }

    private class FakeSharedContentAccess(
        private val metadata: SharedContentMetadata? =
            SharedContentMetadata("shared.bin", 3L),
        private val mimeType: String? = "application/octet-stream",
        private val openable: Boolean = true,
    ) : SharedContentAccess {
        override fun queryMetadata(uri: Uri): SharedContentMetadata? = metadata

        override fun getType(uri: Uri): String? = mimeType

        override fun openInputStream(uri: Uri): InputStream? =
            if (openable) ByteArrayInputStream(byteArrayOf(1, 2, 3)) else null
    }
}
