package com.naac.downloader

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityShareIntentTest {
    @Test
    fun manifestAcceptsPlainTextShares() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "https://example.invalid/video")
        val activities = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY,
        )

        assertTrue(
            activities.any { it.activityInfo.name == MainActivity::class.java.name },
        )
    }

    @Test
    fun manifestAcceptsGenericSingleFileShares() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_SEND).setType("application/pdf")
        val activities = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY,
        )

        assertTrue(
            activities.any { it.activityInfo.name == MainActivity::class.java.name },
        )
    }

    @Test
    fun manifestResolvesContentActionViewForKnownAndGenericMimeTypes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val contentUri = Uri.parse("content://test.shared/files/sample")

        listOf("video/mp4", "application/octet-stream").forEach { mimeType ->
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(contentUri, mimeType)
            val activities = context.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY,
            )

            assertTrue(
                "$mimeType should resolve to Naac Downloader",
                activities.any { it.activityInfo.name == MainActivity::class.java.name },
            )
        }
    }

    @Test
    fun manifestDoesNotClaimWebActionViewLinks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("https://example.invalid/video.mp4"), "video/mp4")
        val activities = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_DEFAULT_ONLY,
        )

        assertTrue(
            activities.none { it.activityInfo.name == MainActivity::class.java.name },
        )
    }
}
