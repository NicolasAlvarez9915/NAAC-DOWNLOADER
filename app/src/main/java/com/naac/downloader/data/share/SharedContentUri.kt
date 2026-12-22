package com.naac.downloader.data.share

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Parcelable

internal fun Intent.findSharedFileContentUri(): Uri? {
    val primaryUri = when (action) {
        Intent.ACTION_SEND -> sharedStreamUri()
        Intent.ACTION_VIEW -> data
        else -> null
    }
    return primaryUri?.takeIf(::isContentUri)
        ?: firstContentUri(clipData)
}

private fun Intent.sharedStreamUri(): Uri? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    }
    @Suppress("DEPRECATION")
    val extra = getParcelableExtra<Parcelable>(Intent.EXTRA_STREAM)
    return extra as? Uri
}

private fun firstContentUri(clipData: android.content.ClipData?): Uri? {
    if (clipData == null) return null
    for (index in 0 until clipData.itemCount) {
        clipData.getItemAt(index).uri?.takeIf(::isContentUri)?.let { return it }
    }
    return null
}

private fun isContentUri(uri: Uri): Boolean =
    uri.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true)
