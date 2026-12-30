package com.example.ui.phone

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.model.UiState
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.ui.components.ErrorStateView
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.YouTubePlayerController
import com.example.ui.theme.MyTubeRed

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneShortsScreen(
    shortsState: UiState<List<VideoItem>>,
    onLoadShorts: (forceRefresh: Boolean) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        if (shortsState is UiState.Idle) {
            onLoadShorts(false)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("shorts_screen")
    ) {
        when (shortsState) {
            UiState.Idle, UiState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MyTubeRed)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading Shorts...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            is UiState.Error -> {
                ErrorStateView(
                    error = shortsState.error,
                    onRetry = { onLoadShorts(true) },
                    onOpenLibrary = onOpenLibrary
                )
            }

            is UiState.Success -> {
                val shorts = shortsState.data
                val pagerState = rememberPagerState(pageCount = { shorts.size })

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val video = shorts[page]
                    val isSettledActive = pagerState.settledPage == page
                    ShortVideoPage(
                        video = video,
                        isActive = isSettledActive,
                        onLikeToggle = { onLikeToggle(video) },
                        onSaveToggle = { onSaveToggle(video) },
                        onShare = { onShare(video) },
                        onOpenInYouTube = { onOpenInYouTube(video) }
                    )
                }
            }
        }

        // Top Shorts Header Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xB8000000), Color.Transparent)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MyTubeRed,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Shorts",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(
                        text = "Under 5 min",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            IconButton(
                onClick = { onLoadShorts(true) },
                modifier = Modifier.testTag("shorts_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh Shorts",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun ShortVideoPage(
    video: VideoItem,
    isActive: Boolean,
    onLikeToggle: () -> Unit,
    onSaveToggle: () -> Unit,
    onShare: () -> Unit,
    onOpenInYouTube: () -> Unit
) {
    val controller = remember(video.id) { YouTubePlayerController() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isActive && video.isEmbeddable) {
            YouTubeIFramePlayer(
                videoId = video.id,
                startSeconds = 0L,
                controller = controller,
                reloadKey = 0,
                onProgress = { _, _ -> },
                onEnded = { controller.seekBy(-video.durationSeconds.coerceAtLeast(1L)) },
                onError = { _ -> },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Bottom readability scrim & video metadata
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xCC000000), Color(0xF0000000))
                    )
                )
                .padding(start = 16.dp, end = 76.dp, top = 44.dp, bottom = 22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = video.channelTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dur = FormatUtils.formatDuration(video.durationSeconds)
                    if (dur.isNotBlank()) {
                        Surface(
                            color = MyTubeRed.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = dur,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.95f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right-side vertical action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShortRailAction(
                icon = if (video.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                label = "Like",
                active = video.isLiked,
                onClick = onLikeToggle,
                testTag = "short_like_${video.id}"
            )
            ShortRailAction(
                icon = if (video.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                label = "Save",
                active = video.isSaved,
                onClick = onSaveToggle,
                testTag = "short_save_${video.id}"
            )
            ShortRailAction(
                icon = Icons.Outlined.Share,
                label = "Share",
                onClick = onShare,
                testTag = "short_share_${video.id}"
            )
            ShortRailAction(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                label = "YouTube",
                onClick = onOpenInYouTube,
                testTag = "short_youtube_${video.id}"
            )
        }
    }
}

@Composable
private fun ShortRailAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .background(Color(0x88000000), CircleShape)
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MyTubeRed else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f)
        )
    }
}
