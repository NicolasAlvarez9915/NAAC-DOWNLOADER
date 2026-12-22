package com.naac.downloader.ui.browser

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BrowserNotice {
    EMPTY_ADDRESS,
    INVALID_ADDRESS,
    UNSUPPORTED_SCHEME,
    CREDENTIALS_NOT_ALLOWED,
    HTTPS_REQUIRED,
    TLS_FAILED,
    PAGE_LOAD_FAILED,
    HTTP_ERROR,
    DOWNLOAD_UNAVAILABLE,
}

data class BrowserNavigationRequest(
    val id: Long,
    val url: String,
)

data class BrowserUiState(
    val isOpen: Boolean = false,
    val address: String = "",
    val currentUrl: String? = null,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val progress: Int = 0,
    val notice: BrowserNotice? = null,
    val navigationRequest: BrowserNavigationRequest? = null,
)

enum class BrowserBackAction {
    GO_BACK,
    CLOSE_BROWSER,
}

class BrowserController(
    private val addressValidator: BrowserAddressValidator = BrowserAddressValidator(),
) {
    private val mutableUiState = MutableStateFlow(BrowserUiState())
    private var nextNavigationId = 0L

    val uiState: StateFlow<BrowserUiState> = mutableUiState.asStateFlow()

    fun open(initialAddress: String? = null) {
        mutableUiState.value = mutableUiState.value.copy(
            isOpen = true,
            currentUrl = null,
            isLoading = false,
            canGoBack = false,
            progress = 0,
            notice = null,
            navigationRequest = null,
        )
        if (initialAddress != null) {
            setAddress(initialAddress)
            navigateAddress()
        }
    }

    fun close() {
        mutableUiState.value = mutableUiState.value.copy(
            isOpen = false,
            currentUrl = null,
            isLoading = false,
            canGoBack = false,
            progress = 0,
            notice = null,
            navigationRequest = null,
        )
    }

    fun setAddress(address: String) {
        mutableUiState.value = mutableUiState.value.copy(
            address = address,
            notice = null,
        )
    }

    fun navigateAddress() {
        val current = mutableUiState.value
        when (val result = addressValidator.validate(current.address)) {
            is BrowserAddressResult.Https -> {
                nextNavigationId++
                mutableUiState.value = current.copy(
                    isOpen = true,
                    address = result.url,
                    isLoading = true,
                    progress = 0,
                    notice = null,
                    navigationRequest = BrowserNavigationRequest(
                        id = nextNavigationId,
                        url = result.url,
                    ),
                )
            }

            is BrowserAddressResult.HttpRequiresHttps -> {
                mutableUiState.value = current.copy(
                    isOpen = true,
                    isLoading = false,
                    progress = 0,
                    notice = BrowserNotice.HTTPS_REQUIRED,
                    navigationRequest = null,
                )
            }

            is BrowserAddressResult.Rejected -> {
                mutableUiState.value = current.copy(
                    isOpen = true,
                    isLoading = false,
                    progress = 0,
                    notice = result.reason.toNotice(),
                    navigationRequest = null,
                )
            }
        }
    }

    fun allowWebNavigation(url: String): Boolean =
        when (val result = addressValidator.validate(url)) {
            is BrowserAddressResult.Https -> true
            is BrowserAddressResult.HttpRequiresHttps -> {
                showNotice(BrowserNotice.HTTPS_REQUIRED)
                false
            }

            is BrowserAddressResult.Rejected -> {
                showNotice(result.reason.toNotice())
                false
            }
        }

    fun onPageStarted(url: String): Boolean {
        if (!allowWebNavigation(url)) return false
        mutableUiState.value = mutableUiState.value.copy(
            address = url,
            currentUrl = url,
            isLoading = true,
            progress = 0,
            notice = null,
        )
        return true
    }

    fun onPageFinished(url: String, canGoBack: Boolean) {
        if (!allowWebNavigation(url)) return
        mutableUiState.value = mutableUiState.value.copy(
            address = url,
            currentUrl = url,
            isLoading = false,
            canGoBack = canGoBack,
            progress = 100,
        )
    }

    fun onProgressChanged(progress: Int) {
        mutableUiState.value = mutableUiState.value.copy(
            progress = progress.coerceIn(0, 100),
        )
    }

    fun onReloadStarted() {
        mutableUiState.value = mutableUiState.value.copy(
            isLoading = true,
            progress = 0,
            notice = null,
        )
    }

    fun onLoadingStopped() {
        mutableUiState.value = mutableUiState.value.copy(isLoading = false)
    }

    fun onPageLoadFailed() {
        showNotice(BrowserNotice.PAGE_LOAD_FAILED)
    }

    fun onTlsFailure() {
        showNotice(BrowserNotice.TLS_FAILED)
    }

    fun onHttpError() {
        showNotice(BrowserNotice.HTTP_ERROR)
    }

    fun onDownloadAttempt() {
        showNotice(BrowserNotice.DOWNLOAD_UNAVAILABLE)
    }

    fun handleBack(canGoBack: Boolean): BrowserBackAction {
        if (canGoBack) return BrowserBackAction.GO_BACK
        close()
        return BrowserBackAction.CLOSE_BROWSER
    }

    private fun showNotice(notice: BrowserNotice) {
        mutableUiState.value = mutableUiState.value.copy(
            isLoading = false,
            notice = notice,
        )
    }

    private fun BrowserAddressError.toNotice(): BrowserNotice =
        when (this) {
            BrowserAddressError.EMPTY_ADDRESS -> BrowserNotice.EMPTY_ADDRESS
            BrowserAddressError.INVALID_ADDRESS -> BrowserNotice.INVALID_ADDRESS
            BrowserAddressError.UNSUPPORTED_SCHEME -> BrowserNotice.UNSUPPORTED_SCHEME
            BrowserAddressError.CREDENTIALS_NOT_ALLOWED ->
                BrowserNotice.CREDENTIALS_NOT_ALLOWED
        }
}
