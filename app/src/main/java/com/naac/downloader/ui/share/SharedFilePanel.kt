package com.naac.downloader.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.naac.downloader.R
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileFailureReason
import com.naac.downloader.domain.model.SharedFileStorageKind

@Composable
fun SharedFilePanel(
    state: SharedFileUiState,
    canSaveDirectlyToDownloads: Boolean,
    onSave: (IncomingSharedFile) -> Unit,
    onCancelSave: () -> Unit,
    onSkipFile: () -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.notice?.let { notice ->
            NoticeCard(notice = notice, onDismiss = onDismissNotice)
        }

        if (state.pendingCount > 0) {
            Text(
                text = stringResource(R.string.share_queue_count, state.pendingCount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (val active = state.active) {
            null -> if (state.notice == null) {
                Text(
                    text = stringResource(R.string.files_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.files_empty_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is ActiveSharedFile.Loading -> {
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.share_reading_metadata),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            is ActiveSharedFile.Ready -> ReadyFile(
                file = active.file,
                canSaveDirectlyToDownloads = canSaveDirectlyToDownloads,
                onSave = onSave,
                onSkipFile = onSkipFile,
            )

            is ActiveSharedFile.Saving -> SavingFile(
                active = active,
                onCancelSave = onCancelSave,
            )
        }
    }
}

@Composable
private fun ReadyFile(
    file: IncomingSharedFile,
    canSaveDirectlyToDownloads: Boolean,
    onSave: (IncomingSharedFile) -> Unit,
    onSkipFile: () -> Unit,
) {
    Text(
        text = stringResource(R.string.share_review_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    FileMetadata(file)
    Button(
        onClick = { onSave(file) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(
                if (canSaveDirectlyToDownloads) {
                    R.string.share_save_to_downloads
                } else {
                    R.string.share_choose_destination
                },
            ),
        )
    }
    OutlinedButton(
        onClick = onSkipFile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.share_skip_file))
    }
}

@Composable
private fun FileMetadata(file: IncomingSharedFile) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MetadataRow(
            label = stringResource(R.string.share_file_name),
            value = file.displayName,
        )
        MetadataRow(
            label = stringResource(R.string.share_file_type),
            value = file.mimeType,
        )
        MetadataRow(
            label = stringResource(R.string.share_file_size),
            value = file.sizeBytes?.let {
                stringResource(R.string.share_file_size_bytes, it)
            } ?: stringResource(R.string.share_file_size_unknown),
        )
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SavingFile(
    active: ActiveSharedFile.Saving,
    onCancelSave: () -> Unit,
) {
    Text(
        text = stringResource(R.string.share_saving_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    FileMetadata(active.file)

    val totalBytes = active.progress.totalBytes
    if (totalBytes != null && totalBytes > 0) {
        LinearProgressIndicator(
            progress = {
                (active.progress.bytesCopied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(
                R.string.share_progress_bytes,
                active.progress.bytesCopied,
                totalBytes,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text(
            text = stringResource(R.string.share_progress_indeterminate),
            style = MaterialTheme.typography.bodyMedium,
        )
    }

    OutlinedButton(
        onClick = onCancelSave,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.share_cancel_save))
    }
}

@Composable
private fun NoticeCard(
    notice: SharedFileNotice,
    onDismiss: () -> Unit,
) {
    val message = when (notice) {
        is SharedFileNotice.Saved -> savedMessage(notice.file)
        is SharedFileNotice.Failed -> failureMessage(notice.reason, notice.cleanupFailed)
        is SharedFileNotice.Cancelled -> stringResource(
            if (notice.cleanupFailed) {
                R.string.share_cancelled_cleanup_failed
            } else {
                R.string.share_cancelled
            },
        )

        SharedFileNotice.QueueFull -> stringResource(R.string.share_queue_full)
        SharedFileNotice.DestinationPickerCancelled ->
            stringResource(R.string.share_picker_cancelled)

        SharedFileNotice.Skipped -> stringResource(R.string.share_skipped)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.share_dismiss_notice))
                }
            }
        }
    }
}

@Composable
private fun savedMessage(file: SavedSharedFile): String {
    val destination = stringResource(
        if (file.storageKind == SharedFileStorageKind.DOWNLOADS) {
            R.string.share_destination_downloads
        } else {
            R.string.share_destination_selected
        },
    )
    return stringResource(R.string.share_saved_success, file.displayName, destination)
}

@Composable
private fun failureMessage(
    reason: SharedFileFailureReason,
    cleanupFailed: Boolean,
): String {
    val message = stringResource(
        when (reason) {
            SharedFileFailureReason.UNSUPPORTED_ACTION -> R.string.share_error_unsupported
            SharedFileFailureReason.MISSING_CONTENT_URI -> R.string.share_error_missing_uri
            SharedFileFailureReason.UNREADABLE_CONTENT -> R.string.share_error_unreadable
            SharedFileFailureReason.COPY_FAILED -> R.string.share_error_copy
            SharedFileFailureReason.SAVE_FAILED -> R.string.share_error_save
        },
    )
    return if (cleanupFailed) {
        "$message ${stringResource(R.string.share_cleanup_warning)}"
    } else {
        message
    }
}
