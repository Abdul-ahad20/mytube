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
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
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

@OptIn(ExperimentalMaterial3Api::class)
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
    // Keep ONE warm controller/WebView instance across video changes for instant YouTube-style switching!
    val controller = remember { YouTubePlayerController() }
    var descriptionExpanded by remember(video.id) { mutableStateOf(false) }

    // Double-tap seek visual feedback state (accumulates rapid taps: -10s, -20s, +10s, +20s...)
    var seekFeedbackDelta by remember { mutableLongStateOf(0L) }
    var seekFeedbackVersion by remember { mutableIntStateOf(0) }

    // Unified clean MyTube player overlay state (works identically in portrait and landscape fullscreen)
    var showOverlay by remember { mutableStateOf(true) }
    var showSwipeSuggestions by remember(video.id) { mutableStateOf(false) }
    var overlayInteractionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    if (showSettingsSheet) {
        PlayerSettingsSheet(
            controller = controller,
            autoplayEnabled = state.autoplayEnabled,
            onToggleAutoplay = onToggleAutoplay,
            onDismiss = { showSettingsSheet = false }
        )
    }

    // Prefetch thumbnails of top related videos for zero-flicker instant transitions
    LaunchedEffect(state.relatedVideos) {
        state.relatedVideos.take(4).forEach { rel ->
            if (rel.thumbnailUrl.isNotBlank()) {
                val req = ImageRequest.Builder(context)
                    .data(rel.thumbnailUrl)
                    .build()
                context.imageLoader.enqueue(req)
            }
        }
    }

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

    // Safety auto-clear so seek cover never gets stuck on slow networks
    LaunchedEffect(controller.isSeeking, seekFeedbackVersion) {
        if (controller.isSeeking) {
            delay(1100)
            controller.isSeeking = false
        }
    }

    LaunchedEffect(video.id) {
        showOverlay = true
        overlayInteractionTick++
    }

    // Auto-hide controls while playing after 3.2s; keep visible when paused, ended, or scrubbing
    LaunchedEffect(showOverlay, controller.isPlaying, isScrubbing, showSwipeSuggestions, overlayInteractionTick) {
        if (showOverlay && controller.isPlaying && !isScrubbing && !showSwipeSuggestions) {
            delay(3200)
            showOverlay = false
        }
    }

    LaunchedEffect(controller.hasEnded) {
        if (controller.hasEnded) {
            showOverlay = true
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

    val controlsVisible = (showOverlay || controller.isPaused || controller.hasEnded || !controller.isReady) &&
        !showSwipeSuggestions &&
        state.playbackError == null &&
        video.isEmbeddable

    val totalDurationSec = (controller.durationSeconds.takeIf { it > 0L } ?: video.durationSeconds).coerceAtLeast(0L)
    val effectiveCurSec = if (isScrubbing) scrubValue.toLong() else controller.currentSeconds.coerceIn(0L, totalDurationSec.takeIf { it > 0L } ?: Long.MAX_VALUE)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Video Player Surface (16:9 in Portrait, full-screen in Landscape)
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
                        text = state.playbackError ?: "Embedding is disabled by the video owner.",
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
                        } else {
                            Button(
                                onClick = { onOpenInYouTube(video) },
                                colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                                modifier = Modifier.testTag("player_fallback_youtube_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Watch externally")
                            }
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
                        if (showSwipeSuggestions) {
                            showSwipeSuggestions = false
                        } else {
                            showOverlay = !showOverlay
                        }
                        overlayInteractionTick++
                    },
                    onSwipeUp = {
                        showSwipeSuggestions = true
                        showOverlay = false
                        overlayInteractionTick++
                    },
                    onSwipeDown = {
                        when {
                            showSwipeSuggestions -> {
                                showSwipeSuggestions = false
                                overlayInteractionTick++
                            }
                            state.isFullscreen -> onToggleFullscreen(false)
                            else -> onBack() // Portrait swipe-down closes player back to Search / Home / Library!
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 100% opaque thumbnail cover while paused, ended, seeking/double-tap, switching, or loading
            // so YouTube's internal "More videos" & watermark flash NEVER show!
            androidx.compose.animation.AnimatedVisibility(
                visible = (!controller.isReady || controller.isPaused || controller.isSeeking || seekFeedbackDelta != 0L || controller.isTransitioning || controller.hasEnded) &&
                    state.playbackError == null &&
                    video.isEmbeddable,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Clean buffering spinner
            if (controller.isBuffering && state.playbackError == null && video.isEmbeddable) {
                CircularProgressIndicator(
                    color = MyTubeRed,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(40.dp)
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
                        .background(Brush.horizontalGradient(listOf(Color(0x99000000), Color.Transparent)))
                        .testTag("seek_feedback_rewind"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(color = Color(0xCC0D0D12), shape = RoundedCornerShape(99.dp)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.FastRewind, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(26.dp))
                            Text("${seekFeedbackDelta}s", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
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
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x99000000))))
                        .testTag("seek_feedback_forward"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(color = Color(0xCC0D0D12), shape = RoundedCornerShape(99.dp)) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.FastForward, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(26.dp))
                            Text("+${seekFeedbackDelta}s", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }
                }
            }

            // Unified Clean MyTube Overlay (Top: Back + Autoplay ON/OFF + Captions CC | Center: Play/Pause/±10s | Bottom: Time + Seekbar + Fullscreen)
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                val dragThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
                var overlayDragTotal by remember { mutableFloatStateOf(0f) }
                var overlayDragTriggered by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Color.Black.copy(alpha = if (controller.isPaused || controller.hasEnded) 0.45f else 0.25f)
                        )
                        .pointerInput(state.isFullscreen, isScrubbing, dragThresholdPx) {
                            if (!isScrubbing) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        overlayDragTotal = 0f
                                        overlayDragTriggered = false
                                    },
                                    onDragEnd = {
                                        overlayDragTotal = 0f
                                        overlayDragTriggered = false
                                    },
                                    onDragCancel = {
                                        overlayDragTotal = 0f
                                        overlayDragTriggered = false
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        if (!overlayDragTriggered) {
                                            overlayDragTotal += dragAmount
                                            if (overlayDragTotal < -dragThresholdPx) {
                                                // Swipe UP -> open MyTube's own in-app Up Next drawer!
                                                overlayDragTriggered = true
                                                showSwipeSuggestions = true
                                                showOverlay = false
                                                overlayInteractionTick++
                                            } else if (overlayDragTotal > dragThresholdPx) {
                                                // Swipe DOWN -> exit fullscreen, or close portrait player back to previous screen!
                                                overlayDragTriggered = true
                                                if (state.isFullscreen) {
                                                    onToggleFullscreen(false)
                                                } else {
                                                    onBack()
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                ) {
                    // Top Overlay Bar — Back button on left; Autoplay ON/OFF + Captions (CC) on right (exact YouTube Mobile layout!)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xD9000000), Color.Transparent)))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (state.isFullscreen) onToggleFullscreen(false) else onBack()
                            },
                            modifier = Modifier.testTag(if (state.isFullscreen) "fullscreen_back_button" else "player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (state.isFullscreen) "Exit fullscreen" else "Back",
                                tint = Color.White
                            )
                        }
                        if (state.isFullscreen) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = video.channelTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        // Autoplay ON/OFF switch pill RIGHT next to Captions (CC) button!
                        AutoplayTopToggle(
                            enabled = state.autoplayEnabled,
                            onToggle = {
                                onToggleAutoplay(!state.autoplayEnabled)
                                overlayInteractionTick++
                            },
                            testTag = "player_autoplay_toggle"
                        )
                        IconButton(
                            onClick = {
                                controller.toggleCaptions()
                                overlayInteractionTick++
                            },
                            modifier = Modifier.testTag("player_captions_button")
                        ) {
                            Icon(
                                imageVector = if (controller.captionsEnabled) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaption,
                                contentDescription = if (controller.captionsEnabled) "Turn off captions" else "Turn on captions",
                                tint = if (controller.captionsEnabled) MyTubeRed else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                showSettingsSheet = true
                                overlayInteractionTick++
                            },
                            modifier = Modifier.testTag("player_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Playback settings",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Center Transport Controls (Rewind 10s • Play/Pause/Replay • Forward 10s)
                    if (!controller.isBuffering || !controller.isPlaying) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    controller.seekBy(-10)
                                    triggerDoubleTapSeekFeedback(-10)
                                    overlayInteractionTick++
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color(0x66000000), CircleShape)
                                    .testTag("player_rewind_10_button")
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (controller.hasEnded) {
                                        onCancelAutoplay()
                                        controller.seekTo(0)
                                        controller.play()
                                    } else {
                                        controller.togglePlayPause()
                                    }
                                    overlayInteractionTick++
                                },
                                modifier = Modifier
                                    .size(60.dp)
                                    .background(Color(0x99000000), CircleShape)
                                    .testTag("player_play_pause_button")
                            ) {
                                val icon = when {
                                    controller.hasEnded -> Icons.Filled.Replay
                                    controller.isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = if (controller.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    controller.seekBy(10)
                                    triggerDoubleTapSeekFeedback(10)
                                    overlayInteractionTick++
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color(0x66000000), CircleShape)
                                    .testTag("player_forward_10_button")
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                    }

                    // Bottom Overlay Bar: Timestamp (left) + Fullscreen Landscape Button (right, NO volume button!) + Red Seekbar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val curStr = FormatUtils.formatDuration(effectiveCurSec).ifBlank { "0:00" }
                            val durStr = FormatUtils.formatDuration(totalDurationSec)
                            Text(
                                text = if (durStr.isNotBlank()) "$curStr / $durStr" else curStr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Subtle pull-up chip so users can tap OR swipe up for MyTube's own Up Next videos
                                Surface(
                                    onClick = {
                                        showSwipeSuggestions = true
                                        showOverlay = false
                                        overlayInteractionTick++
                                    },
                                    color = Color(0x8816161F),
                                    shape = RoundedCornerShape(99.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.testTag("player_up_next_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowUp,
                                            contentDescription = "Show Up Next videos",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Up Next",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onToggleFullscreen(!state.isFullscreen)
                                        overlayInteractionTick++
                                    },
                                    modifier = Modifier.testTag("player_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                        contentDescription = if (state.isFullscreen) "Exit fullscreen" else "Enter fullscreen landscape",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                        if (totalDurationSec > 0L) {
                            Slider(
                                value = effectiveCurSec.toFloat().coerceIn(0f, totalDurationSec.toFloat()),
                                onValueChange = {
                                    isScrubbing = true
                                    scrubValue = it
                                    overlayInteractionTick++
                                },
                                onValueChangeFinished = {
                                    controller.seekTo(scrubValue.toLong())
                                    isScrubbing = false
                                    overlayInteractionTick++
                                },
                                valueRange = 0f..totalDurationSec.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MyTubeRed,
                                    activeTrackColor = MyTubeRed,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .testTag("player_seek_slider")
                            )
                        }
                    }
                }
            }

            // Sleek compact Autoplay countdown pill when video ends and Autoplay is ON
            val countdown = state.autoplayCountdownSec
            val nextUp = state.relatedVideos.firstOrNull()
            androidx.compose.animation.AnimatedVisibility(
                visible = countdown != null && nextUp != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 48.dp)
            ) {
                if (countdown != null && nextUp != null) {
                    Surface(
                        color = Color(0xEC101018),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MyTubeRed.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = nextUp.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Up next in ${countdown}s",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MyTubeRed
                                )
                                Text(
                                    text = nextUp.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = onCancelAutoplay) {
                                Text("Cancel", color = Color.White.copy(alpha = 0.85f))
                            }
                            Button(
                                onClick = {
                                    onCancelAutoplay()
                                    onRelatedVideoClick(nextUp)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Play", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // MyTube's own Swipe-Up "Up Next" horizontal drawer (works in BOTH portrait & fullscreen!)
            val dismissThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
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
                    color = Color(0xF50B0B12),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(dismissThresholdPx) {
                            detectVerticalDragGestures(
                                onDragStart = { sheetDragAccumulator = 0f },
                                onDragEnd = {
                                    if (sheetDragAccumulator > dismissThresholdPx) {
                                        showSwipeSuggestions = false
                                    }
                                    sheetDragAccumulator = 0f
                                },
                                onDragCancel = { sheetDragAccumulator = 0f },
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
                            .padding(top = 8.dp, bottom = if (state.isFullscreen) 18.dp else 10.dp)
                    ) {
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
                                .padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (state.relatedVideos.isNotEmpty()) {
                                    "Up Next • ${state.relatedVideos.size}"
                                } else {
                                    "Up Next"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            IconButton(
                                onClick = { showSwipeSuggestions = false },
                                modifier = Modifier.testTag("close_swipe_suggestions_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close Up Next", tint = Color.White)
                            }
                        }

                        if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MyTubeRed, modifier = Modifier.size(28.dp))
                            }
                        } else if (state.relatedVideos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No related videos available right now.",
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

        // Video Metadata + Action Row + Up Next List (Portrait mode)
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
                                    text = "${FormatUtils.formatCompactCount(video.likeCount)} likes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Clean Action Pills (Like / Save / Share / Not Interested)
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
                Text(
                    text = "Up Next",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
                item { SkeletonVideoList(count = 4) }
            } else if (state.relatedVideos.isEmpty()) {
                item {
                    Text(
                        text = "No closely related videos found right now.",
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
private fun AutoplayTopToggle(
    enabled: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(99.dp),
        color = if (enabled) MyTubeRed.copy(alpha = 0.90f) else Color(0x991C1C24),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.3f else 0.25f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = if (enabled) "Autoplay on" else "Autoplay off",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (enabled) "Auto ON" else "Auto OFF",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSettingsSheet(
    controller: YouTubePlayerController,
    autoplayEnabled: Boolean,
    onToggleAutoplay: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    val qualityOptions = listOf(
        "auto" to "Auto",
        "small" to "240p",
        "medium" to "360p",
        "large" to "480p",
        "hd720" to "720p HD",
        "hd1080" to "1080p FHD"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Playback Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Playback Speed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Playback Speed (${if (controller.playbackSpeed == 1f) "Normal" else "${controller.playbackSpeed}x"})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(speedOptions, key = { "spd_$it" }) { rate ->
                        FilterChip(
                            selected = controller.playbackSpeed == rate,
                            onClick = { controller.setPlaybackRate(rate) },
                            label = { Text(if (rate == 1f) "Normal" else "${rate}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MyTubeRed.copy(alpha = 0.22f),
                                selectedLabelColor = MyTubeRed
                            )
                        )
                    }
                }
            }

            // Video Quality
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Video Quality",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualityOptions, key = { "q_${it.first}" }) { (key, label) ->
                        FilterChip(
                            selected = controller.videoQuality == key,
                            onClick = { controller.setQuality(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MyTubeRed.copy(alpha = 0.22f),
                                selectedLabelColor = MyTubeRed
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Toggle Rows
            SettingsToggleRow(
                label = "Captions (CC)",
                checked = controller.captionsEnabled,
                onCheckedChange = { controller.toggleCaptions() }
            )
            SettingsToggleRow(
                label = "Autoplay Next Video",
                checked = autoplayEnabled,
                onCheckedChange = onToggleAutoplay
            )
            SettingsToggleRow(
                label = "Loop Current Video",
                checked = controller.loopEnabled,
                onCheckedChange = { controller.toggleLoop() }
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
