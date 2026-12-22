package com.naac.downloader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.naac.downloader.data.local.NaacDatabase
import com.naac.downloader.data.local.RoomStoredFileRepository
import com.naac.downloader.data.share.AndroidSharedContentAccess
import com.naac.downloader.data.share.AndroidSharedFileDestinationFactory
import com.naac.downloader.data.share.AndroidSharedFileIntentParser
import com.naac.downloader.data.share.AndroidSharedFileStorage
import com.naac.downloader.data.share.IncomingShareDestination
import com.naac.downloader.data.share.IncomingShareIntentRouter
import com.naac.downloader.data.share.SharedLinkParser
import com.naac.downloader.domain.usecase.SaveReceivedSharedFile
import com.naac.downloader.ui.HomeScreen
import com.naac.downloader.ui.link.ReceivedLinkFlowController
import com.naac.downloader.ui.share.SharedFileFlowController
import com.naac.downloader.ui.theme.NaacDownloaderTheme

class MainActivity : ComponentActivity() {
    private lateinit var sharedFileController: SharedFileFlowController
    private lateinit var receivedLinkController: ReceivedLinkFlowController
    private lateinit var sharedLinkParser: SharedLinkParser
    private var lastRoutedIntent: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedFileController = createSharedFileController()
        sharedLinkParser = SharedLinkParser()
        receivedLinkController = ReceivedLinkFlowController(sharedLinkParser)
        if (savedInstanceState == null) {
            routeIncomingIntent(intent)
        }
        enableEdgeToEdge()
        setContent {
            NaacDownloaderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    HomeScreen(
                        sharedFileController = sharedFileController,
                        receivedLinkController = receivedLinkController,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeIncomingIntent(intent)
    }

    override fun onDestroy() {
        if (::sharedFileController.isInitialized) {
            sharedFileController.close()
        }
        super.onDestroy()
    }

    private fun createSharedFileController(): SharedFileFlowController {
        val contentAccess = AndroidSharedContentAccess(contentResolver)
        val storage = AndroidSharedFileStorage(
            contentAccess = contentAccess,
            destinationFactory = AndroidSharedFileDestinationFactory(contentResolver),
        )
        val fileRepository = RoomStoredFileRepository(
            NaacDatabase.getInstance(applicationContext).storedFileRecordDao(),
        )
        return SharedFileFlowController(
            parser = AndroidSharedFileIntentParser(contentAccess),
            saveReceivedSharedFile = SaveReceivedSharedFile(storage, fileRepository),
        )
    }

    private fun routeIncomingIntent(intent: Intent) {
        if (intent === lastRoutedIntent) return
        val destination = IncomingShareIntentRouter.destinationFor(intent, sharedLinkParser)
        if (destination == IncomingShareDestination.IGNORE) return
        lastRoutedIntent = intent
        when (destination) {
            IncomingShareDestination.FILE_HANDLER -> sharedFileController.receive(intent)
            IncomingShareDestination.LINK_RECEIVER -> receivedLinkController.receive(intent)
            IncomingShareDestination.IGNORE -> Unit
        }
    }
}
