package com.kirill.musiclibrary.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirill.musiclibrary.BuildConfig
import com.kirill.musiclibrary.data.ThemeMode
import com.kirill.musiclibrary.domain.Format
import com.kirill.musiclibrary.domain.LibraryUiState
import com.kirill.musiclibrary.domain.RefreshState
import com.kirill.musiclibrary.ui.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val settings = viewModel.currentSettings
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val refreshState by viewModel.refreshState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader("Appearance")
            Text(
                "Theme",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            SettingSwitch(
                title = "Dynamic colour",
                subtitle = "Use Material You colours on Android 12+",
                checked = settings.dynamicColor,
                onCheckedChange = { viewModel.setDynamicColor(it) },
            )
            HorizontalDivider()

            SectionHeader("Data")
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { viewModel.refreshLibrary() },
                    enabled = refreshState !is RefreshState.Checking,
                ) {
                    if (refreshState is RefreshState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Update library")
                }
            }
            Text(
                text = refreshStatus(refreshState, settings.lastCheckedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (libraryState is LibraryUiState.Ready) {
                val library = (libraryState as LibraryUiState.Ready).library
                HorizontalDivider()
                SectionHeader("Library")
                StatLine("Artists", library.counts.artists.toString())
                StatLine("Albums", library.counts.albums.toString())
                StatLine("Discs", library.counts.discs.toString())
                StatLine("Tracks", library.counts.tracks.toString())
                StatLine("Total duration", Format.longDuration(library.counts.durationSeconds))
                StatLine(
                    "Coverage",
                    "${library.counts.covers}/${library.counts.albums} albums with cover art",
                )
                StatLine(
                    "Lyrics",
                    "${library.counts.lyrics}/${library.counts.tracks} tracks with lyrics",
                )
                StatLine("Generated at", library.generatedAt)
                StatLine("Source hash", library.sourceHash)
                StatLine("Schema version", library.schemaVersion.toString())
            }

            HorizontalDivider()
            SectionHeader("About")
            StatLine("App version", BuildConfig.VERSION_NAME)
            Text(
                "Read-only catalogue fetched from the public music library and cached on this " +
                    "device. Data refreshes automatically while the app is open, or on demand. " +
                    "Everything works offline once the catalogue has been downloaded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

private fun refreshStatus(state: RefreshState, lastCheckedAt: Long): String = when (state) {
    is RefreshState.Checking -> "Updating…"
    is RefreshState.UpToDate -> "Up to date"
    is RefreshState.Updated -> "Updated to ${state.generatedAt}"
    is RefreshState.Failed -> "Update failed: ${state.message}"
    RefreshState.Idle ->
        if (lastCheckedAt > 0) {
            "Last checked ${DateUtils.getRelativeTimeSpanString(lastCheckedAt)}"
        } else {
            "Not updated yet"
        }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
