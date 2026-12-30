package com.example.ui.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.core.model.UiState
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.ui.components.ErrorStateView
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.YouTubePlayerController
import com.example.ui.theme.MyTubeRed

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PhoneShortsScreen(
    shortsState: UiState<List<VideoItem>>,
    onLoadShorts: (forceRefresh: Boolean) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onShortViewed: (VideoItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Single warm player instance reused across ALL Shorts swipes for instant ~250ms transitions!
    val sharedController = remember { YouTubePlayerController() }
    var showSettingsSheet by remember { mutableStateOf(false) }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val speedOptions = listOf(0.5f, 1f, 1.25f, 1.5f, 2f)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Shorts Settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Playback Speed",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speedOptions.forEach { rate ->
                        FilterChip(
                            selected = sharedController.playbackSpeed == rate,
                            onClick = { sharedController.setPlaybackRate(rate) },
                            label = { Text(if (rate == 1f) "1x" else "${rate}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MyTubeRed.copy(alpha = 0.22f),
                                selectedLabelColor = MyTubeRed
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Captions (CC)", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Switch(checked = sharedController.captionsEnabled, onCheckedChange = { sharedController.toggleCaptions() })
                }
            }
        }
    }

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
                val activeVideo = shorts.getOrNull(pagerState.settledPage) ?: shorts.first()

                // Prefetch next 2 Shorts thumbnails & learn taste after user lingers 1.5s on a Short
                LaunchedEffect(pagerState.settledPage, shorts.size) {
                    for (offset in 1..2) {
                        val next = shorts.getOrNull(pagerState.settledPage + offset) ?: continue
                        if (next.thumbnailUrl.isNotBlank()) {
                            context.imageLoader.enqueue(
                                ImageRequest.Builder(context)
                                    .data(next.thumbnailUrl)
                                    .build()
                            )
                        }
                    }
                    kotlinx.coroutines.delay(1500)
                    onShortViewed(activeVideo)
                }

                // Persistent single WebView behind the pager UI — NEVER torn down while swiping!
                if (activeVideo.isEmbeddable) {
                    YouTubeIFramePlayer(
                        videoId = activeVideo.id,
                        startSeconds = 0L,
                        controller = sharedController,
                        reloadKey = 0,
                        onProgress = { _, _ -> },
                        onEnded = {
                            sharedController.seekTo(0)
                            sharedController.play()
                        },
                        onError = { _ -> },
                        onSingleTapOverlay = { sharedController.togglePlayPause() },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = if (pagerState.isScrollInProgress || !sharedController.isReady || sharedController.isTransitioning || sharedController.isPaused) 0f else 1f
                            }
                    )
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val video = shorts[page]
                    val showThumbnail = pagerState.isScrollInProgress ||
                        pagerState.settledPage != page ||
                        !sharedController.isReady ||
                        sharedController.isTransitioning ||
                        sharedController.isPaused
                    ShortVideoOverlayPage(
                        video = video,
                        showThumbnail = showThumbnail,
                        isPaused = pagerState.settledPage == page && sharedController.isPaused && !pagerState.isScrollInProgress,
                        onLikeToggle = { onLikeToggle(video) },
                        onSaveToggle = { onSaveToggle(video) },
                        onShare = { onShare(video) },
                        onTogglePlayPause = { sharedController.togglePlayPause() }
                    )
                }

                if (sharedController.isBuffering && !pagerState.isScrollInProgress && activeVideo.isEmbeddable) {
                    CircularProgressIndicator(
                        color = MyTubeRed,
                        strokeWidth = 3.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .align(Alignment.Center)
                    )
                }
            }
        }

        // Clean Shorts Top Header Overlay (Captions CC + Refresh; NO YouTube logo)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xB8000000), Color.Transparent)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { sharedController.toggleCaptions() },
                    modifier = Modifier.testTag("shorts_captions_button")
                ) {
                    Icon(
                        imageVector = if (sharedController.captionsEnabled) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaption,
                        contentDescription = if (sharedController.captionsEnabled) "Turn off captions" else "Turn on captions",
                        tint = if (sharedController.captionsEnabled) MyTubeRed else Color.White
                    )
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.testTag("shorts_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Shorts settings",
                        tint = Color.White
                    )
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
}

@Composable
private fun ShortVideoOverlayPage(
    video: VideoItem,
    showThumbnail: Boolean,
    isPaused: Boolean,
    onLikeToggle: () -> Unit,
    onSaveToggle: () -> Unit,
    onShare: () -> Unit,
    onTogglePlayPause: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTogglePlayPause
            )
    ) {
        if (showThumbnail) {
            AsyncImage(
                model = video.thumbnailUrl,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = isPaused,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .background(Color(0x88000000), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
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

        // Right-side vertical action rail (Like / Save / Share — zero YouTube clutter)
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
