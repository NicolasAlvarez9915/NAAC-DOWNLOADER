package com.naac.downloader.data.share

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedLinkParserTest {
    private val parser = SharedLinkParser()

    @Test
    fun extractsHttpAndHttpsLinksFromAccompanyingText() {
        assertEquals(
            SharedLinkParseResult.Valid("https://example.com/watch?v=42"),
            parser.parse("Mira esto: https://example.com/watch?v=42."),
        )
        assertEquals(
            SharedLinkParseResult.Valid("http://example.com/video"),
            parser.parse("http://example.com/video"),
        )
    }

    @Test
    fun rejectsEmptyTextAndTextWithoutAWebUrl() {
        assertEquals(
            SharedLinkParseResult.Invalid(SharedLinkValidationError.EMPTY_TEXT),
            parser.parse("  "),
        )
        assertEquals(
            SharedLinkParseResult.Invalid(SharedLinkValidationError.NO_WEB_URL),
            parser.parse("Este texto no contiene un enlace."),
        )
    }

    @Test
    fun rejectsUnsupportedSchemesCredentialsAndMalformedUrls() {
        assertEquals(
            SharedLinkParseResult.Invalid(SharedLinkValidationError.UNSUPPORTED_SCHEME),
            parser.parse("ftp://example.com/video"),
        )
        assertEquals(
            SharedLinkParseResult.Invalid(SharedLinkValidationError.CREDENTIALS_NOT_ALLOWED),
            parser.parse("https://user:password@example.com/video"),
        )
        assertEquals(
            SharedLinkParseResult.Invalid(SharedLinkValidationError.MALFORMED_URL),
            parser.parse("https://example.com:invalid/video"),
        )
    }

    @Test
    fun preservesBalancedParenthesesAndTrimsAnUnmatchedClosingMark() {
        assertEquals(
            SharedLinkParseResult.Valid("https://example.com/watch(part)"),
            parser.parse("https://example.com/watch(part)"),
        )
        assertEquals(
            SharedLinkParseResult.Valid("https://example.com/watch"),
            parser.parse("Enlace: https://example.com/watch)."),
        )
    }
}
