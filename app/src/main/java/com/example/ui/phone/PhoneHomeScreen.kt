package com.example.ui.phone

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.UiState
import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.ui.HomeUiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MobileFeedVideoCard
import com.example.ui.components.MyTubeBrandMark
import com.example.ui.components.MyTubeProfileAvatar
import com.example.ui.components.SkeletonBrush
import com.example.ui.components.VideoThumbnailBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneHomeScreen(
    state: HomeUiState,
    verticalListState: LazyListState,
    userPhotoUrl: String?,
    onCategorySelected: (VideoCategory) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onOpenLibraryClick: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onNotInterested: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("phone_home_screen")
    ) {
        // Compact Mobile Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MyTubeBrandMark(modifier = Modifier.weight(1f))

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("home_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search videos",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = onProfileClick,
                modifier = Modifier.testTag("home_profile_button")
            ) {
                MyTubeProfileAvatar(
                    size = 30.dp,
                    showBorder = true,
                    photoUrl = userPhotoUrl
                )
            }
        }

        // Compact Mobile Category Chip Rail
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(VideoCategory.entries, key = { it.id }) { category ->
                val selected = state.selectedCategory == category
                FilterChip(
                    selected = selected,
                    onClick = { onCategorySelected(category) },
                    label = {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                        selectedLabelColor = MaterialTheme.colorScheme.background
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("category_chip_${category.id}")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            when (val ui = state.shelvesState) {
                UiState.Idle, UiState.Loading -> {
                    MobileSkeletonFeed()
                }
                is UiState.Error -> {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            ErrorStateView(
                                error = ui.error,
                                onRetry = onRefresh,
                                onOpenLibrary = onOpenLibraryClick
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val shelves = ui.data
                    val continueShelf = remember(shelves) {
                        shelves.firstOrNull { it.id == "continue_watching" }
                    }
                    // Flatten remote & recommended shelves into a crisp mobile-first vertical feed with dedup
                    val verticalFeedVideos = remember(shelves, state.selectedCategory) {
                        val seen = HashSet<String>()
                        val ordered = mutableListOf<Pair<String, VideoItem>>()
                        val feedShelves = shelves.filterNot { it.id == "continue_watching" || it.id == "recently_watched" }
                        feedShelves.forEach { shelf ->
                            shelf.videos.forEach { video ->
                                if (seen.add(video.id)) {
                                    ordered.add(shelf.title to video)
                                }
                            }
                        }
                        ordered
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = shelves.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        LazyColumn(
                            state = verticalListState,
                            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_feed_list")
                        ) {
                            // Top lead video full-width edge-to-edge card (phone-native hero)
                            val leadVideo = state.spotlightVideo
                                ?.takeIf { state.selectedCategory == VideoCategory.ALL }
                                ?: verticalFeedVideos.firstOrNull()?.second
                            if (leadVideo != null) {
                                item(key = "lead_${leadVideo.id}") {
                                    MobileFeedVideoCard(
                                        video = leadVideo,
                                        onClick = { onVideoClick(leadVideo) },
                                        onSaveToggle = { onSaveToggle(leadVideo) },
                                        onLikeToggle = { onLikeToggle(leadVideo) },
                                        onNotInterested = { onNotInterested(leadVideo) },
                                        onShare = { onShare(leadVideo) },
                                        onOpenInYouTube = { onOpenInYouTube(leadVideo) }
                                    )
                                }
                            }

                            // Compact mobile Continue Watching strip only when user has in-progress videos
                            if (continueShelf != null && continueShelf.videos.isNotEmpty() && state.selectedCategory == VideoCategory.ALL) {
                                item(key = "continue_strip") {
                                    MobileContinueWatchingStrip(
                                        videos = continueShelf.videos,
                                        onVideoClick = onVideoClick
                                    )
                                }
                            }

                            // Refresh personalized banner row
                            if (state.selectedCategory == VideoCategory.ALL) {
                                item(key = "rec_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Recommended Feed",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = onRefreshRecommendations,
                                            modifier = Modifier.testTag("refresh_recommendations_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = "Refresh recommendations",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val remaining = verticalFeedVideos.filter { it.second.id != leadVideo?.id }
                            items(
                                items = remaining,
                                key = { (_, video) -> "feed_${video.id}" }
                            ) { (_, video) ->
                                MobileFeedVideoCard(
                                    video = video,
                                    onClick = { onVideoClick(video) },
                                    onSaveToggle = { onSaveToggle(video) },
                                    onLikeToggle = { onLikeToggle(video) },
                                    onNotInterested = { onNotInterested(video) },
                                    onShare = { onShare(video) },
                                    onOpenInYouTube = { onOpenInYouTube(video) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileContinueWatchingStrip(
    videos: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Continue Watching",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(videos, key = { "cw_${it.id}" }) { video ->
                Column(
                    modifier = Modifier
                        .width(168.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onVideoClick(video) }
                ) {
                    VideoThumbnailBox(
                        video = video,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}

@Composable
private fun MobileSkeletonFeed() {
    val brush = SkeletonBrush()
    LazyColumn(
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize()
    ) {
        items(3) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(brush)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(brush)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(brush)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(brush)
                        )
                    }
                }
            }
        }
    }
}
