package com.naac.downloader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.naac.downloader.R

private const val DOWNLOADS_TAB = 0
private const val FILES_TAB = 1

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HomeScreen(modifier: Modifier = Modifier) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(DOWNLOADS_TAB) }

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
        },
    ) { contentPadding ->
        when (selectedTabIndex) {
            FILES_TAB -> EmptySection(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                title = stringResource(R.string.files_empty_title),
                description = stringResource(R.string.files_empty_description),
            )

            else -> EmptySection(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                title = stringResource(R.string.downloads_empty_title),
                description = stringResource(R.string.downloads_empty_description),
            )
        }
    }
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
