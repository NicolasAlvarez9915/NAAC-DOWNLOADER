package com.naac.downloader.ui.browser

import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.naac.downloader.R

@Composable
fun IntegratedBrowserScreen(
    controller: BrowserController,
    modifier: Modifier = Modifier,
) {
    val state by controller.uiState.collectAsState()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val webViewReference = remember { mutableStateOf<WebView?>(null) }
    var lastLoadedNavigationId by remember { mutableLongStateOf(0L) }

    val goBack: () -> Unit = {
        val webView = webViewReference.value
        when (controller.handleBack(webView?.canGoBack() == true)) {
            BrowserBackAction.GO_BACK -> webView?.goBack()
            BrowserBackAction.CLOSE_BROWSER -> Unit
        }
    }

    BackHandler(enabled = true, onBack = goBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = goBack) {
                    Text(
                        stringResource(
                            if (state.canGoBack) {
                                R.string.browser_back
                            } else {
                                R.string.browser_back_to_downloads
                            },
                        ),
                    )
                }
                Text(
                    text = stringResource(R.string.browser_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = controller::close) {
                    Text(stringResource(R.string.browser_close))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.address,
                    onValueChange = controller::setAddress,
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.browser_address_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            controller.navigateAddress()
                            keyboardController?.hide()
                        },
                    ),
                )
                TextButton(
                    onClick = {
                        controller.navigateAddress()
                        keyboardController?.hide()
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text(stringResource(R.string.browser_navigate))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = goBack,
                    enabled = state.canGoBack,
                ) {
                    Text(stringResource(R.string.browser_back))
                }
                OutlinedButton(
                    onClick = {
                        if (state.isLoading) {
                            webViewReference.value?.stopLoading()
                            controller.onLoadingStopped()
                        } else {
                            val webView = webViewReference.value
                            if (state.currentUrl != null && webView?.url != null) {
                                controller.onReloadStarted()
                                webView.reload()
                            } else {
                                controller.navigateAddress()
                            }
                        }
                    },
                    enabled = state.isLoading || state.address.isNotBlank(),
                ) {
                    Text(
                        stringResource(
                            if (state.isLoading) {
                                R.string.browser_stop
                            } else {
                                R.string.browser_reload
                            },
                        ),
                    )
                }
            }

            state.notice?.let { notice ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(notice.messageResource()),
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    progress = { state.progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (state.currentUrl != null || state.navigationRequest != null) {
                    AndroidView(
                        factory = { viewContext ->
                            WebView(viewContext).apply {
                                configureBrowserWebView(this, controller)
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(
                                        view: WebView,
                                        newProgress: Int,
                                    ) {
                                        controller.onProgressChanged(newProgress)
                                    }
                                }
                                setDownloadListener { _, _, _, _, _ ->
                                    stopLoading()
                                    controller.onDownloadAttempt()
                                }
                                webViewReference.value = this
                            }
                        },
                        update = { webView ->
                            webViewReference.value = webView
                            webView.alpha = if (state.isLoading) 0f else 1f
                            val request = state.navigationRequest
                            if (request != null && request.id != lastLoadedNavigationId) {
                                lastLoadedNavigationId = request.id
                                webView.loadUrl(request.url)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                when {
                    state.isLoading -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(40.dp))
                        Text(
                            text = stringResource(R.string.browser_loading_status),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    state.currentUrl == null -> {
                        Text(
                            text = stringResource(R.string.browser_empty_prompt),
                            modifier = Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    DisposableEffect(webViewReference) {
        onDispose {
            webViewReference.value?.apply {
                stopLoading()
                webChromeClient = null
                destroy()
            }
        }
    }
}

private fun BrowserNotice.messageResource(): Int =
    when (this) {
        BrowserNotice.EMPTY_ADDRESS -> R.string.browser_error_empty
        BrowserNotice.INVALID_ADDRESS -> R.string.browser_error_invalid
        BrowserNotice.UNSUPPORTED_SCHEME -> R.string.browser_error_scheme
        BrowserNotice.CREDENTIALS_NOT_ALLOWED -> R.string.browser_error_credentials
        BrowserNotice.HTTPS_REQUIRED -> R.string.browser_error_https_required
        BrowserNotice.TLS_FAILED -> R.string.browser_error_tls
        BrowserNotice.PAGE_LOAD_FAILED -> R.string.browser_error_load
        BrowserNotice.HTTP_ERROR -> R.string.browser_error_http
        BrowserNotice.DOWNLOAD_UNAVAILABLE -> R.string.browser_error_download
    }
