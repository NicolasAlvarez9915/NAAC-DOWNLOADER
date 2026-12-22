package com.naac.downloader.ui.link

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naac.downloader.data.share.SharedLinkValidationError
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceivedLinkFlowControllerTest {
    @Test
    fun receivesTextFromIntentExtraAndClipDataFallback() {
        val controller = ReceivedLinkFlowController()

        controller.receive(
            Intent(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_TEXT, "Ve esto https://example.com/first"),
        )
        assertEquals(
            "https://example.com/first",
            controller.uiState.value.receivedUrl,
        )

        val clipIntent = Intent(Intent.ACTION_SEND)
        clipIntent.clipData = ClipData.newPlainText(
            "shared link",
            "https://example.com/from-clip",
        )
        controller.receive(clipIntent)
        assertEquals(
            "https://example.com/from-clip",
            controller.uiState.value.receivedUrl,
        )

        val mixedIntent = Intent(Intent.ACTION_SEND)
            .putExtra(Intent.EXTRA_TEXT, "hola")
        val mixedClipData = ClipData.newRawUri(
            "thumbnail",
            Uri.parse("content://share/thumbnail"),
        )
        mixedClipData.addItem(ClipData.Item("https://example.com/also-from-clip"))
        mixedIntent.clipData = mixedClipData
        controller.receive(mixedIntent)
        assertEquals(
            "https://example.com/also-from-clip",
            controller.uiState.value.receivedUrl,
        )
    }

    @Test
    fun rejectsInvalidInputWithoutRemovingCurrentLinkAndCanReplaceOrDismiss() {
        val controller = ReceivedLinkFlowController()
        controller.paste("https://example.com/first")

        controller.paste("javascript:alert(1)")
        assertEquals(
            "https://example.com/first",
            controller.uiState.value.receivedUrl,
        )
        assertEquals(
            SharedLinkValidationError.UNSUPPORTED_SCHEME,
            controller.uiState.value.validationError,
        )

        controller.paste("https://example.com/second")
        assertEquals(
            "https://example.com/second",
            controller.uiState.value.receivedUrl,
        )
        assertEquals(null, controller.uiState.value.validationError)

        controller.dismissLink()
        assertEquals(ReceivedLinkUiState(), controller.uiState.value)
    }

    @Test
    fun repeatedSameLinkDoesNotCreateAdditionalState() {
        val controller = ReceivedLinkFlowController()
        controller.paste("https://example.com/video")
        val acceptedState = controller.uiState.value

        controller.paste("https://example.com/video")

        assertEquals(acceptedState, controller.uiState.value)
    }

    @Test
    fun showsRecoverableErrorWhenSharedTextHasNoUrl() {
        val controller = ReceivedLinkFlowController()

        controller.receive(
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "hola"),
        )

        assertEquals(null, controller.uiState.value.receivedUrl)
        assertEquals(
            SharedLinkValidationError.NO_WEB_URL,
            controller.uiState.value.validationError,
        )
    }
}
