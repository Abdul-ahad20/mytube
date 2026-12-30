package com.example.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.LibraryTab
import com.example.core.model.VideoItem
import com.example.core.model.WatchHistorySummary
import com.example.ui.components.EmptyArtState
import com.example.ui.components.VideoRowCard

@Composable
fun PhoneLibraryScreen(
    selectedTab: LibraryTab,
    onTabSelected: (LibraryTab) -> Unit,
    watchHistory: List<WatchHistorySummary>,
    continueWatching: List<VideoItem>,
    savedVideos: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveSaved: (String) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.VideoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if ((selectedTab == LibraryTab.HISTORY || selectedTab == LibraryTab.RECENT) && watchHistory.isNotEmpty()) {
                IconButton(
                    onClick = { confirmClearHistory = true },
                    modifier = Modifier.testTag("clear_watch_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear watch history",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryTab.entries, key = { it.name }) { tab ->
                val count = when (tab) {
                    LibraryTab.HISTORY -> watchHistory.size
                    LibraryTab.CONTINUE -> continueWatching.size
                    LibraryTab.SAVED -> savedVideos.size
                    LibraryTab.RECENT -> watchHistory.take(15).size
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { onTabSelected(tab) },
                    label = {
                        Text(if (count > 0) "${tab.label} ($count)" else tab.label)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (selectedTab) {
            LibraryTab.HISTORY -> {
                if (watchHistory.isEmpty()) {
                    EmptyArtState(
                        title = "No watch history yet",
                        message = "Videos you watch sync securely to your account so you can easily resume or revisit them anywhere.",
                        icon = Icons.Filled.History,
                        actionLabel = "Explore Videos",
                        onAction = onExploreClick
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                        items(watchHistory, key = { it.video.id }) { summary ->
                            VideoRowCard(
                                video = summary.video,
                                onClick = { onVideoClick(summary.video) },
                                onSaveToggle = { onSaveToggle(summary.video) },
                                onRemove = { onRemoveHistoryItem(summary.video.id) },
                                onOpenInYouTube = { onOpenInYouTube(summary.video) }
                            )
                        }
                    }
                }
            }

            LibraryTab.CONTINUE -> {
                if (continueWatching.isEmpty()) {
                    EmptyArtState(
                        title = "Nothing in progress",
                        message = "Start watching a video and pause partway through — MyTube saves your spot automatically.",
                        icon = Icons.Filled.PlayCircle,
                        useGeneratedArt = false,
                        actionLabel = "Explore Videos",
                        onAction = onExploreClick
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                        items(continueWatching, key = { it.id }) { video ->
                            VideoRowCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onSaveToggle = { onSaveToggle(video) },
                                onRemove = { onRemoveHistoryItem(video.id) },
                                onOpenInYouTube = { onOpenInYouTube(video) }
                            )
                        }
                    }
                }
            }

            LibraryTab.SAVED -> {
                if (savedVideos.isEmpty()) {
                    EmptyArtState(
                        title = "No saved videos",
                        message = "Bookmark any video from the player or card menu to build your personal watch-later list.",
                        icon = Icons.Filled.Bookmark,
                        actionLabel = "Explore Videos",
                        onAction = onExploreClick
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                        items(savedVideos, key = { it.id }) { video ->
                            VideoRowCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onRemove = { onRemoveSaved(video.id) },
                                onOpenInYouTube = { onOpenInYouTube(video) }
                            )
                        }
                    }
                }
            }

            LibraryTab.RECENT -> {
                val recent = watchHistory.take(15)
                if (recent.isEmpty()) {
                    EmptyArtState(
                        title = "No recently viewed videos",
                        message = "Your latest viewed videos appear here for quick replay.",
                        useGeneratedArt = true,
                        actionLabel = "Explore Videos",
                        onAction = onExploreClick
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                        items(recent, key = { "rec_${it.video.id}" }) { summary ->
                            VideoRowCard(
                                video = summary.video,
                                onClick = { onVideoClick(summary.video) },
                                onSaveToggle = { onSaveToggle(summary.video) },
                                onRemove = { onRemoveHistoryItem(summary.video.id) },
                                onOpenInYouTube = { onOpenInYouTube(summary.video) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear watch history?") },
            text = { Text("This clears your synced watch history and continue-watching positions across your account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    }
                ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }
}
