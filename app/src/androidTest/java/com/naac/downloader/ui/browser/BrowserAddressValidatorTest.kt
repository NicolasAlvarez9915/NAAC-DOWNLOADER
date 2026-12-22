package com.naac.downloader.ui.browser

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrowserAddressValidatorTest {
    private val validator = BrowserAddressValidator()

    @Test
    fun prependsHttpsToAddressWithoutScheme() {
        assertEquals(
            BrowserAddressResult.Https("https://example.com/watch"),
            validator.validate("example.com/watch"),
        )
        assertEquals(
            BrowserAddressResult.Https("https://localhost:8080"),
            validator.validate("localhost:8080"),
        )
    }

    @Test
    fun acceptsHttpsAndRequiresHttpsForHttp() {
        assertEquals(
            BrowserAddressResult.Https("https://example.com/video"),
            validator.validate("https://example.com/video"),
        )
        assertEquals(
            BrowserAddressResult.HttpRequiresHttps("http://example.com/video"),
            validator.validate("http://example.com/video"),
        )
    }

    @Test
    fun rejectsNativeSchemesCredentialsAndMalformedAddresses() {
        listOf(
            "javascript:alert(1)",
            "file:///sdcard/video",
            "content://provider/item",
            "intent://example.com",
            "data:text/html,test",
            "ftp://example.com/file",
            "custom://example.com",
        ).forEach { address ->
            assertEquals(
                address,
                BrowserAddressResult.Rejected(BrowserAddressError.UNSUPPORTED_SCHEME),
                validator.validate(address),
            )
        }

        assertEquals(
            BrowserAddressResult.Rejected(BrowserAddressError.CREDENTIALS_NOT_ALLOWED),
            validator.validate("https://user:secret@example.com"),
        )
        assertEquals(
            BrowserAddressResult.Rejected(BrowserAddressError.INVALID_ADDRESS),
            validator.validate("https://example.com:bad"),
        )
        assertEquals(
            BrowserAddressResult.Rejected(BrowserAddressError.EMPTY_ADDRESS),
            validator.validate(" "),
        )
    }
}
