package com.naac.downloader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.platform.app.InstrumentationRegistry
import com.naac.downloader.ui.theme.NaacDownloaderTheme
import com.naac.downloader.ui.browser.BrowserController
import com.naac.downloader.ui.browser.IntegratedBrowserScreen
import com.naac.downloader.ui.link.ReceivedLinkFlowController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun initialContentShowsDownloadsSection() {
        composeRule.setContent {
            NaacDownloaderTheme {
                HomeScreen()
            }
        }

        composeRule.onNodeWithText("Naac Downloader").assertIsDisplayed()
        composeRule.onNodeWithText("Descargas").assertIsSelected()
        composeRule
            .onNodeWithText("Sin descargas todavía")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("La función de descargas aún no está disponible en esta versión.")
            .assertIsDisplayed()
    }

    @Test
    fun selectingFilesShowsItsEmptyState() {
        composeRule.setContent {
            NaacDownloaderTheme {
                HomeScreen()
            }
        }

        composeRule.onNodeWithText("Archivos").performClick()

        composeRule.onNodeWithText("Archivos").assertIsSelected()
        composeRule.onNodeWithText("Sin archivos").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "Comparte un archivo con Naac Downloader para guardarlo en Descargas.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun selectedSectionSurvivesSavedStateRestore() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            NaacDownloaderTheme {
                HomeScreen()
            }
        }

        composeRule.onNodeWithText("Archivos").performClick()
        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Archivos").assertIsSelected()
        composeRule.onNodeWithText("Sin archivos").assertIsDisplayed()
    }

    @Test
    fun clipboardIsAppliedOnlyAfterExplicitPasteAction() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val clipboardManager =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val url = "https://example.com/copied"
        clipboardManager.setPrimaryClip(ClipData.newPlainText("link", url))
        val controller = ReceivedLinkFlowController()

        composeRule.setContent {
            NaacDownloaderTheme {
                HomeScreen(receivedLinkController = controller)
            }
        }

        assertEquals(null, controller.uiState.value.receivedUrl)

        composeRule.onNodeWithText("Pegar enlace").performClick()
        composeRule.onNodeWithText(url).assertIsDisplayed()
        composeRule.onNodeWithText("Listo para continuar en una fase posterior.")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Descartar enlace").performClick()
        assertEquals(null, controller.uiState.value.receivedUrl)

        clipboardManager.setPrimaryClip(ClipData.newPlainText("", ""))
    }

    @Test
    fun opensBrowserWithoutReceivedLinkAndReturnsToDownloads() {
        val controller = BrowserController()
        composeRule.setContent {
            NaacDownloaderTheme {
                HomeScreen(browserController = controller)
            }
        }

        composeRule.onNodeWithText("Abrir navegador").performClick()
        composeRule.onNodeWithText("Navegador").assertIsDisplayed()
        composeRule.onNodeWithText("Dirección web").assertIsDisplayed()
        composeRule
            .onNodeWithText("Introduce una dirección HTTPS y pulsa Ir para navegar.")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Ir").performClick()
        composeRule.onNodeWithText("Escribe una dirección web.").assertIsDisplayed()

        composeRule.onNodeWithText("Cerrar navegador").performClick()
        composeRule.onNodeWithText("Descargas").assertIsSelected()
        composeRule.onNodeWithText("Abrir navegador").assertIsDisplayed()
    }

    @Test
    fun showsBrowserControlsAndStatusWhilePageIsLoading() {
        val controller = BrowserController()
        controller.open()
        controller.onPageStarted("https://example.com/loading")
        controller.onProgressChanged(12)

        composeRule.setContent {
            NaacDownloaderTheme {
                IntegratedBrowserScreen(controller)
            }
        }

        composeRule.onNodeWithText("Dirección web").assertIsDisplayed()
        composeRule.onNodeWithText("Cargando página...").assertIsDisplayed()
        composeRule.onNodeWithText("Detener").assertIsDisplayed()
    }
}
