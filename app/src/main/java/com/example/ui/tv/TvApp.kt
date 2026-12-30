package com.example.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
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
import com.example.ui.auth.findActivity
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
import kotlinx.coroutines.delay

enum class TvDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    SHORTS("Shorts", Icons.Rounded.Bolt),
    EXPLORE("Explore", Icons.Filled.Explore),
    SEARCH("Search", Icons.Filled.Search),
    LIBRARY("Library", Icons.Filled.VideoLibrary),
    PROFILE("Profile", Icons.Filled.Person)
}

@Composable
fun TvMyTubeApp(
    homeState: HomeUiState,
    shortsState: UiState<List<VideoItem>>,
    exploreCategory: VideoCategory,
    exploreVideos: UiState<List<VideoItem>>,
    searchState: SearchUiState,
    searchHistory: List<SearchHistoryItem>,
    watchHistory: List<WatchHistorySummary>,
    continueWatching: List<VideoItem>,
    savedVideos: List<VideoItem>,
    playerState: PlayerUiState,
    settings: AppSettings,
    personalization: PersonalizationSummary,
    onLoadShorts: (Boolean) -> Unit,
    onSelectExploreCategory: (VideoCategory, Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onClearSearch: () -> Unit,
    onRemoveSearchHistory: (String) -> Unit,
    onRefreshHome: () -> Unit,
    onRefreshRecommendations: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onClosePlayer: () -> Unit,
    onPlaybackProgress: (String, Long, Long) -> Unit,
    onPlaybackEnded: () -> Unit,
    onPlaybackError: (String) -> Unit,
    onRetryPlayback: () -> Unit = {},
    onCancelAutoplay: () -> Unit = {},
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
            onCancelAutoplay = onCancelAutoplay,
            onToggleAutoplay = onAutoplayChange,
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
        // Main Video Content Stage (Left / Center — videos front and center!)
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
                    TvDestination.SHORTS -> TvShortsContent(
                        shortsState = shortsState,
                        onLoadShorts = onLoadShorts,
                        onVideoClick = onOpenVideo,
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
                        onQueryChange = onSearchQueryChange,
                        onSubmit = onSearchSubmit,
                        onClear = onClearSearch,
                        onRemoveHistory = onRemoveSearchHistory,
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

        // Subtle divider separating content stage from the right-side TV navigation bar
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant)
        )

        // Right-Side TV D-pad Navigation Rail
        Column(
            modifier = Modifier
                .width(216.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("tv_right_nav_rail"),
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
            var switchFocused by remember { mutableStateOf(false) }
            Surface(
                onClick = { onInterfaceModeChange(InterfaceMode.PHONE) },
                shape = RoundedCornerShape(10.dp),
                color = if (switchFocused) MyTubeRed else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (switchFocused) BorderStroke(2.dp, Color.White) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { switchFocused = it.isFocused }
                    .testTag("tv_switch_to_phone_button")
            ) {
                Text(
                    text = "Switch to Phone View",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (switchFocused) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                )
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

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (focused) BorderStroke(2.dp, Color.White) else null,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .testTag("tv_nav_${dest.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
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
private fun TvShortsContent(
    shortsState: UiState<List<VideoItem>>,
    onLoadShorts: (Boolean) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (shortsState is UiState.Idle) onLoadShorts(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MyTubeRed,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Shorts (Under 5 min)",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            OutlinedButton(onClick = { onLoadShorts(true) }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh")
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        when (shortsState) {
            UiState.Idle, UiState.Loading -> SkeletonHomeFeed(modifier = Modifier.padding(horizontal = 32.dp))
            is UiState.Error -> Box(modifier = Modifier.padding(32.dp)) {
                ErrorStateView(shortsState.error, { onLoadShorts(true) }, onOpenLibrary)
            }
            is UiState.Success -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 240.dp),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(shortsState.data, key = { "tv_short_${it.id}" }) { video ->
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
    onQueryChange: (String) -> Unit,
    onSubmit: (String?) -> Unit,
    onClear: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit
) {
    var pendingDeleteQuery by remember { mutableStateOf<String?>(null) }

    pendingDeleteQuery?.let { queryToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteQuery = null },
            icon = {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text("Remove search history?") },
            text = { Text("\"$queryToDelete\"") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveHistory(queryToDelete)
                        pendingDeleteQuery = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteQuery = null }) { Text("Cancel") }
            }
        )
    }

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

        // Live D-pad focusable autocomplete suggestions while typing
        val isActivelyTyping = state.query.isNotBlank() &&
            !state.query.trim().equals(state.submittedQuery.trim(), ignoreCase = true)
        if (state.suggestions.isNotEmpty() && isActivelyTyping) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("tv_search_suggestions_row")
            ) {
                items(state.suggestions, key = { "tv_sug_${it.lowercase()}" }) { sug ->
                    var focused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { onSubmit(sug) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (focused) MyTubeRed else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (focused) BorderStroke(2.dp, Color.White) else null,
                        modifier = Modifier
                            .onFocusChanged { focused = it.isFocused }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = if (focused) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = sug,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (focused) Color.White else MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (val res = state.resultsState) {
            UiState.Idle -> {
                if (recentSearches.isEmpty()) {
                    Text(
                        text = "No recent searches yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Recent Searches",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentSearches, key = { it.query }) { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { onSubmit(item.query) }) {
                                    Text(item.query)
                                }
                                TextButton(onClick = { pendingDeleteQuery = item.query }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete ${item.query}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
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
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) MyTubeRedBright else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .background(if (focused) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(if (focused) 8.dp else 0.dp)
            .testTag("tv_video_card_${video.id}")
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
    onCancelAutoplay: () -> Unit = {},
    onToggleAutoplay: (Boolean) -> Unit = {},
    onSaveToggle: (VideoItem) -> Unit,
    onLikeToggle: (VideoItem) -> Unit,
    onOpenInYouTube: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val video = state.activeVideo ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    // Reuse ONE warm controller/WebView across TV video switches for instant playback!
    val controller = remember { YouTubePlayerController() }
    var showSuggestionsTray by remember(video.id) { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var seekFeedbackDelta by remember { mutableLongStateOf(0L) }
    var seekFeedbackVersion by remember { mutableIntStateOf(0) }
    val rootFocus = remember { FocusRequester() }
    val firstSuggestionFocus = remember(video.id) { FocusRequester() }
    val playFocus = remember(video.id) { FocusRequester() }

    val triggerSeekFeedback: (Long) -> Unit = { delta ->
        val sameDir = (seekFeedbackDelta < 0L && delta < 0L) || (seekFeedbackDelta > 0L && delta > 0L)
        seekFeedbackDelta = if (sameDir) seekFeedbackDelta + delta else delta
        seekFeedbackVersion++
    }

    // Keep TV player edge-to-edge immersive while watching
    DisposableEffect(activity) {
        if (activity != null) {
            val insetsController = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Prefetch thumbnails of top related videos for instant switching on TV
    LaunchedEffect(state.relatedVideos) {
        state.relatedVideos.take(4).forEach { rel ->
            if (rel.thumbnailUrl.isNotBlank()) {
                val req = ImageRequest.Builder(context).data(rel.thumbnailUrl).build()
                context.imageLoader.enqueue(req)
            }
        }
    }

    LaunchedEffect(seekFeedbackVersion) {
        if (seekFeedbackDelta != 0L) {
            delay(850)
            seekFeedbackDelta = 0L
        }
    }

    LaunchedEffect(controller.isSeeking, seekFeedbackVersion) {
        if (controller.isSeeking) {
            delay(1100)
            controller.isSeeking = false
        }
    }

    if (showSettingsDialog) {
        val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Playback Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Speed", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(speeds, key = { "tv_spd_$it" }) { rate ->
                            val selected = controller.playbackSpeed == rate
                            OutlinedButton(
                                onClick = { controller.setPlaybackRate(rate) },
                                border = BorderStroke(1.dp, if (selected) MyTubeRed else MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = if (rate == 1f) "1x" else "${rate}x",
                                    color = if (selected) MyTubeRed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Loop Video")
                        OutlinedButton(onClick = { controller.toggleLoop() }) {
                            Text(if (controller.loopEnabled) "ON" else "OFF")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Done") }
            }
        )
    }

    // Automatically open MyTube's Up Next / More Videos tray when the video ends
    LaunchedEffect(controller.hasEnded) {
        if (controller.hasEnded) {
            showSuggestionsTray = true
        }
    }

    LaunchedEffect(showSuggestionsTray, state.relatedVideos.size) {
        runCatching {
            if (showSuggestionsTray) {
                if (state.relatedVideos.isNotEmpty()) firstSuggestionFocus.requestFocus()
                else playFocus.requestFocus()
            } else {
                rootFocus.requestFocus()
            }
        }
    }

    BackHandler {
        if (showSuggestionsTray) {
            showSuggestionsTray = false
        } else {
            onBack()
        }
    }

    // True full-screen YouTube TV experience: press D-pad DOWN to scroll down into Up Next
    // right inside MyTube, D-pad UP or Back to return to clean playback.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.MediaPlayPause, Key.Spacebar -> {
                            controller.togglePlayPause()
                            true
                        }
                        Key.MediaRewind -> {
                            controller.seekBy(-10)
                            triggerSeekFeedback(-10)
                            true
                        }
                        Key.MediaFastForward -> {
                            controller.seekBy(10)
                            triggerSeekFeedback(10)
                            true
                        }
                        Key.DirectionLeft -> {
                            if (!showSuggestionsTray) {
                                controller.seekBy(-10)
                                triggerSeekFeedback(-10)
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!showSuggestionsTray) {
                                controller.seekBy(10)
                                triggerSeekFeedback(10)
                                true
                            } else false
                        }
                        Key.DirectionDown -> {
                            if (!showSuggestionsTray) {
                                showSuggestionsTray = true
                                true
                            } else false
                        }
                        Key.DirectionUp -> {
                            if (showSuggestionsTray) {
                                showSuggestionsTray = false
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        // Full-screen video player surface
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
                        Text("Watch externally")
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
                onDoubleTapSeek = triggerSeekFeedback,
                onSwipeUp = { showSuggestionsTray = true },
                onSwipeDown = { showSuggestionsTray = false },
                modifier = Modifier.fillMaxSize()
            )
            // Opaque thumbnail cover when paused/seeking/ended/switching so YouTube's More Videos grid never flashes
            AnimatedVisibility(
                visible = !controller.isReady || controller.isPaused || controller.isSeeking || seekFeedbackDelta != 0L || controller.isTransitioning || controller.hasEnded,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (controller.isBuffering && state.playbackError == null && video.isEmbeddable) {
            CircularProgressIndicator(
                color = MyTubeRed,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Sleek remote seek feedback badge (-10s / +10s)
        AnimatedVisibility(
            visible = seekFeedbackDelta != 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (seekFeedbackDelta < 0L) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 48.dp)
        ) {
            Surface(color = Color(0xD90D0D14), shape = RoundedCornerShape(16.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (seekFeedbackDelta < 0L) Icons.Filled.FastRewind else Icons.Filled.FastForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (seekFeedbackDelta > 0L) "+${seekFeedbackDelta}s" else "${seekFeedbackDelta}s",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // Minimal bottom cue pill inviting TV users to scroll down for suggestions
        AnimatedVisibility(
            visible = !showSuggestionsTray,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
        ) {
            Surface(
                onClick = { showSuggestionsTray = true },
                color = Color(0xB80A0A0F),
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.testTag("tv_open_suggestions_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Text(
                        text = "Press Down for Up Next  •  ◀ ▶ ±10s",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // YouTube-TV-style slide-up bottom overlay with transport controls + horizontal suggestions row
        AnimatedVisibility(
            visible = showSuggestionsTray,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xE808080C), Color(0xFC08080C))
                        )
                    )
                    .padding(top = 36.dp, bottom = 22.dp)
                    .testTag("tv_suggestions_drawer")
            ) {
                // Active video info + quick remote controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(video.channelTitle, buildMetadataLine(video))
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back", color = Color.White)
                        }
                        Button(
                            onClick = { controller.togglePlayPause() },
                            colors = ButtonDefaults.buttonColors(containerColor = MyTubeRed),
                            modifier = Modifier.focusRequester(playFocus)
                        ) {
                            Icon(
                                if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (controller.isPlaying) "Pause" else "Play")
                        }
                        OutlinedButton(onClick = { controller.seekBy(-10) }) {
                            Icon(Icons.Filled.Replay10, contentDescription = null, tint = Color.White)
                        }
                        OutlinedButton(onClick = { controller.seekBy(10) }) {
                            Icon(Icons.Filled.Forward10, contentDescription = null, tint = Color.White)
                        }
                        OutlinedButton(onClick = { controller.toggleCaptions() }) {
                            Icon(
                                if (controller.captionsEnabled) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaption,
                                contentDescription = "Captions",
                                tint = if (controller.captionsEnabled) MyTubeRed else Color.White
                            )
                        }
                        OutlinedButton(onClick = { showSettingsDialog = true }) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Playback settings",
                                tint = Color.White
                            )
                        }
                        OutlinedButton(onClick = { onLikeToggle(video) }) {
                            Icon(
                                if (state.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = null,
                                tint = if (state.isLiked) MyTubeRed else Color.White
                            )
                        }
                        OutlinedButton(onClick = { onSaveToggle(video) }) {
                            Icon(
                                if (state.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = if (state.isSaved) MyTubeRed else Color.White
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleAutoplay(!state.autoplayEnabled) },
                            border = BorderStroke(
                                1.dp,
                                if (state.autoplayEnabled) MyTubeRed else Color.White.copy(alpha = 0.45f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (state.autoplayEnabled) MyTubeRed.copy(alpha = 0.25f) else Color.Transparent
                            ),
                            modifier = Modifier.testTag("tv_autoplay_toggle")
                        ) {
                            Text(
                                text = if (state.autoplayEnabled) "Auto ON" else "Auto OFF",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val countdown = state.autoplayCountdownSec
                        val headerText = if (countdown != null) "Up Next in ${countdown}s" else "Up Next"
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        if (countdown != null) {
                            TextButton(onClick = onCancelAutoplay) {
                                Text("Cancel", color = MyTubeRed)
                            }
                        }
                    }
                    Text(
                        text = "Press Up or Back to hide",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MyTubeRed)
                    }
                } else {
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme.copy(
                            onBackground = Color.White,
                            onSurface = Color.White,
                            onSurfaceVariant = Color(0xB8FFFFFF)
                        )
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 32.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(state.relatedVideos, key = { "tv_rel_${it.id}" }) { rel ->
                                val isFirst = state.relatedVideos.firstOrNull()?.id == rel.id
                                TvVideoCard(
                                    video = rel,
                                    onClick = {
                                        showSuggestionsTray = false
                                        onRelatedClick(rel)
                                    },
                                    modifier = if (isFirst) Modifier.focusRequester(firstSuggestionFocus) else Modifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
