package com.naac.downloader.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.naac.downloader.ui.theme.NaacDownloaderTheme
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreenIdentifiesAppAndExplainsCurrentScope() {
        composeRule.setContent {
            NaacDownloaderTheme {
                HomeScreen()
            }
        }

        composeRule.onNodeWithText("Naac Downloader").assertIsDisplayed()
        composeRule
            .onNodeWithText(
                "La recepción y gestión de archivos estarán disponibles en una próxima etapa.",
            )
            .assertIsDisplayed()
    }
}
