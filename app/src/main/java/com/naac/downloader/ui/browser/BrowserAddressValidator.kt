package com.naac.downloader.ui.browser

import com.naac.downloader.data.share.SharedLinkParseResult
import com.naac.downloader.data.share.SharedLinkParser
import com.naac.downloader.data.share.SharedLinkValidationError

enum class BrowserAddressError {
    EMPTY_ADDRESS,
    INVALID_ADDRESS,
    UNSUPPORTED_SCHEME,
    CREDENTIALS_NOT_ALLOWED,
}

sealed interface BrowserAddressResult {
    data class Https(val url: String) : BrowserAddressResult

    data class HttpRequiresHttps(val url: String) : BrowserAddressResult

    data class Rejected(val reason: BrowserAddressError) : BrowserAddressResult
}

class BrowserAddressValidator(
    private val sharedLinkParser: SharedLinkParser = SharedLinkParser(),
) {
    fun validate(address: CharSequence?): BrowserAddressResult {
        val input = address?.toString()?.trim()
            ?: return rejected(BrowserAddressError.EMPTY_ADDRESS)
        if (input.isEmpty()) return rejected(BrowserAddressError.EMPTY_ADDRESS)
        if (input.any(Char::isWhitespace)) {
            return rejected(BrowserAddressError.INVALID_ADDRESS)
        }

        val scheme = SCHEME_PREFIX.find(input)?.groupValues?.get(1)?.lowercase()
        val hasHostPort = HOST_WITH_PORT.matches(input)
        val candidate = when {
            input.startsWith("//") ->
                return rejected(BrowserAddressError.UNSUPPORTED_SCHEME)

            scheme == "https" || scheme == "http" -> {
                if (!input.startsWith("$scheme://", ignoreCase = true)) {
                    return rejected(BrowserAddressError.INVALID_ADDRESS)
                }
                input
            }

            scheme in NON_WEB_SCHEMES ->
                return rejected(BrowserAddressError.UNSUPPORTED_SCHEME)

            scheme != null && !hasHostPort ->
                return rejected(BrowserAddressError.UNSUPPORTED_SCHEME)

            else -> "https://$input"
        }

        return when (val parsed = sharedLinkParser.parse(candidate)) {
            is SharedLinkParseResult.Valid -> {
                if (parsed.url.startsWith("https://", ignoreCase = true)) {
                    BrowserAddressResult.Https(parsed.url)
                } else {
                    BrowserAddressResult.HttpRequiresHttps(parsed.url)
                }
            }

            is SharedLinkParseResult.Invalid -> rejected(
                when (parsed.reason) {
                    SharedLinkValidationError.EMPTY_TEXT ->
                        BrowserAddressError.EMPTY_ADDRESS

                    SharedLinkValidationError.UNSUPPORTED_SCHEME ->
                        BrowserAddressError.UNSUPPORTED_SCHEME

                    SharedLinkValidationError.CREDENTIALS_NOT_ALLOWED ->
                        BrowserAddressError.CREDENTIALS_NOT_ALLOWED

                    SharedLinkValidationError.NO_WEB_URL,
                    SharedLinkValidationError.MALFORMED_URL,
                    -> BrowserAddressError.INVALID_ADDRESS
                },
            )
        }
    }

    private fun rejected(reason: BrowserAddressError) =
        BrowserAddressResult.Rejected(reason)

    private companion object {
        val SCHEME_PREFIX = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")
        val HOST_WITH_PORT = Regex(
            "^(?:\\[[0-9A-Fa-f:.]+]|[A-Za-z0-9.-]+):[0-9]+(?:[/?#].*)?$",
        )
        val NON_WEB_SCHEMES = setOf(
            "content",
            "data",
            "file",
            "ftp",
            "intent",
            "javascript",
            "mailto",
        )
    }
}
