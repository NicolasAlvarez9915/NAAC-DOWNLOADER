package com.naac.downloader.data.share

import android.content.Intent
import android.net.Uri
import java.net.URI

enum class SharedLinkValidationError {
    EMPTY_TEXT,
    NO_WEB_URL,
    UNSUPPORTED_SCHEME,
    MALFORMED_URL,
    CREDENTIALS_NOT_ALLOWED,
}

sealed interface SharedLinkParseResult {
    data class Valid(val url: String) : SharedLinkParseResult

    data class Invalid(val reason: SharedLinkValidationError) : SharedLinkParseResult
}

class SharedLinkParser {
    fun parseIntent(intent: Intent): SharedLinkParseResult {
        val candidates = buildList {
            intent.sharedText()
                ?.takeIf { it.isNotBlank() }
                ?.let(::add)

            val clipData = intent.clipData
            if (clipData != null) {
                for (index in 0 until clipData.itemCount) {
                    val item = clipData.getItemAt(index)
                    item.text?.takeIf { it.isNotBlank() }?.let(::add)
                    item.uri
                        ?.takeIf { it.isWebUri() }
                        ?.toString()
                        ?.let(::add)
                }
            }
        }

        var firstFailure: SharedLinkParseResult.Invalid? = null
        for (candidate in candidates) {
            when (val result = parse(candidate)) {
                is SharedLinkParseResult.Valid -> return result
                is SharedLinkParseResult.Invalid -> if (firstFailure == null) {
                    firstFailure = result
                }
            }
        }
        return firstFailure ?: parse(null)
    }

    fun parse(text: CharSequence?): SharedLinkParseResult {
        val input = text?.toString()?.trim()
            ?: return invalid(SharedLinkValidationError.EMPTY_TEXT)
        if (input.isEmpty()) return invalid(SharedLinkValidationError.EMPTY_TEXT)

        val candidate = WEB_URL.find(input)?.value?.let(::trimTrailingPunctuation)
        if (candidate.isNullOrEmpty()) {
            val error = if (UNSUPPORTED_URL.containsMatchIn(input)) {
                SharedLinkValidationError.UNSUPPORTED_SCHEME
            } else {
                SharedLinkValidationError.NO_WEB_URL
            }
            return invalid(error)
        }

        val uri = try {
            URI.create(candidate)
        } catch (_: IllegalArgumentException) {
            return invalid(SharedLinkValidationError.MALFORMED_URL)
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return invalid(SharedLinkValidationError.UNSUPPORTED_SCHEME)
        }
        if (uri.rawUserInfo != null) {
            return invalid(SharedLinkValidationError.CREDENTIALS_NOT_ALLOWED)
        }
        if (uri.host.isNullOrBlank() || uri.rawAuthority.isNullOrBlank()) {
            return invalid(SharedLinkValidationError.MALFORMED_URL)
        }
        if (uri.port != -1 && uri.port !in 1..MAX_PORT) {
            return invalid(SharedLinkValidationError.MALFORMED_URL)
        }

        return SharedLinkParseResult.Valid(candidate)
    }

    private fun trimTrailingPunctuation(value: String): String {
        var end = value.length
        while (end > 0) {
            val last = value[end - 1]
            val opening = when (last) {
                ')' -> '('
                ']' -> '['
                '}' -> '{'
                else -> null
            }
            val isUnmatchedClosing = opening != null &&
                value.take(end).count { it == last } > value.take(end).count { it == opening }
            if (last in TRAILING_PUNCTUATION || isUnmatchedClosing) {
                end--
            } else {
                break
            }
        }
        return value.substring(0, end)
    }

    private fun invalid(reason: SharedLinkValidationError) =
        SharedLinkParseResult.Invalid(reason)

    @Suppress("DEPRECATION")
    private fun Intent.sharedText(): CharSequence? =
        getCharSequenceExtra(Intent.EXTRA_TEXT)

    private fun Uri.isWebUri(): Boolean =
        scheme.equals("http", ignoreCase = true) ||
            scheme.equals("https", ignoreCase = true)

    private companion object {
        const val MAX_PORT = 65535
        const val TRAILING_PUNCTUATION = ".,;:!?"
        val WEB_URL = Regex("(?i)https?://[^\\s<>\"']+")
        val UNSUPPORTED_URL = Regex(
            "(?i)\\b(?:[a-z][a-z0-9+.-]*://|(?:ftp|file|content|javascript|data|mailto|intent):)\\S+",
        )
    }
}
