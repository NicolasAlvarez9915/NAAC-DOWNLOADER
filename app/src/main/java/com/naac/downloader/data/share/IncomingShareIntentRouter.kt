package com.naac.downloader.data.share

import android.content.Intent

enum class IncomingShareDestination {
    FILE_HANDLER,
    LINK_RECEIVER,
    IGNORE,
}

object IncomingShareIntentRouter {
    fun destinationFor(
        intent: Intent,
        linkParser: SharedLinkParser = SharedLinkParser(),
    ): IncomingShareDestination =
        when (intent.action) {
            Intent.ACTION_VIEW -> IncomingShareDestination.FILE_HANDLER
            Intent.ACTION_SEND -> when {
                intent.type
                    ?.substringBefore(';')
                    ?.trim()
                    ?.equals(PLAIN_TEXT_MIME, ignoreCase = true) == true ->
                    when {
                        linkParser.parseIntent(intent) is SharedLinkParseResult.Valid ->
                            IncomingShareDestination.LINK_RECEIVER

                        intent.findSharedFileContentUri() != null ->
                            IncomingShareDestination.FILE_HANDLER

                        else -> IncomingShareDestination.LINK_RECEIVER
                    }

                else -> IncomingShareDestination.FILE_HANDLER
            }

            else -> IncomingShareDestination.IGNORE
        }

    private const val PLAIN_TEXT_MIME = "text/plain"
}
