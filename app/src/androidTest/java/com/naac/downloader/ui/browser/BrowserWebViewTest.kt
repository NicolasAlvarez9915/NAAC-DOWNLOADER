package com.naac.downloader.ui.browser

import android.Manifest
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebSettings
import android.webkit.WebResourceRequest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrowserWebViewTest {
    @Test
    fun webViewSettingsDisableFileContentAndMixedContentAccess() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val webView = WebView(instrumentation.targetContext)
            try {
                configureBrowserWebView(webView, BrowserController())

                assertTrue(webView.settings.javaScriptEnabled)
                assertFalse(webView.settings.allowFileAccess)
                assertFalse(webView.settings.allowContentAccess)
                assertFalse(webView.settings.allowFileAccessFromFileURLs)
                assertFalse(webView.settings.allowUniversalAccessFromFileURLs)
                assertFalse(webView.settings.javaScriptCanOpenWindowsAutomatically)
                assertFalse(webView.settings.supportMultipleWindows())
                assertEquals(
                    WebSettings.MIXED_CONTENT_NEVER_ALLOW,
                    webView.settings.mixedContentMode,
                )
                assertTrue(webView.settings.safeBrowsingEnabled)
            } finally {
                webView.destroy()
            }
        }
    }

    @Test
    fun clientAllowsOnlyHttpsNavigationAndNeverContinuesTlsErrors() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val webView = WebView(instrumentation.targetContext)
            try {
                val controller = BrowserController()
                val client = BrowserWebViewClient(controller)

                assertFalse(client.shouldOverrideUrlLoading(webView, request("https://example.com")))
                assertTrue(client.shouldOverrideUrlLoading(webView, request("http://example.com")))
                assertEquals(BrowserNotice.HTTPS_REQUIRED, controller.uiState.value.notice)
                assertTrue(client.shouldOverrideUrlLoading(webView, request("file:///sdcard/video")))
                assertEquals(BrowserNotice.UNSUPPORTED_SCHEME, controller.uiState.value.notice)

                var cancelled = false
                cancelTlsError({ cancelled = true }, controller)
                assertTrue(cancelled)
                assertEquals(BrowserNotice.TLS_FAILED, controller.uiState.value.notice)
            } finally {
                webView.destroy()
            }
        }
    }

    @Test
    fun manifestDeclaresInternetWithoutEnablingGlobalCleartextTraffic() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        assertEquals(
            android.content.pm.PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.INTERNET),
        )
        assertEquals(
            0,
            context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC,
        )
    }

    private fun request(url: String): WebResourceRequest =
        object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(url)

            override fun isForMainFrame(): Boolean = true

            override fun hasGesture(): Boolean = false

            override fun getMethod(): String = "GET"

            override fun getRequestHeaders(): Map<String, String> = emptyMap()

            override fun isRedirect(): Boolean = false
        }
}
