package com.example.ui.phone

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.ui.PlayerUiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.SkeletonVideoList
import com.example.ui.components.VideoRowCard
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.YouTubePlayerController
import com.example.ui.components.buildMetadataLine
import com.example.ui.theme.MyTubeRed
import com.example.ui.theme.VerifiedBlue

@Composable
fun PhonePlayerScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onRelatedVideoClick: (VideoItem) -> Unit,
    onProgress: (videoId: String, positionSeconds: Long, durationSeconds: Long) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    onCancelAutoplay: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onSaveToggle: (VideoItem) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onNotInterested: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onRetryPlayback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val video = state.activeVideo ?: return
    val context = LocalContext.current
    val activity = context as? Activity
    val controller = remember(video.id) { YouTubePlayerController() }
    var descriptionExpanded by remember(video.id) { mutableStateOf(false) }

    BackHandler {
        if (state.isFullscreen) {
            onToggleFullscreen(false)
        } else {
            onBack()
        }
    }

    // Manage orientation & immersive bars during fullscreen
    DisposableEffect(state.isFullscreen) {
        if (activity != null) {
            val insetsController = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            if (state.isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && state.isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Video Player Surface
        Box(
            modifier = if (state.isFullscreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }
        ) {
            if (state.playbackError != null || !video.isEmbeddable) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = state.playbackError ?: "This video can only be played inside the official YouTube app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (video.isEmbeddable) {
                            OutlinedButton(
                                onClick = onRetryPlayback,
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("player_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", color = Color.White)
                            }
                        }
                        Button(
                            onClick = { onOpenInYouTube(video) },
                            colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                            modifier = Modifier.testTag("player_fallback_youtube_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open in YouTube")
                        }
                    }
                }
            } else {
                YouTubeIFramePlayer(
                    videoId = video.id,
                    startSeconds = video.resumePositionSeconds,
                    controller = controller,
                    reloadKey = state.reloadToken,
                    onProgress = { pos, dur -> onProgress(video.id, pos, dur) },
                    onEnded = onEnded,
                    onError = onError,
                    onCustomFullscreenChanged = onToggleFullscreen,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (controller.isBuffering && state.playbackError == null && video.isEmbeddable) {
                CircularProgressIndicator(
                    color = MyTubeRed,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            }

            // Back button overlay
            IconButton(
                onClick = {
                    if (state.isFullscreen) onToggleFullscreen(false) else onBack()
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            // Autoplay Up Next banner
            val countdown = state.autoplayCountdownSec
            val nextVideo = state.relatedVideos.firstOrNull()
            if (countdown != null && nextVideo != null) {
                Surface(
                    color = Color(0xE60B0B0F),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "Up next in ${countdown}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MyTubeRed
                            )
                            Text(
                                text = nextVideo.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = onCancelAutoplay) {
                            Text("Cancel", color = Color.White)
                        }
                    }
                }
            }
        }

        if (state.isFullscreen) {
            return@Column
        }

        // Native quick transport bar (hidden when player has errored or embedding is disabled)
        if (state.playbackError == null && video.isEmbeddable) {
            Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.seekBy(-10) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { controller.togglePlayPause() }) {
                        Icon(
                            imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (controller.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { controller.seekBy(10) }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    val cur = FormatUtils.formatDuration(controller.currentSeconds).ifBlank { "0:00" }
                    val dur = FormatUtils.formatDuration(controller.durationSeconds.takeIf { it > 0 } ?: video.durationSeconds)
                    if (dur.isNotBlank()) {
                        Text(
                            text = "$cur / $dur",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.toggleMute() }) {
                        Icon(
                            imageVector = if (controller.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                            contentDescription = if (controller.isMuted) "Unmute" else "Mute",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onToggleFullscreen(!state.isFullscreen) },
                        modifier = Modifier.testTag("player_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (state.isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (state.isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        }

        // Video Metadata + Action Row + Related Videos
        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("player_details_list")
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val meta = buildMetadataLine(video)
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    // Channel info row
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChannelAvatar(
                            channelTitle = video.channelTitle,
                            avatarUrl = video.channelAvatarUrl,
                            size = 40.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = video.channelTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (video.isChannelVerified) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = VerifiedBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (video.likeCount != null && video.likeCount > 0L) {
                                Text(
                                    text = "${FormatUtils.formatCompactCount(video.likeCount)} likes on YouTube",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Horizontal Action Pills
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            ActionPill(
                                icon = if (state.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                label = if (state.isLiked) "Liked" else "Like",
                                active = state.isLiked,
                                onClick = { onLikeToggle(video) },
                                testTag = "player_like_button"
                            )
                        }
                        item {
                            ActionPill(
                                icon = if (state.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (state.isSaved) "Saved" else "Save",
                                active = state.isSaved,
                                onClick = { onSaveToggle(video) },
                                testTag = "player_save_button"
                            )
                        }
                        item {
                            ActionPill(
                                icon = Icons.Outlined.Share,
                                label = "Share",
                                onClick = { onShare(video) },
                                testTag = "player_share_button"
                            )
                        }
                        item {
                            ActionPill(
                                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                label = "YouTube",
                                onClick = { onOpenInYouTube(video) },
                                testTag = "player_open_youtube_button"
                            )
                        }
                        item {
                            ActionPill(
                                icon = Icons.Outlined.ThumbDown,
                                label = "Not Interested",
                                onClick = { onNotInterested(video) },
                                testTag = "player_not_interested_button"
                            )
                        }
                    }

                    // Expandable Description
                    if (video.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { descriptionExpanded = !descriptionExpanded }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (descriptionExpanded) "Description (tap to collapse)" else "Description",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Text(
                                        text = video.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (descriptionExpanded) 40 else 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Related Videos",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Context-matched",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (state.isLoadingRelated) {
                item { SkeletonVideoList(count = 4) }
            } else if (state.relatedVideos.isEmpty()) {
                item {
                    Text(
                        text = "No closely related videos found right now. Try refreshing when connected to the API.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(state.relatedVideos, key = { "rel_${it.id}" }) { relVideo ->
                    VideoRowCard(
                        video = relVideo,
                        onClick = { onRelatedVideoClick(relVideo) },
                        onSaveToggle = { onSaveToggle(relVideo) },
                        onNotInterested = { onNotInterested(relVideo) },
                        onOpenInYouTube = { onOpenInYouTube(relVideo) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
