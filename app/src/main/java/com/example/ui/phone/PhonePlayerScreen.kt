package com.example.ui.phone

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.example.core.model.VideoItem
import com.example.core.util.FormatUtils
import com.example.ui.PlayerUiState
import com.example.ui.auth.findActivity
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.SkeletonVideoList
import com.example.ui.components.VideoRowCard
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.YouTubePlayerController
import com.example.ui.components.buildMetadataLine
import com.example.ui.theme.MyTubeRed
import com.example.ui.theme.VerifiedBlue
import kotlinx.coroutines.delay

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
    onToggleAutoplay: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val video = state.activeVideo ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val controller = remember(video.id) { YouTubePlayerController() }
    var descriptionExpanded by remember(video.id) { mutableStateOf(false) }

    // Double-tap seek visual feedback state (accumulates rapid taps: -10s, -20s, +10s, +20s...)
    var seekFeedbackDelta by remember { mutableLongStateOf(0L) }
    var seekFeedbackVersion by remember { mutableIntStateOf(0) }

    // Fullscreen overlay & swipe-up in-app "More Videos / Up Next" tray state
    var showFullscreenOverlay by remember(state.isFullscreen) { mutableStateOf(state.isFullscreen) }
    var showSwipeSuggestions by remember(video.id) { mutableStateOf(false) }
    var overlayInteractionTick by remember { mutableIntStateOf(0) }

    val triggerDoubleTapSeekFeedback: (Long) -> Unit = { delta ->
        val sameDirection = (seekFeedbackDelta < 0L && delta < 0L) || (seekFeedbackDelta > 0L && delta > 0L)
        seekFeedbackDelta = if (sameDirection) seekFeedbackDelta + delta else delta
        seekFeedbackVersion++
    }

    LaunchedEffect(seekFeedbackVersion) {
        if (seekFeedbackDelta != 0L) {
            delay(850)
            seekFeedbackDelta = 0L
        }
    }

    // Automatically cover YouTube's end-screen / pause "More Videos" strip with MyTube's own
    // in-app suggestions carousel so every suggested video plays right inside MyTube.
    LaunchedEffect(controller.hasEnded) {
        if (controller.hasEnded) {
            showSwipeSuggestions = true
        }
    }

    LaunchedEffect(controller.isPaused, state.isFullscreen) {
        if (controller.isPaused && state.isFullscreen) {
            showSwipeSuggestions = true
        }
    }

    LaunchedEffect(state.isFullscreen, showFullscreenOverlay, showSwipeSuggestions, overlayInteractionTick) {
        if (state.isFullscreen && showFullscreenOverlay && !showSwipeSuggestions) {
            delay(3500)
            showFullscreenOverlay = false
        }
    }

    BackHandler {
        when {
            showSwipeSuggestions -> showSwipeSuggestions = false
            state.isFullscreen -> onToggleFullscreen(false)
            else -> onBack()
        }
    }

    // Manage orientation & immersive system bars cleanly during fullscreen landscape mode
    DisposableEffect(state.isFullscreen, activity) {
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
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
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
                    onDoubleTapSeek = triggerDoubleTapSeekFeedback,
                    onSingleTapOverlay = {
                        if (state.isFullscreen) {
                            if (showSwipeSuggestions) {
                                showSwipeSuggestions = false
                            } else {
                                showFullscreenOverlay = !showFullscreenOverlay
                            }
                            overlayInteractionTick++
                        }
                    },
                    onSwipeUp = {
                        showSwipeSuggestions = true
                        showFullscreenOverlay = false
                        overlayInteractionTick++
                    },
                    onSwipeDown = {
                        if (showSwipeSuggestions) {
                            showSwipeSuggestions = false
                            overlayInteractionTick++
                        } else if (state.isFullscreen) {
                            onToggleFullscreen(false)
                        }
                    },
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

            // Double-tap -10s rewind ripple indicator (left side)
            androidx.compose.animation.AnimatedVisibility(
                visible = seekFeedbackDelta < 0L,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.38f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0x99000000), Color.Transparent)
                            )
                        )
                        .testTag("seek_feedback_rewind"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color(0xCC0D0D12),
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastRewind,
                                contentDescription = "Rewind",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "${seekFeedbackDelta} sec",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Double-tap +10s forward ripple indicator (right side)
            androidx.compose.animation.AnimatedVisibility(
                visible = seekFeedbackDelta > 0L,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.38f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color(0x99000000))
                            )
                        )
                        .testTag("seek_feedback_forward"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color(0xCC0D0D12),
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = "Forward",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "+${seekFeedbackDelta} sec",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Fullscreen landscape top & bottom translucent overlay bars
            if (state.isFullscreen) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showFullscreenOverlay && !showSwipeSuggestions,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xD9000000), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { onToggleFullscreen(false) },
                            modifier = Modifier.testTag("fullscreen_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${video.channelTitle}  •  Double-tap ±10s  •  Swipe up for more videos",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        AutoplayTogglePill(
                            enabled = state.autoplayEnabled,
                            onDarkSurface = true,
                            onToggle = {
                                onToggleAutoplay(!state.autoplayEnabled)
                                overlayInteractionTick++
                            },
                            testTag = "fullscreen_autoplay_toggle"
                        )
                        Surface(
                            color = Color(0xCC1C1C24),
                            shape = RoundedCornerShape(99.dp),
                            onClick = {
                                showSwipeSuggestions = true
                                overlayInteractionTick++
                            },
                            modifier = Modifier.testTag("fullscreen_suggestions_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "More videos",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "More Videos",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom quick controls in landscape fullscreen + swipe-up hint handle
                if (state.playbackError == null && video.isEmbeddable) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFullscreenOverlay && !showSwipeSuggestions,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xE6000000))
                                    )
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            controller.seekBy(-10)
                                            triggerDoubleTapSeekFeedback(-10)
                                            overlayInteractionTick++
                                        },
                                        modifier = Modifier.testTag("fullscreen_rewind_10_button")
                                    ) {
                                        Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            controller.togglePlayPause()
                                            overlayInteractionTick++
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            controller.seekBy(10)
                                            triggerDoubleTapSeekFeedback(10)
                                            overlayInteractionTick++
                                        },
                                        modifier = Modifier.testTag("fullscreen_forward_10_button")
                                    ) {
                                        Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
                                    }
                                    val cur = FormatUtils.formatDuration(controller.currentSeconds).ifBlank { "0:00" }
                                    val dur = FormatUtils.formatDuration(controller.durationSeconds.takeIf { it > 0 } ?: video.durationSeconds)
                                    if (dur.isNotBlank()) {
                                        Text(
                                            text = "$cur / $dur",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            controller.toggleMute()
                                            overlayInteractionTick++
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (controller.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                                            contentDescription = if (controller.isMuted) "Unmute" else "Mute",
                                            tint = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleFullscreen(false) },
                                        modifier = Modifier.testTag("fullscreen_exit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.FullscreenExit,
                                            contentDescription = "Exit fullscreen",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                            // Subtle "Swipe up for more videos" pill handle at bottom center
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showSwipeSuggestions = true }
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Swipe up for more videos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }
            } else {
                // Portrait back button overlay
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(Color(0x66000000), CircleShape)
                        .testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }

            // Real YouTube-style Swipe-Up bottom "More Videos & Up Next" horizontal carousel
            // Completely replaces YouTube's own end-screen/pause grid so every tap plays inside MyTube.
            var sheetDragAccumulator by remember { mutableFloatStateOf(0f) }
            androidx.compose.animation.AnimatedVisibility(
                visible = showSwipeSuggestions,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Surface(
                    color = Color(0xF00B0B10),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (sheetDragAccumulator > 80f) {
                                        showSwipeSuggestions = false
                                    }
                                    sheetDragAccumulator = 0f
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0f) sheetDragAccumulator += dragAmount
                                }
                            )
                        }
                        .testTag("swipe_suggestions_sheet")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 14.dp)
                    ) {
                        // Drag handle pill
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(42.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val countdown = state.autoplayCountdownSec
                            val headerText = when {
                                countdown != null -> "Up next in ${countdown}s  •  More videos"
                                controller.hasEnded -> "More videos on MyTube"
                                else -> "More videos"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = headerText,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                if (countdown != null) {
                                    TextButton(
                                        onClick = onCancelAutoplay,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Cancel", color = MyTubeRed, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            IconButton(
                                onClick = { showSwipeSuggestions = false },
                                modifier = Modifier.testTag("close_swipe_suggestions_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close more videos", tint = Color.White)
                            }
                        }

                        if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MyTubeRed, modifier = Modifier.size(28.dp))
                            }
                        } else if (state.relatedVideos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Loading fresh recommendations...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(state.relatedVideos, key = { "swipe_rel_${it.id}" }) { rel ->
                                    SwipeSuggestionCard(
                                        video = rel,
                                        compact = !state.isFullscreen,
                                        onClick = {
                                            showSwipeSuggestions = false
                                            onRelatedVideoClick(rel)
                                        }
                                    )
                                }
                            }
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
                        IconButton(
                            onClick = {
                                controller.seekBy(-10)
                                triggerDoubleTapSeekFeedback(-10)
                            },
                            modifier = Modifier.testTag("player_rewind_10_button")
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { controller.togglePlayPause() }) {
                            Icon(
                                imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                controller.seekBy(10)
                                triggerDoubleTapSeekFeedback(10)
                            },
                            modifier = Modifier.testTag("player_forward_10_button")
                        ) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AutoplayTogglePill(
                            enabled = state.autoplayEnabled,
                            onDarkSurface = false,
                            onToggle = { onToggleAutoplay(!state.autoplayEnabled) },
                            testTag = "player_autoplay_toggle"
                        )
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
                        text = "Up Next & Suggestions",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Plays in MyTube",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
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
private fun SwipeSuggestionCard(
    video: VideoItem,
    compact: Boolean,
    onClick: () -> Unit
) {
    val cardWidth = if (compact) 156.dp else 208.dp
    Surface(
        onClick = onClick,
        color = Color(0xFF191922),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .width(cardWidth)
            .testTag("swipe_suggestion_${video.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                val dur = FormatUtils.formatDuration(video.durationSeconds)
                if (dur.isNotBlank()) {
                    Surface(
                        color = Color(0xCC000000),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = dur,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = video.channelTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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

@Composable
private fun AutoplayTogglePill(
    enabled: Boolean,
    onDarkSurface: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    val bgColor = when {
        enabled -> MyTubeRed.copy(alpha = if (onDarkSurface) 0.90f else 0.16f)
        onDarkSurface -> Color(0xCC1C1C24)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        enabled && onDarkSurface -> Color.White
        enabled -> MyTubeRed
        onDarkSurface -> Color.White.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderStroke = if (enabled && !onDarkSurface) {
        BorderStroke(1.dp, MyTubeRed.copy(alpha = 0.45f))
    } else null

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(99.dp),
        color = bgColor,
        border = borderStroke,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = if (enabled) "Autoplay is on" else "Autoplay is off",
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (enabled) "Auto ON" else "Auto OFF",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1
            )
        }
    }
}
