package com.naac.downloader.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.naac.downloader.ui.theme.NaacDownloaderTheme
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
                "La recepción y administración de archivos aún no está disponible; " +
                    "se implementará en una etapa posterior.",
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
}
