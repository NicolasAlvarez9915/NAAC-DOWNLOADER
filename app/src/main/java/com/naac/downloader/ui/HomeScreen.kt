package com.naac.downloader.ui

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.naac.downloader.R
import com.naac.downloader.data.share.SharedLinkValidationError
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.ui.browser.BrowserController
import com.naac.downloader.ui.browser.IntegratedBrowserScreen
import com.naac.downloader.ui.link.ReceivedLinkFlowController
import com.naac.downloader.ui.link.ReceivedLinkUiState
import com.naac.downloader.ui.share.SharedFileFlowController
import com.naac.downloader.ui.share.SharedFilePanel
import com.naac.downloader.ui.share.SharedFileUiState
import kotlinx.coroutines.flow.MutableStateFlow

private const val DOWNLOADS_TAB = 0
private const val FILES_TAB = 1

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HomeScreen(
    modifier: Modifier = Modifier,
    sharedFileController: SharedFileFlowController? = null,
    receivedLinkController: ReceivedLinkFlowController? = null,
    browserController: BrowserController? = null,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(DOWNLOADS_TAB) }
    val context = LocalContext.current
    val activeBrowserController = remember(browserController) {
        browserController ?: BrowserController()
    }
    val linkController = remember(receivedLinkController) {
        receivedLinkController ?: ReceivedLinkFlowController()
    }
    val shareStateFlow = remember(sharedFileController) {
        sharedFileController?.uiState ?: MutableStateFlow(SharedFileUiState())
    }
    val shareState by shareStateFlow.collectAsState()
    val linkState by linkController.uiState.collectAsState()
    val browserState by activeBrowserController.uiState.collectAsState()
    val safDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val selectedUri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && selectedUri != null) {
            sharedFileController?.saveToSafDocument(selectedUri.toString())
        } else {
            sharedFileController?.onDestinationPickerCancelled()
        }
    }

    LaunchedEffect(shareState.active?.requestId, shareState.notice) {
        if (shareState.active != null || shareState.notice != null) {
            selectedTabIndex = FILES_TAB
        }
    }
    LaunchedEffect(linkState.receivedUrl, linkState.validationError) {
        if (linkState.receivedUrl != null || linkState.validationError != null) {
            selectedTabIndex = DOWNLOADS_TAB
        }
    }

    val pasteLink: () -> Unit = {
        val clipboardManager =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboardManager.primaryClip
        val item = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        val text = item?.text
            ?: item?.uri?.takeIf {
                it.scheme.equals("http", ignoreCase = true) ||
                    it.scheme.equals("https", ignoreCase = true)
            }?.toString()
        linkController.paste(text)
    }
    val openBrowser: () -> Unit = {
        selectedTabIndex = DOWNLOADS_TAB
        activeBrowserController.open()
    }
    val openReceivedLink: () -> Unit = {
        selectedTabIndex = DOWNLOADS_TAB
        linkState.receivedUrl?.let(activeBrowserController::open)
    }

    val requestSave: (IncomingSharedFile) -> Unit = { file ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            sharedFileController?.saveToDownloads()
        } else {
            safDocumentLauncher.launch(
                Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = file.mimeType
                    putExtra(Intent.EXTRA_TITLE, file.displayName)
                },
            )
        }
    }

    if (browserState.isOpen) {
        IntegratedBrowserScreen(
            controller = activeBrowserController,
            modifier = modifier,
        )
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    CenterAlignedTopAppBar(
                        title = { Text(stringResource(R.string.app_name)) },
                    )
                    PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                        Tab(
                            selected = selectedTabIndex == DOWNLOADS_TAB,
                            onClick = { selectedTabIndex = DOWNLOADS_TAB },
                            text = { Text(stringResource(R.string.section_downloads)) },
                        )
                        Tab(
                            selected = selectedTabIndex == FILES_TAB,
                            onClick = { selectedTabIndex = FILES_TAB },
                            text = { Text(stringResource(R.string.section_files)) },
                        )
                    }
                }
            }
        ) { contentPadding ->
            if (shareState.active != null || shareState.notice != null) {
                SharedFilePanel(
                    state = shareState,
                    canSaveDirectlyToDownloads = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    onSave = requestSave,
                    onCancelSave = { sharedFileController?.cancelCurrentSave() },
                    onSkipFile = { sharedFileController?.skipCurrentFile() },
                    onDismissNotice = { sharedFileController?.dismissNotice() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                )
            } else {
                when (selectedTabIndex) {
                    FILES_TAB -> EmptySection(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                        title = stringResource(R.string.files_empty_title),
                        description = stringResource(R.string.files_empty_description),
                    )

                    else -> DownloadsSection(
                        state = linkState,
                        onPasteLink = pasteLink,
                        onOpenBrowser = openBrowser,
                        onOpenReceivedLink = openReceivedLink,
                        onDismissLink = { linkController.dismissLink() },
                        onDismissError = { linkController.dismissError() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding),
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadsSection(
    state: ReceivedLinkUiState,
    onPasteLink: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenReceivedLink: () -> Unit,
    onDismissLink: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onPasteLink,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.link_paste_action))
            }
            OutlinedButton(
                onClick = onOpenBrowser,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.browser_open_action))
            }
        }

        state.receivedUrl?.let { url ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.link_received_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.link_ready_status),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onOpenReceivedLink) {
                        Text(stringResource(R.string.browser_open_received_action))
                    }
                    TextButton(onClick = onDismissLink) {
                        Text(stringResource(R.string.link_dismiss_action))
                    }
                }
            }
        }

        state.validationError?.let { error ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(error.messageResource()),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onDismissError) {
                        Text(stringResource(R.string.share_dismiss_notice))
                    }
                }
            }
        }

        if (state.receivedUrl == null && state.validationError == null) {
            EmptySection(
                title = stringResource(R.string.downloads_empty_title),
                description = stringResource(R.string.downloads_empty_description),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

private fun SharedLinkValidationError.messageResource(): Int =
    when (this) {
        SharedLinkValidationError.EMPTY_TEXT -> R.string.link_error_empty
        SharedLinkValidationError.NO_WEB_URL -> R.string.link_error_not_found
        SharedLinkValidationError.UNSUPPORTED_SCHEME -> R.string.link_error_unsupported
        SharedLinkValidationError.MALFORMED_URL -> R.string.link_error_malformed
        SharedLinkValidationError.CREDENTIALS_NOT_ALLOWED -> R.string.link_error_credentials
    }

@Composable
private fun EmptySection(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            modifier = Modifier
                .padding(top = 12.dp)
                .widthIn(max = 480.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
