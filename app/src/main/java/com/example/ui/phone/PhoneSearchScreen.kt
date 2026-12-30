package com.example.ui.phone

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.SearchDurationFilter
import com.example.core.model.SearchHistoryItem
import com.example.core.model.SearchSortOrder
import com.example.core.model.UiState
import com.example.core.model.VideoItem
import com.example.ui.SearchUiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.SkeletonVideoList
import com.example.ui.components.VideoRowCard

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneSearchScreen(
    state: SearchUiState,
    recentSearches: List<SearchHistoryItem>,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onClearInput: () -> Unit,
    onSortSelected: (SearchSortOrder) -> Unit,
    onDurationSelected: (SearchDurationFilter) -> Unit,
    onLoadMore: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onNotInterested: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var pendingDeleteQuery by remember { mutableStateOf<String?>(null) }

    pendingDeleteQuery?.let { queryToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteQuery = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Remove from search history?") },
            text = { Text("\"$queryToDelete\"") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveHistory(queryToDelete)
                        pendingDeleteQuery = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_search_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteQuery = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Large Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Search videos, channels, topics...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = onClearInput,
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        onSubmitSearch(null)
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_input_field")
            )
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = {
                    keyboard?.hide()
                    onSubmitSearch(null)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .testTag("search_submit_button")
                    .height(52.dp)
            ) {
                Text("Go")
            }
        }

        // Live autocomplete suggestions while typing
        val isActivelyTyping = state.query.isNotBlank() &&
            !state.query.trim().equals(state.submittedQuery.trim(), ignoreCase = true)
        if (state.suggestions.isNotEmpty() && isActivelyTyping) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("search_suggestions_list")
            ) {
                items(state.suggestions, key = { "sug_${it.lowercase()}" }) { suggestion ->
                    val isRecent = recentSearches.any { it.query.equals(suggestion, ignoreCase = true) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                keyboard?.hide()
                                onSubmitSearch(suggestion)
                            }
                            .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isRecent) Icons.Filled.History else Icons.Filled.Search,
                            contentDescription = null,
                            tint = if (isRecent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onQueryChange(suggestion) },
                            modifier = Modifier.testTag("fill_suggestion_${suggestion.take(16)}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NorthWest,
                                contentDescription = "Fill suggestion into search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            return@Column
        }

        // Results / Search History Only
        when (val results = state.resultsState) {
            UiState.Idle -> {
                if (recentSearches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No recent searches yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Videos you search for will appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_history_list")
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onClearAllHistory,
                                    modifier = Modifier.testTag("clear_search_history_button")
                                ) {
                                    Text("Clear all")
                                }
                            }
                        }
                        items(recentSearches, key = { it.query }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            keyboard?.hide()
                                            onSubmitSearch(item.query)
                                        },
                                        onLongClick = {
                                            pendingDeleteQuery = item.query
                                        }
                                    )
                                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("search_history_item_${item.query}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = item.query,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onQueryChange(item.query) },
                                    modifier = Modifier.testTag("fill_history_${item.query}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NorthWest,
                                        contentDescription = "Edit ${item.query}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            UiState.Loading -> {
                SkeletonVideoList(
                    count = 6,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 8.dp)
                )
            }

            is UiState.Error -> {
                Box(modifier = Modifier.weight(1f)) {
                    ErrorStateView(
                        error = results.error,
                        onRetry = { onSubmitSearch(state.submittedQuery) },
                        onOpenLibrary = onOpenLibrary
                    )
                }
            }

            is UiState.Success -> {
                // Sort & Duration Filters
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(SearchSortOrder.entries, key = { it.apiValue }) { order ->
                        FilterChip(
                            selected = state.filters.order == order,
                            onClick = { onSortSelected(order) },
                            label = { Text(order.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    items(
                        SearchDurationFilter.entries.filter {
                            it != SearchDurationFilter.ANY && it != SearchDurationFilter.SHORT
                        },
                        key = { it.apiValue }
                    ) { dur ->
                        FilterChip(
                            selected = state.filters.duration == dur,
                            onClick = {
                                val next = if (state.filters.duration == dur) SearchDurationFilter.ANY else dur
                                onDurationSelected(next)
                            },
                            label = { Text(dur.label) }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_results_list")
                ) {
                    items(results.data, key = { it.id }) { video ->
                        VideoRowCard(
                            video = video,
                            onClick = { onVideoClick(video) },
                            onSaveToggle = { onSaveToggle(video) },
                            onNotInterested = { onNotInterested(video) },
                            onOpenInYouTube = { onOpenInYouTube(video) }
                        )
                    }
                    if (state.nextPageToken != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = onLoadMore,
                                        modifier = Modifier.testTag("search_load_more_button")
                                    ) {
                                        Text("Load more results")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
