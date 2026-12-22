package com.naac.downloader.ui.link

import android.content.Intent
import com.naac.downloader.data.share.SharedLinkParseResult
import com.naac.downloader.data.share.SharedLinkParser
import com.naac.downloader.data.share.SharedLinkValidationError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReceivedLinkUiState(
    val receivedUrl: String? = null,
    val validationError: SharedLinkValidationError? = null,
)

class ReceivedLinkFlowController(
    private val parser: SharedLinkParser = SharedLinkParser(),
) {
    private val mutableUiState = MutableStateFlow(ReceivedLinkUiState())

    val uiState: StateFlow<ReceivedLinkUiState> = mutableUiState.asStateFlow()

    fun receive(intent: Intent) {
        acceptResult(parser.parseIntent(intent))
    }

    fun paste(text: CharSequence?) {
        acceptResult(parser.parse(text))
    }

    fun dismissLink() {
        mutableUiState.value = ReceivedLinkUiState()
    }

    fun dismissError() {
        mutableUiState.value = mutableUiState.value.copy(validationError = null)
    }

    private fun acceptResult(result: SharedLinkParseResult) {
        when (result) {
            is SharedLinkParseResult.Valid -> {
                val current = mutableUiState.value
                mutableUiState.value = if (current.receivedUrl == result.url) {
                    current.copy(validationError = null)
                } else {
                    ReceivedLinkUiState(receivedUrl = result.url)
                }
            }

            is SharedLinkParseResult.Invalid -> {
                mutableUiState.value = mutableUiState.value.copy(
                    validationError = result.reason,
                )
            }
        }
    }

}
