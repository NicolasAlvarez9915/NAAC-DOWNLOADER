package com.naac.downloader.ui.browser

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrowserControllerTest {
    @Test
    fun validHttpsAddressCreatesNavigationRequest() {
        val controller = BrowserController()
        controller.open()
        controller.setAddress("example.com/page")

        controller.navigateAddress()

        assertEquals(
            "https://example.com/page",
            controller.uiState.value.navigationRequest?.url,
        )
        assertTrue(controller.uiState.value.isLoading)
        assertEquals(null, controller.uiState.value.notice)
    }

    @Test
    fun httpAndInvalidSchemesDoNotCreateNavigationRequests() {
        val controller = BrowserController()
        controller.open("http://example.com/video")

        assertEquals(BrowserNotice.HTTPS_REQUIRED, controller.uiState.value.notice)
        assertEquals(null, controller.uiState.value.navigationRequest)
        assertFalse(controller.uiState.value.isLoading)

        controller.setAddress("javascript:alert(1)")
        controller.navigateAddress()

        assertEquals(BrowserNotice.UNSUPPORTED_SCHEME, controller.uiState.value.notice)
        assertEquals(null, controller.uiState.value.navigationRequest)
    }

    @Test
    fun loadingControlsAndBackActionUpdateBrowserState() {
        val controller = BrowserController()
        controller.open("https://example.com")

        assertTrue(controller.onPageStarted("https://example.com"))
        controller.onProgressChanged(45)
        assertEquals(45, controller.uiState.value.progress)
        controller.onPageFinished("https://example.com/next", canGoBack = true)
        assertFalse(controller.uiState.value.isLoading)
        assertTrue(controller.uiState.value.canGoBack)
        assertEquals(100, controller.uiState.value.progress)
        assertEquals(
            BrowserBackAction.GO_BACK,
            controller.handleBack(canGoBack = true),
        )

        controller.onReloadStarted()
        assertTrue(controller.uiState.value.isLoading)
        controller.onLoadingStopped()
        assertFalse(controller.uiState.value.isLoading)
        assertEquals(
            BrowserBackAction.CLOSE_BROWSER,
            controller.handleBack(canGoBack = false),
        )
        assertFalse(controller.uiState.value.isOpen)
    }

    @Test
    fun reportsTlsPageAndDownloadFailuresWithoutSensitiveUrlDetails() {
        val controller = BrowserController()
        controller.open()

        controller.onTlsFailure()
        assertEquals(BrowserNotice.TLS_FAILED, controller.uiState.value.notice)
        controller.onPageLoadFailed()
        assertEquals(BrowserNotice.PAGE_LOAD_FAILED, controller.uiState.value.notice)
        controller.onDownloadAttempt()
        assertEquals(BrowserNotice.DOWNLOAD_UNAVAILABLE, controller.uiState.value.notice)
        assertEquals(null, controller.uiState.value.currentUrl)
    }
}
