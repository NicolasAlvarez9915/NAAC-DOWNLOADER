package com.naac.downloader.ui.share

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.ui.theme.NaacDownloaderTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedFilePanelTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun presentsMetadataAndStartsSaveAction() {
        var saveRequested = false
        val file = IncomingSharedFile(
            requestId = "request-1",
            sourceUri = "content://shared/report",
            displayName = "report.pdf",
            mimeType = "application/pdf",
            sizeBytes = 42L,
        )

        composeRule.setContent {
            NaacDownloaderTheme {
                SharedFilePanel(
                    state = SharedFileUiState(
                        active = ActiveSharedFile.Ready(file),
                        pendingCount = 2,
                    ),
                    canSaveDirectlyToDownloads = true,
                    onSave = { saveRequested = true },
                    onCancelSave = {},
                    onSkipFile = {},
                    onDismissNotice = {},
                )
            }
        }

        composeRule.onNodeWithText("report.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("application/pdf").assertIsDisplayed()
        composeRule.onNodeWithText("42 bytes").assertIsDisplayed()
        composeRule.onNodeWithText("En cola: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar en Descargas").performClick()

        assertTrue(saveRequested)
    }

    @Test
    fun displaysClearErrorForSharesWithoutAFileUri() {
        composeRule.setContent {
            NaacDownloaderTheme {
                SharedFilePanel(
                    state = SharedFileUiState(
                        notice = SharedFileNotice.Failed(
                            SharedFileFailureReason.MISSING_CONTENT_URI,
                        ),
                    ),
                    canSaveDirectlyToDownloads = true,
                    onSave = {},
                    onCancelSave = {},
                    onSkipFile = {},
                    onDismissNotice = {},
                )
            }
        }

        composeRule
            .onNodeWithText(
                "La aplicación remitente no proporcionó un archivo legible. " +
                    "Comparte el archivo, no solo el texto o enlace.",
            )
            .assertIsDisplayed()
    }
}
