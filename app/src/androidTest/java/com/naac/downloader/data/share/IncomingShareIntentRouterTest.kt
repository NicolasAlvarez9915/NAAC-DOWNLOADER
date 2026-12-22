package com.naac.downloader.data.share

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IncomingShareIntentRouterTest {
    @Test
    fun routesPlainTextSharesToLinkReceiver() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://example.com/video")

        assertEquals(
            IncomingShareDestination.LINK_RECEIVER,
            IncomingShareIntentRouter.destinationFor(intent),
        )
    }

    @Test
    fun routesValidSharedUrlBeforeContentThumbnail() {
        val contentUri = Uri.parse("content://share/file")
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://example.com/video")
            .putExtra(Intent.EXTRA_STREAM, contentUri)

        assertEquals(
            IncomingShareDestination.LINK_RECEIVER,
            IncomingShareIntentRouter.destinationFor(intent),
        )
    }

    @Test
    fun routesClipDataUrlBeforeContentThumbnailWhenExtraTextHasNoUrl() {
        val clipData = ClipData.newRawUri(
            "preview",
            Uri.parse("content://share/thumbnail"),
        )
        clipData.addItem(ClipData.Item("Watch this https://example.com/video"))
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "hola")
        intent.clipData = clipData

        assertEquals(
            IncomingShareDestination.LINK_RECEIVER,
            IncomingShareIntentRouter.destinationFor(intent),
        )
    }

    @Test
    fun routesTextWithoutUrlToFileHandlerWhenContentUriExists() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "hola")
            .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://share/file"))

        assertEquals(
            IncomingShareDestination.FILE_HANDLER,
            IncomingShareIntentRouter.destinationFor(intent),
        )
    }

    @Test
    fun routesTextWithoutUrlOrFileUriToLinkReceiverForRecoverableError() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "hola")

        assertEquals(
            IncomingShareDestination.LINK_RECEIVER,
            IncomingShareIntentRouter.destinationFor(intent),
        )
    }

    @Test
    fun keepsVideoFileSharesAndActionViewInFileHandler() {
        val sendIntent = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, Uri.parse("content://share/video"))
        val viewIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://share/viewed"), "video/mp4")

        assertEquals(
            IncomingShareDestination.FILE_HANDLER,
            IncomingShareIntentRouter.destinationFor(sendIntent),
        )
        assertEquals(
            IncomingShareDestination.FILE_HANDLER,
            IncomingShareIntentRouter.destinationFor(viewIntent),
        )
    }

    @Test
    fun ignoresUnrelatedActions() {
        assertEquals(
            IncomingShareDestination.IGNORE,
            IncomingShareIntentRouter.destinationFor(Intent(Intent.ACTION_MAIN)),
        )
    }
}
