package com.example.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AppSettings
import com.example.core.model.InterfaceMode
import com.example.core.model.LibraryTab
import com.example.core.model.PersonalizationSummary
import com.example.core.model.SearchHistoryItem
import com.example.core.model.ThemeMode
import com.example.core.model.UiState
import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.core.model.WatchHistorySummary
import com.example.ui.HomeUiState
import com.example.ui.PlayerUiState
import com.example.ui.SearchUiState
import com.example.ui.components.EmptyArtState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MyTubeBrandMark
import com.example.ui.components.SkeletonHomeFeed
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.YouTubePlayerController
import com.example.ui.components.buildMetadataLine
import com.example.ui.phone.PhoneProfileScreen
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MyTubeRed
import com.example.ui.theme.MyTubeRedBright

enum class TvDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    EXPLORE("Explore", Icons.Filled.Explore),
    SEARCH("Search", Icons.Filled.Search),
    LIBRARY("Library", Icons.Filled.VideoLibrary),
    PROFILE("Profile", Icons.Filled.Person)
}

@Composable
fun TvMyTubeApp(
    homeState: HomeUiState,
    exploreCategory: VideoCategory,
    exploreVideos: UiState<List<VideoItem>>,
    searchState: SearchUiState,
    searchHistory: List<SearchHistoryItem>,
    popularTopics: List<String>,
    watchHistory: List<WatchHistorySummary>,
    continueWatching: List<VideoItem>,
    savedVideos: List<VideoItem>,
    playerState: PlayerUiState,
    settings: AppSettings,
    personalization: PersonalizationSummary,
    onSelectExploreCategory: (VideoCategory, Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onClearSearch: () -> Unit,
    onRefreshHome: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onClosePlayer: () -> Unit,
    onPlaybackProgress: (String, Long, Long) -> Unit,
    onPlaybackEnded: () -> Unit,
    onPlaybackError: (String) -> Unit,
    onRetryPlayback: () -> Unit = {},
    onSaveToggle: (VideoItem) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onToggleInterest: (VideoCategory) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onInterfaceModeChange: (InterfaceMode) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onRegionChange: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearWatchHistory: () -> Unit,
    onResetPersonalization: () -> Unit,
    userEmail: String? = null,
    userPhotoUrl: String? = null,
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (playerState.activeVideo != null) {
        TvPlayerScreen(
            state = playerState,
            onBack = onClosePlayer,
            onRelatedClick = onOpenVideo,
            onProgress = onPlaybackProgress,
            onEnded = onPlaybackEnded,
            onError = onPlaybackError,
            onRetryPlayback = onRetryPlayback,
            onSaveToggle = onSaveToggle,
            onLikeToggle = onLikeToggle,
            onOpenInYouTube = onOpenInYouTube,
            modifier = modifier
        )
        return
    }

    var currentDest by remember { mutableStateOf(TvDestination.HOME) }

    BackHandler(enabled = currentDest != TvDestination.HOME) {
        currentDest = TvDestination.HOME
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("tv_root_layout")
    ) {
        // Left TV D-pad Navigation Rail
        Column(
            modifier = Modifier
                .width(210.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MyTubeBrandMark(showTagline = true, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
            Spacer(modifier = Modifier.height(12.dp))
            TvDestination.entries.forEach { dest ->
                TvNavRailItem(
                    dest = dest,
                    selected = currentDest == dest,
                    onClick = { currentDest = dest }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onInterfaceModeChange(InterfaceMode.PHONE) }
            ) {
                Text(
                    text = "Switch to Phone View",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            AnimatedContent(
                targetState = currentDest,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tvNav"
            ) { dest ->
                when (dest) {
                    TvDestination.HOME -> TvHomeContent(
                        homeState = homeState,
                        onVideoClick = onOpenVideo,
                        onRefresh = onRefreshHome,
                        onOpenLibrary = { currentDest = TvDestination.LIBRARY }
                    )
                    TvDestination.EXPLORE -> TvExploreContent(
                        selectedCategory = exploreCategory,
                        videosState = exploreVideos,
                        onCategorySelected = onSelectExploreCategory,
                        onVideoClick = onOpenVideo,
                        onOpenLibrary = { currentDest = TvDestination.LIBRARY }
                    )
                    TvDestination.SEARCH -> TvSearchContent(
                        state = searchState,
                        recentSearches = searchHistory,
                        popularTopics = popularTopics,
                        onQueryChange = onSearchQueryChange,
                        onSubmit = onSearchSubmit,
                        onClear = onClearSearch,
                        onVideoClick = onOpenVideo,
                        onOpenLibrary = { currentDest = TvDestination.LIBRARY }
                    )
                    TvDestination.LIBRARY -> TvLibraryContent(
                        continueWatching = continueWatching,
                        watchHistory = watchHistory,
                        savedVideos = savedVideos,
                        onVideoClick = onOpenVideo
                    )
                    TvDestination.PROFILE -> PhoneProfileScreen(
                        settings = settings,
                        personalization = personalization,
                        savedCount = savedVideos.size,
                        historyCount = watchHistory.size,
                        continueCount = continueWatching.size,
                        userEmail = userEmail,
                        userPhotoUrl = userPhotoUrl,
                        onOpenLibraryTab = { _: LibraryTab -> currentDest = TvDestination.LIBRARY },
                        onDisplayNameChange = onDisplayNameChange,
                        onToggleInterest = onToggleInterest,
                        onThemeChange = onThemeChange,
                        onInterfaceModeChange = onInterfaceModeChange,
                        onAutoplayChange = onAutoplayChange,
                        onReducedMotionChange = onReducedMotionChange,
                        onRegionChange = onRegionChange,
                        onClearSearchHistory = onClearSearchHistory,
                        onClearWatchHistory = onClearWatchHistory,
                        onResetPersonalization = onResetPersonalization,
                        onRefreshRecommendations = onRefreshRecommendations,
                        onSignOut = onSignOut,
                        onDeleteAccount = onDeleteAccount
                    )
                }
            }
        }
    }
}

@Composable
private fun TvNavRailItem(
    dest: TvDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> MyTubeRed
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val fg = when {
        focused -> Color.White
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent {
                if (it.type == KeyEventType.KeyUp && (it.key == Key.DirectionCenter || it.key == Key.Enter)) {
                    onClick()
                    true
                } else false
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("tv_nav_${dest.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(dest.icon, contentDescription = dest.label, tint = fg, modifier = Modifier.size(22.dp))
        Text(
            text = dest.label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg
        )
    }
}

@Composable
private fun TvHomeContent(
    homeState: HomeUiState,
    onVideoClick: (VideoItem) -> Unit,
    onRefresh: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    when (val ui = homeState.shelvesState) {
        UiState.Idle, UiState.Loading -> SkeletonHomeFeed(modifier = Modifier.padding(28.dp))
        is UiState.Error -> Box(modifier = Modifier.padding(28.dp)) {
            ErrorStateView(ui.error, onRetry = onRefresh, onOpenLibrary = onOpenLibrary)
        }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(30.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(ui.data, key = { "tv_${it.id}" }) { shelf ->
                    Column {
                        Text(
                            text = shelf.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 32.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            items(shelf.videos, key = { "tv_${shelf.id}_${it.id}" }) { video ->
                                TvVideoCard(video = video, onClick = { onVideoClick(video) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvExploreContent(
    selectedCategory: VideoCategory,
    videosState: UiState<List<VideoItem>>,
    onCategorySelected: (VideoCategory, Boolean) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit
) {
    val cats = VideoCategory.entries
    LaunchedEffect(Unit) {
        if (videosState is UiState.Idle) onCategorySelected(selectedCategory, false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 24.dp)
    ) {
        Text(
            text = "Explore Categories",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(cats, key = { it.id }) { cat ->
                var focused by remember { mutableStateOf(false) }
                val active = cat == selectedCategory
                val label = if (cat == VideoCategory.ALL) "Trending" else cat.label
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        focused -> MyTubeRed
                        active -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = if (focused) BorderStroke(2.dp, Color.White) else null,
                    modifier = Modifier
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onCategorySelected(cat, false) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (focused) Color.White else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        when (videosState) {
            UiState.Idle, UiState.Loading -> SkeletonHomeFeed(modifier = Modifier.padding(horizontal = 32.dp))
            is UiState.Error -> Box(modifier = Modifier.padding(32.dp)) {
                ErrorStateView(videosState.error, { onCategorySelected(selectedCategory, true) }, onOpenLibrary)
            }
            is UiState.Success -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    items(videosState.data, key = { it.id }) { video ->
                        TvVideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSearchContent(
    state: SearchUiState,
    recentSearches: List<SearchHistoryItem>,
    popularTopics: List<String>,
    onQueryChange: (String) -> Unit,
    onSubmit: (String?) -> Unit,
    onClear: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        Text(
            text = "Search MyTube",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Type with remote or keyboard...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit(null) }),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onSubmit(null) },
                colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)
            ) { Text("Search") }
            if (state.query.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                ) { Text("Clear") }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        when (val res = state.resultsState) {
            UiState.Idle -> {
                val quickPicks = (recentSearches.map { it.query } + popularTopics).distinct().take(10)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(quickPicks, key = { it }) { topic ->
                        OutlinedButton(onClick = { onSubmit(topic) }) { Text(topic) }
                    }
                }
            }
            UiState.Loading -> SkeletonHomeFeed()
            is UiState.Error -> ErrorStateView(res.error, { onSubmit(state.submittedQuery) }, onOpenLibrary)
            is UiState.Success -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 260.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    items(res.data, key = { it.id }) { video ->
                        TvVideoCard(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TvLibraryContent(
    continueWatching: List<VideoItem>,
    watchHistory: List<WatchHistorySummary>,
    savedVideos: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit
) {
    if (continueWatching.isEmpty() && watchHistory.isEmpty() && savedVideos.isEmpty()) {
        EmptyArtState(
            title = "Your TV Library is empty",
            message = "Watch or save videos on MyTube to resume and revisit them on the big screen."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        if (continueWatching.isNotEmpty()) {
            item { TvShelfRow("Continue Watching", continueWatching, onVideoClick) }
        }
        if (savedVideos.isNotEmpty()) {
            item { TvShelfRow("Saved Videos", savedVideos, onVideoClick) }
        }
        if (watchHistory.isNotEmpty()) {
            item { TvShelfRow("Watch History", watchHistory.map { it.video }, onVideoClick) }
        }
    }
}

@Composable
private fun TvShelfRow(
    title: String,
    videos: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(videos, key = { "${title}_${it.id}" }) { video ->
                TvVideoCard(video = video, onClick = { onVideoClick(video) })
            }
        }
    }
}

@Composable
private fun TvVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reducedMotion) 1.05f else 1f,
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.78f),
        label = "tvCardScale"
    )

    Column(
        modifier = modifier
            .width(292.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent {
                if (it.type == KeyEventType.KeyUp && (it.key == Key.DirectionCenter || it.key == Key.Enter)) {
                    onClick()
                    true
                } else false
            }
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) MyTubeRedBright else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .background(if (focused) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(if (focused) 8.dp else 0.dp)
    ) {
        VideoThumbnailBox(
            video = video,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = video.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = listOf(video.channelTitle, buildMetadataLine(video))
                .filter { it.isNotBlank() }
                .joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvPlayerScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onRelatedClick: (VideoItem) -> Unit,
    onProgress: (String, Long, Long) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    onRetryPlayback: () -> Unit = {},
    onSaveToggle: (VideoItem) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val video = state.activeVideo ?: return
    val controller = remember(video.id) { YouTubePlayerController() }
    val playFocus = remember { FocusRequester() }

    BackHandler { onBack() }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.MediaPlayPause, Key.Spacebar -> {
                            controller.togglePlayPause()
                            true
                        }
                        Key.MediaRewind -> {
                            controller.seekBy(-10)
                            true
                        }
                        Key.MediaFastForward -> {
                            controller.seekBy(10)
                            true
                        }
                        else -> false
                    }
                } else false
            },
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(modifier = Modifier.weight(0.68f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                if (state.playbackError != null || !video.isEmbeddable) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.playbackError ?: "Open in official YouTube app to watch.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (video.isEmbeddable) {
                                OutlinedButton(
                                    onClick = onRetryPlayback,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry", color = Color.White)
                                }
                            }
                            Button(
                                onClick = { onOpenInYouTube(video) },
                                colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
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
                        onProgress = { p, d -> onProgress(video.id, p, d) },
                        onEnded = onEnded,
                        onError = onError,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (controller.isBuffering && state.playbackError == null && video.isEmbeddable) {
                    CircularProgressIndicator(color = MyTubeRed, modifier = Modifier.align(Alignment.Center))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = video.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = listOf(video.channelTitle, buildMetadataLine(video))
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back")
                    }
                }
                item {
                    Button(
                        onClick = { controller.togglePlayPause() },
                        colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                        modifier = Modifier.focusRequester(playFocus)
                    ) {
                        Icon(
                            if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (controller.isPlaying) "Pause" else "Play")
                    }
                }
                item {
                    OutlinedButton(onClick = { controller.seekBy(-10) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("-10s")
                    }
                }
                item {
                    OutlinedButton(onClick = { controller.seekBy(10) }) {
                        Icon(Icons.Filled.Forward10, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+10s")
                    }
                }
                item {
                    OutlinedButton(onClick = { controller.toggleMute() }) {
                        Icon(
                            if (controller.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (controller.isMuted) "Unmute" else "Mute")
                    }
                }
                item {
                    OutlinedButton(onClick = { onLikeToggle(video) }) {
                        Icon(
                            if (state.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (state.isLiked) "Liked" else "Like")
                    }
                }
                item {
                    OutlinedButton(onClick = { onSaveToggle(video) }) {
                        Icon(
                            if (state.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (state.isSaved) "Saved" else "Save")
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(0.32f)) {
            Text(
                text = "Up Next & Related",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (state.isLoadingRelated) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MyTubeRed)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(state.relatedVideos, key = { "tv_rel_${it.id}" }) { rel ->
                        TvVideoCard(
                            video = rel,
                            onClick = { onRelatedClick(rel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
