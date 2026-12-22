package com.naac.downloader.ui.browser

import android.annotation.SuppressLint
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient

@Suppress("DEPRECATION")
internal fun configureBrowserWebView(
    webView: WebView,
    controller: BrowserController,
) {
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        allowFileAccessFromFileURLs = false
        allowUniversalAccessFromFileURLs = false
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
    }
    webView.webViewClient = BrowserWebViewClient(controller)
}

internal class BrowserWebViewClient(
    private val controller: BrowserController,
) : WebViewClient() {
    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean = !controller.allowWebNavigation(request.url.toString())

    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
        if (!controller.onPageStarted(url)) {
            view.stopLoading()
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        controller.onPageFinished(url, view.canGoBack())
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError,
    ) {
        if (request.isForMainFrame) {
            controller.onPageLoadFailed()
        }
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse,
    ) {
        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
            controller.onHttpError()
        }
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError,
    ) {
        cancelTlsError(handler::cancel, controller)
    }
}

internal fun cancelTlsError(
    cancel: () -> Unit,
    controller: BrowserController,
) {
    cancel()
    controller.onTlsFailure()
}
